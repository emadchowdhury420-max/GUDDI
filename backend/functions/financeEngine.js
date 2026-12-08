/**
 * Pure deterministic Phase 18 Financial Engine shared by Cloud Functions & tests.
 * Enforces strict separation of collected vs estimated/pending, gross vs net profit,
 * currency explicitness, and dynamic net-profit-based referral reward computation.
 */

const DAY_MS = 86_400_000;
const DHAKA_OFFSET_MS = 6 * 3600 * 1000;

function formatDhakaDate(ms) {
  const shifted = new Date(ms + DHAKA_OFFSET_MS);
  return shifted.toISOString().slice(0, 10);
}

function getPeriodDateBounds(periodType, nowMs = Date.now()) {
  if (periodType === "ALL_TIME") {
    return { startMs: 0, endMs: Number.MAX_SAFE_INTEGER, periodKey: "ALL_TIME" };
  }
  const shifted = new Date(nowMs + DHAKA_OFFSET_MS);
  const y = shifted.getUTCFullYear();
  const m = shifted.getUTCMonth();
  const d = shifted.getUTCDate();
  const todayStart = Date.UTC(y, m, d) - DHAKA_OFFSET_MS;
  const todayEnd = todayStart + DAY_MS - 1;
  const todayStr = formatDhakaDate(nowMs);

  if (periodType === "DAILY") {
    return { startMs: todayStart, endMs: todayEnd, periodKey: `DAILY_${todayStr}` };
  }
  if (periodType === "WEEKLY") {
    return { startMs: todayStart - 6 * DAY_MS, endMs: todayEnd, periodKey: `WEEKLY_${todayStr}` };
  }
  if (periodType === "MONTHLY") {
    const monthStart = Date.UTC(y, m, 1) - DHAKA_OFFSET_MS;
    const ym = todayStr.slice(0, 7);
    return { startMs: monthStart, endMs: todayEnd, periodKey: `MONTHLY_${ym}` };
  }
  throw new Error(`Unsupported periodType: ${periodType}`);
}

function parseYyyyMmDdMiddayMs(dateStr) {
  if (typeof dateStr !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(dateStr.trim())) {
    return null;
  }
  const [y, m, d] = dateStr.trim().split("-").map(Number);
  return Date.UTC(y, m - 1, d, 12, 0, 0) - DHAKA_OFFSET_MS;
}

function round2(n) {
  return Math.round((Number(n) || 0) * 100) / 100;
}

function dedupeBy(list, getKey) {
  const map = new Map();
  for (const item of Array.isArray(list) ? list : []) {
    if (!item) continue;
    const key = String(getKey(item) || "").trim();
    if (!key || map.has(key)) continue;
    map.set(key, item);
  }
  return Array.from(map.values());
}

/**
 * Computes Gross Collected Revenue, Confirmed Business Expenses, Applicable Deductions
 * (Fees, Refunds, Taxes, Adjustments), and Actual Net Profit for a period.
 * Strictly ignores ESTIMATED ad revenue, clicks/impressions, and PENDING/REJECTED payments.
 */
function computeNetProfitSummary({
  periodType = "MONTHLY",
  adRevenueRecords = [],
  premiumSales = [],
  expenses = [],
  usdToBdtRate = null,
  nowMs = Date.now(),
}) {
  const { startMs, endMs, periodKey } = getPeriodDateBounds(periodType, nowMs);
  const inBoundsMs = (ms) => periodType === "ALL_TIME" || (typeof ms === "number" && ms >= startMs && ms <= endMs);
  const inBoundsDate = (dateStr) => {
    if (periodType === "ALL_TIME") return true;
    const ms = parseYyyyMmDdMiddayMs(dateStr);
    return ms !== null && ms >= startMs && ms <= endMs;
  };

  const uniqueAds = dedupeBy(adRevenueRecords, (r) => r.recordId);
  const uniqueSales = dedupeBy(premiumSales, (s) => s.saleId || s.paymentId);
  const uniqueExpenses = dedupeBy(expenses, (e) => e.expenseId);

  let confirmedAdUsd = 0;
  let estimatedAdUsd = 0;
  for (const rec of uniqueAds) {
    if (!inBoundsDate(rec.reportDate)) continue;
    const amt = Math.max(0, Number(rec.revenueUsd) || 0);
    if (rec.verificationStatus === "API_CONFIRMED" || rec.verificationStatus === "MANUAL_VERIFIED") {
      confirmedAdUsd += amt;
    } else {
      estimatedAdUsd += amt;
    }
  }

  let approvedPremiumSalesBdt = 0;
  let approvedSalesCount = 0;
  for (const sale of uniqueSales) {
    // Never count rewarded ads as sales revenue
    if (String(sale.paymentMethod || "").toUpperCase() === "REWARDED_AD") continue;
    if (!inBoundsMs(sale.approvedAtMillis)) continue;
    const amt = Math.max(0, Number(sale.approvedAmountBdt) || 0);
    approvedPremiumSalesBdt += amt;
    approvedSalesCount += 1;
  }

  const validFx = typeof usdToBdtRate === "number" && usdToBdtRate > 0 ? usdToBdtRate : null;
  const confirmedAdRevenueBdt = validFx ? confirmedAdUsd * validFx : 0;

  let confirmedBusinessExpensesBdt = 0;
  let confirmedFeesRefundsTaxesAdjBdt = 0;
  let confirmedExpensesUsd = 0;
  let pendingExpensesBdt = 0;

  for (const exp of uniqueExpenses) {
    if (exp.status === "VOIDED") continue;
    if (!inBoundsDate(exp.paymentDate)) continue;
    const rawAmt = Math.max(0, Number(exp.amount) || 0);
    const currency = String(exp.currency || "BDT").toUpperCase();
    const bdtAmt = currency === "USD" ? (validFx ? rawAmt * validFx : 0) : rawAmt;

    if (currency === "USD" && !validFx) {
      confirmedExpensesUsd += rawAmt;
    }

    if (exp.status === "PENDING_ADJUSTMENT") {
      pendingExpensesBdt += bdtAmt;
      continue;
    }

    if (exp.category === "EXPENSE") {
      confirmedBusinessExpensesBdt += bdtAmt;
    } else if (["FEE", "REFUND", "TAX", "ADJUSTMENT"].includes(exp.category)) {
      confirmedFeesRefundsTaxesAdjBdt += bdtAmt;
    }
  }

  const totalCollectedRevenueBdt = round2(approvedPremiumSalesBdt + confirmedAdRevenueBdt);
  const totalConfirmedExpensesBdt = round2(confirmedBusinessExpensesBdt + confirmedFeesRefundsTaxesAdjBdt);
  const actualNetProfitBdt = round2(totalCollectedRevenueBdt - totalConfirmedExpensesBdt);

  return {
    periodType,
    periodKey,
    confirmedAdUsd: round2(confirmedAdUsd),
    estimatedAdUsd: round2(estimatedAdUsd),
    confirmedAdRevenueBdt: round2(confirmedAdRevenueBdt),
    approvedPremiumSalesBdt: round2(approvedPremiumSalesBdt),
    approvedSalesCount,
    totalCollectedRevenueBdt,
    confirmedBusinessExpensesBdt: round2(confirmedBusinessExpensesBdt),
    confirmedDeductionsBdt: round2(confirmedFeesRefundsTaxesAdjBdt),
    totalConfirmedExpensesBdt,
    pendingExpensesBdt: round2(pendingExpensesBdt),
    unconvertedExpensesUsd: round2(confirmedExpensesUsd),
    actualNetProfitBdt,
    usdToBdtRate: validFx,
  };
}

/**
 * Dynamically calculates referral cash rewards strictly from Actual Net Profit.
 * Zero or negative net profit always yields ৳0 and stages NO rewards.
 * Deterministic doc ID (`profit_${periodKey}_${referrerUserId}`) prevents duplicate calculations.
 */
function computeDynamicReferralRewards({
  netProfitSummary,
  approvedReferrals = [],
  rewardRatePercent = 20,
}) {
  const rate = Math.max(0, Math.min(100, Number(rewardRatePercent) || 0));
  if (!netProfitSummary || netProfitSummary.actualNetProfitBdt <= 0 || rate <= 0) {
    return {
      totalPoolBdt: 0,
      rewardRatePercent: rate,
      rewards: [],
    };
  }

  const uniqueApproved = dedupeBy(approvedReferrals, (r) => r.referredUserId || r.referralId)
    .filter((r) => r.status === "APPROVED" && r.referrerUserId);

  if (uniqueApproved.length === 0) {
    return {
      totalPoolBdt: 0,
      rewardRatePercent: rate,
      rewards: [],
    };
  }

  const totalPoolBdt = round2(netProfitSummary.actualNetProfitBdt * (rate / 100));
  if (totalPoolBdt <= 0) {
    return { totalPoolBdt: 0, rewardRatePercent: rate, rewards: [] };
  }

  const countsByReferrer = new Map();
  for (const ref of uniqueApproved) {
    countsByReferrer.set(ref.referrerUserId, (countsByReferrer.get(ref.referrerUserId) || 0) + 1);
  }
  const totalEligibleReferrals = uniqueApproved.length;

  const rewards = [];
  for (const [referrerUserId, count] of countsByReferrer.entries()) {
    const share = round2((totalPoolBdt * count) / totalEligibleReferrals);
    if (share <= 0) continue;
    const safePeriodKey = String(netProfitSummary.periodKey).replace(/[^a-zA-Z0-9_-]/g, "_");
    rewards.push({
      rewardCalcId: `profit_${safePeriodKey}_${referrerUserId}`.slice(0, 128),
      referrerUserId,
      periodKey: netProfitSummary.periodKey,
      periodType: netProfitSummary.periodType,
      attributableRevenueBdt: netProfitSummary.totalCollectedRevenueBdt,
      attributableExpensesBdt: netProfitSummary.totalConfirmedExpensesBdt,
      attributableNetProfitBdt: netProfitSummary.actualNetProfitBdt,
      rewardRatePercent: rate,
      eligibleReferralsCount: count,
      calculatedRewardBdt: share,
      status: "PENDING",
    });
  }

  return {
    totalPoolBdt,
    rewardRatePercent: rate,
    rewards,
  };
}

function evaluateRewardedAdCompletion({
  verifiedCreditsCount,
  requiredAdsCount = 3,
  rewardDurationHours = 6,
}) {
  const reqCount = Math.max(1, Math.min(50, Number(requiredAdsCount) || 3));
  const hours = Math.max(1, Math.min(168, Number(rewardDurationHours) || 6));
  const count = Math.max(0, Number(verifiedCreditsCount) || 0);
  const progressInCycle = count % reqCount;
  const grantAccess = count > 0 && progressInCycle === 0;
  return {
    requiredAdsCount: reqCount,
    rewardDurationHours: hours,
    currentProgress: grantAccess ? reqCount : progressInCycle,
    adsRemaining: grantAccess ? 0 : reqCount - progressInCycle,
    shouldGrantAdFreeAccess: grantAccess,
    grantedHours: grantAccess ? hours : 0,
  };
}

module.exports = {
  getPeriodDateBounds,
  computeNetProfitSummary,
  computeDynamicReferralRewards,
  evaluateRewardedAdCompletion,
};
