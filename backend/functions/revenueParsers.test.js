const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  STARTIO_APP_ID,
  ADSTERRA_PLACEMENT_ID,
  parseStartIoReport,
  parseAdverticaReport,
  parseAdsterraStats,
} = require("./revenueParsers");

test("parseStartIoReport filters strictly for GUDDI App ID 211277591 and preserves null metrics honestly", () => {
  const payload = {
    logs: [],
    data: [
      {
        date: "20261205",
        application: `GUDDI (${STARTIO_APP_ID})`,
        impressions: 12000,
        clicks: 340,
        revenue: 18.45,
        cpm: 1.54,
      },
      {
        date: "2026-12-05",
        application: "OTHER_APP_999999",
        impressions: 90000,
        clicks: 2000,
        revenue: 999.99,
      },
      {
        date: "2026-12-06",
        applicationId: STARTIO_APP_ID,
        revenue: 4.1,
      },
    ],
  };

  const rows = parseStartIoReport(payload);
  assert.equal(rows.length, 2);
  assert.equal(rows[0].network, "START_IO");
  assert.equal(rows[0].reportDate, "2026-12-05");
  assert.equal(rows[0].revenueUsd, 18.45);
  assert.equal(rows[0].verificationStatus, "API_CONFIRMED");
  assert.equal(rows[0].impressions, 12000);
  assert.equal(rows[0].clicks, 340);
  assert.equal(rows[0].ecpmUsd, 1.54);

  assert.equal(rows[1].reportDate, "2026-12-06");
  assert.equal(rows[1].impressions, null);
  assert.equal(rows[1].clicks, null);
  assert.equal(rows[1].ecpmUsd, null);
});

test("parseAdverticaReport parses saved report rows without fabricating missing fields", () => {
  const payload = {
    data: {
      rows: [
        {
          date: "2026-12-05",
          placement: { name: "320x50 Banner" },
          earnings: "6.75",
          impressions: "4500",
          clicks: 90,
          ecpm: 1.5,
        },
        {
          date: "2026-12-05",
          ad_format: { name: "Smartlink GUDDI" },
          revenue: 3.2,
        },
      ],
    },
  };

  const rows = parseAdverticaReport(payload);
  assert.equal(rows.length, 2);
  assert.equal(rows[0].network, "ADVERTICA");
  assert.equal(rows[0].placementName, "320x50 Banner");
  assert.equal(rows[0].revenueUsd, 6.75);
  assert.equal(rows[0].verificationStatus, "API_CONFIRMED");
  assert.equal(rows[1].placementName, "Smartlink GUDDI");
  assert.equal(rows[1].revenueUsd, 3.2);
  assert.equal(rows[1].impressions, null);
});

test("parseAdsterraStats filters Smartlink_2 placement 32678615 and validates numeric fields", () => {
  const payload = {
    items: [
      {
        date: "2026-12-05",
        placement: Number(ADSTERRA_PLACEMENT_ID),
        impression: 8200,
        clicks: 610,
        cpm: 2.1,
        revenue: 17.22,
      },
      {
        date: "2026-12-05",
        placement: 99999999,
        impression: 5000,
        revenue: 50.0,
      },
    ],
  };

  const rows = parseAdsterraStats(payload);
  assert.equal(rows.length, 1);
  assert.equal(rows[0].network, "ADSTERRA");
  assert.equal(rows[0].recordId, `api_adsterra_2026-12-05_${ADSTERRA_PLACEMENT_ID}`);
  assert.equal(rows[0].revenueUsd, 17.22);
  assert.equal(rows[0].impressions, 8200);
  assert.equal(rows[0].clicks, 610);
  assert.equal(rows[0].ecpmUsd, 2.1);
});

test("parsers throw explicit errors on malformed API payloads", () => {
  assert.throws(() => parseStartIoReport({}), /Unexpected Start\.io/);
  assert.throws(() => parseAdverticaReport({}), /Unexpected Advertica/);
  assert.throws(() => parseAdsterraStats({}), /Unexpected Adsterra/);
});
