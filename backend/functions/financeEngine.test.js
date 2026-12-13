const { test } = require("node:test");
const assert = require("node:assert/strict");
const { computeNetProfitSummary } = require("./financeEngine");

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
