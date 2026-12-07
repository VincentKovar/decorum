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
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function baseMatchPayload(overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    hostUid: ALICE_UID,
    title: "Velvet Salon",
    roomCode: "DEC482",
    publicRoom: true,
    status: "waiting",
    maxPlayers: 4,
    memberUids: [ALICE_UID],
    seatOrder: [ALICE_UID],
    playerNames: { [ALICE_UID]: "Alice" },
    readyUids: [ALICE_UID],
    roundNumber: 1,
    maxRounds: 3,
    decreeSuit: "",
    decreeCardCode: "",
    leadSuit: "",
    currentTurnSeatId: "",
    dealerIndex: 0,
    trickNumber: 0,
    hands: {},
    bids: {},
    tricksWon: {},
    harmonyBonus: {},
    scores: { [ALICE_UID]: 0 },
    tableCards: [],
    lastTrickWinnerSeatId: "",
    lastTrickNote: "",
    winnerSeatId: "",
    updatedByUid: ALICE_UID,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Users: owner can create/read/update own profile; cross-user & unauthenticated denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  const profile = {
    userId: ALICE_UID,
    displayName: "Alice",
    email: "alice@example.com",
    notificationsEnabled: true,
    gamesPlayed: 0,
    gamesWon: 0,
    totalPrestige: 0,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(profile));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(profile));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamesPlayed: 1,
      gamesWon: 1,
      totalPrestige: 14,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user PII read/write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp & ghost key
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice2",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Room codes: atomic batch create succeeds, list denied, get works", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Standalone room_codes create without match fails existsAfter
  await assertFails(
    aliceDb.collection("room_codes").doc("DEC482").set({
      matchId: "match_orphan",
      hostUid: ALICE_UID,
      createdAt: now,
    })
  );

  // Atomic batch creating match + room_code succeeds
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("matches").doc("match_1"), baseMatchPayload());
  batch.set(aliceDb.collection("room_codes").doc("DEC482"), {
    matchId: "match_1",
    hostUid: ALICE_UID,
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Bob can look up a specific room code, but cannot list all room codes
  await assertSucceeds(bobDb.collection("room_codes").doc("DEC482").get());
  await assertFails(bobDb.collection("room_codes").get());
});

test("Matches: join, start game, gameplay turn, terminal lock, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").set(baseMatchPayload({ publicRoom: false }))
  );

  // Unfiltered query on matches must fail
  await assertFails(bobDb.collection("matches").get());

  // Private waiting match must not be exposed in public waiting query
  await assertSucceeds(
    bobDb
      .collection("matches")
      .where("publicRoom", "==", true)
      .where("status", "==", "waiting")
      .get()
  );

  // Bob joins waiting match
  await assertSucceeds(
    bobDb.collection("matches").doc("match_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatOrder: [ALICE_UID, BOB_UID],
      playerNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      readyUids: [ALICE_UID, BOB_UID],
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Host Alice starts game -> bidding
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").update({
      status: "bidding",
      roundNumber: 1,
      decreeSuit: "VELVET",
      decreeCardCode: "VELVET_13",
      leadSuit: "",
      currentTurnSeatId: ALICE_UID,
      dealerIndex: 0,
      trickNumber: 0,
      hands: {
        [ALICE_UID]: ["VELVET_14", "GILT_10"],
        [BOB_UID]: ["VELVET_09", "SAGE_12"],
      },
      bids: { [ALICE_UID]: -1, [BOB_UID]: -1 },
      tricksWon: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      harmonyBonus: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      scores: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      tableCards: [],
      lastTrickWinnerSeatId: "",
      lastTrickNote: "Decree Suit is Velvet",
      updatedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Non-member Charlie cannot read or modify active match
  await assertFails(charlieDb.collection("matches").doc("match_1").get());
  await assertFails(
    charlieDb.collection("matches").doc("match_1").update({
      lastTrickNote: "Hijack",
      updatedByUid: CHARLIE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Member query matches Kotlin repository
  await assertSucceeds(
    bobDb.collection("matches").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Finish the match -> terminal lock prevents further updates
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").update({
      status: "finished",
      winnerSeatId: ALICE_UID,
      scores: { [ALICE_UID]: 12, [BOB_UID]: 8 },
      updatedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("matches").doc("match_1").update({
      winnerSeatId: BOB_UID,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Chat messages: match members can send emoji chat; non-members denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_chat").set(baseMatchPayload())
  );
  await assertSucceeds(
    bobDb.collection("matches").doc("match_chat").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatOrder: [ALICE_UID, BOB_UID],
      playerNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      readyUids: [ALICE_UID, BOB_UID],
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("matches")
      .doc("match_chat")
      .collection("messages")
      .doc("msg_1")
      .set({
        matchId: "match_chat",
        senderUid: ALICE_UID,
        senderName: "Alice",
        text: "Good luck at the salon! 🎭👑",
        reactionEmoji: "🎭",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Scoped member list query succeeds
  await assertSucceeds(
    bobDb
      .collection("matches")
      .doc("match_chat")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Charlie cannot read unfiltered messages, Alice's messages, or send messages
  await assertFails(
    charlieDb
      .collection("matches")
      .doc("match_chat")
      .collection("messages")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("matches")
      .doc("match_chat")
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("matches")
      .doc("match_chat")
      .collection("messages")
      .doc("msg_1")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("matches")
      .doc("match_chat")
      .collection("messages")
      .doc("msg_bad")
      .set({
        matchId: "match_chat",
        senderUid: CHARLIE_UID,
        senderName: "Charlie",
        text: "Intruder",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: new Date(Date.now() - 1000),
      })
  );
});
