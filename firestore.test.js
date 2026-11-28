const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTime = () => new Date(Date.now() - 5000);
const futureTime = () => new Date(Date.now() + 120000);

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("tournaments").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("broadcasts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("games").where("approvalStatus", "==", "APPROVED").get());
  await assertFails(unauthDb.collection("teams").where("visibility", "==", "PUBLIC").get());
});

test("User profiles: owner write, PII isolation, public discovery, and private profile protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_gamer",
      displayName: "Alice",
      bio: "Pro sniper",
      avatarAssetId: "avatar_cyber_1",
      gamingInterests: ["Battle Royale", "FPS"],
      visibility: "PUBLIC",
      followersCount: 0,
      followingCount: 0,
      totalBroadcasts: 0,
      tournamentsPlayed: 0,
      tournamentsWon: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private PII doc only accessible by owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      notifyTournaments: true,
      notifyLive: true,
      notifyTeams: true,
      notifyFollows: true,
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private PII doc or overwrite Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastTime() }));

  // Bob CAN query public profiles
  await assertSucceeds(bobDb.collection("users").where("visibility", "==", "PUBLIC").get());

  // Unfiltered users list fails
  await assertFails(bobDb.collection("users").get());

  // Reject ghost field & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: futureTime(),
    })
  );

  // Switch Alice to PRIVATE: Bob cannot get Alice's profile anymore
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      visibility: "PRIVATE",
      updatedAt: pastTime(),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Tournaments, registrations, matches, standings & terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t1").set({
      hostUid: ALICE_UID,
      hostUsername: "alice_gamer",
      title: "Vish Arena Open Cup",
      gameId: "game_bgmi",
      gameName: "Battle Arena Mobile",
      description: "Weekly knockout cup",
      coverKey: "banner_esports_1",
      format: "KNOCKOUT",
      registrationMethod: "INDIVIDUAL",
      approvalMode: "MANUAL",
      visibility: "PUBLIC",
      maxParticipants: 16,
      participantCount: 0,
      startDateMillis: Date.now() + 86400000,
      registrationDeadlineMillis: Date.now() + 43200000,
      rulesText: "Fair play only",
      prizeDetails: "Champion Crest + 5000 Arena Points",
      status: "UPCOMING",
      likesCount: 0,
      authorizedUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob registers individually
  await assertSucceeds(
    bobDb.collection("tournaments").doc("t1").collection("registrations").doc("reg_bob").set({
      tournamentId: "t1",
      hostUid: ALICE_UID,
      applicantUid: BOB_UID,
      applicantName: "BobPro",
      status: "PENDING",
      note: "Ready to compete",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot self-approve his own PENDING registration via update
  await assertFails(
    bobDb.collection("tournaments").doc("t1").collection("registrations").doc("reg_bob").update({
      status: "APPROVED",
      updatedAt: pastTime(),
    })
  );

  // Alice (host) approves Bob
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t1").collection("registrations").doc("reg_bob").update({
      status: "APPROVED",
      updatedAt: pastTime(),
    })
  );

  // Host creates a match & updates result
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t1").collection("matches").doc("m1").set({
      tournamentId: "t1",
      hostUid: ALICE_UID,
      visibility: "PUBLIC",
      authorizedUids: [ALICE_UID],
      roundNumber: 1,
      groupName: "Round 1",
      participantAId: ALICE_UID,
      participantAName: "alice_gamer",
      participantBId: BOB_UID,
      participantBName: "BobPro",
      scoreA: 0,
      scoreB: 0,
      winnerId: "",
      winnerName: "",
      status: "SCHEDULED",
      linkedBroadcastId: "",
      scheduledTimeMillis: Date.now() + 90000000,
      announcement: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Complete match & tournament -> terminal state locks subsequent updates
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t1").collection("matches").doc("m1").update({
      scoreA: 1,
      scoreB: 2,
      winnerId: BOB_UID,
      winnerName: "BobPro",
      status: "COMPLETED",
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    aliceDb.collection("tournaments").doc("t1").collection("matches").doc("m1").update({
      scoreA: 5,
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t1").update({
      status: "COMPLETED",
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    aliceDb.collection("tournaments").doc("t1").update({
      title: "Tampered After Complete",
      updatedAt: pastTime(),
    })
  );
});

test("Private broadcasts & private codes: hidden from discovery, non-listable codes, authorized unlock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    aliceDb.collection("broadcasts").doc("b_priv").set({
      hostUid: ALICE_UID,
      hostUsername: "alice_gamer",
      hostAvatarKey: "avatar_cyber_1",
      title: "Scrim Finals Private",
      description: "Invite only scrim",
      gameId: "game_bgmi",
      gameName: "Battle Arena Mobile",
      tournamentId: "",
      matchId: "",
      visibility: "PRIVATE",
      broadcastMode: "SCREEN_FACECAM",
      micEnabled: true,
      facecamEnabled: true,
      coverKey: "banner_esports_2",
      status: "LIVE",
      agoraChannel: "vish_b_priv",
      viewerCount: 1,
      likesCount: 0,
      authorizedUids: [ALICE_UID],
      recordingDurationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("private_codes").doc("ARENA777").set({
      targetType: "BROADCAST",
      targetId: "b_priv",
      hostUid: ALICE_UID,
      title: "Scrim Finals Private",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Listing private_codes is forbidden
  await assertFails(bobDb.collection("private_codes").get());
  // Charlie cannot read private broadcast directly
  await assertFails(charlieDb.collection("broadcasts").doc("b_priv").get());
  // Public discovery query succeeds (returns 0 private streams)
  await assertSucceeds(bobDb.collection("broadcasts").where("visibility", "==", "PUBLIC").get());

  // Bob looks up exact code ARENA777 and unlocks private stream
  await assertSucceeds(bobDb.collection("private_codes").doc("ARENA777").get());
  await assertSucceeds(
    bobDb.collection("broadcasts").doc("b_priv").update({
      authorizedUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(bobDb.collection("broadcasts").doc("b_priv").get());

  // Live chat inside broadcast
  await assertSucceeds(
    bobDb.collection("broadcasts").doc("b_priv").collection("chat").doc("msg1").set({
      broadcastId: "b_priv",
      hostUid: ALICE_UID,
      visibility: "PRIVATE",
      authorizedUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      senderUsername: "BobPro",
      senderAvatarKey: "avatar_cyber_2",
      text: "GGs!",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("broadcasts").doc("b_priv").collection("chat").where("authorizedUids", "array-contains", BOB_UID).get()
  );
});

test("Teams, follows, conversations, notifications, and reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastTime();

  // Team creation and invite acceptance
  await assertSucceeds(
    aliceDb.collection("teams").doc("team_1").set({
      name: "Volt Strikers",
      tag: "VOLT",
      description: "Competitive mobile squad",
      logoKey: "team_emblem_1",
      visibility: "PUBLIC",
      leaderUid: ALICE_UID,
      leaderName: "alice_gamer",
      memberUids: [ALICE_UID],
      memberNames: ["alice_gamer"],
      invitedUids: [BOB_UID],
      wins: 0,
      tournamentsPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("teams").doc("team_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: ["alice_gamer", "BobPro"],
      invitedUids: [],
      updatedAt: pastTime(),
    })
  );
  // Charlie (not invited) cannot join team
  await assertFails(
    charlieDb.collection("teams").doc("team_1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberNames: ["alice_gamer", "BobPro", "Charlie"],
      invitedUids: [],
      updatedAt: pastTime(),
    })
  );

  // Follow relationship
  await assertSucceeds(
    bobDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerUid: BOB_UID,
      targetUid: ALICE_UID,
      followerUsername: "BobPro",
      targetUsername: "alice_gamer",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).delete()
  );

  // Conversation & DM
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessage: "Ready for scrim?",
      lastSenderUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(charlieDb.collection("conversations").doc("conv_1").get());
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("dm1").set({
      senderUid: BOB_UID,
      senderName: "Bob",
      text: "Yes! Joining lobby now.",
      participantUids: [ALICE_UID, BOB_UID],
      readBy: [BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Notifications
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      userId: ALICE_UID,
      senderUid: BOB_UID,
      type: "FOLLOW",
      title: "New Follower",
      message: "BobPro started following you",
      readStatus: false,
      refId: BOB_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      readStatus: true,
      updatedAt: pastTime(),
    })
  );

  // Report
  await assertSucceeds(
    bobDb.collection("reports").doc("rep1").set({
      reporterUid: BOB_UID,
      targetType: "BROADCAST",
      targetId: "b_priv",
      reason: "Unsportsmanlike conduct",
      details: "Toxic chat behavior",
      status: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("FCM token sync and Admin push announcements security rules", async () => {
  const adminUid = "admin_uid_9";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(adminUid).set({ role: "ADMIN" });
  });

  const adminDb = testEnv.authenticatedContext(adminUid).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  // Alice creates private/account with fcmToken and updates token
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      fcmToken: "fcm_token_v1",
      notifyTournaments: true,
      notifyLive: true,
      notifyTeams: true,
      notifyFollows: true,
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").update({
      fcmToken: "fcm_token_v2",
      updatedAt: pastTime(),
    })
  );

  // Regular player cannot create an admin announcement or escalate to /admins
  await assertFails(
    bobDb.collection("admins").doc(BOB_UID).set({ role: "ADMIN" })
  );
  await assertFails(
    bobDb.collection("announcements").doc("ann_fake").set({
      title: "Fake Alert",
      message: "Unauthorized",
      category: "GENERAL",
      priority: "HIGH",
      active: true,
      senderUid: BOB_UID,
      senderName: "Bob",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin publishes active announcement
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set({
      title: "Season 4 Kickoff",
      message: "Qualifiers open tonight at 19:00 UTC!",
      category: "TOURNAMENT",
      priority: "HIGH",
      active: true,
      senderUid: adminUid,
      senderName: "Vish Arena Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin publishes inactive draft announcement
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_draft").set({
      title: "Draft Maintenance",
      message: "Hidden draft",
      category: "MAINTENANCE",
      priority: "NORMAL",
      active: false,
      senderUid: adminUid,
      senderName: "Vish Arena Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Players can query active announcements, but cannot read inactive draft or unfiltered list
  await assertSucceeds(
    aliceDb.collection("announcements").where("active", "==", true).get()
  );
  await assertFails(
    aliceDb.collection("announcements").doc("ann_draft").get()
  );
  await assertFails(
    aliceDb.collection("announcements").get()
  );
});

test("Tournament Manager activation, policy, suspension, disputes, announcements & moderated chat", async () => {
  const adminUid = "admin_uid_10";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(adminUid).set({ role: "ADMIN" });
  });

  const adminDb = testEnv.authenticatedContext(adminUid).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  // Admin sets activation mode to APPROVAL
  await assertSucceeds(
    adminDb.collection("platform_settings").doc("organizer_policy").set({
      activationMode: "APPROVAL",
      requireVerifiedEmail: false,
      updatedByUid: adminUid,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular player cannot overwrite platform_settings
  await assertFails(
    bobDb.collection("platform_settings").doc("organizer_policy").update({
      activationMode: "AUTOMATIC",
      updatedByUid: BOB_UID,
      updatedAt: pastTime(),
    })
  );

  // Under APPROVAL mode, Alice cannot self-activate directly as ACTIVE
  await assertFails(
    aliceDb.collection("organizer_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_org",
      displayName: "Alice Org",
      status: "ACTIVE",
      acceptedTerms: true,
      acceptedRules: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice submits PENDING organizer activation
  await assertSucceeds(
    aliceDb.collection("organizer_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_org",
      displayName: "Alice Org",
      status: "PENDING",
      acceptedTerms: true,
      acceptedRules: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-upgrade from PENDING to ACTIVE
  await assertFails(
    aliceDb.collection("organizer_profiles").doc(ALICE_UID).update({
      status: "ACTIVE",
      updatedAt: pastTime(),
    })
  );

  // Pending organizer cannot create a tournament
  await assertFails(
    aliceDb.collection("tournaments").doc("t_mgr").set({
      hostUid: ALICE_UID,
      hostUsername: "alice_org",
      title: "Blocked Pending Cup",
      gameId: "game_bgmi",
      gameName: "Battle Arena Mobile",
      description: "Should fail while pending",
      coverKey: "banner_esports_1",
      format: "KNOCKOUT",
      registrationMethod: "INDIVIDUAL",
      approvalMode: "AUTOMATIC",
      visibility: "PUBLIC",
      maxParticipants: 16,
      participantCount: 0,
      startDateMillis: Date.now() + 86400000,
      registrationDeadlineMillis: Date.now() + 43200000,
      rulesText: "Fair play",
      prizeDetails: "Trophy",
      status: "UPCOMING",
      likesCount: 0,
      authorizedUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Super Admin approves Alice as ACTIVE
  await assertSucceeds(
    adminDb.collection("organizer_profiles").doc(ALICE_UID).update({
      status: "ACTIVE",
      assignedByUid: adminUid,
      updatedAt: pastTime(),
    })
  );

  // Now Alice creates a tournament and a match
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t_mgr").set({
      hostUid: ALICE_UID,
      hostUsername: "alice_org",
      title: "Vish Championship Series",
      gameId: "game_bgmi",
      gameName: "Battle Arena Mobile",
      description: "Official manager cup",
      coverKey: "banner_esports_1",
      format: "KNOCKOUT",
      registrationMethod: "INDIVIDUAL",
      approvalMode: "AUTOMATIC",
      visibility: "PUBLIC",
      maxParticipants: 16,
      participantCount: 0,
      startDateMillis: Date.now() + 86400000,
      registrationDeadlineMillis: Date.now() + 43200000,
      rulesText: "Fair play",
      prizeDetails: "Trophy",
      status: "ONGOING",
      likesCount: 0,
      authorizedUids: [ALICE_UID],
      mutedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t_mgr").collection("matches").doc("m_mgr").set({
      tournamentId: "t_mgr",
      hostUid: ALICE_UID,
      visibility: "PUBLIC",
      authorizedUids: [ALICE_UID],
      roundNumber: 1,
      groupName: "Round 1",
      participantAId: ALICE_UID,
      participantAName: "Alice",
      participantBId: BOB_UID,
      participantBName: "Bob",
      scoreA: 1,
      scoreB: 0,
      winnerId: "",
      winnerName: "",
      status: "AWAITING_RESULTS",
      linkedBroadcastId: "",
      scheduledTimeMillis: Date.now() + 3600000,
      announcement: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob files a dispute on the match
  await assertSucceeds(
    bobDb.collection("tournaments").doc("t_mgr").collection("disputes").doc("d1").set({
      tournamentId: "t_mgr",
      hostUid: ALICE_UID,
      matchId: "m_mgr",
      matchTitle: "Alice vs Bob",
      visibility: "PUBLIC",
      authorizedUids: [ALICE_UID, BOB_UID],
      reporterUid: BOB_UID,
      reporterName: "Bob",
      respondentName: "Alice",
      reason: "Score dispute",
      details: "Screenshot shows round win",
      status: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager Alice reviews and resolves dispute
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t_mgr").collection("disputes").doc("d1").update({
      status: "RESOLVED",
      resolutionNotes: "Verified screenshot; score adjusted.",
      resolvedByUid: ALICE_UID,
      resolvedByName: "Alice Org",
      updatedAt: pastTime(),
    })
  );

  // Manager sends tournament announcement
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t_mgr").collection("announcements").doc("ann_m1").set({
      tournamentId: "t_mgr",
      hostUid: ALICE_UID,
      visibility: "PUBLIC",
      authorizedUids: [ALICE_UID],
      senderUid: ALICE_UID,
      senderName: "Alice Org",
      title: "Check-in Reminder",
      message: "Join lobby 10 minutes early",
      recipientScope: "ALL",
      recipientCount: 8,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob posts tournament chat, Alice pins & hides, then mutes Bob
  await assertSucceeds(
    bobDb.collection("tournaments").doc("t_mgr").collection("chat").doc("c1").set({
      tournamentId: "t_mgr",
      hostUid: ALICE_UID,
      matchId: "GENERAL",
      visibility: "PUBLIC",
      authorizedUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      senderUsername: "Bob",
      senderAvatarKey: "avatar_cyber_2",
      text: "GLHF everyone!",
      pinned: false,
      hidden: false,
      reportedByUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t_mgr").collection("chat").doc("c1").update({
      pinned: true,
      hidden: true,
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t_mgr").update({
      mutedUids: [BOB_UID],
      updatedAt: pastTime(),
    })
  );
  // Muted Bob cannot post chat
  await assertFails(
    bobDb.collection("tournaments").doc("t_mgr").collection("chat").doc("c2").set({
      tournamentId: "t_mgr",
      hostUid: ALICE_UID,
      matchId: "GENERAL",
      visibility: "PUBLIC",
      authorizedUids: [ALICE_UID, BOB_UID],
      senderUid: BOB_UID,
      senderUsername: "Bob",
      senderAvatarKey: "avatar_cyber_2",
      text: "Muted spam",
      pinned: false,
      hidden: false,
      reportedByUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Super Admin suspends Alice -> Alice loses write permissions on tournaments but can still read
  await assertSucceeds(
    adminDb.collection("organizer_profiles").doc(ALICE_UID).update({
      status: "SUSPENDED",
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(aliceDb.collection("tournaments").doc("t_mgr").get());
  await assertFails(
    aliceDb.collection("tournaments").doc("t_mgr").update({
      title: "Tampered while suspended",
      updatedAt: pastTime(),
    })
  );
});

test("Super Admin shared Firebase & Cloudinary parity across users, games, private tournaments, broadcasts, codes, teams & reports", async () => {
  const adminUid = "super_admin_uid";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(adminUid).set({ role: "SUPER_ADMIN" });
  });

  const adminDb = testEnv.authenticatedContext(adminUid).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastTime();

  // 1. User creates private profile with Cloudinary photoUrl -> Admin can list, read, and moderate
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_gamer",
      displayName: "Alice",
      photoUrl: "https://res.cloudinary.com/demo/image/upload/v1/alice.jpg",
      visibility: "PRIVATE",
      followersCount: 0,
      followingCount: 0,
      totalBroadcasts: 0,
      tournamentsPlayed: 0,
      tournamentsWon: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      tournamentsWon: 2,
      updatedAt: pastTime(),
    })
  );

  // 2. Game submitted PENDING -> Admin approves and swaps Cloudinary coverKey; non-admin cannot self-approve
  await assertSucceeds(
    aliceDb.collection("games").doc("g_pending").set({
      name: "CyberClash",
      category: "Shooter",
      description: "5v5 tactical",
      supportedPlatform: "Android",
      coverKey: "https://res.cloudinary.com/demo/image/upload/v1/game.png",
      creatorUid: ALICE_UID,
      approvalStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("games").doc("g_pending").update({
      approvalStatus: "APPROVED",
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    adminDb.collection("games").doc("g_pending").update({
      approvalStatus: "APPROVED",
      updatedAt: pastTime(),
    })
  );

  // 3. Private tournament + subcollections + Admin edits & terminal override
  await assertSucceeds(
    aliceDb.collection("tournaments").doc("t_priv").set({
      hostUid: ALICE_UID,
      hostUsername: "alice_gamer",
      title: "Private Elite Cup",
      gameId: "g_pending",
      gameName: "CyberClash",
      description: "Private invite cup",
      coverKey: "https://res.cloudinary.com/demo/image/upload/v1/tourney.jpg",
      format: "LEAGUE",
      registrationMethod: "INDIVIDUAL",
      approvalMode: "MANUAL",
      visibility: "PRIVATE",
      maxParticipants: 16,
      participantCount: 1,
      startDateMillis: Date.now() + 86400000,
      registrationDeadlineMillis: Date.now() + 43200000,
      rulesText: "Be fair",
      prizeDetails: "Gold",
      status: "COMPLETED",
      likesCount: 0,
      authorizedUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("tournaments").doc("t_priv").get());
  await assertSucceeds(adminDb.collection("tournaments").get());
  await assertSucceeds(
    adminDb.collection("tournaments").doc("t_priv").update({
      title: "Admin Edited Elite Cup",
      status: "ONGOING",
      updatedAt: pastTime(),
    })
  );

  // Admin manages registrations, matches, standings, announcements & chat on private tournament
  await assertSucceeds(
    bobDb.collection("tournaments").doc("t_priv").collection("registrations").doc("r1").set({
      tournamentId: "t_priv",
      hostUid: ALICE_UID,
      applicantUid: BOB_UID,
      applicantName: "Bob",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("tournaments").doc("t_priv").collection("registrations").doc("r1").update({
      status: "APPROVED",
      checkedIn: true,
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    adminDb.collection("tournaments").doc("t_priv").collection("matches").doc("m1").set({
      tournamentId: "t_priv",
      hostUid: ALICE_UID,
      visibility: "PRIVATE",
      authorizedUids: [ALICE_UID],
      roundNumber: 1,
      groupName: "Round 1",
      participantAId: ALICE_UID,
      participantAName: "Alice",
      participantBId: BOB_UID,
      participantBName: "Bob",
      scoreA: 0,
      scoreB: 0,
      winnerId: "",
      winnerName: "",
      status: "SCHEDULED",
      linkedBroadcastId: "",
      scheduledTimeMillis: Date.now() + 3600000,
      announcement: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("tournaments").doc("t_priv").collection("standings").doc("s1").set({
      tournamentId: "t_priv",
      hostUid: ALICE_UID,
      visibility: "PRIVATE",
      authorizedUids: [ALICE_UID],
      participantId: BOB_UID,
      participantName: "Bob",
      groupName: "League",
      played: 1,
      wins: 1,
      draws: 0,
      losses: 0,
      points: 3,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("tournaments").doc("t_priv").collection("announcements").doc("a1").set({
      tournamentId: "t_priv",
      hostUid: ALICE_UID,
      visibility: "PRIVATE",
      authorizedUids: [ALICE_UID],
      senderUid: adminUid,
      senderName: "Super Admin",
      title: "Admin Notice",
      message: "Schedule updated by Admin",
      recipientScope: "ALL",
      recipientCount: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(adminDb.collection("tournaments").doc("t_priv").collection("chat").get());

  // 4. Private Agora broadcast + Cloudinary VOD + Admin moderation & Private Code management
  await assertSucceeds(
    aliceDb.collection("broadcasts").doc("b_admin_test").set({
      hostUid: ALICE_UID,
      hostUsername: "alice_gamer",
      hostAvatarKey: "https://res.cloudinary.com/demo/image/upload/v1/alice.jpg",
      title: "Private Arena Stream",
      description: "Live Agora stream",
      gameId: "g_pending",
      gameName: "CyberClash",
      tournamentId: "t_priv",
      matchId: "m1",
      visibility: "PRIVATE",
      broadcastMode: "SCREEN_FACECAM",
      micEnabled: true,
      facecamEnabled: true,
      coverKey: "https://res.cloudinary.com/demo/image/upload/v1/stream_cover.jpg",
      status: "LIVE",
      agoraChannel: "vish_b_admin_test",
      viewerCount: 1,
      likesCount: 0,
      authorizedUids: [ALICE_UID],
      recordingDurationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("broadcasts").doc("b_admin_test").get());
  await assertSucceeds(adminDb.collection("broadcasts").get());
  await assertSucceeds(
    adminDb.collection("broadcasts").doc("b_admin_test").update({
      status: "RECORDED",
      videoUrl: "https://res.cloudinary.com/demo/video/upload/v1/replay.mp4",
      recordingDurationSec: 180,
      viewerCount: 0,
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("private_codes").doc("PRIV999").set({
      targetType: "BROADCAST",
      targetId: "b_admin_test",
      hostUid: ALICE_UID,
      title: "Private Arena Stream",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("private_codes").get());
  await assertSucceeds(adminDb.collection("private_codes").get());
  await assertSucceeds(
    adminDb.collection("private_codes").doc("PRIV999").update({
      revoked: true,
      updatedAt: pastTime(),
    })
  );

  // 5. Moderation report lifecycle: Bob submits -> Admin reviews/resolves; Bob cannot modify status
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_admin").set({
      reporterUid: BOB_UID,
      targetType: "BROADCAST",
      targetId: "b_admin_test",
      reason: "Rule violation",
      details: "Needs Super Admin review",
      status: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("reports").doc("rep_admin").update({
      status: "RESOLVED",
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_admin").update({
      status: "RESOLVED",
      updatedAt: pastTime(),
    })
  );
});


