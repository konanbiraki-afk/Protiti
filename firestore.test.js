const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

function buildProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice Learner",
    email: "alice@example.com",
    totalXp: 120,
    currentStreak: 3,
    longestStreak: 5,
    lastStudyEpochDay: 20429,
    todayEpochDay: 20429,
    todayStudiedCount: 12,
    todayXp: 60,
    totalStudySeconds: 420,
    totalQuestionsAnswered: 18,
    totalCorrectAnswers: 15,
    revisionAttempts: 4,
    revisionSuccesses: 3,
    unlockedAchievements: ["first_steps"],
    dailyChallengeDate: "2026-12-07",
    dailyChallengeCompleted: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildSettingsPayload(ts) {
  return {
    themeId: "MIDNIGHT_CYAN",
    fontSizeScale: "MEDIUM",
    dailyTarget: 20,
    reminderEnabled: true,
    reminderHour: 20,
    reminderMinute: 0,
    notificationMode: "SOUND",
    preferTypingRecall: true,
    autoPlayHaptics: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildProgressPayload(ts) {
  return {
    categoryId: "ENGLISH_VOCAB",
    serial: 1,
    easeFactor: 2.5,
    intervalDays: 1,
    repetitions: 1,
    lapses: 0,
    dueEpochDay: 20430,
    lastReviewedEpochDay: 20429,
    correctCount: 1,
    wrongCount: 0,
    activeMistake: false,
    lastAttemptToken: "attempt_1",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("progress").get());
});

test("Authenticated owner: profile, settings, progress, daily_stats, and history create & update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalXp: 150,
      todayStudiedCount: 15,
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set(buildSettingsPayload(created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").update({
      themeId: "SLATE_EMERALD",
      fontSizeScale: "LARGE",
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("termi_1").set(buildProgressPayload(created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("termi_1").update({
      easeFactor: 2.6,
      intervalDays: 6,
      repetitions: 2,
      dueEpochDay: 20435,
      correctCount: 2,
      activeMistake: false,
      lastAttemptToken: "attempt_2",
      updatedAt: updated,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("progress").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_stats").doc("2026-12-07").set({
      dateKey: "2026-12-07",
      epochDay: 20429,
      studiedCount: 10,
      correctCount: 9,
      xpEarned: 60,
      studySeconds: 180,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("sess_001").set({
      mode: "FLASHCARD",
      categoryId: "ENGLISH_VOCAB",
      localDate: "2026-12-07",
      itemsPracticed: 10,
      correctCount: 9,
      xpAwarded: 60,
      durationSeconds: 180,
      createdAt: created,
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's profile or subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = new Date(Date.now() - 5000);
    await db.collection("users").doc(BOB_UID).set(buildProfilePayload(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("progress").doc("termi_1").set(buildProgressPayload(ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ totalXp: 999, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("progress").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("progress").doc("termi_2").set(buildProgressPayload(new Date(Date.now() - 1000))));
});

test("Security bounds: rejects extra @DocumentId 'id', immutable createdAt tampering, future timestamps, and ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("termi_1").set(buildProgressPayload(created))
  );

  // Reject ghost/id field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("termi_2").set({
      ...buildProgressPayload(created),
      id: "termi_2",
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("termi_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("termi_3").set(
      buildProgressPayload(new Date(Date.now() + 60000))
    )
  );

  // Reject invalid enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      ...buildSettingsPayload(created),
      themeId: "UNKNOWN_THEME",
    })
  );

  // Reject history mutation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("sess_001").set({
      mode: "MCQ",
      categoryId: "ENGLISH_MCQ",
      localDate: "2026-12-07",
      itemsPracticed: 5,
      correctCount: 4,
      xpAwarded: 40,
      durationSeconds: 90,
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("sess_001").update({
      xpAwarded: 999,
    })
  );

  // Custom imported category IDs succeed while invalid characters fail
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("pack_custom_1").set({
      ...buildProgressPayload(created),
      categoryId: "bangla_grammar",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("pack_bad_1").set({
      ...buildProgressPayload(created),
      categoryId: "bad/category!",
    })
  );
});
