const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const CHARLIE_UID = "charlie_uid_303";
const CHAT_ALICE_BOB = "alice_uid_101_bob_uid_202";
const ALICE_CODE = "AL1CE7";
const BOB_CODE = "B0B99K";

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

test("PublicProfile & UserCodeLookup: 6-char code creation, get lookup, and no listing scraping", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      userCode: ALICE_CODE,
      online: true,
      discoverable: true,
      statusText: "Available",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("userCodes").doc(ALICE_CODE).set({
      userId: ALICE_UID,
      displayName: "Alice",
      userCode: ALICE_CODE,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can look up Alice by exact 6-char code
  await assertSucceeds(bobDb.collection("userCodes").doc(ALICE_CODE).get());
  // Bob cannot list all userCodes
  await assertFails(bobDb.collection("userCodes").get());
  // Bob cannot hijack Alice's code lookup
  await assertFails(
    bobDb.collection("userCodes").doc(ALICE_CODE).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserContacts: owner can save and block contacts, other users denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      peerId: BOB_UID,
      peerName: "Bob",
      peerCode: BOB_CODE,
      saved: true,
      blocked: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );

  // Bob cannot read or modify Alice's private contacts
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).update({
      blocked: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Block enforcement: blocking user prevents peer from sending messages or removing block", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create unblocked thread & send message
  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ALICE_BOB).set({
      participantIds: [ALICE_UID, BOB_UID],
      blockedBy: [],
      lastMessageText: "Hey Bob!",
      lastSenderId: ALICE_UID,
      lastSenderName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ALICE_BOB).collection("messages").doc("msg_1").set({
      chatId: CHAT_ALICE_BOB,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantIds: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Hey Bob!",
      createdAt: new Date(Date.now() - 5000),
    })
  );

  // Alice blocks Bob in the chat thread
  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ALICE_BOB).update({
      blockedBy: [ALICE_UID],
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Bob CANNOT remove Alice's block
  await assertFails(
    bobDb.collection("chats").doc(CHAT_ALICE_BOB).update({
      blockedBy: [],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob CANNOT send a message while blocked
  await assertFails(
    bobDb.collection("chats").doc(CHAT_ALICE_BOB).collection("messages").doc("msg_blocked").set({
      chatId: CHAT_ALICE_BOB,
      senderId: BOB_UID,
      senderName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Why did you block me?",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Alice unblocks Bob -> Bob can message again
  await assertSucceeds(
    aliceDb.collection("chats").doc(CHAT_ALICE_BOB).update({
      blockedBy: [],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc(CHAT_ALICE_BOB).collection("messages").doc("msg_2").set({
      chatId: CHAT_ALICE_BOB,
      senderId: BOB_UID,
      senderName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      messageType: "TEXT",
      text: "Glad we're back!",
      createdAt: new Date(Date.now() - 200),
    })
  );

  // Charlie cannot read or write
  await assertFails(charlieDb.collection("chats").doc(CHAT_ALICE_BOB).get());
});
