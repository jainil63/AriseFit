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

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("hunters").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("guilds").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("accountability_feed").where("visibility", "==", "PUBLIC").get());
});

test("User profile & subcollections (workouts, routines, daily_logs) enforce strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  // Alice creates her profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Sung Jin-Woo",
      fitnessGoal: "MONARCH_BALANCE",
      targetBodyZones: ["CHEST", "BACK", "LEGS"],
      restingHeartRate: 54,
      hrvMs: 78,
      sleepHours: 7.5,
      fatiguePercent: 22,
      bodyWeightKg: 74.5,
      heightCm: 178.0,
      age: 24,
      bodyType: "SKINNY",
      onboardingCompleted: false,
      dailySteps: 8400,
      sorenessLevel: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice updates body onboarding fields (valid) and invalid bodyType is rejected
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bodyType: "MEDIUM",
      heightCm: 179.0,
      age: 25,
      bodyWeightKg: 76.0,
      onboardingCompleted: true,
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bodyType: "INVALID_TYPE",
      updatedAt: pastDate(1500),
    })
  );

  // Bob cannot read or update Alice's private profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastDate(1000) }));

  // Alice creates and updates a workout log
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").doc("w_1").set({
      userId: ALICE_UID,
      title: "Shadow Chest Press",
      bodyZone: "CHEST",
      rankDifficulty: "B",
      durationMinutes: 45,
      totalVolumeKg: 4200.0,
      setsCompleted: 16,
      repsCompleted: 140,
      xpEarned: 320,
      rpe: 8,
      dateKey: "2026-12-02",
      exercisesSummary: "Bench Press 4x8, Incline DB 4x10",
      aiAdjusted: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workouts").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workouts").get());

  // Alice creates and toggles a daily routine
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("routines").doc("r_1").set({
      userId: ALICE_UID,
      title: "Morning 5km Run",
      scheduledTime: "06:30",
      category: "FITNESS",
      targetBodyZone: "CARDIO",
      xpReward: 100,
      active: true,
      streakCount: 4,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("routines").doc("r_1").update({
      lastCompletedDate: "2026-12-02",
      streakCount: 5,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("routines").doc("r_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_logs").doc("2026-12-02").set({
      id: "2026-12-02",
      userId: ALICE_UID,
      dateKey: "2026-12-02",
      workoutsCount: 1,
      routinesCompleted: 2,
      routinesTotal: 4,
      compliancePercent: 50,
      xpEarned: 420,
      intensityLevel: 3,
      bodyZonesTrained: ["CHEST"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid daily log write
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_logs").doc("2026-12-02").set({
      userId: ALICE_UID,
      dateKey: "2026-12-02",
      workoutsCount: 1,
      routinesCompleted: 2,
      routinesTotal: 4,
      compliancePercent: 50,
      xpEarned: 420,
      intensityLevel: 3,
      bodyZonesTrained: ["CHEST"],
      readinessScore: 84,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Hunters leaderboard supports non-existent self get, public ranking queries, and +1 rally boosts only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  // Regression check: reading non-existent hunter doc before creation must succeed (not PERMISSION_DENIED)
  await assertSucceeds(aliceDb.collection("hunters").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("hunters").doc(ALICE_UID).set({
      userId: ALICE_UID,
      hunterName: "JinWoo",
      rankTier: "S",
      level: 14,
      totalXp: 4200,
      complianceRate: 92,
      streakDays: 12,
      weeklyWorkouts: 5,
      strStat: 28,
      agiStat: 24,
      vitStat: 22,
      endStat: 20,
      disStat: 30,
      boostsReceived: 0,
      lastActiveDate: "2026-12-02",
      visibility: "PUBLIC",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered public leaderboard query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("hunters").where("visibility", "==", "PUBLIC").get());
  await assertFails(aliceDb.collection("hunters").get());

  // Bob can send a +1 boost to Alice
  await assertSucceeds(
    bobDb.collection("hunters").doc(ALICE_UID).update({
      boostsReceived: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob CANNOT inflate Alice's XP or jump boosts by +5
  await assertFails(
    bobDb.collection("hunters").doc(ALICE_UID).update({
      totalXp: 999999,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("hunters").doc(ALICE_UID).update({
      boostsReceived: 10,
      updatedAt: pastDate(500),
    })
  );
});

test("Guilds, invite codes, and shared accountability feed enforce membership & query parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("guilds").doc("ahjin_squad").set({
      name: "Ahjin Guild",
      inviteCode: "AHJIN01",
      leaderId: ALICE_UID,
      memberUids: [ALICE_UID],
      focusGoal: "Daily Quest 100%",
      visibility: "PUBLIC",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("guild_invites").doc("AHJIN01").set({
      guildId: "ahjin_squad",
      leaderId: ALICE_UID,
      guildName: "Ahjin Guild",
      createdAt: created,
    })
  );

  // Listing guild_invites is forbidden (prevents scraping)
  await assertFails(bobDb.collection("guild_invites").get());
  await assertSucceeds(bobDb.collection("guild_invites").doc("AHJIN01").get());

  // Bob cannot post to Ahjin Guild feed before joining
  await assertFails(
    bobDb.collection("accountability_feed").doc("evt_bad").set({
      guildId: "ahjin_squad",
      userId: BOB_UID,
      hunterName: "Igris",
      rankTier: "A",
      eventType: "WORKOUT",
      summary: "Sneaking in",
      xpEarned: 150,
      compliancePercent: 80,
      visibility: "PUBLIC",
      memberUids: [ALICE_UID],
      createdAt: created,
    })
  );

  // Bob joins public guild
  await assertSucceeds(
    bobDb.collection("guilds").doc("ahjin_squad").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(2000),
    })
  );

  // Now Bob can post to accountability_feed
  await assertSucceeds(
    bobDb.collection("accountability_feed").doc("evt_1").set({
      guildId: "ahjin_squad",
      userId: BOB_UID,
      hunterName: "Igris",
      rankTier: "A",
      eventType: "WORKOUT",
      summary: "Cleared B-Rank Back & Core Dungeon (+280 XP)",
      xpEarned: 280,
      compliancePercent: 100,
      visibility: "PUBLIC",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: pastDate(1000),
    })
  );

  // Filtered query matches rule; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("accountability_feed").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(aliceDb.collection("accountability_feed").get());
});
