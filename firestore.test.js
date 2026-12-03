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
const ADMIN_UID = "admin_epannxd";
const THREAD_ID = "alice_123_bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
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

function validUserPayload(uid, displayName = "Penonton") {
  const ts = nowMinus(5000);
  return {
    userId: uid,
    displayName,
    rankTitle: "Murid",
    rankLevel: 0,
    streakDays: 0,
    bestStreak: 0,
    xp: 0,
    verifiedAge: false,
    mutedPrivate: false,
    role: "user",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("publicChat").where("hidden", "==", false).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("follows").where("followerUid", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("dmThreads").where("memberUids", "array-contains", ALICE_UID).get());
});

test("Users & PII isolation: valid create, restricted update, role/xp/verifiedAge lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "Alice"))
  );

  // Self-assigned admin or verifiedAge rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "Bob"),
      role: "admin",
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID, "Bob"),
      verifiedAge: true,
    })
  );

  // Owner allowed partial update (displayName, mutedPrivate, updatedAt)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Archive",
      mutedPrivate: true,
      updatedAt: nowMinus(500),
    })
  );

  // Owner cannot elevate role or verifiedAge or xp via client update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      verifiedAge: true,
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 9999,
      updatedAt: nowMinus(500),
    })
  );

  // Private PII doc strictly isolated to owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      birthDateIso: "2000-01-15",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );

  // Unfiltered user list fails for non-admin
  await assertFails(bobDb.collection("users").get());
});

test("PublicChat: filtered list, create, reaction update, owner/admin delete, ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(
    aliceDb.collection("publicChat").doc("msg_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      authorRank: "Murid",
      text: "Lagi nonton Frieren nih!",
      animeSlug: "frieren",
      animeTitle: "Sousou no Frieren",
      animeSource: "SAMEHADAKU",
      reactions: {},
      hidden: false,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Ghost field / future timestamp / spoofing rejected
  await assertFails(
    bobDb.collection("publicChat").doc("msg_2").set({
      authorUid: ALICE_UID, // spoofed
      authorName: "Alice",
      authorRank: "Murid",
      text: "Spoof",
      reactions: {},
      hidden: false,
      reportCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("publicChat").doc("msg_3").set({
      authorUid: BOB_UID,
      authorName: "Bob",
      authorRank: "Murid",
      text: "Future",
      reactions: {},
      hidden: false,
      reportCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(
    bobDb.collection("publicChat").where("hidden", "==", false).orderBy("createdAt", "desc").limit(30).get()
  );
  await assertFails(bobDb.collection("publicChat").get());

  // Other user can react (reactions + updatedAt only), cannot change text or delete Alice's msg
  await assertSucceeds(
    bobDb.collection("publicChat").doc("msg_1").update({
      reactions: { fire: 1 },
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    bobDb.collection("publicChat").doc("msg_1").update({
      text: "Hijacked",
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(bobDb.collection("publicChat").doc("msg_1").delete());

  // Owner can delete own message
  await assertSucceeds(aliceDb.collection("publicChat").doc("msg_1").delete());
});

test("Follows & DM threads/messages: member isolation and query parity", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "Alice"));
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "Bob"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const ts = nowMinus(3000);

  // Follow creation requires deterministic id
  await assertSucceeds(
    aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).set({
      followerUid: ALICE_UID,
      followingUid: BOB_UID,
      followerName: "Alice",
      followingName: "Bob",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("follows").doc("wrong_id").set({
      followerUid: ALICE_UID,
      followingUid: BOB_UID,
      followerName: "Alice",
      followingName: "Bob",
      createdAt: ts,
    })
  );

  // Filtered follow list
  await assertSucceeds(
    aliceDb.collection("follows").where("followerUid", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("follows").get());

  // DM thread + message
  await assertSucceeds(
    aliceDb.collection("dmThreads").doc(THREAD_ID).set({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessage: "Halo!",
      lastSenderUid: ALICE_UID,
      mutedBy: [],
      typingUids: [],
      readBy: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("dmThreads").doc(THREAD_ID).collection("messages").doc("dm_1").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Halo Bob!",
      readBy: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query messages cleanly; Charlie denied on unfiltered or Alice-scoped queries
  await assertSucceeds(
    bobDb.collection("dmThreads").doc(THREAD_ID).collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .orderBy("createdAt", "asc")
      .get()
  );
  await assertFails(
    charlieDb.collection("dmThreads").doc(THREAD_ID).collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("dmThreads").doc(THREAD_ID).collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("dmThreads").doc(THREAD_ID).get()
  );
});

test("Notifications, Reports, Changelog, AdminAudit & Email spoofing test", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_UID).set({ role: "admin" });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: "deandrisiburian@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ts = nowMinus(2000);

  // Spoofed email without email_verified == true cannot act as admin
  await assertFails(
    spoofAdminDb.collection("changelog").doc("v2_0_0").set({
      versionName: "2.0.0",
      versionCode: 5,
      title: "Fake",
      notes: "Spoof",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Real admin can publish changelog & write immutable audit
  await assertSucceeds(
    realAdminDb.collection("changelog").doc("v2_0_0").set({
      versionName: "2.0.0",
      versionCode: 5,
      title: "Anime-in v2",
      notes: "Google Sign-In, Chat, DM, NekoPoi, PiP",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    realAdminDb.collection("adminAudit").doc("audit_1").set({
      actorUid: ADMIN_UID,
      action: "PUBLISH_CHANGELOG",
      targetPath: "changelog/v2_0_0",
      detail: "Published v2.0.0",
      createdAt: ts,
    })
  );
  // Audit cannot be mutated or deleted even by admin
  await assertFails(realAdminDb.collection("adminAudit").doc("audit_1").delete());

  // User notifications isolated by {userId}
  await assertSucceeds(
    aliceDb.collection("notifications").doc(ALICE_UID).collection("items").doc("n1").set({
      userId: ALICE_UID,
      channel: "episode",
      title: "Episode baru",
      body: "Ep 12 tayang",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("notifications").doc(ALICE_UID).collection("items").get()
  );

  // Reports create allowed for signed-in user with status open; read/update admin only
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      targetType: "chat",
      targetId: "msg_1",
      reason: "Spam link iklan",
      status: "open",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(aliceDb.collection("reports").get());
  await assertSucceeds(realAdminDb.collection("reports").get());
});
