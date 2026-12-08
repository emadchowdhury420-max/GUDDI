const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  computeNetProfitSummary,
  computeDynamicReferralRewards,
  evaluateRewardedAdCompletion,
} = require("./financeEngine");

test("Phase 18 financeEngine: Net Profit deducts confirmed expenses/fees/taxes/refunds and excludes estimated/pending/rewarded", () => {
  const now = Date.UTC(2026, 11, 6, 6, 0, 0);
  const summary = computeNetProfitSummary({
    periodType: "MONTHLY",
    usdToBdtRate: 120,
    nowMs: now,
    adRevenueRecords: [
      // Confirmed API revenue: $10 * 120 = 1200 BDT
      {
        recordId: "startio_1",
        network: "START_IO",
        reportDate: "2026-12-06",
        revenueUsd: 10,
        verificationStatus: "API_CONFIRMED",
      },
      // Duplicate recordId ignored
      {
        recordId: "startio_1",
        network: "START_IO",
        reportDate: "2026-12-06",
        revenueUsd: 999,
        verificationStatus: "API_CONFIRMED",
      },
      // Estimated revenue excluded from Net Profit
      {
        recordId: "est_1",
        network: "ADVERTICA",
        reportDate: "2026-12-06",
        revenueUsd: 500,
        verificationStatus: "ESTIMATED",
      },
    ],
    premiumSales: [
      {
        saleId: "sale_1",
        paymentMethod: "bKash",
        approvedAmountBdt: 99,
        approvedAtMillis: now - 3600 * 1000,
      },
      // Rewarded ad access must NEVER count as sales revenue
      {
        saleId: "sale_rewarded_invalid",
        paymentMethod: "REWARDED_AD",
        approvedAmountBdt: 99,
        approvedAtMillis: now - 1800 * 1000,
      },
    ],
    expenses: [
      {
        expenseId: "exp_1",
        category: "EXPENSE",
        currency: "BDT",
        amount: 200,
        paymentDate: "2026-12-06",
        status: "CONFIRMED",
      },
      // Duplicate expenseId ignored
      {
        expenseId: "exp_1",
        category: "EXPENSE",
        currency: "BDT",
        amount: 500,
        paymentDate: "2026-12-06",
        status: "CONFIRMED",
      },
      {
        expenseId: "fee_1",
        category: "FEE",
        currency: "BDT",
        amount: 50,
        paymentDate: "2026-12-06",
        status: "CONFIRMED",
      },
      {
        expenseId: "tax_1",
        category: "TAX",
        currency: "BDT",
        amount: 49,
        paymentDate: "2026-12-06",
        status: "CONFIRMED",
      },
      {
        expenseId: "void_1",
        category: "EXPENSE",
        currency: "BDT",
        amount: 1000,
        paymentDate: "2026-12-06",
        status: "VOIDED",
      },
    ],
  });

  // Gross collected = 1200 + 99 = 1299
  assert.equal(summary.totalCollectedRevenueBdt, 1299);
  assert.equal(summary.estimatedAdUsd, 500);
  // Confirmed expenses = 200, Deductions (fee + tax) = 99 -> Total = 299
  assert.equal(summary.confirmedBusinessExpensesBdt, 200);
  assert.equal(summary.confirmedDeductionsBdt, 99);
  assert.equal(summary.actualNetProfitBdt, 1000);
});

test("Phase 18 financeEngine: Dynamic referral reward is 20% of Net Profit (not gross) and 0 when Net Profit <= 0", () => {
  const positiveSummary = {
    periodType: "MONTHLY",
    periodKey: "MONTHLY_2026-12",
    totalCollectedRevenueBdt: 1299,
    totalConfirmedExpensesBdt: 299,
    actualNetProfitBdt: 1000,
  };

  const rewardsOut = computeDynamicReferralRewards({
    netProfitSummary: positiveSummary,
    rewardRatePercent: 20,
    approvedReferrals: [
      { referralId: "ref_1", referredUserId: "ref_1", referrerUserId: "alice", status: "APPROVED" },
      { referralId: "ref_2", referredUserId: "ref_2", referrerUserId: "alice", status: "APPROVED" },
      { referralId: "ref_3", referredUserId: "ref_3", referrerUserId: "bob", status: "APPROVED" },
      // Unapproved referral ignored
      { referralId: "ref_4", referredUserId: "ref_4", referrerUserId: "bob", status: "PENDING" },
    ],
  });

  assert.equal(rewardsOut.totalPoolBdt, 200); // 20% of 1000 (not 1299)
  assert.equal(rewardsOut.rewards.length, 2);
  const aliceReward = rewardsOut.rewards.find((r) => r.referrerUserId === "alice");
  const bobReward = rewardsOut.rewards.find((r) => r.referrerUserId === "bob");
  assert.equal(aliceReward.calculatedRewardBdt, 133.33);
  assert.equal(bobReward.calculatedRewardBdt, 66.67);
  assert.equal(aliceReward.status, "PENDING"); // Must require manual Admin approval

  // Zero or negative profit protection
  const lossOut = computeDynamicReferralRewards({
    netProfitSummary: { ...positiveSummary, actualNetProfitBdt: -250 },
    rewardRatePercent: 20,
    approvedReferrals: [{ referralId: "ref_1", referredUserId: "ref_1", referrerUserId: "alice", status: "APPROVED" }],
  });
  assert.equal(lossOut.totalPoolBdt, 0);
  assert.equal(lossOut.rewards.length, 0);
});

test("Phase 18 financeEngine: Rewarded Ad completion tracks configurable X ads -> Y hours", () => {
  const step1 = evaluateRewardedAdCompletion({ verifiedCreditsCount: 1, requiredAdsCount: 3, rewardDurationHours: 6 });
  assert.equal(step1.shouldGrantAdFreeAccess, false);
  assert.equal(step1.adsRemaining, 2);

  const step3 = evaluateRewardedAdCompletion({ verifiedCreditsCount: 3, requiredAdsCount: 3, rewardDurationHours: 6 });
  assert.equal(step3.shouldGrantAdFreeAccess, true);
  assert.equal(step3.grantedHours, 6);
});
