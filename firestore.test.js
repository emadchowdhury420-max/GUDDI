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
const ADMIN_UID = "admin_uid_789";
const ADMIN_EMAIL = "emadchowdhury420@gmail.com";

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

test("Users collection: owner create/read/update succeeds; cross-user PII read & role elevation fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@gmail.com", email_verified: true }).firestore();
  const past = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());

  // Valid Kotlin-mirrored user create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      phoneNumber: "+8801712345678",
      email: "alice@gmail.com",
      displayName: "Alice Streamer",
      countryCode: "+880",
      isPhoneVerified: true,
      agreedToTerms: true,
      subscriptionTier: "FREE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner read succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user PII read & list fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Ghost field & subscriptionTier escalation fail
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      agreedToTerms: true,
      subscriptionTier: "VIP_AD_FREE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionTier: "VIP_AD_FREE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial profile update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Admin security: verified admin email succeeds; unverified spoofed admin fails", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const regularDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  const moviePayload = {
    contentId: "movie_1",
    title: "Dhaka Noir",
    originalTitle: "ঢাকা নয়ার",
    synopsis: "A gripping crime thriller.",
    posterUrl: "https://example.com/poster.jpg",
    bannerUrl: "https://example.com/banner.jpg",
    videoUrl: "https://example.com/movie.mp4",
    trailerUrl: "https://example.com/trailer.mp4",
    contentType: "MOVIE",
    genres: ["Crime", "Thriller"],
    languages: ["Bangla"],
    countries: ["Bangladesh"],
    industries: ["Dhallywood"],
    cast: ["Chanchal Chowdhury"],
    director: "Mostofa Sarwar Farooki",
    releaseYear: 2026,
    durationMinutes: 130,
    quality: "4K UHD",
    isPublished: true,
    isFeatured: true,
    isGuddiOriginal: true,
    isAdult18Plus: false,
    createdAt: past,
    updatedAt: past,
  };

  // Unverified email spoof & regular user must fail
  await assertFails(spoofedAdminDb.collection("content").doc("movie_1").set(moviePayload));
  await assertFails(regularDb.collection("content").doc("movie_1").set(moviePayload));

  // Verified admin succeeds
  await assertSucceeds(verifiedAdminDb.collection("content").doc("movie_1").set(moviePayload));

  // Draft content hidden from regular users, visible to admin
  await assertSucceeds(
    verifiedAdminDb.collection("content").doc("draft_1").set({
      ...moviePayload,
      contentId: "draft_1",
      title: "Secret Draft",
      isPublished: false,
    })
  );

  await assertSucceeds(regularDb.collection("content").where("isPublished", "==", true).get());
  await assertFails(regularDb.collection("content").doc("draft_1").get());
  await assertSucceeds(verifiedAdminDb.collection("content").doc("draft_1").get());

  // Audit log creation succeeds for admin, update/delete fail even for admin
  await assertSucceeds(
    verifiedAdminDb.collection("audit_logs").doc("log_1").set({
      logId: "log_1",
      adminId: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      action: "CREATE_CONTENT",
      details: "Published movie_1",
      createdAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("audit_logs").doc("log_1").update({ action: "TAMPERED" })
  );
  await assertFails(verifiedAdminDb.collection("audit_logs").doc("log_1").delete());

  // Backend PIN custom claim { admin: true } grants Admin access
  const pinClaimAdminDb = testEnv.authenticatedContext("pin_admin_uid", {
    admin: true,
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(pinClaimAdminDb.collection("content").doc("draft_1").get());
});

test("Personal collections (watchlist, watch_history, continue_watching, downloads): scoped queries succeed, cross-user & unfiltered fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("watchlist").doc(`${ALICE_UID}_movie_1`).set({
      userId: ALICE_UID,
      contentId: "movie_1",
      title: "Dhaka Noir",
      posterUrl: "https://example.com/p.jpg",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("watchlist").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered list & cross-user read fail
  await assertFails(aliceDb.collection("watchlist").get());
  await assertFails(bobDb.collection("watchlist").doc(`${ALICE_UID}_movie_1`).get());

  // Downloads metadata sync
  await assertSucceeds(
    aliceDb.collection("downloads").doc(`${ALICE_UID}_movie_1_720p`).set({
      userId: ALICE_UID,
      contentId: "movie_1",
      title: "Dhaka Noir",
      quality: "720p",
      status: "DOWNLOADING",
      fileSizeMb: 450.5,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("downloads").doc(`${ALICE_UID}_movie_1_720p`).update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future tampered timestamp fails
  await assertFails(
    aliceDb.collection("watch_history").doc(`${ALICE_UID}_movie_1`).set({
      userId: ALICE_UID,
      contentId: "movie_1",
      positionMs: 1000,
      durationMs: 60000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Series metadata (seasons, episodes, genres, banners), ratings & ad-free trial subscriptions", async () => {
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // Admin creates genre, banner, season, episode; non-admin fails
  await assertFails(
    aliceDb.collection("genres").doc("g1").set({
      genreId: "g1",
      name: "Thriller",
      emoji: "🔪",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("genres").doc("g1").set({
      genreId: "g1",
      name: "Thriller",
      emoji: "🔪",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("seasons").doc("s1").set({
      seasonId: "s1",
      contentId: "series_1",
      seasonNumber: 1,
      title: "Season 1",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("episodes").doc("ep1").set({
      episodeId: "ep1",
      seasonId: "s1",
      contentId: "series_1",
      episodeNumber: 1,
      title: "Pilot",
      description: "First episode",
      thumbnailUrl: "https://example.com/ep1.jpg",
      durationMinutes: 45,
      releaseDate: "2026",
      videoUrl: "https://example.com/ep1.mp4",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Authenticated users can read seasons/episodes/genres
  await assertSucceeds(aliceDb.collection("seasons").where("contentId", "==", "series_1").get());
  await assertSucceeds(aliceDb.collection("episodes").where("contentId", "==", "series_1").get());

  // Content ratings (1..10 allowed, out-of-range rejected)
  await assertFails(
    aliceDb.collection("content_ratings").doc(`${ALICE_UID}_series_1`).set({
      userId: ALICE_UID,
      contentId: "series_1",
      rating: 11,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("content_ratings").doc(`${ALICE_UID}_series_1`).set({
      userId: ALICE_UID,
      contentId: "series_1",
      rating: 9,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Legacy subscription collections remain strictly locked down (no active plans)
  await assertFails(
    aliceDb.collection("subscriptions").doc(`${ALICE_UID}_paid`).set({
      userId: ALICE_UID,
      planName: "GUDDI Ad-Free Pass",
      status: "ACTIVE",
      adFreeActive: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("subscriptions").doc(`${ALICE_UID}_trial`).set({
      userId: ALICE_UID,
      planName: "GUDDI Ad-Free Pass",
      status: "TRIAL",
      adFreeActive: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("subscriptions").doc(`${ALICE_UID}_trial`).get());
});

test("Phase 10 ad_settings & ad_diagnostics: admin-only configuration writes, 320x50 validation, regular user blocked", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  const validAdConfig = {
    configId: "global_config",
    startIoEnabled: true,
    adverticaEnabled: true,
    activeProvider: "START_IO",
    fallbackEnabled: true,
    testModeEnabled: true,
    homeBannerEnabled: true,
    browseBannerEnabled: true,
    detailBannerEnabled: false,
    bannerWidth: 320,
    bannerHeight: 50,
    updatedBy: ADMIN_EMAIL,
    createdAt: past,
    updatedAt: past,
  };

  // Unauthenticated reads fail
  await assertFails(unauthDb.collection("ad_settings").doc("global_config").get());

  // Regular user cannot write ad_settings
  await assertFails(aliceDb.collection("ad_settings").doc("global_config").set(validAdConfig));

  // Admin cannot write non-320x50 dimensions or invalid provider
  await assertFails(
    verifiedAdminDb.collection("ad_settings").doc("global_config").set({
      ...validAdConfig,
      bannerWidth: 300,
      bannerHeight: 250,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("ad_settings").doc("global_config").set({
      ...validAdConfig,
      activeProvider: "POPUP_NETWORK",
    })
  );

  // Admin valid 320x50 config succeeds; guest AND signed-in user can read ad_settings
  await assertSucceeds(verifiedAdminDb.collection("ad_settings").doc("global_config").set(validAdConfig));
  await assertSucceeds(unauthDb.collection("ad_settings").doc("global_config").get());
  await assertSucceeds(unauthDb.collection("ad_settings").get());
  await assertSucceeds(aliceDb.collection("ad_settings").doc("global_config").get());

  // Guest cannot write ad_settings
  await assertFails(unauthDb.collection("ad_settings").doc("global_config").set(validAdConfig));

  // Phase 10 rework: full 3-network & 5-placement config with frequency caps succeeds; out-of-bounds frequency cap fails
  const fullPhase10Config = {
    ...validAdConfig,
    adsterraEnabled: true,
    activeProvider: "ADSTERRA",
    downloadsAudioSlotEnabled: true,
    preWatchInterstitialEnabled: true,
    startIoAppId: "211277591",
    adsterraSmartlinkId: "32678615",
    adsterraSmartlinkUrl: "https://example.adsterra.com/smartlink/32678615",
    homePlacementProvider: "START_IO",
    homePlacementFormat: "BANNER_320X50",
    browsePlacementProvider: "ADVERTICA",
    browsePlacementFormat: "BANNER_320X50",
    detailPlacementProvider: "ADVERTICA",
    detailPlacementFormat: "SMARTLINK",
    downloadsAudioPlacementProvider: "ADSTERRA",
    downloadsAudioPlacementFormat: "DIRECT_SMARTLINK",
    preWatchPlacementProvider: "ADVERTICA",
    preWatchPlacementFormat: "POPUP",
    popupMaxPerSession: 2,
    popupCooldownSeconds: 180,
    redirectMaxPerSession: 1,
    redirectCooldownSeconds: 300,
    forceSuppressAllAds: false,
  };
  await assertSucceeds(verifiedAdminDb.collection("ad_settings").doc("global_config").set(fullPhase10Config));
  await assertFails(
    verifiedAdminDb.collection("ad_settings").doc("global_config").set({
      ...fullPhase10Config,
      popupMaxPerSession: 99,
    })
  );

  // Ad diagnostics: guest (with userId guest_viewer) and signed-in user can log own diagnostic; cannot spoof or read list; admin can read
  const diag = {
    diagId: "d1",
    userId: "guest_viewer",
    provider: "START_IO",
    placement: "home_banner",
    status: "FAILED",
    message: "No fill returned",
    createdAt: past,
  };
  await assertSucceeds(unauthDb.collection("ad_diagnostics").doc("d1").set(diag));
  await assertFails(
    unauthDb.collection("ad_diagnostics").doc("d_spoof").set({
      ...diag,
      diagId: "d_spoof",
      userId: ALICE_UID,
    })
  );
  await assertSucceeds(
    aliceDb.collection("ad_diagnostics").doc("d2").set({
      ...diag,
      diagId: "d2",
      userId: ALICE_UID,
      provider: "ADSTERRA",
      placement: "downloads_audio_slot_direct_smartlink",
      status: "LOADED",
      message: "Smartlink_2 ID 32678615 ready",
    })
  );
  await assertFails(unauthDb.collection("ad_diagnostics").get());
  await assertFails(aliceDb.collection("ad_diagnostics").get());
  await assertSucceeds(verifiedAdminDb.collection("ad_diagnostics").get());

  // Ad traffic events: guest can create valid traffic telemetry; invalid enum/spoofed uid fails; only admin can read
  await assertSucceeds(
    unauthDb.collection("ad_traffic_events").doc("evt_1").set({
      eventId: "evt_1",
      userId: "guest_viewer",
      sessionId: "sess_abc123",
      provider: "ADVERTICA",
      placement: "HOME_BANNER",
      format: "BANNER_320X50",
      eventType: "IMPRESSION",
      isTestMode: false,
      message: "DOM creative rendered",
      createdAt: past,
    })
  );
  await assertFails(
    unauthDb.collection("ad_traffic_events").doc("evt_bad").set({
      eventId: "evt_bad",
      userId: "guest_viewer",
      sessionId: "sess_abc123",
      provider: "ADVERTICA",
      placement: "HOME_BANNER",
      format: "BANNER_320X50",
      eventType: "FAKE_EVENT",
      isTestMode: false,
      createdAt: past,
    })
  );
  await assertFails(unauthDb.collection("ad_traffic_events").get());
  await assertSucceeds(verifiedAdminDb.collection("ad_traffic_events").get());
});

test("Phase 11 referrals, referral_codes, wallets, rewards & notifications: fraud prevention and admin-only wallet credits", async () => {
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // Alice claims unique referral code
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("GUDDIALICE1").set({
      code: "GUDDIALICE1",
      ownerUserId: ALICE_UID,
      referralLink: "https://guddi.app/ref/GUDDIALICE1",
      createdAt: past,
    })
  );

  // Bob cannot hijack Alice's code
  await assertFails(
    bobDb.collection("referral_codes").doc("GUDDIALICE1").set({
      code: "GUDDIALICE1",
      ownerUserId: BOB_UID,
      referralLink: "https://guddi.app/ref/GUDDIALICE1",
      createdAt: past,
    })
  );

  // Self-referral fails
  await assertFails(
    aliceDb.collection("referrals").doc(ALICE_UID).set({
      referralId: ALICE_UID,
      referrerUserId: ALICE_UID,
      referredUserId: ALICE_UID,
      referralCode: "GUDDIALICE1",
      status: "PENDING",
      hasLoggedIn: true,
      hasDramaOrSeriesActivity: false,
      twoDayConditionMet: false,
      rewardGranted: false,
      rewardAmountBdt: 10,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob registers using Alice's code -> Pending referral created
  await assertSucceeds(
    bobDb.collection("referrals").doc(BOB_UID).set({
      referralId: BOB_UID,
      referrerUserId: ALICE_UID,
      referredUserId: BOB_UID,
      referralCode: "GUDDIALICE1",
      referrerDisplayName: "Alice",
      referredDisplayName: "Bob",
      status: "PENDING",
      hasLoggedIn: true,
      hasDramaOrSeriesActivity: false,
      qualifyingContentTitle: "",
      activeDateKeys: ["2026-12-05"],
      twoDayConditionMet: false,
      suspiciousFlags: [],
      rejectionReason: "",
      rewardGranted: false,
      rewardAmountBdt: 10,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Referred user can update drama/series activity telemetry, CANNOT approve own status or change referrer
  await assertSucceeds(
    bobDb.collection("referrals").doc(BOB_UID).update({
      hasDramaOrSeriesActivity: true,
      qualifyingContentTitle: "Karagar (Series)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("referrals").doc(BOB_UID).update({
      status: "APPROVED",
      rewardGranted: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("referrals").doc(BOB_UID).update({
      referrerUserId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Client cannot manipulate wallet balance or forge reward approval notification
  await assertFails(
    aliceDb.collection("referral_wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      totalEarnedBdt: 1000,
      pendingRewardsBdt: 0,
      approvedRewardsBdt: 1000,
      totalSuccessfulReferrals: 100,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("notifications").doc("fake_approved").set({
      notificationId: "fake_approved",
      userId: ALICE_UID,
      title: "Fake Reward",
      message: "Credited 10 BDT",
      type: "REFERRAL_APPROVED",
      isRead: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Legitimate registration notification from Bob for Alice succeeds
  await assertSucceeds(
    bobDb.collection("notifications").doc(`ref_reg_${BOB_UID}`).set({
      notificationId: `ref_reg_${BOB_UID}`,
      userId: ALICE_UID,
      title: "New Referral Registered",
      message: "Bob joined with your referral code (Pending ৳10 qualification).",
      type: "REFERRAL_REGISTERED",
      referralId: BOB_UID,
      status: "PENDING",
      amountBdt: 10,
      isRead: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Admin can credit exact ৳10 reward once, wallet & immutable ledger succeed, duplicate reward fails
  await assertSucceeds(
    verifiedAdminDb.collection("referral_rewards").doc(BOB_UID).set({
      rewardId: BOB_UID,
      userId: ALICE_UID,
      referredUserId: BOB_UID,
      referralId: BOB_UID,
      rewardType: "REFERRAL_BDT_10",
      amountBdt: 10,
      status: "CREDITED",
      approvedBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("referral_transactions").doc(`reward_${BOB_UID}`).set({
      txId: `reward_${BOB_UID}`,
      userId: ALICE_UID,
      referralId: BOB_UID,
      referredUserId: BOB_UID,
      type: "REFERRAL_REWARD_CREDIT",
      amountBdt: 10,
      status: "APPROVED",
      description: "৳10 BDT reward for referring Bob",
      createdBy: ADMIN_EMAIL,
      createdAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("referral_transactions").doc(`reward_${BOB_UID}`).update({ amountBdt: 500 })
  );
});

test("Phase 12 user_profiles, support_settings privacy, payment history & account_deletion_requests", async () => {
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // User creates & updates own user_profiles preferences; Bob cannot read/edit Alice's profile
  await assertSucceeds(
    aliceDb.collection("user_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      avatarUrl: "avatar:crimson_dragon",
      bio: "Dhaka thriller fan",
      preferredLanguage: "Bangla / English",
      videoQualityPreference: "1080p Full HD",
      downloadQuality: "720p HD",
      pushNotificationsEnabled: true,
      accountNotificationsEnabled: true,
      appearancePreference: "OBSIDIAN_DARK",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("user_profiles").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("user_profiles").doc(ALICE_UID).update({
      bio: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified email/phone spoofing directly on users/{uid} fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      displayName: "Alice",
      agreedToTerms: true,
      subscriptionTier: "FREE",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "spoofed@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Support settings forbid whatsappNumber private phone exposure while allowing official links by Admin
  await assertFails(
    verifiedAdminDb.collection("support_settings").doc("global_config").set({
      configId: "global_config",
      supportEmail: ADMIN_EMAIL,
      whatsappNumber: "+8801700000000",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("support_settings").doc("global_config").set({
      configId: "global_config",
      supportEmail: ADMIN_EMAIL,
      whatsappLink: "https://wa.me/example",
      telegramLink: "https://t.me/example",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Account deletion request: user submits PENDING, can cancel, cannot self-mark PROCESSED
  await assertSucceeds(
    aliceDb.collection("account_deletion_requests").doc(ALICE_UID).set({
      requestId: ALICE_UID,
      userId: ALICE_UID,
      reason: "Switching devices",
      status: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("account_deletion_requests").doc(ALICE_UID).get());
  await assertFails(
    aliceDb.collection("account_deletion_requests").doc(ALICE_UID).update({
      status: "PROCESSED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("account_deletion_requests").doc(ALICE_UID).update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("account_deletion_requests").doc(ALICE_UID).update({
      status: "PENDING",
      reason: "Confirmed deletion",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Phase 13 support_tickets, conversations, attachments, internal notes isolation, FAQs & notifications", async () => {
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);
  const ticketId = "TKT_20261205_AB12CD";

  // 1. User cannot self-create a ticket with RESOLVED status or pre-assigned staff
  await assertFails(
    aliceDb.collection("support_tickets").doc(ticketId).set({
      ticketId,
      userId: ALICE_UID,
      userDisplayName: "Alice",
      category: "bKash Payment",
      subject: "TrxID issue",
      description: "Payment sent",
      status: "RESOLVED",
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Valid OPEN ticket creation by Alice succeeds; Bob cannot read/update Alice's ticket
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc(ticketId).set({
      ticketId,
      userId: ALICE_UID,
      userDisplayName: "Alice",
      userContact: "alice@gmail.com",
      category: "bKash Payment",
      subject: "Pending TrxID verification",
      description: "Submitted bKash payment 3 hours ago.",
      status: "OPEN",
      hasAttachment: true,
      attachmentCount: 1,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("support_tickets").doc(ticketId).get());
  await assertFails(
    aliceDb.collection("support_tickets").doc(ticketId).update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. Screenshot attachment & user message succeed; Bob cannot read Alice's attachment or message
  await assertSucceeds(
    aliceDb.collection("support_attachments").doc("att_1").set({
      attachmentId: "att_1",
      ticketId,
      userId: ALICE_UID,
      fileName: "bkash_receipt.jpg",
      mimeType: "image/jpeg",
      byteSize: 24500,
      imageDataBase64: "AQIDBA==",
      createdAt: past,
    })
  );
  await assertFails(bobDb.collection("support_attachments").doc("att_1").get());

  await assertSucceeds(
    aliceDb.collection("support_messages").doc("msg_1").set({
      messageId: "msg_1",
      ticketId,
      ticketOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderName: "Alice",
      senderRole: "USER",
      body: "Attached my receipt screenshot.",
      createdAt: past,
    })
  );
  // User cannot spoof ADMIN role or edit/delete existing messages
  await assertFails(
    aliceDb.collection("support_messages").doc("msg_spoof").set({
      messageId: "msg_spoof",
      ticketId,
      ticketOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderName: "Fake Admin",
      senderRole: "ADMIN",
      body: "Approved!",
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("support_messages").doc("msg_1").update({ body: "Edited" }));
  await assertFails(bobDb.collection("support_messages").doc("msg_1").get());

  // 4. Support submission notifications: deterministic user confirmation & admin alert succeed; user cannot forge admin reply alert
  await assertSucceeds(
    aliceDb.collection("support_notifications").doc(`tkt_user_${ticketId}`).set({
      notificationId: `tkt_user_${ticketId}`,
      userId: ALICE_UID,
      ticketId,
      audience: "USER",
      type: "TICKET_SUBMITTED",
      title: "Ticket Submitted",
      message: "Ticket received.",
      ticketStatus: "OPEN",
      isRead: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("support_notifications").doc(`tkt_admin_${ticketId}`).set({
      notificationId: `tkt_admin_${ticketId}`,
      userId: ALICE_UID,
      ticketId,
      audience: "ADMIN",
      type: "ADMIN_NEW_TICKET",
      title: "New Ticket",
      message: "New bKash ticket from Alice.",
      ticketStatus: "OPEN",
      isRead: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("support_notifications").doc(`tkt_admin_${ticketId}`).get());
  await assertFails(
    aliceDb.collection("support_notifications").doc("forged_admin_reply").set({
      notificationId: "forged_admin_reply",
      userId: ALICE_UID,
      ticketId,
      audience: "USER",
      type: "ADMIN_REPLY",
      title: "Admin replied",
      message: "Spoof",
      isRead: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 5. Internal Admin Notes strictly invisible & unwritable to normal users
  await assertSucceeds(
    verifiedAdminDb.collection("support_internal_notes").doc("note_1").set({
      noteId: "note_1",
      ticketId,
      adminId: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      noteText: "Checked bKash ledger, valid receipt.",
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("support_internal_notes").doc("note_1").get());
  await assertFails(aliceDb.collection("support_internal_notes").get());
  await assertFails(
    aliceDb.collection("support_internal_notes").doc("note_bad").set({
      noteId: "note_bad",
      ticketId,
      adminId: ALICE_UID,
      noteText: "Trying to inject note",
      createdAt: past,
    })
  );

  // 6. Admin replies, resolves ticket, notifies user & manages FAQ; messages remain immutable once closed
  await assertSucceeds(
    verifiedAdminDb.collection("support_messages").doc("msg_admin_1").set({
      messageId: "msg_admin_1",
      ticketId,
      ticketOwnerId: ALICE_UID,
      senderId: ADMIN_UID,
      senderName: "GUDDI Admin",
      senderRole: "ADMIN",
      body: "Your bKash payment is verified.",
      createdAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("support_tickets").doc(ticketId).update({
      status: "CLOSED",
      assignedStaffEmail: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("support_messages").doc("msg_after_close").set({
      messageId: "msg_after_close",
      ticketId,
      ticketOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderName: "Alice",
      senderRole: "USER",
      body: "Cannot post on closed ticket",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // 7. Admin FAQ create & non-admin FAQ write denial
  await assertFails(
    aliceDb.collection("support_faqs").doc("faq_1").set({
      faqId: "faq_1",
      category: "Account & Login",
      question: "Unauthorized FAQ?",
      answer: "Denied",
      displayOrder: 1,
      isPublished: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("support_faqs").doc("faq_1").set({
      faqId: "faq_1",
      category: "Account & Login",
      question: "How to log in?",
      answer: "Use Google Sign-In or Mobile OTP.",
      displayOrder: 1,
      isPublished: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("support_faqs").where("isPublished", "==", true).get());
});

test("Phase 14 Notifications: Preferences, Tokens, In-app Notifications, Announcements & Delivery Logs", async () => {
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Notification Preferences: Alice creates & updates her own preferences
  await assertSucceeds(
    aliceDb.collection("notification_preferences").doc(ALICE_UID).set({
      userId: ALICE_UID,
      contentUpdates: true,
      promotionalAnnouncements: false,
      downloadUpdates: true,
      referralUpdates: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob cannot read Alice's preferences
  await assertFails(aliceDb.collection("notification_preferences").doc(BOB_UID).get());
  await assertFails(bobDb.collection("notification_preferences").doc(ALICE_UID).get());

  // Alice updates her own preferences
  await assertSucceeds(
    aliceDb.collection("notification_preferences").doc(ALICE_UID).update({
      promotionalAnnouncements: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2. Notification Tokens: Alice registers device token
  await assertSucceeds(
    aliceDb.collection("notification_tokens").doc("token_alice_1").set({
      tokenId: "token_alice_1",
      userId: ALICE_UID,
      fcmToken: "fcm_token_alice_sample_1234567890_abcdef",
      deviceModel: "Pixel 7 Pro",
      platform: "ANDROID",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob cannot hijack or modify Alice's token
  await assertFails(
    bobDb.collection("notification_tokens").doc("token_alice_1").update({
      fcmToken: "hijacked_token_1234567890",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 3. Announcements: Non-admin cannot create announcements
  await assertFails(
    aliceDb.collection("announcements").doc("ann_1").set({
      announcementId: "ann_1",
      title: "Unauthorized Announcement",
      message: "This should fail",
      category: "CONTENT_UPDATES",
      targetGroup: "ALL",
      isPublished: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Admin can create announcements
  await assertSucceeds(
    verifiedAdminDb.collection("announcements").doc("ann_1").set({
      announcementId: "ann_1",
      title: "New Movie Release: Dhaka Noir 2",
      message: "Dhaka Noir 2 is now streaming exclusively on GUDDI!",
      category: "CONTENT_UPDATES",
      targetGroup: "ALL",
      deepLink: "guddi://content/movie_1",
      isPublished: true,
      publishedAt: past,
      createdBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Users can read published announcements
  await assertSucceeds(aliceDb.collection("announcements").doc("ann_1").get());
  await assertSucceeds(aliceDb.collection("announcements").where("isPublished", "==", true).get());

  // 4. Delivery logs: Admin only
  await assertFails(
    aliceDb.collection("notification_delivery_logs").doc("log_1").set({
      logId: "log_1",
      announcementId: "ann_1",
      targetGroup: "ALL",
      recipientCount: 150,
      successCount: 148,
      failureCount: 2,
      status: "DELIVERED",
      deliveredAt: past,
    })
  );

  await assertSucceeds(
    verifiedAdminDb.collection("notification_delivery_logs").doc("log_1").set({
      logId: "log_1",
      announcementId: "ann_1",
      targetGroup: "ALL",
      recipientCount: 150,
      successCount: 148,
      failureCount: 2,
      status: "DELIVERED",
      deliveredAt: past,
    })
  );
});

test("Phase 16 Security: block admin_users self-promotion, audit_logs snooping, and payment_requests self-approval", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Unauthenticated and regular users cannot read or write admin_users
  await assertFails(unauthDb.collection("admin_users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("admin_users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("admin_users").get());
  await assertFails(
    aliceDb.collection("admin_users").doc(ALICE_UID).set({
      adminId: ALICE_UID,
      email: "alice@gmail.com",
      role: "OWNER",
      permissions: ["ALL"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Unauthenticated and regular users cannot read or write audit_logs
  await assertFails(unauthDb.collection("audit_logs").get());
  await assertFails(aliceDb.collection("audit_logs").get());
  await assertFails(
    aliceDb.collection("audit_logs").doc("fake_log").set({
      logId: "fake_log",
      adminId: ALICE_UID,
      adminEmail: "alice@gmail.com",
      action: "PRIVILEGE_ESCALATION",
      details: "Attempted forge",
      createdAt: past,
    })
  );

  // 3. Payment requests collection completely disabled
  await assertFails(
    aliceDb.collection("payment_requests").doc("pay_alice_1").set({
      paymentId: "pay_alice_1",
      userId: ALICE_UID,
      planName: "Monthly Ad-Free",
      amount: 99,
      method: "bKash",
      transactionId: "TRX123456",
      status: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(verifiedAdminDb.collection("payment_requests").get());
});

test("Phase 17 Financial Security: ad_revenue_records, ad_network_sync_status, premium_sales & revenue_settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Ordinary & unauthenticated users cannot read or write any Phase 17 financial collection
  await assertFails(unauthDb.collection("ad_revenue_records").get());
  await assertFails(aliceDb.collection("ad_revenue_records").get());
  await assertFails(unauthDb.collection("premium_sales").get());
  await assertFails(aliceDb.collection("premium_sales").get());
  await assertFails(aliceDb.collection("ad_network_sync_status").get());
  await assertFails(aliceDb.collection("revenue_settings").doc("global_config").get());

  // 2. Client cannot forge API_CONFIRMED ad revenue even as admin (reserved for trusted backend Admin SDK)
  await assertFails(
    verifiedAdminDb.collection("ad_revenue_records").doc("forged_api_rec").set({
      recordId: "forged_api_rec",
      network: "START_IO",
      placementName: "App 211277591",
      reportDate: "2026-12-06",
      currency: "USD",
      revenueUsd: 100.0,
      verificationStatus: "API_CONFIRMED",
      enteredBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 3. Admin can write MANUAL_VERIFIED and ESTIMATED records; updates require correctionReason >= 3 chars; delete blocked
  await assertSucceeds(
    verifiedAdminDb.collection("ad_revenue_records").doc("manual_adv_1").set({
      recordId: "manual_adv_1",
      network: "ADVERTICA",
      placementName: "Smartlink GUDDI",
      reportDate: "2026-12-05",
      currency: "USD",
      revenueUsd: 7.5,
      verificationStatus: "MANUAL_VERIFIED",
      enteredBy: ADMIN_EMAIL,
      isCorrected: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("ad_revenue_records").doc("manual_adv_1").update({
      revenueUsd: 9.0,
      correctionReason: "no",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("ad_revenue_records").doc("manual_adv_1").update({
      revenueUsd: 9.0,
      isCorrected: true,
      correctionReason: "Matched final Advertica dashboard CSV export",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    verifiedAdminDb.collection("ad_revenue_records").doc("manual_adv_1").update({
      verificationStatus: "API_CONFIRMED",
      isCorrected: true,
      correctionReason: "Attempted status escalation",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(verifiedAdminDb.collection("ad_revenue_records").doc("manual_adv_1").delete());

  // 4. ad_network_sync_status blocks client spoofing of ACTIVE_SYNCED while allowing diagnostics
  await assertFails(
    verifiedAdminDb.collection("ad_network_sync_status").doc("START_IO").set({
      networkId: "START_IO",
      displayName: "Start.io",
      identifierLabel: "App ID: 211277591",
      apiStatus: "ACTIVE_SYNCED",
      supportsAutoSync: true,
      updatedBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("ad_network_sync_status").doc("START_IO").set({
      networkId: "START_IO",
      displayName: "Start.io",
      identifierLabel: "App ID: 211277591",
      apiStatus: "CREDENTIALS_MISSING",
      lastAttemptAt: past,
      lastErrorMessage: "Configure backend secrets",
      supportsAutoSync: true,
      updatedBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 5. Legacy premium_sales collection is strictly locked down even for admin writes
  const validSale = {
    saleId: "pay_bkash_01",
    paymentId: "pay_bkash_01",
    userId: ALICE_UID,
    subscriptionPackage: "Monthly Ad-Free Pass (৳99)",
    paymentMethod: "Nagad",
    approvedAmountBdt: 99,
    transactionReference: "NGD987654",
    durationDays: 30,
    approvedBy: ADMIN_EMAIL,
    approvedAt: past,
    createdAt: past,
  };
  await assertFails(aliceDb.collection("premium_sales").doc("pay_bkash_01").set(validSale));
  await assertFails(verifiedAdminDb.collection("premium_sales").doc("pay_bkash_01").set(validSale));

  // 6. revenue_settings only accessible and writable on global_config by admin
  await assertFails(
    aliceDb.collection("revenue_settings").doc("global_config").set({
      configId: "global_config",
      backendSyncEndpointUrl: "https://evil.example.com",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("revenue_settings").doc("global_config").set({
      configId: "global_config",
      backendSyncEndpointUrl: "https://us-central1-guddi-prod.cloudfunctions.net/syncAdRevenue",
      usdToBdtRate: 120.5,
      updatedBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Phase 18 Finance Security: expenses, profit rewards, wallet premium purchase, withdrawals, milestones & rewarded ads", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. business_expenses: Admin create + edit with editReason >= 3; non-admin & delete blocked
  await assertFails(unauthDb.collection("business_expenses").get());
  await assertFails(aliceDb.collection("business_expenses").get());
  await assertFails(
    aliceDb.collection("business_expenses").doc("exp_1").set({
      expenseId: "exp_1",
      category: "EXPENSE",
      description: "Server hosting",
      currency: "BDT",
      amount: 500,
      paymentDate: "2026-12-06",
      status: "CONFIRMED",
      enteredBy: "alice@gmail.com",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("business_expenses").doc("exp_1").set({
      expenseId: "exp_1",
      category: "EXPENSE",
      subCategory: "Cloud Hosting",
      description: "December CDN & Cloud server cost",
      currency: "BDT",
      amount: 1200,
      paymentDate: "2026-12-06",
      receiptReference: "INV-2026-12",
      status: "CONFIRMED",
      enteredBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("business_expenses").doc("exp_1").update({
      amount: 1400,
      editReason: "ok",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("business_expenses").doc("exp_1").update({
      amount: 1400,
      editReason: "Updated after invoice tax line check",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(verifiedAdminDb.collection("business_expenses").doc("exp_1").delete());

  // 2. finance_settings: Admin write; minWithdrawalBdt >= 500 enforced; non-admin write blocked
  await assertFails(
    aliceDb.collection("finance_settings").doc("global_finance_config").set({
      configId: "global_finance_config",
      referralRewardRatePercent: 50,
      minWithdrawalBdt: 500,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("finance_settings").doc("global_finance_config").set({
      configId: "global_finance_config",
      referralRewardRatePercent: 20,
      minWithdrawalBdt: 100,
      updatedBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("finance_settings").doc("global_finance_config").set({
      configId: "global_finance_config",
      referralRewardRatePercent: 20,
      minWithdrawalBdt: 500,
      backendFinanceEndpointUrl: "https://us-central1-guddi-prod.cloudfunctions.net",
      updatedBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Rewarded ad settings locked down (removed feature)
  await assertFails(
    verifiedAdminDb.collection("rewarded_ad_settings").doc("global_config").set({
      configId: "global_config",
      isEnabled: true,
      requiredAdsCount: 3,
      rewardDurationHours: 6,
      updatedBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 3. referral_profit_rewards: client creation strictly forbidden; Admin can approve/reject without altering reward amount
  await assertFails(
    aliceDb.collection("referral_profit_rewards").doc("prof_fake_1").set({
      rewardCalcId: "prof_fake_1",
      referrerUserId: ALICE_UID,
      periodKey: "MONTHLY_2026-12",
      periodType: "MONTHLY",
      attributableNetProfitBdt: 2000,
      rewardRatePercent: 20,
      calculatedRewardBdt: 400,
      status: "APPROVED",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("referral_profit_rewards").doc("prof_fake_2").set({
      rewardCalcId: "prof_fake_2",
      referrerUserId: ALICE_UID,
      periodKey: "MONTHLY_2026-12",
      periodType: "MONTHLY",
      attributableNetProfitBdt: 2000,
      rewardRatePercent: 20,
      calculatedRewardBdt: 400,
      status: "PENDING",
      createdAt: past,
      updatedAt: past,
    })
  );
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("referral_profit_rewards").doc("prof_alice_1").set({
      rewardCalcId: "prof_alice_1",
      referrerUserId: ALICE_UID,
      periodKey: "MONTHLY_2026-12",
      periodType: "MONTHLY",
      attributableNetProfitBdt: 1500,
      rewardRatePercent: 20,
      calculatedRewardBdt: 300,
      status: "PENDING",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("referral_wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      totalEarnedBdt: 700,
      pendingRewardsBdt: 0,
      approvedRewardsBdt: 700,
      pendingWithdrawalBdt: 0,
      withdrawnBdt: 0,
      totalSuccessfulReferrals: 5,
      createdAt: past,
      updatedAt: past,
    });
  });

  // Pending profit reward hidden from non-admin; admin cannot tamper amount when approving; valid approval succeeds once
  await assertFails(aliceDb.collection("referral_profit_rewards").doc("prof_alice_1").get());
  await assertFails(
    verifiedAdminDb.collection("referral_profit_rewards").doc("prof_alice_1").update({
      calculatedRewardBdt: 9999,
      status: "APPROVED",
      reviewedBy: ADMIN_EMAIL,
      reviewedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("referral_profit_rewards").doc("prof_alice_1").update({
      status: "APPROVED",
      reviewedBy: ADMIN_EMAIL,
      reviewedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("referral_profit_rewards").doc("prof_alice_1").get());
  await assertFails(bobDb.collection("referral_profit_rewards").doc("prof_alice_1").get());
  await assertFails(
    verifiedAdminDb.collection("referral_profit_rewards").doc("prof_alice_1").update({
      status: "REJECTED",
      rejectionReason: "Cannot double-review",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 4. Cash Withdrawal >= ৳500 atomic hold & Admin payout/rejection validation (Alice has ৳700 approved)
  const wdrTs = new Date(Date.now() - 900);
  const tooSmallWdr = aliceDb.batch();
  tooSmallWdr.update(aliceDb.collection("referral_wallets").doc(ALICE_UID), {
    approvedRewardsBdt: 500,
    pendingWithdrawalBdt: 200,
    updatedAt: wdrTs,
  });
  tooSmallWdr.set(aliceDb.collection("withdrawal_requests").doc("wdr_small"), {
    withdrawalId: "wdr_small",
    userId: ALICE_UID,
    amountBdt: 200,
    method: "bKash",
    accountNumber: "01711223344",
    status: "PENDING",
    createdAt: wdrTs,
    updatedAt: wdrTs,
  });
  await assertFails(tooSmallWdr.commit());

  const validWdrBatch = aliceDb.batch();
  validWdrBatch.update(aliceDb.collection("referral_wallets").doc(ALICE_UID), {
    approvedRewardsBdt: 200,
    pendingWithdrawalBdt: 500,
    updatedAt: wdrTs,
  });
  validWdrBatch.set(aliceDb.collection("withdrawal_requests").doc("wdr_alice_1"), {
    withdrawalId: "wdr_alice_1",
    userId: ALICE_UID,
    amountBdt: 500,
    method: "bKash",
    accountNumber: "01711223344",
    status: "PENDING",
    createdAt: wdrTs,
    updatedAt: wdrTs,
  });
  validWdrBatch.set(aliceDb.collection("referral_transactions").doc("wdr_req_wdr_alice_1"), {
    txId: "wdr_req_wdr_alice_1",
    userId: ALICE_UID,
    withdrawalId: "wdr_alice_1",
    type: "WITHDRAWAL_REQUEST",
    amountBdt: -500,
    status: "PENDING",
    description: "Withdrawal request via bKash (01711223344) held pending review",
    createdBy: ALICE_UID,
    createdAt: wdrTs,
  });
  await assertSucceeds(validWdrBatch.commit());
  await assertFails(bobDb.collection("withdrawal_requests").doc("wdr_alice_1").get());
  await assertFails(
    aliceDb.collection("withdrawal_requests").doc("wdr_alice_1").update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("withdrawal_requests").doc("wdr_alice_1").update({
      status: "PAID",
      payoutReference: "BKX889900",
      reviewedBy: ADMIN_EMAIL,
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Legacy payment_settings collection stays locked down", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(unauthDb.collection("payment_settings").doc("global_config").get());
  await assertFails(aliceDb.collection("payment_settings").doc("global_config").get());
  await assertFails(verifiedAdminDb.collection("payment_settings").doc("global_config").delete());
});

test("Phase 20 bhoot_audio_stories & bhoot_artists: published reads allowed, drafts hidden, admin-only CRUD with immutable createdAt", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  const publishedStory = {
    storyId: "story_01",
    title: "Nishirater Smasanghat",
    synopsis: "Midnight horror audio drama.",
    artistName: "Arya Sen",
    artistAvatarUrl: "https://example.com/arya.jpg",
    coverUrl: "https://example.com/cover.jpg",
    audioUrl: "https://example.com/audio.mp3",
    durationSeconds: 620,
    releaseDate: "2026-12-07",
    copyrightInfo: "© Bhoot.com & GUDDI",
    isFeatured: true,
    isPublished: true,
    createdAt: past,
    updatedAt: past,
  };

  // Regular user cannot create stories or narrators
  await assertFails(aliceDb.collection("bhoot_audio_stories").doc("story_01").set(publishedStory));
  await assertFails(
    aliceDb.collection("bhoot_artists").doc("art_01").set({
      artistId: "art_01",
      name: "Arya Sen",
      imageUrl: "https://example.com/arya.jpg",
      bio: "Narrator",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Admin creates published + draft stories and narrator
  await assertSucceeds(verifiedAdminDb.collection("bhoot_audio_stories").doc("story_01").set(publishedStory));
  await assertSucceeds(
    verifiedAdminDb.collection("bhoot_audio_stories").doc("story_draft").set({
      ...publishedStory,
      storyId: "story_draft",
      title: "Unpublished Draft",
      isPublished: false,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("bhoot_artists").doc("art_01").set({
      artistId: "art_01",
      name: "Arya Sen",
      imageUrl: "https://example.com/arya.jpg",
      bio: "Master of midnight narration",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Public/users can read published stories & narrators; draft story hidden
  await assertSucceeds(unauthDb.collection("bhoot_audio_stories").where("isPublished", "==", true).get());
  await assertSucceeds(aliceDb.collection("bhoot_audio_stories").doc("story_01").get());
  await assertFails(aliceDb.collection("bhoot_audio_stories").doc("story_draft").get());
  await assertSucceeds(verifiedAdminDb.collection("bhoot_audio_stories").doc("story_draft").get());
  await assertSucceeds(unauthDb.collection("bhoot_artists").get());

  // Admin can update preserving createdAt, cannot overwrite createdAt, and can delete
  await assertFails(
    verifiedAdminDb.collection("bhoot_audio_stories").doc("story_01").update({
      title: "Updated Title",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("bhoot_audio_stories").doc("story_01").update({
      title: "Updated Title",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(verifiedAdminDb.collection("bhoot_artists").doc("art_01").delete());
  await assertSucceeds(verifiedAdminDb.collection("bhoot_audio_stories").doc("story_draft").delete());
});

test("Phase 22 staff management: unauthenticated blocked, authenticated staff workflows enforced, owner-only salary payout & publish escalation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // 1. Unauthenticated access blocked on all Phase 22 collections
  await assertFails(unauthDb.collection("staff_members").get());
  await assertFails(unauthDb.collection("staff_tasks").get());
  await assertFails(unauthDb.collection("staff_submissions").get());
  await assertFails(unauthDb.collection("staff_tickets").get());
  await assertFails(unauthDb.collection("staff_attendance").get());
  await assertFails(unauthDb.collection("staff_salaries").get());
  await assertFails(unauthDb.collection("staff_audit_logs").get());

  // 2. staff_members: Admin-only create/update; signed-in staff can read roster
  const memberPayload = {
    staffId: "staff_movie_02",
    name: "Tanvir Ahmed",
    email: "movie.guddi@chowdhuryshaheb.com",
    role: "MOVIE_SERIES",
    gender: "MALE",
    workingHours: "2 PM – 6 PM",
    active: true,
    weeklySalaryAmount: 3500,
    createdAt: past,
    updatedAt: past,
  };
  await assertFails(aliceDb.collection("staff_members").doc("staff_movie_02").set(memberPayload));
  await assertSucceeds(verifiedAdminDb.collection("staff_members").doc("staff_movie_02").set(memberPayload));
  await assertSucceeds(aliceDb.collection("staff_members").get());

  // 3. staff_tasks: signed-in user assigns task with matching actorUid; spoofed actorUid fails
  await assertFails(
    aliceDb.collection("staff_tasks").doc("task_bad").set({
      taskId: "task_bad",
      title: "Spoofed task",
      assignedStaffId: "staff_movie_02",
      assignedStaffName: "Tanvir Ahmed",
      description: "Research 3 movies",
      startDate: "2026-12-07",
      deadline: "2026-12-08",
      priority: "HIGH",
      targetQuantity: 3,
      submittedQuantity: 0,
      proofAttachmentUrl: "",
      reviewStatus: "ASSIGNED",
      actorUid: BOB_UID,
      updatedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("staff_tasks").doc("task_01").set({
      taskId: "task_01",
      title: "Research Dhaka thrillers",
      assignedStaffId: "staff_movie_02",
      assignedStaffName: "Tanvir Ahmed",
      description: "Metadata and poster links",
      startDate: "2026-12-07",
      deadline: "2026-12-08",
      priority: "HIGH",
      targetQuantity: 5,
      submittedQuantity: 0,
      proofAttachmentUrl: "",
      reviewStatus: "ASSIGNED",
      actorUid: ALICE_UID,
      updatedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );

  // 4. staff_submissions: staff submits SUBMITTED; manager approves MANAGER_APPROVED; cannot self-promote to OWNER_APPROVED; Admin approves OWNER_APPROVED
  await assertSucceeds(
    aliceDb.collection("staff_submissions").doc("sub_01").set({
      submissionId: "sub_01",
      staffId: "staff_movie_02",
      staffName: "Tanvir Ahmed",
      actorUid: ALICE_UID,
      contentTitle: "Dhaka Noir 2",
      contentType: "MOVIE",
      description: "Crime drama metadata",
      genre: "Thriller",
      posterUrl: "https://example.com/poster.jpg",
      thumbnailUrl: "https://example.com/thumb.jpg",
      releaseYear: "2026",
      castInfo: "Chanchal",
      runtimeMinutes: 120,
      seasonEpisodeInfo: "Movie",
      sourceInfo: "IMDb",
      reviewStatus: "SUBMITTED",
      managerComment: "",
      createdAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("staff_submissions").doc("sub_01").update({
      reviewStatus: "OWNER_APPROVED",
      managerComment: "Trying self-publish",
      reviewedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("staff_submissions").doc("sub_01").update({
      reviewStatus: "MANAGER_APPROVED",
      managerComment: "Metadata verified by manager",
      reviewedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("staff_submissions").doc("sub_01").update({
      reviewStatus: "OWNER_APPROVED",
      managerComment: "Published by Owner",
      reviewedByUid: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 5. staff_attendance: check-in allowed with own actorUid; update/delete admin-only
  await assertSucceeds(
    aliceDb.collection("staff_attendance").doc("att_01").set({
      attendanceId: "att_01",
      staffId: "staff_movie_02",
      staffName: "Tanvir Ahmed",
      actorUid: ALICE_UID,
      dateLabel: "Today",
      checkInTime: "04:12 PM",
      checkOutTime: "Active",
      status: "PRESENT",
      hoursWorked: 4.0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(aliceDb.collection("staff_attendance").doc("att_01").delete());

  // 6. staff_salaries: Owner-only payout; PAID requires non-empty transactionId; regular user & delete blocked
  await assertFails(
    aliceDb.collection("staff_salaries").doc("sal_staff_movie_02").set({
      salaryId: "sal_staff_movie_02",
      staffId: "staff_movie_02",
      staffName: "Tanvir Ahmed",
      periodLabel: "Week 1",
      approvedAmountBdt: 3500,
      paymentMethod: "bKash",
      transactionId: "BKX123",
      paymentStatus: "PAID",
      managerRecommended: true,
      paymentDateMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("staff_salaries").doc("sal_staff_movie_02").set({
      salaryId: "sal_staff_movie_02",
      staffId: "staff_movie_02",
      staffName: "Tanvir Ahmed",
      periodLabel: "Week 1",
      approvedAmountBdt: 3500,
      paymentMethod: "bKash",
      transactionId: "",
      paymentStatus: "PAID",
      managerRecommended: true,
      paymentDateMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("staff_salaries").doc("sal_staff_movie_02").set({
      salaryId: "sal_staff_movie_02",
      staffId: "staff_movie_02",
      staffName: "Tanvir Ahmed",
      periodLabel: "Week 1",
      approvedAmountBdt: 3500,
      paymentMethod: "bKash",
      transactionId: "BKX987654",
      paymentStatus: "PAID",
      managerRecommended: true,
      paymentDateMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(verifiedAdminDb.collection("staff_salaries").doc("sal_staff_movie_02").delete());

  // 7. staff_audit_logs: signed-in actorId write allowed, read admin-only, immutable
  await assertSucceeds(
    aliceDb.collection("staff_audit_logs").doc("slog_01").set({
      logId: "slog_01",
      actorId: ALICE_UID,
      actorName: "alice@gmail.com",
      action: "SUBMIT_CONTENT",
      details: "Submitted Dhaka Noir 2",
      timestampMillis: Date.now(),
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("staff_audit_logs").get());
  await assertSucceeds(verifiedAdminDb.collection("staff_audit_logs").get());
  await assertFails(verifiedAdminDb.collection("staff_audit_logs").doc("slog_01").update({ action: "TAMPERED" }));
  await assertFails(verifiedAdminDb.collection("staff_audit_logs").doc("slog_01").delete());
});

test("Employee Recruitment Applications: PII isolation, Normal User submit/read own, Staff blocked, Owner/Admin approve & activate", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // Seed Bob as an active Staff Manager to verify Staff/Manager isolation
  await assertSucceeds(
    verifiedAdminDb.collection("staff_members").doc(`staff_${BOB_UID}`).set({
      staffId: `staff_${BOB_UID}`,
      name: "Bob Operations Manager",
      email: "bob@gmail.com",
      role: "MANAGER",
      gender: "MALE",
      workingHours: "4 PM – 8 PM",
      active: true,
      weeklySalaryAmount: 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  const validAppId = `app_${ALICE_UID}_1`;
  const validApp = {
    applicationId: validAppId,
    userId: ALICE_UID,
    userEmail: "alice@gmail.com",
    applicantName: "Alice Rahman",
    phoneNumber: "+8801711223344",
    address: "Banani, Dhaka",
    education: "BSc in CSE",
    experienceNote: "3 years OTT content & community support",
    appliedRoleId: "CUSTOMER_SUPPORT",
    appliedRoleTitle: "Female Customer Support Executive",
    nidFrontBase64: "AQIDBAUGBwgJCgs=",
    nidBackBase64: "AQIDBAUGBwgJCgs=",
    liveSelfieBase64: "AQIDBAUGBwgJCgs=",
    status: "PENDING",
    adminNotes: "",
    reviewedBy: "",
    consentAgreed: true,
    createdAt: past,
    updatedAt: past,
  };

  // 1. Unauthenticated access blocked completely
  await assertFails(unauthDb.collection("employee_applications").get());
  await assertFails(unauthDb.collection("employee_applications").doc(validAppId).set(validApp));

  // 2. Normal user cannot forge APPROVED status, skip consent, omit NID/Selfie, or spoof userId
  await assertFails(
    aliceDb.collection("employee_applications").doc("app_spoof_status").set({
      ...validApp,
      applicationId: "app_spoof_status",
      status: "APPROVED",
    })
  );
  await assertFails(
    aliceDb.collection("employee_applications").doc("app_no_consent").set({
      ...validApp,
      applicationId: "app_no_consent",
      consentAgreed: false,
    })
  );
  await assertFails(
    aliceDb.collection("employee_applications").doc("app_no_nid").set({
      ...validApp,
      applicationId: "app_no_nid",
      nidFrontBase64: "",
    })
  );
  await assertFails(
    aliceDb.collection("employee_applications").doc("app_spoof_uid").set({
      ...validApp,
      applicationId: "app_spoof_uid",
      userId: BOB_UID,
    })
  );

  // 3. Valid Normal User submission succeeds; applicant can read & list own application
  await assertSucceeds(aliceDb.collection("employee_applications").doc(validAppId).set(validApp));
  await assertSucceeds(aliceDb.collection("employee_applications").doc(validAppId).get());
  await assertSucceeds(aliceDb.collection("employee_applications").where("userId", "==", ALICE_UID).get());

  // 4. PII & RBAC Isolation: Staff Manager (Bob) and unfiltered users CANNOT view Alice's NID/Selfie or list all applications
  await assertFails(bobDb.collection("employee_applications").doc(validAppId).get());
  await assertFails(bobDb.collection("employee_applications").get());
  await assertFails(aliceDb.collection("employee_applications").get());

  // 5. Neither applicant (Alice) nor Staff Manager (Bob) can approve/reject applications or activate staff_members
  await assertFails(
    aliceDb.collection("employee_applications").doc(validAppId).update({
      status: "APPROVED",
      reviewedBy: "alice@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("employee_applications").doc(validAppId).update({
      status: "APPROVED",
      reviewedBy: "bob@gmail.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("staff_members").doc(`staff_${ALICE_UID}`).set({
      staffId: `staff_${ALICE_UID}`,
      name: "Alice Rahman",
      email: "alice@gmail.com",
      role: "CUSTOMER_SUPPORT",
      gender: "FEMALE",
      workingHours: "5 PM – 9 PM",
      active: true,
      weeklySalaryAmount: 3500,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 6. Verified Owner/Admin CAN list all applications, approve Alice's application, and activate staff_members
  await assertSucceeds(verifiedAdminDb.collection("employee_applications").get());
  await assertSucceeds(
    verifiedAdminDb.collection("employee_applications").doc(validAppId).update({
      status: "APPROVED",
      reviewedBy: ADMIN_EMAIL,
      reviewedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("staff_members").doc(`staff_${ALICE_UID}`).set({
      staffId: `staff_${ALICE_UID}`,
      name: "Alice Rahman",
      email: "alice@gmail.com",
      role: "CUSTOMER_SUPPORT",
      gender: "FEMALE",
      workingHours: "5 PM – 9 PM",
      active: true,
      weeklySalaryAmount: 3500,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Second Owner Gmail (emadchowdhury2824@gmail.com): full Owner permissions, email_verified check & protection from normal users/staff", async () => {
  const SECOND_OWNER_UID = "second_owner_uid_2824";
  const SECOND_OWNER_EMAIL = "emadchowdhury2824@gmail.com";
  const STAFF_ADMIN_UID = "staff_support_uid_99";

  const firstOwnerDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const secondOwnerDb = testEnv.authenticatedContext(SECOND_OWNER_UID, {
    email: SECOND_OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  const unverifiedSecondOwnerDb = testEnv.authenticatedContext("spoof_second_owner", {
    email: SECOND_OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  const normalUserDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const supportStaffAdminDb = testEnv.authenticatedContext(STAFF_ADMIN_UID, {
    email: "support.staff@chowdhuryshaheb.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  // Seed non-owner support staff record in admin_users & both Owners' records
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admin_users").doc(STAFF_ADMIN_UID).set({
      adminId: STAFF_ADMIN_UID,
      email: "support.staff@chowdhuryshaheb.com",
      role: "SUPPORT",
      permissions: ["SUPPORT_TICKETS"],
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Primary Owner",
      agreedToTerms: true,
      subscriptionTier: "FREE",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(SECOND_OWNER_UID).set({
      userId: SECOND_OWNER_UID,
      email: SECOND_OWNER_EMAIL,
      displayName: "Second Owner",
      agreedToTerms: true,
      subscriptionTier: "FREE",
      createdAt: past,
      updatedAt: past,
    });
  });

  // 1. Unverified spoof of second Owner Gmail must FAIL
  await assertFails(
    unverifiedSecondOwnerDb.collection("content").doc("owner2_test_movie").set({
      contentId: "owner2_test_movie",
      title: "Unauthorized Draft",
      contentType: "MOVIE",
      isPublished: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // 2. Verified second Owner succeeds independently across Owner operations (content, admin_users, staff_members, audit_logs)
  await assertSucceeds(
    secondOwnerDb.collection("content").doc("owner2_movie_1").set({
      contentId: "owner2_movie_1",
      title: "Second Owner Exclusive",
      contentType: "MOVIE",
      isPublished: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    secondOwnerDb.collection("admin_users").doc(SECOND_OWNER_UID).set({
      adminId: SECOND_OWNER_UID,
      email: SECOND_OWNER_EMAIL,
      role: "OWNER",
      permissions: ["ALL"],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    firstOwnerDb.collection("admin_users").doc(ADMIN_UID).set({
      adminId: ADMIN_UID,
      email: ADMIN_EMAIL,
      role: "OWNER",
      permissions: ["ALL"],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    secondOwnerDb.collection("audit_logs").doc("owner2_log_1").set({
      logId: "owner2_log_1",
      adminId: SECOND_OWNER_UID,
      adminEmail: SECOND_OWNER_EMAIL,
      action: "OWNER_ACCESS_VERIFIED",
      details: "Second Owner verified independently",
      createdAt: past,
    })
  );

  // 3. Normal user and Staff (even with admin_users SUPPORT record) CANNOT delete or modify Owner accounts/permissions
  await assertFails(normalUserDb.collection("admin_users").doc(SECOND_OWNER_UID).delete());
  await assertFails(supportStaffAdminDb.collection("admin_users").doc(SECOND_OWNER_UID).delete());
  await assertFails(supportStaffAdminDb.collection("admin_users").doc(ADMIN_UID).delete());
  await assertFails(
    supportStaffAdminDb.collection("admin_users").doc(SECOND_OWNER_UID).update({
      role: "SUPPORT",
      permissions: ["READ_ONLY"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    supportStaffAdminDb.collection("admin_users").doc(STAFF_ADMIN_UID).update({
      role: "OWNER",
      permissions: ["ALL"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Normal user and Support Staff CANNOT delete or overwrite either Owner's users/{uid} document
  await assertFails(normalUserDb.collection("users").doc(SECOND_OWNER_UID).delete());
  await assertFails(supportStaffAdminDb.collection("users").doc(SECOND_OWNER_UID).delete());
  await assertFails(supportStaffAdminDb.collection("users").doc(ADMIN_UID).delete());
  await assertFails(
    supportStaffAdminDb.collection("users").doc(SECOND_OWNER_UID).update({
      displayName: "Tampered by Staff",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 5. Neither Owner can be deleted or downgraded on protected admin_users records via client writes
  await assertFails(firstOwnerDb.collection("admin_users").doc(SECOND_OWNER_UID).delete());
  await assertFails(secondOwnerDb.collection("admin_users").doc(ADMIN_UID).delete());
  await assertFails(
    firstOwnerDb.collection("admin_users").doc(SECOND_OWNER_UID).update({
      role: "SUPPORT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 6. Both Owners remain independently read-capable on protected records
  await assertSucceeds(firstOwnerDb.collection("admin_users").doc(SECOND_OWNER_UID).get());
  await assertSucceeds(secondOwnerDb.collection("admin_users").doc(ADMIN_UID).get());
});

test("Telegram Automation collections: admin-only access, zero botToken storage, enum validation & immutable logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const secondOwnerDb = testEnv.authenticatedContext("second_owner_uid_2824", {
    email: "emadchowdhury2824@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  const validSettings = {
    configId: "global_config",
    autoPublishEnabled: true,
    autoUpdateEnabled: true,
    channelUsername: "@GUDDIOfficial",
    channelUrl: "https://t.me/GUDDIOfficial",
    communityUrl: "https://t.me/GUDDIOfficial_Community",
    unpublishPolicy: "KEEP_AS_IS",
    editFallbackPolicy: "FAIL_WITHOUT_DUPLICATE",
    includePoster: true,
    includeInlineButtons: true,
    updatedBy: ADMIN_EMAIL,
    createdAt: past,
    updatedAt: past,
  };

  // 1. Unauthenticated & normal users cannot read or write any telegram_* collections
  await assertFails(unauthDb.collection("telegram_settings").doc("global_config").get());
  await assertFails(aliceDb.collection("telegram_settings").doc("global_config").get());
  await assertFails(aliceDb.collection("telegram_settings").doc("global_config").set(validSettings));
  await assertFails(unauthDb.collection("telegram_posts").get());
  await assertFails(aliceDb.collection("telegram_posts").get());
  await assertFails(aliceDb.collection("telegram_queue").get());
  await assertFails(aliceDb.collection("telegram_publish_logs").get());
  await assertFails(aliceDb.collection("telegram_analytics").get());

  // 2. Bot token MUST NEVER be stored in telegram_settings even by Admin
  await assertFails(
    verifiedAdminDb.collection("telegram_settings").doc("global_config").set({
      ...validSettings,
      botToken: "123456789:ABCDEF_SECRET",
    })
  );
  await assertFails(
    verifiedAdminDb.collection("telegram_settings").doc("global_config").set({
      ...validSettings,
      telegramBotToken: "123456789:ABCDEF_SECRET",
    })
  );

  // 3. Verified Admin & Second Owner can configure telegram_settings
  await assertSucceeds(verifiedAdminDb.collection("telegram_settings").doc("global_config").set(validSettings));
  await assertSucceeds(secondOwnerDb.collection("telegram_settings").doc("global_config").get());

  // 4. telegram_posts, telegram_queue, telegram_analytics & append-only telegram_publish_logs
  const postPayload = {
    postRecordId: "MOVIE_movie_1",
    contentId: "movie_1",
    entityType: "MOVIE",
    title: "Dhaka Noir",
    telegramChatId: "@GUDDIOfficial",
    telegramMessageId: 42,
    publishingStatus: "PUBLISHED",
    captionText: "<b>Dhaka Noir</b>",
    captionHash: "abc123",
    lastPublishedAt: past,
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(verifiedAdminDb.collection("telegram_posts").doc("MOVIE_movie_1").set(postPayload));
  await assertFails(verifiedAdminDb.collection("telegram_posts").doc("MOVIE_movie_1").delete());

  await assertSucceeds(
    verifiedAdminDb.collection("telegram_queue").doc("evt_pub_1").set({
      eventId: "evt_pub_1",
      idempotencyKey: "MANUAL_PUBLISH_MOVIE_movie_1_1",
      postRecordId: "MOVIE_movie_1",
      contentId: "movie_1",
      entityType: "MOVIE",
      title: "Dhaka Noir",
      actionType: "MANUAL_PUBLISH",
      status: "PENDING",
      retryCount: 0,
      maxRetries: 5,
      createdBy: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(verifiedAdminDb.collection("telegram_queue").doc("evt_pub_1").delete());

  await assertSucceeds(
    verifiedAdminDb.collection("telegram_publish_logs").doc("tlog_1").set({
      logId: "tlog_1",
      postRecordId: "MOVIE_movie_1",
      contentId: "movie_1",
      entityType: "MOVIE",
      title: "Dhaka Noir",
      actionType: "MANUAL_PUBLISH",
      status: "PUBLISHED",
      telegramChatId: "@GUDDIOfficial",
      telegramMessageId: 42,
      attemptNumber: 1,
      details: "Published to @GUDDIOfficial",
      actorEmail: ADMIN_EMAIL,
      createdAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("telegram_publish_logs").doc("tlog_1").update({ status: "CANCELLED" })
  );
  await assertFails(verifiedAdminDb.collection("telegram_publish_logs").doc("tlog_1").delete());

  await assertSucceeds(
    verifiedAdminDb.collection("telegram_analytics").doc("summary").set({
      summaryId: "summary",
      totalPublished: 1,
      totalUpdated: 0,
      pendingCount: 0,
      scheduledCount: 0,
      failedCount: 0,
      cancelledCount: 0,
      lastSuccessfulPublish: past,
      lastPublishedTitle: "Dhaka Noir",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Sports Zone sports_matches & sports_highlights: visible reads allowed login-free, hidden denied, admin-only CRUD with immutable createdAt", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  const visibleMatch = {
    matchId: "match_01",
    sport: "FOOTBALL",
    tournamentName: "Champions Cup",
    teamAName: "Team Alpha",
    teamALogoUrl: "https://example.com/a.png",
    teamBName: "Team Beta",
    teamBLogoUrl: "https://example.com/b.png",
    matchBannerUrl: "https://example.com/banner.jpg",
    scoreText: "1 - 0",
    status: "LIVE",
    startTimeEpochMs: Date.now() - 1800000,
    venue: "National Stadium",
    liveStreamUrl: "https://official.example/live.m3u8",
    streamSourceLabel: "Server 1 HD",
    streamServers: [
      {
        serverId: "srv_1",
        label: "Server 1 HD",
        url: "https://official.example/live.m3u8",
        sourceType: "DIRECT",
        priority: 1,
        isEnabled: true,
        embedAllowed: true,
      },
      {
        serverId: "srv_2",
        label: "Official Embed",
        url: "https://official.example/embed/match_01",
        sourceType: "EMBED",
        priority: 2,
        isEnabled: true,
        embedAllowed: true,
      },
    ],
    isVisible: true,
    isFeatured: true,
    createdAt: past,
    updatedAt: past,
  };

  // Non-admin cannot create matches or highlights
  await assertFails(aliceDb.collection("sports_matches").doc("match_01").set(visibleMatch));
  await assertFails(
    aliceDb.collection("sports_highlights").doc("hl_01").set({
      highlightId: "hl_01",
      sport: "CRICKET",
      title: "Final Over Highlights",
      videoUrl: "https://example.com/hl.mp4",
      sourceType: "DIRECT",
      embedAllowed: true,
      durationSeconds: 320,
      isVisible: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Admin creates visible + hidden matches and visible highlight
  await assertSucceeds(verifiedAdminDb.collection("sports_matches").doc("match_01").set(visibleMatch));
  await assertSucceeds(
    verifiedAdminDb.collection("sports_matches").doc("match_hidden").set({
      ...visibleMatch,
      matchId: "match_hidden",
      isVisible: false,
    })
  );

  // Invalid streamServer sourceType and out-of-range priority rejected
  await assertFails(
    verifiedAdminDb.collection("sports_matches").doc("match_bad_type").set({
      ...visibleMatch,
      matchId: "match_bad_type",
      streamServers: [
        {
          serverId: "srv_bad",
          label: "Bad Server",
          url: "https://official.example/live",
          sourceType: "PIRATED",
          priority: 1,
          isEnabled: true,
          embedAllowed: true,
        },
      ],
    })
  );
  await assertFails(
    verifiedAdminDb.collection("sports_matches").doc("match_bad_prio").set({
      ...visibleMatch,
      matchId: "match_bad_prio",
      streamServers: [
        {
          serverId: "srv_bad",
          label: "Bad Priority",
          url: "https://official.example/live",
          sourceType: "DIRECT",
          priority: 150,
          isEnabled: true,
          embedAllowed: true,
        },
      ],
    })
  );

  await assertSucceeds(
    verifiedAdminDb.collection("sports_highlights").doc("hl_01").set({
      highlightId: "hl_01",
      sport: "CRICKET",
      title: "Final Over Highlights",
      tournamentName: "Premier Cup",
      thumbnailUrl: "https://example.com/thumb.jpg",
      videoUrl: "https://official.example/embed/hl_01",
      sourceType: "EMBED",
      embedAllowed: true,
      durationSeconds: 320,
      sourceLabel: "Official Channel",
      isVisible: true,
      isFeatured: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    verifiedAdminDb.collection("sports_highlights").doc("hl_bad").set({
      highlightId: "hl_bad",
      sport: "CRICKET",
      title: "Invalid Source Type",
      videoUrl: "https://example.com/hl.mp4",
      sourceType: "UNKNOWN_TYPE",
      embedAllowed: true,
      durationSeconds: 120,
      isVisible: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Login-free viewers read visible items; hidden items denied
  await assertSucceeds(unauthDb.collection("sports_matches").where("isVisible", "==", true).get());
  await assertSucceeds(unauthDb.collection("sports_highlights").where("isVisible", "==", true).get());
  await assertSucceeds(unauthDb.collection("sports_matches").doc("match_01").get());
  await assertFails(aliceDb.collection("sports_matches").doc("match_hidden").get());
  await assertSucceeds(verifiedAdminDb.collection("sports_matches").doc("match_hidden").get());

  // Admin update preserves createdAt; tampering createdAt fails; delete succeeds
  await assertFails(
    verifiedAdminDb.collection("sports_matches").doc("match_01").update({
      scoreText: "2 - 0",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("sports_matches").doc("match_01").update({
      scoreText: "2 - 0",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(verifiedAdminDb.collection("sports_matches").doc("match_hidden").delete());
  await assertSucceeds(verifiedAdminDb.collection("sports_highlights").doc("hl_01").delete());
});

