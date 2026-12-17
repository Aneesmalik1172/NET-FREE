const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_anees_uid";
const OWNER_EMAIL = "aneesmalik1172@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("vpn_servers").get());
  await assertFails(unauthDb.collection("premium_keys").get());
  await assertFails(unauthDb.collection("app_settings").doc("config").get());
  await assertFails(unauthDb.collection("admin_audit_logs").get());
});

test("Authenticated user: valid FREE profile creation succeeds; self-elevation to PREMIUM fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      authUid: ALICE_UID,
      userId: "NETFAST-A1B2C3D4E5F6",
      accountType: "GOOGLE_LINKED",
      premiumStatus: "FREE",
      activePlan: "NONE",
      recoveryEmail: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attempt privilege escalation on create
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      authUid: BOB_UID,
      userId: "NETFAST-Z9Y8X7W6V5U4",
      accountType: "GUEST",
      premiumStatus: "PREMIUM",
      activePlan: "1_YEAR",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attempt self-elevation on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      premiumStatus: "PREMIUM",
      activePlan: "1_YEAR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Allowed partial update (accountType / recoveryEmail / updatedAt)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      recoveryEmail: "alice.recovery@example.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated user: cannot access another user's profile or private server-only collections", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("users").doc(BOB_UID).set({
      authUid: BOB_UID,
      userId: "NETFAST-BBBB11112222",
      accountType: "GUEST",
      premiumStatus: "FREE",
      activePlan: "NONE",
      createdAt: now,
      updatedAt: now,
    });
    await admin.collection("premium_keys").doc("hash_abc123").set({
      keyHash: "hash_abc123",
      keyPreview: "NF-****-****-****-1234",
      plan: "1_MONTH",
      durationDays: 30,
      status: "UNUSED",
      createdAt: now,
    });
    await admin.collection("vpn_server_secrets").doc("srv_fr").set({
      serverId: "srv_fr",
      managementApiUrl: "https://fr.internal/api",
      managementApiToken: "secret-token",
      updatedAt: now,
    });
    await admin.collection("app_settings").doc("private_contact").set({
      ownerWhatsApp: "923462455545",
      ownerEmail: OWNER_EMAIL,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("premium_keys").doc("hash_abc123").get());
  await assertFails(aliceDb.collection("premium_keys").get());
  await assertFails(aliceDb.collection("vpn_server_secrets").doc("srv_fr").get());
  await assertFails(aliceDb.collection("app_settings").doc("private_contact").get());
  await assertFails(aliceDb.collection("admin_config").doc("auth").get());
  await assertFails(aliceDb.collection("admin_audit_logs").get());
});

test("Email spoofing test: unverified owner email is rejected from admin actions", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(spoofedDb.collection("users").get());
  await assertFails(spoofedDb.collection("app_settings").doc("private_contact").get());
  await assertFails(
    spoofedDb.collection("vpn_servers").doc("srv_fr").set({
      name: "France - Paris",
      countryCode: "FR",
      city: "Paris",
      tier: "FREE",
      serverType: "STANDARD",
      enabled: true,
      configured: false,
      endpointHost: "",
      endpointPort: 51820,
      wireguardPublicKey: "",
      dnsPrimary: "1.1.1.1",
      dnsSecondary: "1.0.0.1",
      allowedIps: "0.0.0.0/0, ::/0",
      healthStatus: "NOT_CONFIGURED",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Verified owner admin: can manage vpn_servers, app_settings, and read premium_keys & audit logs", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("vpn_servers").doc("srv_fr").set({
      name: "France - Paris",
      countryCode: "FR",
      city: "Paris",
      tier: "FREE",
      serverType: "STANDARD",
      enabled: true,
      configured: false,
      endpointHost: "",
      endpointPort: 51820,
      wireguardPublicKey: "",
      dnsPrimary: "1.1.1.1",
      dnsSecondary: "1.0.0.1",
      allowedIps: "0.0.0.0/0, ::/0",
      healthStatus: "NOT_CONFIGURED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("app_settings").doc("config").set({
      ownerName: "ANEES MALIK",
      ownerTitle: "Founder, Developer & CEO",
      announcement: "Welcome to NET FAST",
      maintenanceMode: false,
      planPrices: { "1_WEEK": "$2.99", "1_MONTH": "$7.99" },
      cloudFunctionsBaseUrl: "",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("app_settings").doc("private_contact").set({
      ownerWhatsApp: "923462455545",
      ownerEmail: OWNER_EMAIL,
      updatedAt: now,
    })
  );

  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("premium_keys").get());
  await assertSucceeds(adminDb.collection("admin_audit_logs").get());

  // Ordinary signed-in user CAN read public vpn_servers and app_settings/config, CANNOT write them
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("vpn_servers").get());
  await assertSucceeds(aliceDb.collection("app_settings").doc("config").get());
  await assertFails(
    aliceDb.collection("vpn_servers").doc("srv_fr").update({ enabled: false, updatedAt: now })
  );
});
