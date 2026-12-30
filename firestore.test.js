const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "艾希亚指挥官",
    soulShards: 120,
    selectedHeroId: "iceya",
    selectedSkinId: "iceya_default",
    selectedPetId: "pet_wisp",
    atkLevel: 1,
    hpLevel: 0,
    critLevel: 0,
    energyLevel: 0,
    greedLevel: 0,
    unlockedHeroIds: ["iceya"],
    unlockedSkinIds: ["iceya_default"],
    unlockedPetIds: ["pet_wisp"],
    unlockedAchievementIds: [],
    bestEndlessFloor: 0,
    bestScore: 0,
    totalKills: 0,
    totalRuns: 0,
    totalSyntheses: 0,
    targetFps: 120,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboard(uid, ts) {
  return {
    userId: uid,
    playerName: "艾希亚指挥官",
    heroId: "iceya",
    skinId: "iceya_default",
    mode: "ENDLESS",
    endlessFloor: 12,
    score: 48200,
    kills: 340,
    visibility: "public",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoom(hostUid, ts) {
  return {
    hostUid,
    hostName: "艾希亚指挥官",
    roomCode: "SP7788",
    status: "WAITING",
    mode: "ENDLESS",
    floor: 1,
    seed: 123456,
    memberUids: [hostUid],
    maxPlayers: 4,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPlayerState(uid, ts) {
  return {
    userId: uid,
    playerName: "艾希亚指挥官",
    heroId: "iceya",
    skinId: "iceya_default",
    x: 320.5,
    y: 240.0,
    aimAngle: 0.75,
    hp: 100,
    maxHp: 120,
    weaponName: "苍蓝脉冲刃",
    firing: true,
    skillActive: false,
    kills: 15,
    alive: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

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

test("Unauthenticated users are blocked across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauth.collection("leaderboard").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("coop_rooms").where("status", "==", "WAITING").get());
});

test("Users collection: owner create, partial update, cross-user denial, and shadow field rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      soulShards: 350,
      atkLevel: 2,
      unlockedHeroIds: ["iceya", "lumina"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user read & write
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ soulShards: 999999, updatedAt: new Date(Date.now() - 500) }));

  // Reject immutable createdAt mutation
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field injection
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      soulShards: 400,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject list query on users
  await assertFails(alice.collection("users").get());
});

test("Leaderboard: owner writes, authenticated filtered list succeeds, unfiltered list & cross-user write fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(alice.collection("leaderboard").doc(ALICE_UID).set(validLeaderboard(ALICE_UID, ts)));
  await assertSucceeds(
    alice.collection("leaderboard").doc(ALICE_UID).update({
      endlessFloor: 18,
      score: 91000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered public leaderboard query succeeds for another authenticated user
  await assertSucceeds(bob.collection("leaderboard").where("visibility", "==", "public").get());

  // Unfiltered query must fail
  await assertFails(bob.collection("leaderboard").get());

  // Bob cannot hijack Alice's leaderboard entry
  await assertFails(
    bob.collection("leaderboard").doc(ALICE_UID).update({
      score: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Co-op rooms & player states: create, join, telemetry sync, host start/finish, and terminal lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const roomId = "room_alpha_01";

  // Host creates room
  await assertSucceeds(alice.collection("coop_rooms").doc(roomId).set(validRoom(ALICE_UID, ts)));

  // Open room list query succeeds; unfiltered query fails
  await assertSucceeds(bob.collection("coop_rooms").where("status", "==", "WAITING").get());
  await assertFails(bob.collection("coop_rooms").get());

  // Bob joins WAITING room
  await assertSucceeds(
    bob.collection("coop_rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Alice and Bob sync player telemetry
  await assertSucceeds(
    alice.collection("coop_rooms").doc(roomId).collection("players").doc(ALICE_UID).set(validPlayerState(ALICE_UID, ts))
  );
  await assertSucceeds(
    bob.collection("coop_rooms").doc(roomId).collection("players").doc(BOB_UID).set(validPlayerState(BOB_UID, ts))
  );
  await assertSucceeds(
    alice.collection("coop_rooms").doc(roomId).collection("players").doc(BOB_UID).get()
  );

  // Non-member Charlie cannot read or write player telemetry
  await assertFails(charlie.collection("coop_rooms").doc(roomId).collection("players").doc(ALICE_UID).get());
  await assertFails(
    charlie.collection("coop_rooms").doc(roomId).collection("players").doc(CHARLIE_UID).set(validPlayerState(CHARLIE_UID, ts))
  );

  // Host starts game and finishes it
  await assertSucceeds(
    alice.collection("coop_rooms").doc(roomId).update({
      status: "PLAYING",
      floor: 2,
      seed: 987654,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Charlie cannot join PLAYING room
  await assertFails(
    charlie.collection("coop_rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Host marks room FINISHED
  await assertSucceeds(
    alice.collection("coop_rooms").doc(roomId).update({
      status: "FINISHED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: no further updates allowed after FINISHED
  await assertFails(
    alice.collection("coop_rooms").doc(roomId).update({
      floor: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
