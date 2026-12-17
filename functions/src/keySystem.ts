import * as crypto from "node:crypto";
import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { db, isValidNetFastUserId, isValidPlanCode, PLAN_DURATION_DAYS } from "./firebase";
import { recordAuditLog } from "./adminAuth";

const KEY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function randomSegment(length: number): string {
  const bytes = crypto.randomBytes(length);
  let out = "";
  for (let i = 0; i < length; i++) {
    out += KEY_ALPHABET[bytes[i] % KEY_ALPHABET.length];
  }
  return out;
}

export function generateRawKeyString(): string {
  return `NF-${randomSegment(4)}-${randomSegment(4)}-${randomSegment(4)}-${randomSegment(4)}`;
}

export function hashActivationKey(rawKey: string): string {
  const normalized = rawKey.trim().toUpperCase();
  return crypto.createHash("sha256").update(normalized).digest("hex");
}

export function maskActivationKey(rawKey: string): string {
  const normalized = rawKey.trim().toUpperCase();
  const suffix = normalized.slice(-4);
  return `NF-****-****-****-${suffix}`;
}

export async function generatePremiumKey(
  actorUid: string,
  plan: string,
  customDays?: number
): Promise<{
  rawKey: string;
  keyHash: string;
  keyPreview: string;
  plan: string;
  durationDays: number;
}> {
  let resolvedPlan = plan;
  let durationDays: number;

  if (plan === "CUSTOM") {
    const parsedDays = Number(customDays);
    if (!Number.isInteger(parsedDays) || parsedDays < 1 || parsedDays > 3650) {
      throw new Error("INVALID_ARGUMENT: customDays must be an integer between 1 and 3650.");
    }
    durationDays = parsedDays;
  } else {
    if (!isValidPlanCode(plan)) {
      throw new Error("INVALID_ARGUMENT: Unsupported subscription plan.");
    }
    durationDays = PLAN_DURATION_DAYS[plan];
  }

  const rawKey = generateRawKeyString();
  const keyHash = hashActivationKey(rawKey);
  const keyPreview = maskActivationKey(rawKey);

  await db.collection("premium_keys").doc(keyHash).set({
    keyHash,
    keyPreview,
    plan: resolvedPlan,
    durationDays,
    status: "UNUSED",
    createdAt: FieldValue.serverTimestamp(),
  });

  await recordAuditLog(
    actorUid,
    "GENERATE_PREMIUM_KEY",
    keyHash,
    `Generated ${resolvedPlan} (${durationDays} days) key (${keyPreview})`
  );

  return {
    rawKey,
    keyHash,
    keyPreview,
    plan: resolvedPlan,
    durationDays,
  };
}

export async function redeemPremiumKey(
  authUid: string,
  userId: string,
  rawKey: string
): Promise<{
  plan: string;
  durationDays: number;
  subscriptionExpiryMs: number;
}> {
  if (!isValidNetFastUserId(userId)) {
    throw new Error("INVALID_ARGUMENT: Invalid NET FAST User ID format.");
  }
  const normalizedKey = rawKey.trim().toUpperCase();
  if (!/^NF-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(normalizedKey)) {
    throw new Error("INVALID_KEY: Activation key format must be NF-XXXX-XXXX-XXXX-XXXX.");
  }

  const keyHash = hashActivationKey(normalizedKey);
  const keyRef = db.collection("premium_keys").doc(keyHash);
  const userRef = db.collection("users").doc(authUid);

  const result = await db.runTransaction(async (tx) => {
    const [keySnap, userSnap] = await Promise.all([tx.get(keyRef), tx.get(userRef)]);

    if (!keySnap.exists) {
      throw new Error("INVALID_KEY: Activation key not found.");
    }
    const keyData = keySnap.data()!;
    if (keyData.status !== "UNUSED") {
      throw new Error("KEY_ALREADY_USED: This activation key has already been redeemed or revoked.");
    }

    if (!userSnap.exists) {
      throw new Error("USER_NOT_FOUND: User profile must be registered before activating Premium.");
    }
    const userData = userSnap.data()!;
    if (userData.userId !== userId) {
      throw new Error("USER_MISMATCH: Provided User ID does not match the signed-in profile.");
    }

    const plan = String(keyData.plan);
    const durationDays = Number(keyData.durationDays || PLAN_DURATION_DAYS[plan] || 30);
    const nowMs = Date.now();
    const existingExpiryMs =
      userData.subscriptionExpiry instanceof Timestamp ? userData.subscriptionExpiry.toMillis() : 0;
    const baseMs = existingExpiryMs > nowMs && userData.premiumStatus === "PREMIUM" ? existingExpiryMs : nowMs;
    const newExpiryMs = baseMs + durationDays * 24 * 60 * 60 * 1000;

    const nowTs = Timestamp.fromMillis(nowMs);
    const expiryTs = Timestamp.fromMillis(newExpiryMs);

    tx.update(keyRef, {
      status: "REDEEMED",
      redeemedAt: FieldValue.serverTimestamp(),
      redeemedBy: userId,
      redeemedByAuthUid: authUid,
    });

    tx.update(userRef, {
      premiumStatus: "PREMIUM",
      activePlan: plan,
      subscriptionStart: userData.premiumStatus === "PREMIUM" && userData.subscriptionStart ? userData.subscriptionStart : nowTs,
      subscriptionExpiry: expiryTs,
      updatedAt: FieldValue.serverTimestamp(),
    });

    const historyRef = userRef.collection("history").doc();
    tx.set(historyRef, {
      userId,
      plan,
      action: "KEY_REDEEMED",
      note: `Redeemed key ${String(keyData.keyPreview || "")} (+${durationDays} days)`,
      createdAt: FieldValue.serverTimestamp(),
    });

    return { plan, durationDays, subscriptionExpiryMs: newExpiryMs };
  });

  return result;
}
