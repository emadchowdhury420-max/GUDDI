const { onRequest } = require("firebase-functions/v2/https");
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
  evaluateRewardedAdCompletion,
} = require("./financeEngine");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403";
const OWNER_ADMIN_EMAIL = "emadchowdhury420@gmail.com";

// Server-side secrets managed via `firebase functions:secrets:set ...` (never exposed to Android APK)
const STARTIO_PARTNER_ID = defineSecret("STARTIO_PARTNER_ID");
const STARTIO_API_TOKEN = defineSecret("STARTIO_API_TOKEN");
const ADVERTICA_API_TOKEN = defineSecret("ADVERTICA_API_TOKEN");
const ADVERTICA_REPORT_ID = defineSecret("ADVERTICA_REPORT_ID");
const ADSTERRA_API_TOKEN = defineSecret("ADSTERRA_API_TOKEN");

async function verifyAuthorizedAdmin(req, db) {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    const err = new Error("Missing Firebase ID token.");
    err.statusCode = 401;
    throw err;
  }
  const idToken = authHeader.slice(7).trim();
  const decoded = await admin.auth().verifyIdToken(idToken);
  const isOwnerEmail =
    decoded.email === OWNER_ADMIN_EMAIL && decoded.email_verified === true;
  if (isOwnerEmail) {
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

      const [revSnap, salesSnap, expSnap, refSnap, finCfgSnap, revCfgSnap] = await Promise.all([
        db.collection("ad_revenue_records").get(),
        db.collection("premium_sales").get(),
        db.collection("business_expenses").get(),
        db.collection("referrals").where("status", "==", "APPROVED").get(),
        db.collection("finance_settings").doc("global_finance_config").get(),
        db.collection("revenue_settings").doc("global_config").get(),
      ]);

      const adRevenueRecords = revSnap.docs.map((d) => ({ recordId: d.id, ...d.data() }));
      const premiumSales = salesSnap.docs.map((d) => {
        const data = d.data();
        const ts = data.approvedAt || data.createdAt;
        return {
          saleId: d.id,
          ...data,
          approvedAtMillis: ts && typeof ts.toMillis === "function" ? ts.toMillis() : 0,
        };
      });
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
        premiumSales,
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

exports.verifyRewardedAdCredit = onRequest(
  { region: "asia-southeast1" },
  async (req, res) => {
    const db = getFirestore(admin.app(), DATABASE_ID);
    try {
      if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed. Use POST." });
        return;
      }

      const authHeader = req.headers.authorization || "";
      if (!authHeader.startsWith("Bearer ")) {
        res.status(401).json({ error: "Missing Firebase ID token." });
        return;
      }
      const decoded = await admin.auth().verifyIdToken(authHeader.slice(7).trim());
      const uid = decoded.uid;
      const nonce = String(req.body?.nonce || "").trim();
      const adNetwork = String(req.body?.adNetwork || "START_IO").trim().slice(0, 60);

      if (!/^[a-zA-Z0-9_-]{8,100}$/.test(nonce)) {
        res.status(400).json({ error: "Valid rewarded-ad verification nonce is required." });
        return;
      }

      const cfgSnap = await db.collection("rewarded_ad_settings").doc("global_config").get();
      const cfg = cfgSnap.exists
        ? cfgSnap.data()
        : { isEnabled: true, requiredAdsCount: 3, rewardDurationHours: 6 };
      if (!cfg.isEnabled) {
        res.status(403).json({ error: "Rewarded-ad Ad-Free redemption is currently disabled by Admin." });
        return;
      }

      const creditId = `${uid}_${nonce}`.slice(0, 128);
      const creditRef = db.collection("rewarded_ad_credits").doc(creditId);
      const existingCreditsSnap = await db
        .collection("rewarded_ad_credits")
        .where("userId", "==", uid)
        .get();

      const outcome = await db.runTransaction(async (tx) => {
        const creditSnap = await tx.get(creditRef);
        if (creditSnap.exists) {
          throw Object.assign(new Error("Duplicate rewarded-ad credit nonce blocked."), { statusCode: 409 });
        }

        const newTotalCredits = existingCreditsSnap.size + 1;
        const evalRes = evaluateRewardedAdCompletion({
          verifiedCreditsCount: newTotalCredits,
          requiredAdsCount: cfg.requiredAdsCount,
          rewardDurationHours: cfg.rewardDurationHours,
        });

        const now = FieldValue.serverTimestamp();
        tx.set(creditRef, {
          creditId,
          userId: uid,
          adNetwork,
          nonce,
          verifiedByBackend: true,
          grantedAdFreeHours: evalRes.grantedHours,
          createdAt: now,
        });

        let expiresAtMs = null;
        if (evalRes.shouldGrantAdFreeAccess) {
          const subRef = db.collection("subscriptions").doc(`${uid}_rewarded`);
          const subSnap = await tx.get(subRef);
          const nowMs = Date.now();
          const currentExpiryMs =
            subSnap.exists && subSnap.data().expiresAt && typeof subSnap.data().expiresAt.toMillis === "function"
              ? Math.max(nowMs, subSnap.data().expiresAt.toMillis())
              : nowMs;
          expiresAtMs = currentExpiryMs + evalRes.grantedHours * 3600 * 1000;
          const expiresTs = admin.firestore.Timestamp.fromMillis(expiresAtMs);

          const subPayload = {
            userId: uid,
            planName: `Rewarded Ad-Free Pass (${evalRes.grantedHours}h)`,
            status: "ACTIVE",
            adFreeActive: true,
            expiresAt: expiresTs,
            updatedAt: now,
          };
          if (subSnap.exists) {
            tx.update(subRef, subPayload);
          } else {
            tx.set(subRef, { ...subPayload, createdAt: now });
          }
        }
        return { ...evalRes, expiresAtMs };
      });

      res.status(200).json(outcome);
    } catch (err) {
      const status = err.statusCode || 500;
      res.status(status).json({ error: String(err.message || err) });
    }
  }
);
