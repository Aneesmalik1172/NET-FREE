import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { db, isValidNetFastUserId, isValidPlanCode, PLAN_DURATION_DAYS } from "./firebase";
import { recordAuditLog } from "./adminAuth";

export async function registerGuestUser(
  authUid: string,
  userId: string,
  recoveryEmail?: string
): Promise<FirebaseFirestore.DocumentData> {
  if (!isValidNetFastUserId(userId)) {
    throw new Error("INVALID_ARGUMENT: userId must match NETFAST-XXXXXXXXXXXX.");
  }
  const userRef = db.collection("users").doc(authUid);
  const existingSnap = await userRef.get();
  if (existingSnap.exists) {
    return existingSnap.data()!;
  }

  const profileData: Record<string, unknown> = {
    authUid,
    userId,
    accountType: recoveryEmail ? "GOOGLE_LINKED" : "GUEST",
    premiumStatus: "FREE",
    activePlan: "NONE",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  };
  if (recoveryEmail) {
    profileData.recoveryEmail = recoveryEmail;
  }
  await userRef.set(profileData);
  const freshSnap = await userRef.get();
  return freshSnap.data()!;
}

export async function evaluateAndGetUserProfile(authUid: string): Promise<Record<string, unknown> | null> {
  const userRef = db.collection("users").doc(authUid);
  const snap = await userRef.get();
  if (!snap.exists) return null;
  const data = snap.data()!;

  const nowMs = Date.now();
  const expiryMs = data.subscriptionExpiry instanceof Timestamp ? data.subscriptionExpiry.toMillis() : 0;

  if (data.premiumStatus === "PREMIUM" && expiryMs > 0 && expiryMs <= nowMs) {
    await db.runTransaction(async (tx) => {
      const latest = await tx.get(userRef);
      if (!latest.exists) return;
      const latestData = latest.data()!;
      const latestExpiryMs =
        latestData.subscriptionExpiry instanceof Timestamp ? latestData.subscriptionExpiry.toMillis() : 0;
      if (latestData.premiumStatus === "PREMIUM" && latestExpiryMs > 0 && latestExpiryMs <= Date.now()) {
        tx.update(userRef, {
          premiumStatus: "FREE",
          activePlan: "NONE",
          updatedAt: FieldValue.serverTimestamp(),
        });
        tx.set(userRef.collection("history").doc(), {
          userId: String(latestData.userId),
          plan: String(latestData.activePlan || "NONE"),
          action: "EXPIRED",
          note: "Subscription expired based on server timestamp",
          createdAt: FieldValue.serverTimestamp(),
        });
      }
    });
    const refreshed = await userRef.get();
    return { ...refreshed.data(), serverTimeMs: nowMs };
  }

  return { ...data, serverTimeMs: nowMs };
}

async function findUserDocByNetFastId(userId: string) {
  if (!isValidNetFastUserId(userId)) {
    throw new Error("INVALID_ARGUMENT: Invalid NET FAST User ID.");
  }
  const querySnap = await db.collection("users").where("userId", "==", userId).limit(1).get();
  if (querySnap.empty) {
    throw new Error(`USER_NOT_FOUND: No user found with ID ${userId}.`);
  }
  return querySnap.docs[0];
}

export async function activatePremiumDirectly(
  actorUid: string,
  targetUserId: string,
  plan: string
): Promise<{ subscriptionExpiryMs: number }> {
  if (!isValidPlanCode(plan)) {
    throw new Error("INVALID_ARGUMENT: Invalid subscription plan.");
  }
  const userDoc = await findUserDocByNetFastId(targetUserId);
  const durationDays = PLAN_DURATION_DAYS[plan];
  const nowMs = Date.now();
  const expiryMs = nowMs + durationDays * 24 * 60 * 60 * 1000;

  await db.runTransaction(async (tx) => {
    tx.update(userDoc.ref, {
      premiumStatus: "PREMIUM",
      activePlan: plan,
      subscriptionStart: Timestamp.fromMillis(nowMs),
      subscriptionExpiry: Timestamp.fromMillis(expiryMs),
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(userDoc.ref.collection("history").doc(), {
      userId: targetUserId,
      plan,
      action: "DIRECT_ACTIVATION",
      note: `Directly activated ${plan} (${durationDays} days) by owner`,
      createdAt: FieldValue.serverTimestamp(),
    });
  });

  await recordAuditLog(actorUid, "DIRECT_ACTIVATE_PREMIUM", targetUserId, `Activated ${plan}`);
  return { subscriptionExpiryMs: expiryMs };
}

export async function extendPremium(
  actorUid: string,
  targetUserId: string,
  plan: string
): Promise<{ subscriptionExpiryMs: number }> {
  if (!isValidPlanCode(plan)) {
    throw new Error("INVALID_ARGUMENT: Invalid extension plan.");
  }
  const userDoc = await findUserDocByNetFastId(targetUserId);
  const addDays = PLAN_DURATION_DAYS[plan];

  const expiryMs = await db.runTransaction(async (tx) => {
    const fresh = await tx.get(userDoc.ref);
    const data = fresh.data()!;
    const nowMs = Date.now();
    const currentExpiryMs =
      data.subscriptionExpiry instanceof Timestamp ? data.subscriptionExpiry.toMillis() : 0;
    const baseMs = currentExpiryMs > nowMs && data.premiumStatus === "PREMIUM" ? currentExpiryMs : nowMs;
    const nextExpiryMs = baseMs + addDays * 24 * 60 * 60 * 1000;

    tx.update(userDoc.ref, {
      premiumStatus: "PREMIUM",
      activePlan: data.activePlan && data.activePlan !== "NONE" ? data.activePlan : plan,
      subscriptionStart: data.subscriptionStart || Timestamp.fromMillis(nowMs),
      subscriptionExpiry: Timestamp.fromMillis(nextExpiryMs),
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(userDoc.ref.collection("history").doc(), {
      userId: targetUserId,
      plan,
      action: "EXTENDED",
      note: `Extended subscription by ${addDays} days (${plan})`,
      createdAt: FieldValue.serverTimestamp(),
    });
    return nextExpiryMs;
  });

  await recordAuditLog(actorUid, "EXTEND_PREMIUM", targetUserId, `Extended by ${plan}`);
  return { subscriptionExpiryMs: expiryMs };
}

export async function revokePremium(actorUid: string, targetUserId: string): Promise<void> {
  const userDoc = await findUserDocByNetFastId(targetUserId);
  await db.runTransaction(async (tx) => {
    const fresh = await tx.get(userDoc.ref);
    const prevPlan = String(fresh.data()?.activePlan || "NONE");
    tx.update(userDoc.ref, {
      premiumStatus: "FREE",
      activePlan: "NONE",
      subscriptionExpiry: Timestamp.fromMillis(Date.now()),
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(userDoc.ref.collection("history").doc(), {
      userId: targetUserId,
      plan: prevPlan,
      action: "REVOKED",
      note: "Premium subscription revoked by owner",
      createdAt: FieldValue.serverTimestamp(),
    });
  });

  await recordAuditLog(actorUid, "REVOKE_PREMIUM", targetUserId, "Revoked Premium access");
}

export async function sweepExpiredSubscriptions(): Promise<number> {
  const nowTs = Timestamp.now();
  const expiredSnap = await db
    .collection("users")
    .where("premiumStatus", "==", "PREMIUM")
    .where("subscriptionExpiry", "<=", nowTs)
    .limit(200)
    .get();

  let count = 0;
  for (const doc of expiredSnap.docs) {
    const data = doc.data();
    await db.runTransaction(async (tx) => {
      tx.update(doc.ref, {
        premiumStatus: "FREE",
        activePlan: "NONE",
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.set(doc.ref.collection("history").doc(), {
        userId: String(data.userId),
        plan: String(data.activePlan || "NONE"),
        action: "EXPIRED",
        note: "Scheduled server-side subscription expiration",
        createdAt: FieldValue.serverTimestamp(),
      });
    });
    count++;
  }
  return count;
}

export async function getDashboardStatistics(): Promise<{
  totalUsers: number;
  freeUsers: number;
  premiumUsers: number;
  expiredSubscriptions: number;
  activeKeys: number;
  redeemedKeys: number;
}> {
  const [usersSnap, keysSnap] = await Promise.all([
    db.collection("users").get(),
    db.collection("premium_keys").get(),
  ]);

  let freeUsers = 0;
  let premiumUsers = 0;
  let expiredSubscriptions = 0;
  const nowMs = Date.now();

  for (const doc of usersSnap.docs) {
    const d = doc.data();
    const expiryMs = d.subscriptionExpiry instanceof Timestamp ? d.subscriptionExpiry.toMillis() : 0;
    if (d.premiumStatus === "PREMIUM" && (expiryMs === 0 || expiryMs > nowMs)) {
      premiumUsers++;
    } else {
      freeUsers++;
      if (expiryMs > 0 && expiryMs <= nowMs) {
        expiredSubscriptions++;
      }
    }
  }

  let activeKeys = 0;
  let redeemedKeys = 0;
  for (const doc of keysSnap.docs) {
    const status = doc.data().status;
    if (status === "UNUSED") activeKeys++;
    else if (status === "REDEEMED") redeemedKeys++;
  }

  return {
    totalUsers: usersSnap.size,
    freeUsers,
    premiumUsers,
    expiredSubscriptions,
    activeKeys,
    redeemedKeys,
  };
}
