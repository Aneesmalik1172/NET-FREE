import express, { Request, Response } from "express";
import cors from "cors";
import { onRequest } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { FieldValue } from "firebase-admin/firestore";
import { adminAuth, db } from "./firebase";
import {
  loginAdminWithPassword,
  recordAuditLog,
  setOrRotateAdminPassword,
  verifyAdminSessionToken,
  verifyOwnerFirebaseToken,
} from "./adminAuth";
import { generatePremiumKey, redeemPremiumKey } from "./keySystem";
import {
  activatePremiumDirectly,
  evaluateAndGetUserProfile,
  extendPremium,
  getDashboardStatistics,
  registerGuestUser,
  revokePremium,
  sweepExpiredSubscriptions,
} from "./userSubscriptions";
import { provisionVpnPeerSession, upsertVpnServer } from "./vpnControl";

const app = express();
app.use(cors({ origin: false }));
app.use(express.json({ limit: "64kb" }));

async function verifyFirebaseUser(req: Request): Promise<{ uid: string; email?: string; emailVerified: boolean }> {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw new Error("UNAUTHORIZED: Missing Firebase Auth Bearer token.");
  }
  const decoded = await adminAuth.verifyIdToken(authHeader.slice(7).trim());
  return {
    uid: decoded.uid,
    email: decoded.email,
    emailVerified: Boolean(decoded.email_verified),
  };
}

async function requireAdminSession(req: Request): Promise<{ uid: string; email: string }> {
  const owner = await verifyOwnerFirebaseToken(req.headers.authorization);
  const sessionToken = req.headers["x-admin-session"] as string | undefined;
  if (!verifyAdminSessionToken(sessionToken, owner.uid)) {
    throw new Error("ADMIN_SESSION_REQUIRED: Invalid or expired admin session.");
  }
  return owner;
}

function sendError(res: Response, err: unknown): void {
  const message = err instanceof Error ? err.message : "Internal server error";
  const status = message.startsWith("UNAUTHORIZED")
    ? 401
    : message.startsWith("FORBIDDEN") || message.startsWith("ADMIN_SESSION_REQUIRED") || message.startsWith("PREMIUM_REQUIRED")
    ? 403
    : message.startsWith("RATE_LIMITED")
    ? 429
    : message.startsWith("USER_NOT_FOUND") || message.startsWith("SERVER_NOT_FOUND")
    ? 404
    : 400;
  res.status(status).json({ ok: false, error: message });
}

// --- User Endpoints ---
app.post("/registerGuestUser", async (req, res) => {
  try {
    const caller = await verifyFirebaseUser(req);
    const { userId } = req.body as { userId?: string };
    const profile = await registerGuestUser(
      caller.uid,
      String(userId || ""),
      caller.emailVerified ? caller.email : undefined
    );
    res.json({ ok: true, profile });
  } catch (err) {
    sendError(res, err);
  }
});

app.get("/getUserProfile", async (req, res) => {
  try {
    const caller = await verifyFirebaseUser(req);
    const profile = await evaluateAndGetUserProfile(caller.uid);
    res.json({ ok: true, profile });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/redeemPremiumKey", async (req, res) => {
  try {
    const caller = await verifyFirebaseUser(req);
    const { userId, activationKey } = req.body as { userId?: string; activationKey?: string };
    const result = await redeemPremiumKey(caller.uid, String(userId || ""), String(activationKey || ""));
    res.json({ ok: true, ...result });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/checkSubscriptionExpiry", async (req, res) => {
  try {
    const caller = await verifyFirebaseUser(req);
    const profile = await evaluateAndGetUserProfile(caller.uid);
    res.json({ ok: true, profile });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/provisionVpnPeer", async (req, res) => {
  try {
    const caller = await verifyFirebaseUser(req);
    const { serverId, clientPublicKey } = req.body as { serverId?: string; clientPublicKey?: string };
    const config = await provisionVpnPeerSession(caller.uid, String(serverId || ""), String(clientPublicKey || ""));
    res.json({ ok: true, config });
  } catch (err) {
    sendError(res, err);
  }
});

// --- Admin Authentication Endpoints ---
app.post("/adminLogin", async (req, res) => {
  try {
    const owner = await verifyOwnerFirebaseToken(req.headers.authorization);
    const { password } = req.body as { password?: string };
    const result = await loginAdminWithPassword(owner.uid, owner.email, String(password || ""));
    res.json({ ok: true, ...result });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/adminSetupInitialPassword", async (req, res) => {
  try {
    const owner = await verifyOwnerFirebaseToken(req.headers.authorization);
    const configSnap = await db.collection("admin_config").doc("auth").get();
    if (configSnap.exists) {
      throw new Error("FORBIDDEN: Admin password is already initialized. Use adminLogin instead.");
    }
    const { newPassword } = req.body as { newPassword?: string };
    await setOrRotateAdminPassword(owner.uid, String(newPassword || ""));
    res.json({ ok: true });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/adminChangePassword", async (req, res) => {
  try {
    const owner = await requireAdminSession(req);
    const { currentPassword, newPassword } = req.body as { currentPassword?: string; newPassword?: string };
    await setOrRotateAdminPassword(owner.uid, String(newPassword || ""), String(currentPassword || ""));
    res.json({ ok: true });
  } catch (err) {
    sendError(res, err);
  }
});

// --- Admin Privileged Endpoints ---
app.post("/generatePremiumKey", async (req, res) => {
  try {
    const owner = await requireAdminSession(req);
    const { plan, customDays } = req.body as { plan?: string; customDays?: number };
    const generated = await generatePremiumKey(owner.uid, String(plan || ""), customDays);
    res.json({ ok: true, ...generated });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/activatePremiumDirectly", async (req, res) => {
  try {
    const owner = await requireAdminSession(req);
    const { userId, plan } = req.body as { userId?: string; plan?: string };
    const result = await activatePremiumDirectly(owner.uid, String(userId || ""), String(plan || ""));
    res.json({ ok: true, ...result });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/extendPremium", async (req, res) => {
  try {
    const owner = await requireAdminSession(req);
    const { userId, plan } = req.body as { userId?: string; plan?: string };
    const result = await extendPremium(owner.uid, String(userId || ""), String(plan || ""));
    res.json({ ok: true, ...result });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/revokePremium", async (req, res) => {
  try {
    const owner = await requireAdminSession(req);
    const { userId } = req.body as { userId?: string };
    await revokePremium(owner.uid, String(userId || ""));
    res.json({ ok: true });
  } catch (err) {
    sendError(res, err);
  }
});

app.get("/listUsers", async (req, res) => {
  try {
    await requireAdminSession(req);
    const query = String(req.query.userId || "").trim().toUpperCase();
    let snap;
    if (query) {
      snap = await db.collection("users").where("userId", "==", query).limit(20).get();
    } else {
      snap = await db.collection("users").orderBy("createdAt", "desc").limit(100).get();
    }
    const users = snap.docs.map((d) => ({ authUid: d.id, ...d.data() }));
    res.json({ ok: true, users });
  } catch (err) {
    sendError(res, err);
  }
});

app.get("/getDashboardStatistics", async (req, res) => {
  try {
    await requireAdminSession(req);
    const stats = await getDashboardStatistics();
    res.json({ ok: true, stats });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/manageVPNServers", async (req, res) => {
  try {
    const owner = await requireAdminSession(req);
    const serverId = await upsertVpnServer(owner.uid, req.body);
    res.json({ ok: true, serverId });
  } catch (err) {
    sendError(res, err);
  }
});

app.post("/updateAppSettings", async (req, res) => {
  try {
    const owner = await requireAdminSession(req);
    const { planPrices, announcement, maintenanceMode, ownerName, ownerTitle, ownerWhatsApp, ownerEmail } = req.body;
    await db.collection("app_settings").doc("config").set(
      {
        ownerName: String(ownerName || "ANEES MALIK"),
        ownerTitle: String(ownerTitle || "Founder, Developer & CEO"),
        announcement: String(announcement || ""),
        maintenanceMode: Boolean(maintenanceMode),
        planPrices: planPrices || {},
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    if (ownerWhatsApp || ownerEmail) {
      const contactUpdate: Record<string, unknown> = { updatedAt: FieldValue.serverTimestamp() };
      if (ownerWhatsApp) contactUpdate.ownerWhatsApp = String(ownerWhatsApp);
      if (ownerEmail) contactUpdate.ownerEmail = String(ownerEmail);
      await db.collection("app_settings").doc("private_contact").set(contactUpdate, { merge: true });
    }
    await recordAuditLog(owner.uid, "UPDATE_APP_SETTINGS", "app_settings", "Updated app prices/settings");
    res.json({ ok: true });
  } catch (err) {
    sendError(res, err);
  }
});

export const api = onRequest({ region: "us-central1", cors: false }, app);

export const scheduledExpirySweep = onSchedule("every 1 hours", async () => {
  const expiredCount = await sweepExpiredSubscriptions();
  console.log(`NET FAST scheduled expiry sweep processed ${expiredCount} expired subscriptions.`);
});
