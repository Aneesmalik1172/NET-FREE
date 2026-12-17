const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const USER_A = "NETFAST-A1B2C3D4E5F6";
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

test("Google-free user profile creation and bonus_tasks read/write work with schema validation", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    db.collection("users").doc(USER_A).set({
      authUid: USER_A,
      userId: USER_A,
      accountType: "GUEST",
      premiumStatus: "FREE",
      activePlan: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    db.collection("users").doc("INVALID_ID").set({
      authUid: "INVALID_ID",
      userId: "INVALID_ID",
      accountType: "GUEST",
      premiumStatus: "FREE",
      activePlan: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    db.collection("bonus_tasks").doc("bonus_1").set({
      platform: "YOUTUBE",
      title: "Subscribe on YouTube",
      url: "https://youtube.com/@netfast",
      rewardKey: "NF-TEST-1111-2222-3333",
      durationDays: 3,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(db.collection("bonus_tasks").get());
  await assertSucceeds(db.collection("users").doc(USER_A).collection("history").get());

  // Locked admin secrets remain denied
  await assertFails(db.collection("admin_config").doc("auth").get());
  await assertFails(db.collection("app_settings").doc("private_contact").get());
  await assertFails(db.collection("vpn_server_secrets").doc("srv_fr").get());
});
