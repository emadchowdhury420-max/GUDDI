const crypto = require("node:crypto");
const { onRequest } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const {
  STARTIO_APP_ID,
  ADSTERRA_PLACEMENT_ID,
  parseStartIoReport,
  parseAdverticaReport,
  parseAdsterraStats,
} = require("./revenueParsers");
const {
  computeNetProfitSummary,
  computeDynamicReferralRewards,
} = require("./financeEngine");
const {
  buildPostRecordId,
  renderTelegramPost,
  normalizeEntityType,
} = require("./telegramTemplates");
const {
  createTelegramBotClient,
  TelegramService,
  redactBotToken,
} = require("./telegramPublisher");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403";
const OWNER_ADMIN_EMAIL = "emadchowdhury420@gmail.com";
const SECONDARY_OWNER_EMAIL = "emadchowdhury2824@gmail.com";
const OWNER_ADMIN_EMAILS = new Set([
  OWNER_ADMIN_EMAIL,
  SECONDARY_OWNER_EMAIL,
]);
const OWNER_ADMIN_UID = "guddi_owner_admin";

function isVerifiedOwnerToken(decoded) {
  if (!decoded || decoded.email_verified !== true || typeof decoded.email !== "string") {
    return false;
  }
  return OWNER_ADMIN_EMAILS.has(decoded.email.trim().toLowerCase());
}

const PIN_RATE_LIMIT_MAX_ATTEMPTS = 5;
const PIN_LOCKOUT_MS = 15 * 60 * 1000;

// Server-side secrets managed via `firebase functions:secrets:set ...` (never exposed to Android APK)
const STARTIO_PARTNER_ID = defineSecret("STARTIO_PARTNER_ID");
const STARTIO_API_TOKEN = defineSecret("STARTIO_API_TOKEN");
const ADVERTICA_API_TOKEN = defineSecret("ADVERTICA_API_TOKEN");
const ADVERTICA_REPORT_ID = defineSecret("ADVERTICA_REPORT_ID");
const ADSTERRA_API_TOKEN = defineSecret("ADSTERRA_API_TOKEN");
const ADMIN_PIN_HASH = defineSecret("ADMIN_PIN_HASH");
const ADMIN_PIN_SALT = defineSecret("ADMIN_PIN_SALT");
const TELEGRAM_BOT_TOKEN = defineSecret("TELEGRAM_BOT_TOKEN");

const ALLOWED_PROVIDERS = new Set(["START_IO", "ADVERTICA", "ADSTERRA"]);
const ALLOWED_PLACEMENTS = new Set([
  "HOME_BANNER",
  "BROWSE_BANNER",
  "DETAIL_BANNER",
  "DOWNLOADS_AUDIO_SLOT",
  "PRE_WATCH_INTERSTITIAL",
]);
const ALLOWED_FORMATS = new Set([
  "BANNER_320X50",
  "SMARTLINK",
  "DIRECT_SMARTLINK",
  "POPUP",
  "REDIRECT",
]);
const ALLOWED_TRAFFIC_EVENTS = new Set([
  "REQUESTED",
  "LOADED",
  "IMPRESSION",
  "CLICK",
  "REDIRECT",
  "FAILED",
  "FALLBACK",
]);

function hashCallerBucket(req, prefix = "ip") {
  const forwarded = String(req.headers["x-forwarded-for"] || "").split(",")[0].trim();
  const rawIp = forwarded || req.ip || req.socket?.remoteAddress || "unknown";
  const digest = crypto.createHash("sha256").update(rawIp).digest("hex").slice(0, 32);
  return `${prefix}_${digest}`;
}

function timingSafeHexScryptVerify(pin, saltStr, expectedHashHex) {
  const cleanHex = String(expectedHashHex || "").trim().toLowerCase();
  if (!/^[a-f0-9]{128}$/.test(cleanHex)) {
    return false;
  }
  const expectedBuf = Buffer.from(cleanHex, "hex");
  const derivedBuf = crypto.scryptSync(pin, saltStr, 64);
  if (derivedBuf.length !== expectedBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(derivedBuf, expectedBuf);
}

async function verifyAuthorizedAdmin(req, db) {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    const err = new Error("Missing Firebase ID token.");
    err.statusCode = 401;
    throw err;
  }
  const idToken = authHeader.slice(7).trim();
  const decoded = await admin.auth().verifyIdToken(idToken);
  if (decoded.admin === true) {
    return decoded;
  }
  if (isVerifiedOwnerToken(decoded)) {
    return decoded;
  }
  const adminDoc = await db.collection("admin_users").doc(decoded.uid).get();
  if (!adminDoc.exists) {
    const err = new Error("Forbidden: Owner/Admin privileges required.");
    err.statusCode = 403;
    throw err;
  }
  return decoded;
}

function getDateWindowIso(daysBack = 30) {
  const end = new Date();
  const start = new Date(end.getTime() - daysBack * 86400 * 1000);
  const iso = (d) => d.toISOString().slice(0, 10);
  return {
    startIso: iso(start),
    endIso: iso(end),
    startCompact: iso(start).replace(/-/g, ""),
    endCompact: iso(end).replace(/-/g, ""),
  };
}

async function fetchJsonStrict(url, headers = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 15000);
  try {
    const res = await fetch(url, { method: "GET", headers, signal: controller.signal });
    if (!res.ok) {
      const snippet = (await res.text()).slice(0, 220);
      throw new Error(`HTTP ${res.status}: ${snippet || res.statusText}`);
    }
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

async function upsertRevenueRecords(db, records, batchId) {
  if (!records.length) return;
  const batch = db.batch();
  const now = FieldValue.serverTimestamp();
  for (const rec of records) {
    const ref = db.collection("ad_revenue_records").doc(rec.recordId);
    batch.set(
      ref,
      {
        recordId: rec.recordId,
        network: rec.network,
        placementName: rec.placementName,
        reportDate: rec.reportDate,
        currency: "USD",
        revenueUsd: rec.revenueUsd,
        verificationStatus: "API_CONFIRMED",
        impressions: rec.impressions,
        clicks: rec.clicks,
        ecpmUsd: rec.ecpmUsd,
        notes: rec.notes,
        syncBatchId: batchId,
        enteredBy: "BACKEND_API_SYNC",
        isCorrected: false,
        createdAt: now,
        updatedAt: now,
      },
      { merge: true }
    );
  }
  await batch.commit();
}

async function recordNetworkStatus(db, networkId, displayName, identifierLabel, outcome, adminEmail) {
  const ref = db.collection("ad_network_sync_status").doc(networkId);
  const existing = await ref.get();
  const now = FieldValue.serverTimestamp();
  const payload = {
    networkId,
    displayName,
    identifierLabel,
    apiStatus: outcome.apiStatus,
    lastAttemptAt: now,
    lastErrorMessage: outcome.errorMessage || null,
    supportsAutoSync: outcome.supportsAutoSync,
    updatedBy: adminEmail,
    updatedAt: now,
  };
  if (outcome.apiStatus === "ACTIVE_SYNCED") {
    payload.lastSuccessAt = now;
  }
  if (!existing.exists) {
    payload.createdAt = now;
  }
  await ref.set(payload, { merge: true });
}

/**
 * Validates the Owner Admin PIN strictly server-side using scrypt + timingSafeEqual,
 * enforces brute-force rate limiting, and mints a short-lived Firebase Auth custom token
 * with `{ admin: true }` for Firestore Admin access without ever embedding any PIN in the APK.
 */
exports.verifyAdminPin = onRequest(
  {
    region: "asia-southeast1",
    secrets: [ADMIN_PIN_HASH, ADMIN_PIN_SALT],
  },
  async (req, res) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    try {
      if (req.method !== "POST") {
        res.status(405).json({ ok: false, error: "Method not allowed. Use POST." });
        return;
      }

      const rawPin = typeof req.body?.pin === "string" ? req.body.pin.trim() : "";
      if (rawPin.length < 4 || rawPin.length > 20) {
        res.status(400).json({ ok: false, error: "PIN must be between 4 and 20 characters." });
        return;
      }

      const expectedHash = (process.env.ADMIN_PIN_HASH || ADMIN_PIN_HASH.value() || "").trim();
      const pinSalt = (process.env.ADMIN_PIN_SALT || ADMIN_PIN_SALT.value() || "").trim();
      if (!expectedHash || !pinSalt) {
        res.status(503).json({
          ok: false,
          error: "Server Admin PIN secrets (ADMIN_PIN_HASH, ADMIN_PIN_SALT) are not configured.",
        });
        return;
      }

      const bucketId = hashCallerBucket(req, "pin");
      const rateRef = db.collection("admin_pin_rate_limits").doc(bucketId);
      const nowMs = Date.now();
      const rateSnap = await rateRef.get();
      if (rateSnap.exists) {
        const rateData = rateSnap.data() || {};
        if (typeof rateData.lockedUntilMs === "number" && rateData.lockedUntilMs > nowMs) {
          res.status(429).json({
            ok: false,
            error: "Too many failed Admin PIN attempts. Please wait 15 minutes before retrying.",
          });
          return;
        }
      }

      const isMatch = timingSafeHexScryptVerify(rawPin, pinSalt, expectedHash);
      if (!isMatch) {
        const prevAttempts =
          rateSnap.exists && typeof rateSnap.data()?.attempts === "number"
            ? rateSnap.data().attempts
            : 0;
        const nextAttempts = prevAttempts + 1;
        const lockedUntilMs = nextAttempts >= PIN_RATE_LIMIT_MAX_ATTEMPTS ? nowMs + PIN_LOCKOUT_MS : 0;
        await rateRef.set(
          {
            bucketId,
            attempts: nextAttempts,
            lockedUntilMs,
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
        res.status(401).json({ ok: false, error: "Incorrect Admin PIN. Access denied." });
        return;
      }

      await rateRef.delete().catch(() => {});

      const customToken = await admin.auth().createCustomToken(OWNER_ADMIN_UID, {
        admin: true,
        email: OWNER_ADMIN_EMAIL,
        email_verified: true,
        role: "OWNER",
      });

      const logRef = db.collection("audit_logs").doc();
      await logRef.set({
        logId: logRef.id,
        adminId: OWNER_ADMIN_UID,
        adminEmail: OWNER_ADMIN_EMAIL,
        action: "ADMIN_PIN_LOGIN",
        details: "Verified Owner Admin login via server-side scrypt PIN validation.",
        createdAt: FieldValue.serverTimestamp(),
      });

      res.status(200).json({
        ok: true,
        adminUid: OWNER_ADMIN_UID,
        customToken,
      });
    } catch (err) {
      const status = err.statusCode || 500;
      res.status(status).json({ ok: false, error: String(err.message || err) });
    }
  }
);

/**
 * Records genuine client ad traffic events (Requests, Loads, Impressions, Clicks, Redirects, Failures)
 * for login-free GUDDI users while strictly validating enums and field bounds.
 */
exports.trackAdTrafficEvent = onRequest(
  { region: "asia-southeast1" },
  async (req, res) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    try {
      if (req.method !== "POST") {
        res.status(405).json({ ok: false, error: "Method not allowed. Use POST." });
        return;
      }

      const body = req.body || {};
      const provider = String(body.provider || "").trim().toUpperCase();
      const placement = String(body.placement || "").trim().toUpperCase();
      const format = String(body.format || "").trim().toUpperCase();
      const eventType = String(body.eventType || "").trim().toUpperCase();
      const message = String(body.message || "").trim().slice(0, 300);
      const rawSessionId = String(body.sessionId || "").trim();
      const sessionId = /^[a-zA-Z0-9_-]{4,80}$/.test(rawSessionId)
        ? rawSessionId
        : hashCallerBucket(req, "sess");
      const isTestMode = Boolean(body.isTestMode);

      if (!ALLOWED_PROVIDERS.has(provider)) {
        res.status(400).json({ ok: false, error: "Unsupported ad provider." });
        return;
      }
      if (!ALLOWED_PLACEMENTS.has(placement)) {
        res.status(400).json({ ok: false, error: "Unsupported ad placement." });
        return;
      }
      if (!ALLOWED_FORMATS.has(format)) {
        res.status(400).json({ ok: false, error: "Unsupported ad format." });
        return;
      }
      if (!ALLOWED_TRAFFIC_EVENTS.has(eventType)) {
        res.status(400).json({ ok: false, error: "Unsupported ad traffic event type." });
        return;
      }

      const ref = db.collection("ad_traffic_events").doc();
      await ref.set({
        eventId: ref.id,
        userId: "guest_viewer",
        sessionId,
        provider,
        placement,
        format,
        eventType,
        message,
        isTestMode,
        createdAt: FieldValue.serverTimestamp(),
      });

      res.status(201).json({ ok: true, eventId: ref.id });
    } catch (err) {
      const status = err.statusCode || 500;
      res.status(status).json({ ok: false, error: String(err.message || err) });
    }
  }
);

exports.syncAdRevenue = onRequest(
  {
    region: "asia-southeast1",
    secrets: [
      STARTIO_PARTNER_ID,
      STARTIO_API_TOKEN,
      ADVERTICA_API_TOKEN,
      ADVERTICA_REPORT_ID,
      ADSTERRA_API_TOKEN,
    ],
  },
  async (req, res) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    try {
      if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed. Use POST." });
        return;
      }

      const decodedAdmin = await verifyAuthorizedAdmin(req, db);
      const adminEmail = decodedAdmin.email || decodedAdmin.uid;
      const { startIso, endIso, startCompact, endCompact } = getDateWindowIso(30);
      const batchId = `sync_${Date.now()}`;
      const results = {};

      // 1. Start.io (App ID 211277591)
      const startPartner = process.env.STARTIO_PARTNER_ID || STARTIO_PARTNER_ID.value();
      const startToken = process.env.STARTIO_API_TOKEN || STARTIO_API_TOKEN.value();
      if (!startPartner || !startToken) {
        results.START_IO = {
          apiStatus: "CREDENTIALS_MISSING",
          supportsAutoSync: true,
          recordsImported: 0,
          errorMessage: "Server secrets STARTIO_PARTNER_ID / STARTIO_API_TOKEN are not configured.",
        };
      } else {
        try {
          const url = `https://api.start.io/pub/report/1.0?partner=${encodeURIComponent(
            startPartner
          )}&token=${encodeURIComponent(startToken)}&startDate=${startCompact}&endDate=${endCompact}&dimension=date,application`;
          const json = await fetchJsonStrict(url, { Accept: "application/json" });
          const parsed = parseStartIoReport(json);
          await upsertRevenueRecords(db, parsed, batchId);
          results.START_IO = {
            apiStatus: "ACTIVE_SYNCED",
            supportsAutoSync: true,
            recordsImported: parsed.length,
            errorMessage: null,
          };
        } catch (err) {
          results.START_IO = {
            apiStatus: "SYNC_ERROR",
            supportsAutoSync: true,
            recordsImported: 0,
            errorMessage: String(err.message || err).slice(0, 480),
          };
        }
      }
      await recordNetworkStatus(
        db,
        "START_IO",
        "Start.io",
        `App ID: ${STARTIO_APP_ID}`,
        results.START_IO,
        adminEmail
      );

      // 2. Advertica (320x50 Banner, Smartlink 6a3c32485a, Popup/Redirect)
      const advToken = process.env.ADVERTICA_API_TOKEN || ADVERTICA_API_TOKEN.value();
      const advReportId = process.env.ADVERTICA_REPORT_ID || ADVERTICA_REPORT_ID.value();
      if (!advToken || !advReportId) {
        results.ADVERTICA = {
          apiStatus: "API_UNAVAILABLE",
          supportsAutoSync: false,
          recordsImported: 0,
          errorMessage:
            "Advertica Smartlink/tags do not auto-expose metrics without Publisher API token (ADVERTICA_API_TOKEN) and a saved Report ID (ADVERTICA_REPORT_ID).",
        };
      } else {
        try {
          const url = `https://publisher.advertica.com/api/v1/reports/${encodeURIComponent(
            advReportId
          )}?startDate=${startIso}&endDate=${endIso}`;
          const json = await fetchJsonStrict(url, {
            Accept: "application/json",
            Authorization: `Bearer ${advToken}`,
          });
          const parsed = parseAdverticaReport(json);
          await upsertRevenueRecords(db, parsed, batchId);
          results.ADVERTICA = {
            apiStatus: "ACTIVE_SYNCED",
            supportsAutoSync: true,
            recordsImported: parsed.length,
            errorMessage: null,
          };
        } catch (err) {
          results.ADVERTICA = {
            apiStatus: "SYNC_ERROR",
            supportsAutoSync: true,
            recordsImported: 0,
            errorMessage: String(err.message || err).slice(0, 480),
          };
        }
      }
      await recordNetworkStatus(
        db,
        "ADVERTICA",
        "Advertica",
        "320x50 + Smartlink 6a3c32485a + Popup/Redirect",
        results.ADVERTICA,
        adminEmail
      );

      // 3. Adsterra (Smartlink_2 ID 32678615)
      const adsterraKey = process.env.ADSTERRA_API_TOKEN || ADSTERRA_API_TOKEN.value();
      if (!adsterraKey) {
        results.ADSTERRA = {
          apiStatus: "CREDENTIALS_MISSING",
          supportsAutoSync: true,
          recordsImported: 0,
          errorMessage: "Server secret ADSTERRA_API_TOKEN is not configured.",
        };
      } else {
        try {
          const url = `https://api3.adsterratools.com/publisher/stats.json?placement=${ADSTERRA_PLACEMENT_ID}&start_date=${startIso}&finish_date=${endIso}&group_by[]=date&group_by[]=placement`;
          const json = await fetchJsonStrict(url, {
            Accept: "application/json",
            "X-API-Key": adsterraKey,
          });
          const parsed = parseAdsterraStats(json);
          await upsertRevenueRecords(db, parsed, batchId);
          results.ADSTERRA = {
            apiStatus: "ACTIVE_SYNCED",
            supportsAutoSync: true,
            recordsImported: parsed.length,
            errorMessage: null,
          };
        } catch (err) {
          results.ADSTERRA = {
            apiStatus: "SYNC_ERROR",
            supportsAutoSync: true,
            recordsImported: 0,
            errorMessage: String(err.message || err).slice(0, 480),
          };
        }
      }
      await recordNetworkStatus(
        db,
        "ADSTERRA",
        "Adsterra",
        `Smartlink_2 ID: ${ADSTERRA_PLACEMENT_ID}`,
        results.ADSTERRA,
        adminEmail
      );

      const logRef = db.collection("audit_logs").doc();
      await logRef.set({
        logId: logRef.id,
        adminId: decodedAdmin.uid,
        adminEmail,
        action: "REVENUE_API_SYNC",
        details: `Batch=${batchId} Start.io=${results.START_IO.apiStatus}(${results.START_IO.recordsImported}) Advertica=${results.ADVERTICA.apiStatus}(${results.ADVERTICA.recordsImported}) Adsterra=${results.ADSTERRA.apiStatus}(${results.ADSTERRA.recordsImported})`,
        createdAt: FieldValue.serverTimestamp(),
      });

      res.status(200).json({ batchId, results });
    } catch (err) {
      const status = err.statusCode || 500;
      res.status(status).json({ error: String(err.message || err) });
    }
  }
);

exports.calculateReferralProfitRewards = onRequest(
  { region: "asia-southeast1" },
  async (req, res) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    try {
      if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed. Use POST." });
        return;
      }

      const decodedAdmin = await verifyAuthorizedAdmin(req, db);
      const adminEmail = decodedAdmin.email || decodedAdmin.uid;
      const periodType = ["DAILY", "WEEKLY", "MONTHLY", "ALL_TIME"].includes(req.body?.periodType)
        ? req.body.periodType
        : "MONTHLY";

      const [revSnap, expSnap, refSnap, finCfgSnap, revCfgSnap] = await Promise.all([
        db.collection("ad_revenue_records").get(),
        db.collection("business_expenses").get(),
        db.collection("referrals").where("status", "==", "APPROVED").get(),
        db.collection("finance_settings").doc("global_finance_config").get(),
        db.collection("revenue_settings").doc("global_config").get(),
      ]);

      const adRevenueRecords = revSnap.docs.map((d) => ({ recordId: d.id, ...d.data() }));
      const expenses = expSnap.docs.map((d) => ({ expenseId: d.id, ...d.data() }));
      const approvedReferrals = refSnap.docs.map((d) => ({ referralId: d.id, ...d.data() }));

      const rewardRatePercent =
        finCfgSnap.exists && typeof finCfgSnap.data().referralRewardRatePercent === "number"
          ? finCfgSnap.data().referralRewardRatePercent
          : 20;
      const usdToBdtRate =
        revCfgSnap.exists && typeof revCfgSnap.data().usdToBdtRate === "number"
          ? revCfgSnap.data().usdToBdtRate
          : null;

      const summary = computeNetProfitSummary({
        periodType,
        adRevenueRecords,
        expenses,
        usdToBdtRate,
      });

      const rewardPlan = computeDynamicReferralRewards({
        netProfitSummary: summary,
        approvedReferrals,
        rewardRatePercent,
      });

      const now = FieldValue.serverTimestamp();
      let createdCount = 0;
      let skippedDuplicates = 0;

      for (const reward of rewardPlan.rewards) {
        const ref = db.collection("referral_profit_rewards").doc(reward.rewardCalcId);
        const existing = await ref.get();
        if (existing.exists) {
          skippedDuplicates += 1;
          continue;
        }
        await ref.set({
          ...reward,
          createdAt: now,
          updatedAt: now,
        });
        createdCount += 1;
      }

      const logRef = db.collection("audit_logs").doc();
      await logRef.set({
        logId: logRef.id,
        adminId: decodedAdmin.uid,
        adminEmail,
        action: "CALCULATE_PROFIT_REWARDS",
        details: `Period=${summary.periodKey} NetProfit=${summary.actualNetProfitBdt} BDT Rate=${rewardRatePercent}% Pool=${rewardPlan.totalPoolBdt} Staged=${createdCount} SkippedDup=${skippedDuplicates}`,
        createdAt: now,
      });

      res.status(200).json({
        summary,
        totalPoolBdt: rewardPlan.totalPoolBdt,
        stagedCount: createdCount,
        skippedDuplicates,
      });
    } catch (err) {
      const status = err.statusCode || 500;
      res.status(status).json({ error: String(err.message || err) });
    }
  }
);

function resolveTelegramBotToken() {
  try {
    return (process.env.TELEGRAM_BOT_TOKEN || TELEGRAM_BOT_TOKEN.value() || "").trim();
  } catch {
    return (process.env.TELEGRAM_BOT_TOKEN || "").trim();
  }
}

function buildTelegramService(db) {
  const token = resolveTelegramBotToken();
  const botClient = createTelegramBotClient({ botToken: token });
  return {
    botTokenConfigured: Boolean(token),
    service: new TelegramService({
      db,
      botClient,
      serverTimestampFn: () => FieldValue.serverTimestamp(),
    }),
  };
}

exports.telegramManage = onRequest(
  {
    region: "asia-southeast1",
    secrets: [TELEGRAM_BOT_TOKEN],
  },
  async (req, res) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    try {
      if (req.method !== "POST") {
        res.status(405).json({ ok: false, error: "Method not allowed. Use POST." });
        return;
      }

      const decodedAdmin = await verifyAuthorizedAdmin(req, db);
      const actorEmail = decodedAdmin.email || decodedAdmin.uid;
      const body = req.body || {};
      const action = String(body.action || "").trim().toUpperCase();
      const { botTokenConfigured, service } = buildTelegramService(db);

      if (action === "TEST_CONNECTION") {
        const result = await service.testConnection({
          adminId: decodedAdmin.uid,
          actorEmail,
          botTokenConfigured,
        });
        res.status(result.ok ? 200 : 200).json(result);
        return;
      }

      if (action === "PREVIEW_POST") {
        const settings = await service.loadSettings();
        const bundle = await service.loadCatalogBundle({
          entityType: body.entityType,
          contentId: String(body.contentId || "").trim(),
          seasonId: String(body.seasonId || "").trim(),
          episodeId: String(body.episodeId || "").trim(),
        });
        if (!bundle.content) {
          res.status(404).json({ ok: false, error: "Content not found." });
          return;
        }
        const preview = renderTelegramPost({
          entityType: bundle.entityType,
          content: bundle.content,
          season: bundle.season,
          episode: bundle.episode,
          settings,
        });
        res.status(200).json({ ok: true, preview });
        return;
      }

      if (action === "MANUAL_PUBLISH" || action === "SYNC_UPDATE") {
        const contentId = String(body.contentId || "").trim();
        if (!contentId) {
          res.status(400).json({ ok: false, error: "contentId is required." });
          return;
        }
        const seasonId = String(body.seasonId || "").trim();
        const episodeId = String(body.episodeId || "").trim();
        const entityType = normalizeEntityType(body.entityType);
        const scheduledAtMs =
          typeof body.scheduledAtMs === "number" && Number.isFinite(body.scheduledAtMs)
            ? body.scheduledAtMs
            : null;
        const bundle = await service.loadCatalogBundle({
          entityType,
          contentId,
          seasonId,
          episodeId,
        });
        const title = String(
          body.title || bundle.episode?.title || bundle.season?.title || bundle.content?.title || contentId
        );
        const queued = await service.enqueuePublishEvent({
          entityType,
          contentId,
          seasonId,
          episodeId,
          title,
          actionType: action === "SYNC_UPDATE" ? "SYNC_UPDATE" : scheduledAtMs ? "SCHEDULED_PUBLISH" : "MANUAL_PUBLISH",
          scheduledAtMs,
          actorEmail,
          idempotencyKey: `${action}_${buildPostRecordId({ entityType, contentId, seasonId, episodeId })}_${Date.now()}`,
        });

        let processResult = null;
        if (queued.status === "PENDING") {
          processResult = await service.processEvent(queued.eventId, { actorEmail });
        }
        await service.writeAuditLog(
          decodedAdmin.uid,
          actorEmail,
          `TELEGRAM_${action}`,
          `${entityType} ${contentId} status=${processResult?.status || queued.status}`
        );
        res.status(200).json({ ok: true, queued, processResult });
        return;
      }

      if (action === "RETRY_EVENT") {
        const eventId = String(body.eventId || "").trim();
        if (!eventId) {
          res.status(400).json({ ok: false, error: "eventId is required." });
          return;
        }
        const result = await service.retryEvent({ eventId, actorEmail });
        res.status(200).json({ ok: true, result });
        return;
      }

      if (action === "CANCEL_SCHEDULE") {
        const eventId = String(body.eventId || "").trim();
        const result = await service.cancelScheduledEvent({
          eventId,
          adminId: decodedAdmin.uid,
          actorEmail,
        });
        res.status(200).json(result);
        return;
      }

      if (action === "RESCHEDULE_EVENT") {
        const eventId = String(body.eventId || "").trim();
        const scheduledAtMs = Number(body.scheduledAtMs);
        const result = await service.rescheduleEvent({
          eventId,
          scheduledAtMs,
          adminId: decodedAdmin.uid,
          actorEmail,
        });
        res.status(200).json(result);
        return;
      }

      if (action === "MANUAL_DELETE_POST") {
        const contentId = String(body.contentId || "").trim();
        const seasonId = String(body.seasonId || "").trim();
        const episodeId = String(body.episodeId || "").trim();
        const entityType = normalizeEntityType(body.entityType);
        const postRecordId = buildPostRecordId({ entityType, contentId, seasonId, episodeId });
        const queued = await service.enqueuePublishEvent({
          entityType,
          contentId,
          seasonId,
          episodeId,
          title: String(body.title || contentId),
          actionType: "MANUAL_DELETE",
          actorEmail,
          idempotencyKey: `MANUAL_DELETE_${postRecordId}_${Date.now()}`,
        });
        const processResult = await service.processEvent(queued.eventId, { actorEmail });
        await service.writeAuditLog(
          decodedAdmin.uid,
          actorEmail,
          "TELEGRAM_MANUAL_DELETE_POST",
          `Removed Telegram channel post for ${postRecordId}`
        );
        res.status(200).json({ ok: true, queued, processResult });
        return;
      }

      if (action === "PROCESS_QUEUE") {
        const summary = await service.processDueQueue({ actorEmail });
        res.status(200).json({ ok: true, ...summary });
        return;
      }

      res.status(400).json({ ok: false, error: `Unsupported Telegram action '${action}'.` });
    } catch (err) {
      const status = err.statusCode || 500;
      res.status(status).json({ ok: false, error: redactBotToken(err?.message || err) });
    }
  }
);

exports.telegramProcessQueueCron = onSchedule(
  {
    schedule: "every 1 minutes",
    region: "asia-southeast1",
    timeZone: "Asia/Dhaka",
    secrets: [TELEGRAM_BOT_TOKEN],
  },
  async () => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    const { botTokenConfigured, service } = buildTelegramService(db);
    if (!botTokenConfigured) {
      return;
    }
    await service.processDueQueue({ limit: 20, actorEmail: "cron_asia_dhaka" });
  }
);

exports.onTelegramContentWritten = onDocumentWritten(
  {
    document: "content/{contentId}",
    database: DATABASE_ID,
    region: "asia-southeast1",
    secrets: [TELEGRAM_BOT_TOKEN],
  },
  async (event) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    const { botTokenConfigured, service } = buildTelegramService(db);
    const settings = await service.loadSettings();
    const contentId = event.params.contentId;
    const before = event.data?.before?.exists ? event.data.before.data() : null;
    const after = event.data?.after?.exists ? event.data.after.data() : null;

    const entityType = normalizeEntityType(null, after || before);
    const postRecordId = buildPostRecordId({ entityType, contentId });
    const wasPublished = before?.isPublished === true;
    const isNowPublished = after?.isPublished === true;

    // 1. Newly published or deleted/unpublished
    if (!wasPublished && isNowPublished) {
      if (!settings.autoPublishEnabled) return;
      const q = await service.enqueuePublishEvent({
        entityType,
        contentId,
        title: after.title,
        actionType: "AUTO_PUBLISH",
        actorEmail: "firestore_trigger",
        idempotencyKey: `AUTO_PUBLISH_${postRecordId}_${after.updatedAt?.toMillis?.() || Date.now()}`,
      });
      if (botTokenConfigured && q.status === "PENDING") {
        await service.processEvent(q.eventId, { actorEmail: "firestore_trigger" });
      }
      return;
    }

    if (wasPublished && !isNowPublished) {
      // Never auto-delete Telegram posts! Apply configured Owner unpublish policy.
      const existingPost = await db.collection("telegram_posts").doc(postRecordId).get();
      if (!existingPost.exists || !existingPost.data()?.telegramMessageId) return;
      const q = await service.enqueuePublishEvent({
        entityType,
        contentId,
        title: (after || before)?.title || contentId,
        actionType: "UNPUBLISH_POLICY",
        actorEmail: "firestore_trigger",
        idempotencyKey: `UNPUBLISH_${postRecordId}_${Date.now()}`,
      });
      if (botTokenConfigured && q.status === "PENDING") {
        await service.processEvent(q.eventId, { actorEmail: "firestore_trigger" });
      }
      return;
    }

    // 2. Existing published content updated -> sync existing Telegram message
    if (isNowPublished && settings.autoUpdateEnabled) {
      const existingPost = await db.collection("telegram_posts").doc(postRecordId).get();
      if (!existingPost.exists || !existingPost.data()?.telegramMessageId) return;
      const rendered = renderTelegramPost({
        entityType,
        content: { contentId, ...after },
        settings,
      });
      if (existingPost.data().captionHash === rendered.captionHash) return;
      const q = await service.enqueuePublishEvent({
        entityType,
        contentId,
        title: after.title,
        actionType: "SYNC_UPDATE",
        actorEmail: "firestore_trigger",
        idempotencyKey: `SYNC_${postRecordId}_${rendered.captionHash.slice(0, 16)}`,
      });
      if (botTokenConfigured && q.status === "PENDING") {
        await service.processEvent(q.eventId, { actorEmail: "firestore_trigger" });
      }
    }
  }
);

exports.onTelegramSeasonWritten = onDocumentWritten(
  {
    document: "seasons/{seasonId}",
    database: DATABASE_ID,
    region: "asia-southeast1",
    secrets: [TELEGRAM_BOT_TOKEN],
  },
  async (event) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    const { botTokenConfigured, service } = buildTelegramService(db);
    const settings = await service.loadSettings();
    const seasonId = event.params.seasonId;
    const before = event.data?.before?.exists ? event.data.before.data() : null;
    const after = event.data?.after?.exists ? event.data.after.data() : null;
    if (!after || !after.contentId) return;

    const parentSnap = await db.collection("content").doc(after.contentId).get();
    if (!parentSnap.exists || parentSnap.data()?.isPublished !== true) return;

    const postRecordId = buildPostRecordId({
      entityType: "SEASON",
      contentId: after.contentId,
      seasonId,
    });
    const existingPost = await db.collection("telegram_posts").doc(postRecordId).get();

    if (!before && !settings.autoPublishEnabled) return;
    if (before && (!settings.autoUpdateEnabled || !existingPost.exists || !existingPost.data()?.telegramMessageId)) {
      return;
    }

    const actionType = !before || !existingPost.exists ? "AUTO_PUBLISH" : "SYNC_UPDATE";
    const q = await service.enqueuePublishEvent({
      entityType: "SEASON",
      contentId: after.contentId,
      seasonId,
      title: `${parentSnap.data().title} — ${after.title}`,
      actionType,
      actorEmail: "firestore_trigger",
      idempotencyKey: `${actionType}_${postRecordId}_${after.updatedAt?.toMillis?.() || Date.now()}`,
    });
    if (botTokenConfigured && q.status === "PENDING") {
      await service.processEvent(q.eventId, { actorEmail: "firestore_trigger" });
    }
  }
);

exports.onTelegramEpisodeWritten = onDocumentWritten(
  {
    document: "episodes/{episodeId}",
    database: DATABASE_ID,
    region: "asia-southeast1",
    secrets: [TELEGRAM_BOT_TOKEN],
  },
  async (event) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    const { botTokenConfigured, service } = buildTelegramService(db);
    const settings = await service.loadSettings();
    const episodeId = event.params.episodeId;
    const before = event.data?.before?.exists ? event.data.before.data() : null;
    const after = event.data?.after?.exists ? event.data.after.data() : null;
    if (!after || !after.contentId) return;

    const parentSnap = await db.collection("content").doc(after.contentId).get();
    if (!parentSnap.exists || parentSnap.data()?.isPublished !== true) return;

    const postRecordId = buildPostRecordId({
      entityType: "EPISODE",
      contentId: after.contentId,
      seasonId: after.seasonId || "",
      episodeId,
    });
    const existingPost = await db.collection("telegram_posts").doc(postRecordId).get();

    if (!before && !settings.autoPublishEnabled) return;
    if (before && (!settings.autoUpdateEnabled || !existingPost.exists || !existingPost.data()?.telegramMessageId)) {
      return;
    }

    const actionType = !before || !existingPost.exists ? "AUTO_PUBLISH" : "SYNC_UPDATE";
    const q = await service.enqueuePublishEvent({
      entityType: "EPISODE",
      contentId: after.contentId,
      seasonId: after.seasonId || "",
      episodeId,
      title: `${parentSnap.data().title} • Ep ${after.episodeNumber || ""}`,
      actionType,
      actorEmail: "firestore_trigger",
      idempotencyKey: `${actionType}_${postRecordId}_${after.updatedAt?.toMillis?.() || Date.now()}`,
    });
    if (botTokenConfigured && q.status === "PENDING") {
      await service.processEvent(q.eventId, { actorEmail: "firestore_trigger" });
    }
  }
);

