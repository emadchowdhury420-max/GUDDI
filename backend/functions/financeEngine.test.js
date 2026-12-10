const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  computeNetProfitSummary,
  computeDynamicReferralRewards,
} = require("./financeEngine");

test("financeEngine: Net Profit deducts confirmed expenses/fees/taxes from confirmed Ad Revenue only and excludes estimated records", () => {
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
    expenses: [
      {
        expenseId: "exp_1",
        category: "EXPENSE",
        currency: "BDT",
        amount: 100,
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
        amount: 50,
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

  // Gross collected = 1200 BDT (ad revenue only)
  assert.equal(summary.totalCollectedRevenueBdt, 1200);
  assert.equal(summary.estimatedAdUsd, 500);
  // Confirmed expenses = 100, Deductions (fee + tax) = 100 -> Total = 200
  assert.equal(summary.confirmedBusinessExpensesBdt, 100);
  assert.equal(summary.confirmedDeductionsBdt, 100);
  assert.equal(summary.actualNetProfitBdt, 1000);
});

test("financeEngine: Dynamic referral reward is 20% of Net Profit (not gross) and 0 when Net Profit <= 0", () => {
  const positiveSummary = {
    periodType: "MONTHLY",
    periodKey: "MONTHLY_2026-12",
    totalCollectedRevenueBdt: 1200,
    totalConfirmedExpensesBdt: 200,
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

  assert.equal(rewardsOut.totalPoolBdt, 200);
  assert.equal(rewardsOut.rewards.length, 2);
  const aliceReward = rewardsOut.rewards.find((r) => r.referrerUserId === "alice");
  const bobReward = rewardsOut.rewards.find((r) => r.referrerUserId === "bob");
  assert.equal(aliceReward.calculatedRewardBdt, 133.33);
  assert.equal(bobReward.calculatedRewardBdt, 66.67);
  assert.equal(aliceReward.status, "PENDING");

  // Zero or negative profit protection
  const lossOut = computeDynamicReferralRewards({
    netProfitSummary: { ...positiveSummary, actualNetProfitBdt: -250 },
    rewardRatePercent: 20,
    approvedReferrals: [{ referralId: "ref_1", referredUserId: "ref_1", referrerUserId: "alice", status: "APPROVED" }],
  });
  assert.equal(lossOut.totalPoolBdt, 0);
  assert.equal(lossOut.rewards.length, 0);
});
