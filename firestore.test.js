const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_001";
const BOB = "bob_uid_002";
const ADMIN = "admin_uid_999";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("profiles").doc(ALICE).get());
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("reports").get());
});

test("PII isolation on /users/{uid} and non-spoofable admin check", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext(BOB, { email: "rkd144029@gmail.com", email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN, { email: "rkd144029@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      email: "alice@example.com",
      privateAccount: false,
      messagePrivacy: "following",
      language: "en",
      notifyLikes: true,
      notifyComments: true,
      notifyFollows: true,
      notifyMessages: true,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private doc
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  // Spoofed unverified admin email cannot read Alice's private doc or list reports
  await assertFails(spoofAdminDb.collection("users").doc(ALICE).get());
  await assertFails(spoofAdminDb.collection("reports").get());
  // Verified admin can read
  await assertSucceeds(realAdminDb.collection("users").doc(ALICE).get());
});

test("Profile setup, unique username claim, and self-verify block", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Valid profile create matching ProfileRepository.kt
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE).set({
      userId: ALICE,
      username: "alice_india",
      displayName: "Alice",
      bio: "Exploring Mumbai",
      avatarUrl: "",
      coverUrl: "",
      privateAccount: false,
      messagePrivacy: "following",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      verified: false,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-verification privilege escalation
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE).update({
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unique username claim
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_india").set({ userId: ALICE, createdAt: now })
  );
  await assertFails(
    bobDb.collection("usernames").doc("alice_india").set({ userId: BOB, createdAt: now })
  );

  // Valid filtered profile query
  await assertSucceeds(aliceDb.collection("profiles").where("suspended", "==", false).get());
});

test("Posts CRUD, Kotlin query alignment, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      caption: "Sunset at Marine Drive #mumbai",
      mediaUrl: "https://images.unsplash.com/photo-1570168007204-dfb528c6958f",
      mediaType: "image",
      hashtags: ["mumbai"],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("posts").doc("post_bad").set({
      id: "post_bad",
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      caption: "Bad id",
      mediaType: "text",
      hashtags: [],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("posts").get());

  // Bob cannot edit or delete Alice's post caption
  await assertFails(bobDb.collection("posts").doc("post_1").update({ caption: "Hacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("posts").doc("post_1").delete());

  // Bob can increment likesCount by +1
  await assertSucceeds(bobDb.collection("posts").doc("post_1").update({ likesCount: 1, updatedAt: new Date(Date.now() - 1000) }));
  // Reject future timestamp
  await assertFails(bobDb.collection("posts").doc("post_1").update({ likesCount: 2, updatedAt: new Date(Date.now() + 60000) }));
});

test("Private 1:1 conversations and messages isolate non-participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const malloryDb = testEnv.authenticatedContext("mallory_99").firestore();
  const now = new Date(Date.now() - 3000);
  const convId = [ALICE, BOB].sort().join("_");
  const participants = [ALICE, BOB].sort();

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: participants,
      lastMessage: "Namaste!",
      lastSenderId: ALICE,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m1").set({
      senderId: ALICE,
      participantIds: participants,
      text: "Namaste!",
      imageUrl: "",
      read: false,
      createdAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("conversations").doc(convId).collection("messages").where("participantIds", "array-contains", BOB).get());
  await assertFails(malloryDb.collection("conversations").doc(convId).get());
  await assertFails(malloryDb.collection("conversations").doc(convId).collection("messages").doc("m1").get());
});

test("Stories, reels, savedPosts, notifications, reports, and adminLogs parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN, { email: "rkd144029@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("st1").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      mediaUrl: "",
      mediaType: "text",
      caption: "Morning chai!",
      audience: "public",
      reactionsCount: 0,
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("reels").doc("r1").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      caption: "Jaipur timelapse",
      videoUrl: "https://example.com/jaipur.mp4",
      thumbnailUrl: "",
      hashtags: ["jaipur"],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep1").set({
      reporterId: ALICE,
      targetType: "post",
      targetId: "post_1",
      reason: "Spam or scam",
      details: "Looks automated",
      status: "open",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin cannot list reports or write adminLogs
  await assertFails(aliceDb.collection("reports").get());
  await assertFails(
    aliceDb.collection("adminLogs").doc("l1").set({
      adminId: ALICE,
      action: "fake",
      targetType: "post",
      targetId: "post_1",
      note: "unauthorized",
      createdAt: now,
    })
  );

  // Verified admin can resolve report & append immutable log
  await assertSucceeds(adminDb.collection("reports").doc("rep1").update({ status: "resolved", updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(
    adminDb.collection("adminLogs").doc("l1").set({
      adminId: ADMIN,
      action: "report_resolved",
      targetType: "report",
      targetId: "rep1",
      note: "Resolved",
      createdAt: new Date(Date.now() - 500),
    })
  );
  // Logs are immutable even for admin
  await assertFails(adminDb.collection("adminLogs").doc("l1").delete());
});

test("Online presence fields and 24h Instagram Notes parity and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates profile with presence fields
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE).set({
      userId: ALICE,
      username: "alice_india",
      displayName: "Alice",
      bio: "",
      avatarUrl: "",
      coverUrl: "",
      privateAccount: false,
      messagePrivacy: "following",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      verified: false,
      suspended: false,
      onlineNow: true,
      showActivityStatus: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can hide online status & update lastSeenAt
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE).update({
      onlineNow: false,
      showActivityStatus: false,
      lastSeenAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot spoof Alice's online status
  await assertFails(
    bobDb.collection("profiles").doc(ALICE).update({
      onlineNow: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Alice posts a 24h Note with emoji & song preview metadata
  await assertSucceeds(
    aliceDb.collection("notes").doc(ALICE).set({
      userId: ALICE,
      username: "alice_india",
      displayName: "Alice",
      avatarUrl: "",
      text: "Chai time!",
      emoji: "☕",
      songTitle: "Morning Flute",
      songArtist: "Indie Artist",
      songAudioUrl: "https://example.com/flute.mp3",
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can read/list active notes matching client query filter
  await assertSucceeds(bobDb.collection("notes").where("expiresAtMs", ">", 0).get());

  // Bob cannot overwrite or delete Alice's note
  await assertFails(
    bobDb.collection("notes").doc(ALICE).set({
      userId: ALICE,
      username: "alice_india",
      displayName: "Alice",
      text: "Hacked note",
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("notes").doc(ALICE).delete());

  // Alice can delete her own note
  await assertSucceeds(aliceDb.collection("notes").doc(ALICE).delete());
});

test("Earn Dashboard: anti-fake contentViews, monetization approval gate, and locked products", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN, { email: "rkd144029@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE).set({
      userId: ALICE,
      username: "alice_india",
      displayName: "Alice",
      bio: "",
      avatarUrl: "",
      coverUrl: "",
      privateAccount: false,
      messagePrivacy: "following",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      verified: false,
      suspended: false,
      monetizationActive: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-activate monetization
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE).update({
      monetizationActive: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can record 1 valid view on Alice's reel
  const validViewId = `${BOB}_reel_r1`;
  await assertSucceeds(
    bobDb.collection("contentViews").doc(validViewId).set({
      viewerId: BOB,
      creatorId: ALICE,
      contentType: "reel",
      contentId: "r1",
      valid: true,
      createdAt: now,
    })
  );
  // Self-view blocked (zero fake views)
  await assertFails(
    aliceDb.collection("contentViews").doc(`${ALICE}_reel_r1`).set({
      viewerId: ALICE,
      creatorId: ALICE,
      contentType: "reel",
      contentId: "r1",
      valid: true,
      createdAt: now,
    })
  );
  // Deleting view blocked (immutable)
  await assertFails(bobDb.collection("contentViews").doc(validViewId).delete());

  // Below-threshold monetization application blocked
  await assertFails(
    aliceDb.collection("monetizationApplications").doc(ALICE).set({
      userId: ALICE,
      username: "alice_india",
      displayName: "Alice",
      followersAtApply: 500,
      validViews90dAtApply: 100000,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Threshold met -> pending application allowed
  await assertSucceeds(
    aliceDb.collection("monetizationApplications").doc(ALICE).set({
      userId: ALICE,
      username: "alice_india",
      displayName: "Alice",
      followersAtApply: 1200,
      validViews90dAtApply: 520000,
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Creating product while locked MUST FAIL
  await assertFails(
    aliceDb.collection("products").doc("prod1").set({
      sellerId: ALICE,
      sellerUsername: "alice_india",
      title: "Silk Kurta",
      description: "Handmade Jaipur silk",
      priceInr: 1499,
      category: "Fashion",
      imageUrl: "",
      active: true,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin approves monetization
  await assertSucceeds(
    adminDb.collection("monetizationApplications").doc(ALICE).update({
      status: "approved",
      adminNote: "Verified 90d eligibility",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    adminDb.collection("profiles").doc(ALICE).update({
      monetizationActive: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Now Alice can list a real product!
  await assertSucceeds(
    aliceDb.collection("products").doc("prod1").set({
      sellerId: ALICE,
      sellerUsername: "alice_india",
      title: "Silk Kurta",
      description: "Handmade Jaipur silk",
      priceInr: 1499,
      category: "Fashion",
      imageUrl: "",
      active: true,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("products").where("active", "==", true).get());
});

test("Reels full metadata, own vs peer queries, updateReel, and peer viewsCount increment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates a rich followers-only Trial Reel with all optional fields
  await assertSucceeds(
    aliceDb.collection("reels").doc("r_full").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      caption: "Holi colors in Jaipur #holi #jaipur",
      videoUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/r_full.mp4?alt=media",
      thumbnailUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/r_full.jpg?alt=media",
      hashtags: ["holi", "jaipur"],
      visibility: "followers",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      viewsCount: 0,
      audioTitle: "Desi Lo-Fi Vibes",
      audioArtist: "Trending Beat",
      audioVolume: 85,
      trimStartMs: 1000,
      trimEndMs: 15000,
      overlayText: "Happy Holi!",
      overlayCaption: "Shot in Jaipur",
      stickerText: "🇮🇳 Made in India",
      pollQuestion: "Best color?",
      pollOptions: ["Pink", "Blue"],
      promptText: "Show your Holi pic",
      taggedPeople: ["rohit"],
      location: "Jaipur, India",
      linkUrl: "https://example.com/holi",
      isAiGenerated: false,
      isTrialReel: true,
      hideLikeCount: true,
      hideShareCount: false,
      allowDownloads: true,
      allowTemplate: false,
      allowGifts: true,
      productTitle: "Organic Gulal",
      productPriceInr: 299,
      productLink: "https://example.com/gulal",
      adLabel: "Paid Partnership",
      reminderText: "Live Q&A tonight",
      scheduledAtMs: 0,
      highQuality: true,
      voiceTranslation: "hi",
      shareToStory: true,
      removed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Own profile query (includes private/followers/trial) succeeds for Alice, denied for Bob
  await assertSucceeds(aliceDb.collection("reels").where("authorId", "==", ALICE).get());
  await assertFails(bobDb.collection("reels").where("authorId", "==", ALICE).get());
  // Peer query with visibility == "public" succeeds for Bob
  await assertSucceeds(bobDb.collection("reels").where("authorId", "==", ALICE).where("visibility", "==", "public").get());

  // Alice can update allowed metadata fields (Edit Reel)
  await assertSucceeds(
    aliceDb.collection("reels").doc("r_full").update({
      caption: "Updated Jaipur Holi Reel",
      hashtags: ["holi", "india"],
      visibility: "public",
      location: "Hawa Mahal",
      hideLikeCount: false,
      hideShareCount: false,
      allowDownloads: false,
      allowTemplate: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob CANNOT edit Alice's caption or delete her Reel
  await assertFails(
    bobDb.collection("reels").doc("r_full").update({
      caption: "Hacked",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(bobDb.collection("reels").doc("r_full").delete());

  // Bob CAN increment viewsCount by +1 (anti-inflation blocks +5)
  await assertSucceeds(
    bobDb.collection("reels").doc("r_full").update({
      viewsCount: 1,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    bobDb.collection("reels").doc("r_full").update({
      viewsCount: 6,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject unsafe non-HTTPS product link or out-of-range audioVolume
  await assertFails(
    aliceDb.collection("reels").doc("r_bad").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      caption: "Bad reel",
      videoUrl: "https://example.com/a.mp4",
      thumbnailUrl: "",
      hashtags: [],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      viewsCount: 0,
      audioVolume: 150,
      removed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Global Account Search: cross-device exact/partial/displayName queries, two-way blocks, and verified gate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Bob creates account "701abhaychauhan" with search index fields (cannot self-verify or add PII)
  await assertSucceeds(
    bobDb.collection("usernames").doc("701abhaychauhan").set({
      userId: BOB,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("profiles").doc(BOB).set({
      userId: BOB,
      username: "701abhaychauhan",
      displayName: "Abhay Chauhan",
      displayNameLower: "abhay chauhan",
      searchTokens: ["701abhaychauhan", "701", "abhay", "chauhan", "abhaychauhan", "ab", "abh", "abha"],
      bio: "Creator",
      avatarUrl: "",
      coverUrl: "",
      privateAccount: false,
      messagePrivacy: "everyone",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      verified: false,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CANNOT self-verify his badge
  await assertFails(
    bobDb.collection("profiles").doc(BOB).update({
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice (different device/UID) finds Bob via exact /usernames lookup
  const exactClaim = await assertSucceeds(aliceDb.collection("usernames").doc("701abhaychauhan").get());
  assert.equal(exactClaim.data().userId, BOB);

  // Alice finds Bob via partial token "abhay" (even though username starts with digits "701")
  const tokenSnap = await assertSucceeds(
    aliceDb.collection("profiles")
      .where("suspended", "==", false)
      .where("searchTokens", "array-contains", "abhay")
      .get()
  );
  assert.equal(tokenSnap.docs.length, 1);
  assert.equal(tokenSnap.docs[0].data().username, "701abhaychauhan");

  // Alice finds Bob via displayNameLower prefix scan
  const displaySnap = await assertSucceeds(
    aliceDb.collection("profiles")
      .where("suspended", "==", false)
      .orderBy("displayNameLower")
      .startAt("abhay")
      .endAt("abhay\uf8ff")
      .get()
  );
  assert.equal(displaySnap.docs.length, 1);

  // Two-way block privacy: Bob blocks Alice -> BOTH Bob (blocker) and Alice (blocked) can query their block link
  await assertSucceeds(
    bobDb.collection("blocks").doc(`${BOB}_${ALICE}`).set({
      blockerId: BOB,
      blockedId: ALICE,
      createdAt: now,
    })
  );
  const bobBlocks = await assertSucceeds(
    bobDb.collection("blocks").where("blockerId", "==", BOB).get()
  );
  assert.equal(bobBlocks.docs.length, 1);

  const aliceBlockedBy = await assertSucceeds(
    aliceDb.collection("blocks").where("blockedId", "==", ALICE).get()
  );
  assert.equal(aliceBlockedBy.docs.length, 1);

  // Unrelated third user CANNOT list Bob's or Alice's block records
  const charlieDb = testEnv.authenticatedContext("uid_charlie").firestore();
  await assertFails(charlieDb.collection("blocks").where("blockerId", "==", BOB).get());
  await assertFails(charlieDb.collection("blocks").where("blockedId", "==", ALICE).get());
});

test("Post/Story Upload System: song, tag, draw/effect fields, archive isolation, and 24h expiry visibility", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice publishes a permanent Post with Song, Tag People, Location & carousel
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_rich").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      caption: "Goa sunset #goa",
      mediaUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/p1.jpg?alt=media",
      mediaUrls: [
        "https://firebasestorage.googleapis.com/v0/b/test/o/p1.jpg?alt=media",
        "https://firebasestorage.googleapis.com/v0/b/test/o/p2.jpg?alt=media",
      ],
      mediaType: "image",
      location: "Goa, India",
      taggedPeople: ["701abhaychauhan"],
      musicTitle: "Ocean Breeze",
      musicArtist: "Indie Waves",
      musicAudioUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/song.mp3?alt=media",
      hashtags: ["goa"],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can read Alice's active public post
  await assertSucceeds(bobDb.collection("posts").doc("post_rich").get());

  // Alice archives her post (sets archived=true and visibility="followers")
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_rich").update({
      archived: true,
      visibility: "followers",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Bob can NO LONGER read Alice's archived post, Alice still can (Post Archive)
  await assertFails(bobDb.collection("posts").doc("post_rich").get());
  await assertSucceeds(aliceDb.collection("posts").doc("post_rich").get());

  // Alice creates a Story with Text color, Sticker, Mention, Music, Effect & Draw strokes
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_active").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      mediaUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/st.jpg?alt=media",
      mediaType: "image",
      caption: "Hello India",
      textColorHex: "#FDE047",
      stickerText: "✨ Vibe",
      mention: "701abhaychauhan",
      effect: "vintage",
      drawData: "#FFFFFF:0.100,0.200;0.400,0.500",
      musicTitle: "Morning Chai",
      musicArtist: "Lofi India",
      musicAudioUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/chai.mp3?alt=media",
      audience: "public",
      reactionsCount: 0,
      archived: false,
      expiresAtMs: Date.now() + 86_400_000,
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("stories").doc("story_active").get());

  // Alice archives her active story -> Bob blocked, Alice still sees it in Story Archive
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_active").update({ archived: true })
  );
  await assertFails(bobDb.collection("stories").doc("story_active").get());
  await assertSucceeds(aliceDb.collection("stories").doc("story_active").get());

  // Expired story (past expiresAtMs): denied for Bob, preserved for Alice's Story Archive!
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_expired").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      mediaUrl: "",
      mediaType: "text",
      caption: "Yesterday memory",
      textColorHex: "#FFFFFF",
      effect: "mono",
      audience: "public",
      reactionsCount: 0,
      archived: false,
      expiresAtMs: Date.now() - 60_000,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("stories").doc("story_expired").get());
  await assertSucceeds(aliceDb.collection("stories").doc("story_expired").get());

  // Bob cannot archive or delete Alice's story
  await assertFails(bobDb.collection("stories").doc("story_expired").update({ archived: true }));
  await assertFails(bobDb.collection("stories").doc("story_expired").delete());
});

test("Peer profile public-post query succeeds when owner also has archived and followers-only posts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Bob publishes 1 public post, 1 followers-only post, and 1 archived post
  await assertSucceeds(
    bobDb.collection("posts").doc("bob_pub_1").set({
      authorId: BOB,
      authorUsername: "bob_creator",
      authorDisplayName: "Bob",
      authorAvatarUrl: "",
      caption: "Public sunset",
      mediaUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/b1.jpg?alt=media",
      mediaType: "image",
      hashtags: [],
      visibility: "public",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("bob_foll_1").set({
      authorId: BOB,
      authorUsername: "bob_creator",
      authorDisplayName: "Bob",
      authorAvatarUrl: "",
      caption: "Followers only",
      mediaUrl: "",
      mediaType: "text",
      hashtags: [],
      visibility: "followers",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("bob_arch_1").set({
      authorId: BOB,
      authorUsername: "bob_creator",
      authorDisplayName: "Bob",
      authorAvatarUrl: "",
      caption: "Archived memory",
      mediaUrl: "",
      mediaType: "text",
      hashtags: [],
      visibility: "followers",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      archived: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unfiltered peer query fails (would leak followers/archived)
  await assertFails(aliceDb.collection("posts").where("authorId", "==", BOB).get());
  // Filtered peer query with visibility == "public" succeeds and returns ONLY Bob's public post
  const peerPublicSnap = await assertSucceeds(
    aliceDb.collection("posts")
      .where("authorId", "==", BOB)
      .where("visibility", "==", "public")
      .get()
  );
  assert.equal(peerPublicSnap.docs.length, 1);
  assert.equal(peerPublicSnap.docs[0].id, "bob_pub_1");

  // Owner (Bob) sees all 3 of his own posts
  const ownSnap = await assertSucceeds(bobDb.collection("posts").where("authorId", "==", BOB).get());
  assert.equal(ownSnap.docs.length, 3);
});

test("Story Views & Viewer List: real viewer tracking, self-view block, owner-only list, and notification isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid_003").firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates a Story
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_e2e_1").set({
      authorId: ALICE,
      authorUsername: "alice_india",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      mediaUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/s1.jpg?alt=media",
      mediaType: "image",
      caption: "E2E Story",
      audience: "public",
      reactionsCount: 0,
      archived: false,
      expiresAtMs: Date.now() + 86_400_000,
      createdAt: now,
    })
  );

  // Self-view is strictly blocked (zero fake views)
  await assertFails(
    aliceDb.collection("storyViews").doc(`story_e2e_1_${ALICE}`).set({
      storyId: "story_e2e_1",
      storyAuthorId: ALICE,
      viewerId: ALICE,
      viewerUsername: "alice_india",
      viewerDisplayName: "Alice",
      viewerAvatarUrl: "",
      viewedAt: now,
    })
  );

  // Bob records his real view on Alice's Story
  await assertSucceeds(
    bobDb.collection("storyViews").doc(`story_e2e_1_${BOB}`).set({
      storyId: "story_e2e_1",
      storyAuthorId: ALICE,
      viewerId: BOB,
      viewerUsername: "bob_creator",
      viewerDisplayName: "Bob",
      viewerAvatarUrl: "",
      viewedAt: now,
    })
  );

  // Wrong doc ID spoof rejected
  await assertFails(
    bobDb.collection("storyViews").doc("story_e2e_1_spoofed").set({
      storyId: "story_e2e_1",
      storyAuthorId: ALICE,
      viewerId: BOB,
      viewerUsername: "bob_creator",
      viewedAt: now,
    })
  );

  // Story owner (Alice) lists viewers -> sees Bob
  const ownerViewers = await assertSucceeds(
    aliceDb.collection("storyViews")
      .where("storyId", "==", "story_e2e_1")
      .where("storyAuthorId", "==", ALICE)
      .get()
  );
  assert.equal(ownerViewers.docs.length, 1);
  assert.equal(ownerViewers.docs[0].data().viewerUsername, "bob_creator");

  // Third party (Charlie) CANNOT list Alice's Story viewers
  await assertFails(
    charlieDb.collection("storyViews")
      .where("storyId", "==", "story_e2e_1")
      .where("storyAuthorId", "==", ALICE)
      .get()
  );

  // Viewer cannot mutate view record
  await assertFails(
    bobDb.collection("storyViews").doc(`story_e2e_1_${BOB}`).update({
      viewerUsername: "hacked",
    })
  );

  // Like, Comment & Follow notifications strictly isolated to recipient
  await assertSucceeds(
    bobDb.collection("notifications").doc("n_like").set({
      recipientId: ALICE,
      actorId: BOB,
      actorUsername: "bob_creator",
      type: "like",
      targetId: "post_1",
      message: "@bob_creator liked your post",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("notifications").doc("n_comment").set({
      recipientId: ALICE,
      actorId: BOB,
      actorUsername: "bob_creator",
      type: "comment",
      targetId: "post_1",
      message: "@bob_creator commented: Nice!",
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("notifications").doc("n_follow").set({
      recipientId: ALICE,
      actorId: BOB,
      actorUsername: "bob_creator",
      type: "follow",
      targetId: BOB,
      message: "@bob_creator started following you",
      read: false,
      createdAt: now,
    })
  );
  const aliceNotifs = await assertSucceeds(
    aliceDb.collection("notifications").where("recipientId", "==", ALICE).get()
  );
  assert.equal(aliceNotifs.docs.length, 3);
  await assertFails(
    charlieDb.collection("notifications").where("recipientId", "==", ALICE).get()
  );
});

test("Two-Account Global Search, Follow System, Duplicate Prevention & Private Account Rules", async () => {
  const ACC_A = "account_a_uid";
  const ACC_B = "account_b_uid";
  const dbA = testEnv.authenticatedContext(ACC_A).firestore();
  const dbB = testEnv.authenticatedContext(ACC_B).firestore();
  const now = new Date(Date.now() - 2000);

  // 1. Register Account A & Account B with unique usernames + search indexes
  await assertSucceeds(
    dbA.collection("usernames").doc("rohit_sharma").set({ userId: ACC_A, createdAt: now })
  );
  await assertSucceeds(
    dbA.collection("profiles").doc(ACC_A).set({
      userId: ACC_A,
      username: "rohit_sharma",
      displayName: "Rohit Sharma",
      displayNameLower: "rohit sharma",
      searchTokens: ["rohit_sharma", "rohit", "sharma", "roh"],
      bio: "Mumbai creator",
      avatarUrl: "",
      coverUrl: "",
      privateAccount: false,
      messagePrivacy: "everyone",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      verified: false,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Duplicate username reservation by Account B MUST FAIL
  await assertFails(
    dbB.collection("usernames").doc("rohit_sharma").set({ userId: ACC_B, createdAt: now })
  );

  // Account B registers unique username (private account)
  await assertSucceeds(
    dbB.collection("usernames").doc("priya_verma").set({ userId: ACC_B, createdAt: now })
  );
  await assertSucceeds(
    dbB.collection("profiles").doc(ACC_B).set({
      userId: ACC_B,
      username: "priya_verma",
      displayName: "Priya Verma",
      displayNameLower: "priya verma",
      searchTokens: ["priya_verma", "priya", "verma", "pri"],
      bio: "Delhi travel",
      avatarUrl: "",
      coverUrl: "",
      privateAccount: true,
      messagePrivacy: "following",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      verified: false,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Global Account Search from Account A finds Account B (exact + partial token)
  const exactLookup = await assertSucceeds(dbA.collection("usernames").doc("priya_verma").get());
  assert.equal(exactLookup.data().userId, ACC_B);
  const partialSearch = await assertSucceeds(
    dbA.collection("profiles").where("suspended", "==", false).where("searchTokens", "array-contains", "priya").get()
  );
  assert.equal(partialSearch.docs.length, 1);
  assert.equal(partialSearch.docs[0].data().username, "priya_verma");

  // 3. Follow System: A follows B using deterministic ID ACC_A_ACC_B
  const followId = `${ACC_A}_${ACC_B}`;
  await assertSucceeds(
    dbA.collection("follows").doc(followId).set({
      followerId: ACC_A,
      followingId: ACC_B,
      createdAt: now,
    })
  );
  // Duplicate follow doc with different/random ID MUST FAIL at DB rules layer
  await assertFails(
    dbA.collection("follows").doc(`${ACC_A}_${ACC_B}_dup`).set({
      followerId: ACC_A,
      followingId: ACC_B,
      createdAt: now,
    })
  );
  // Update counts (+1 each)
  await assertSucceeds(
    dbA.collection("profiles").doc(ACC_A).update({ followingCount: 1, updatedAt: new Date(Date.now() - 500) })
  );
  await assertSucceeds(
    dbA.collection("profiles").doc(ACC_B).update({ followersCount: 1, updatedAt: new Date(Date.now() - 500) })
  );

  // 4. Query B's Followers list and A's Following list (both succeed, including third-party read)
  const bFollowers = await assertSucceeds(
    dbA.collection("follows").where("followingId", "==", ACC_B).get()
  );
  assert.equal(bFollowers.docs.length, 1);
  assert.equal(bFollowers.docs[0].data().followerId, ACC_A);

  const aFollowing = await assertSucceeds(
    dbB.collection("follows").where("followerId", "==", ACC_A).get()
  );
  assert.equal(aFollowing.docs.length, 1);
  assert.equal(aFollowing.docs[0].data().followingId, ACC_B);

  // 5. Unfollow cleans up and returns counts to 0
  await assertSucceeds(dbA.collection("follows").doc(followId).delete());
  await assertSucceeds(
    dbA.collection("profiles").doc(ACC_A).update({ followingCount: 0, updatedAt: new Date(Date.now() - 300) })
  );
  await assertSucceeds(
    dbA.collection("profiles").doc(ACC_B).update({ followersCount: 0, updatedAt: new Date(Date.now() - 300) })
  );
  const afterUnfollow = await assertSucceeds(
    dbB.collection("follows").where("followingId", "==", ACC_B).get()
  );
  assert.equal(afterUnfollow.docs.length, 0);

  // 6. Owner-only edits & private content isolation
  await assertFails(
    dbB.collection("profiles").doc(ACC_A).update({ bio: "hacked bio", updatedAt: new Date(Date.now() - 200) })
  );
  await assertSucceeds(
    dbB.collection("posts").doc("b_priv_post").set({
      authorId: ACC_B,
      authorUsername: "priya_verma",
      authorDisplayName: "Priya Verma",
      caption: "Followers only post",
      mediaUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/p.jpg?alt=media",
      mediaType: "image",
      hashtags: [],
      visibility: "followers",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      removed: false,
      archived: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  // Non-owner A cannot read B's followers-only post
  await assertFails(dbA.collection("posts").doc("b_priv_post").get());
  await assertFails(dbA.collection("posts").where("authorId", "==", ACC_B).get());
  // B's followers-only story is also hidden from A
  await assertSucceeds(
    dbB.collection("stories").doc("b_priv_story").set({
      authorId: ACC_B,
      authorUsername: "priya_verma",
      authorDisplayName: "Priya Verma",
      mediaType: "image",
      audience: "followers",
      reactionsCount: 0,
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
    })
  );
  await assertFails(dbA.collection("stories").doc("b_priv_story").get());
});




