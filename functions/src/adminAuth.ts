import * as crypto from "node:crypto";
import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { db, adminAuth, OWNER_EMAIL } from "./firebase";

const SESSION_SECRET =
  process.env.ADMIN_SESSION_SECRET || crypto.randomBytes(32).toString("hex");
const MAX_FAILED_ATTEMPTS = 5;
const LOCKOUT_MS = 15 * 60 * 1000;
const SESSION_TTL_MS = 30 * 60 * 1000;

export function hashPassword(password: string, saltHex?: string): { hash: string; salt: string } {
  const salt = saltHex || crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(password, salt, 64);
  return { hash: derived.toString("hex"), salt };
}

export function verifyPassword(password: string, salt: string, expectedHash: string): boolean {
  const derived = crypto.scryptSync(password, salt, 64);
  const expectedBuf = Buffer.from(expectedHash, "hex");
  if (derived.length !== expectedBuf.length) return false;
  return crypto.timingSafeEqual(derived, expectedBuf);
}

export async function recordAuditLog(actorUid: string, action: string, targetId: string, details: string): Promise<void> {
  await db.collection("admin_audit_logs").add({
    actorUid,
    action,
    targetId,
    details: details.slice(0, 500),
    createdAt: FieldValue.serverTimestamp(),
  });
}

export async function verifyOwnerFirebaseToken(authHeader: string | undefined): Promise<{ uid: string; email: string }> {
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw new Error("UNAUTHORIZED: Missing Bearer Firebase ID token.");
  }
  const idToken = authHeader.slice(7).trim();
  const decoded = await adminAuth.verifyIdToken(idToken);
  const email = (decoded.email || "").toLowerCase();
  const adminDoc = await db.collection("admins").doc(decoded.uid).get();
  const isOwnerEmail = decoded.email_verified === true && email === OWNER_EMAIL;
  if (!adminDoc.exists && !isOwnerEmail) {
    throw new Error("FORBIDDEN: Caller is not an authorized NET FAST owner.");
  }
  return { uid: decoded.uid, email };
}

export function createAdminSessionToken(uid: string): { token: string; expiresAtMs: number } {
  const expiresAtMs = Date.now() + SESSION_TTL_MS;
  const payload = Buffer.from(JSON.stringify({ uid, exp: expiresAtMs })).toString("base64url");
  const sig = crypto.createHmac("sha256", SESSION_SECRET).update(payload).digest("base64url");
  return { token: `${payload}.${sig}`, expiresAtMs };
}

export function verifyAdminSessionToken(sessionToken: string | undefined, expectedUid: string): boolean {
  if (!sessionToken || !sessionToken.includes(".")) return false;
  const [payload, sig] = sessionToken.split(".", 2);
  const expectedSig = crypto.createHmac("sha256", SESSION_SECRET).update(payload).digest("base64url");
  const sigBuf = Buffer.from(sig);
  const expBuf = Buffer.from(expectedSig);
  if (sigBuf.length !== expBuf.length || !crypto.timingSafeEqual(sigBuf, expBuf)) return false;
  try {
    const parsed = JSON.parse(Buffer.from(payload, "base64url").toString("utf8")) as { uid: string; exp: number };
    return parsed.uid === expectedUid && typeof parsed.exp === "number" && Date.now() < parsed.exp;
  } catch {
    return false;
  }
}

export async function loginAdminWithPassword(
  ownerUid: string,
  ownerEmail: string,
  password: string
): Promise<{
  sessionToken: string;
  expiresAtMs: number;
  mustChangeInitialPassword: boolean;
}> {
  const limitRef = db.collection("admin_rate_limits").doc(ownerUid);
  const limitSnap = await limitRef.get();
  const nowMs = Date.now();

  if (limitSnap.exists) {
    const data = limitSnap.data()!;
    const lockedUntilMs = Number(data.lockedUntilMs || 0);
    if (lockedUntilMs > nowMs) {
      const waitSec = Math.ceil((lockedUntilMs - nowMs) / 1000);
      await recordAuditLog(ownerUid, "ADMIN_LOGIN_BLOCKED", ownerUid, `Rate limited for ${waitSec}s`);
      throw new Error(`RATE_LIMITED: Too many failed attempts. Try again in ${waitSec}s.`);
    }
  }

  const configRef = db.collection("admin_config").doc("auth");
  const configSnap = await configRef.get();

  let passwordValid = false;
  let mustChangeInitialPassword = false;

  if (!configSnap.exists) {
    const initialPw = process.env.INITIAL_ADMIN_PASSWORD || "";
    if (!initialPw) {
      throw new Error(
        "SETUP_REQUIRED: Initial admin password is not configured on backend. Use first-time owner setup or set INITIAL_ADMIN_PASSWORD."
      );
    }
    const a = Buffer.from(password);
    const b = Buffer.from(initialPw);
    passwordValid = a.length === b.length && crypto.timingSafeEqual(a, b);
    if (passwordValid) {
      const { hash, salt } = hashPassword(initialPw);
      await configRef.set({
        passwordHash: hash,
        passwordSalt: salt,
        mustChangeInitialPassword: true,
        updatedAt: FieldValue.serverTimestamp(),
      });
      mustChangeInitialPassword = true;
    }
  } else {
    const cfg = configSnap.data()!;
    passwordValid = verifyPassword(password, String(cfg.passwordSalt), String(cfg.passwordHash));
    mustChangeInitialPassword = Boolean(cfg.mustChangeInitialPassword);
  }

  if (!passwordValid) {
    const prevAttempts = limitSnap.exists ? Number(limitSnap.data()!.failedAttempts || 0) : 0;
    const nextAttempts = prevAttempts + 1;
    const lockedUntilMs = nextAttempts >= MAX_FAILED_ATTEMPTS ? nowMs + LOCKOUT_MS : 0;
    await limitRef.set({
      failedAttempts: nextAttempts,
      lockedUntilMs,
      updatedAt: Timestamp.now(),
    });
    await recordAuditLog(ownerUid, "ADMIN_LOGIN_FAILED", ownerUid, `Failed login attempt #${nextAttempts} (${ownerEmail})`);
    throw new Error("INVALID_CREDENTIALS: Incorrect admin password.");
  }

  // Clear rate limit on success
  await limitRef.set({
    failedAttempts: 0,
    lockedUntilMs: 0,
    updatedAt: Timestamp.now(),
  });

  // Ensure owner doc exists in admins/{uid}
  await db.collection("admins").doc(ownerUid).set(
    {
      email: ownerEmail,
      role: "OWNER",
      createdAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  const session = createAdminSessionToken(ownerUid);
  await recordAuditLog(ownerUid, "ADMIN_LOGIN_SUCCESS", ownerUid, `Owner ${ownerEmail} authenticated`);
  return {
    sessionToken: session.token,
    expiresAtMs: session.expiresAtMs,
    mustChangeInitialPassword,
  };
}

export async function setOrRotateAdminPassword(
  ownerUid: string,
  newPassword: string,
  currentPassword?: string
): Promise<void> {
  if (typeof newPassword !== "string" || newPassword.length < 10) {
    throw new Error("INVALID_ARGUMENT: New admin password must be at least 10 characters.");
  }
  const configRef = db.collection("admin_config").doc("auth");
  const configSnap = await configRef.get();

  if (configSnap.exists) {
    if (!currentPassword) {
      throw new Error("INVALID_ARGUMENT: Current password is required to change password.");
    }
    const cfg = configSnap.data()!;
    if (!verifyPassword(currentPassword, String(cfg.passwordSalt), String(cfg.passwordHash))) {
      await recordAuditLog(ownerUid, "ADMIN_PASSWORD_CHANGE_FAILED", ownerUid, "Current password mismatch");
      throw new Error("INVALID_CREDENTIALS: Current password is incorrect.");
    }
  }

  const { hash, salt } = hashPassword(newPassword);
  await configRef.set({
    passwordHash: hash,
    passwordSalt: salt,
    mustChangeInitialPassword: false,
    updatedAt: FieldValue.serverTimestamp(),
  });
  await recordAuditLog(ownerUid, "ADMIN_PASSWORD_UPDATED", ownerUid, "Admin password rotated securely with scrypt");
}
