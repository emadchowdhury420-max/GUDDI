/**
 * Pure parsers & validators for Start.io, Advertica, and Adsterra official reporting APIs.
 * Never fabricates data: missing fields stay null; non-numeric or invalid rows are skipped.
 */

const STARTIO_APP_ID = "211277591";
const ADSTERRA_PLACEMENT_ID = "32678615";

function toIsoDate(raw) {
  if (!raw) return null;
  const s = String(raw).trim();
  if (/^\d{4}-\d{2}-\d{2}$/.test(s)) return s;
  if (/^\d{8}$/.test(s)) return `${s.slice(0, 4)}-${s.slice(4, 6)}-${s.slice(6, 8)}`;
  return null;
}

function toNonNegNumber(val) {
  if (val === null || val === undefined || val === "") return null;
  const n = Number(val);
  if (!Number.isFinite(n) || n < 0) return null;
  return n;
}

function toNonNegInt(val) {
  const n = toNonNegNumber(val);
  return n === null ? null : Math.round(n);
}

/**
 * Start.io Publisher Report 1.0 response:
 * { logs: [], data: [ { date, application, impressions, clicks, revenue, cpm } ] }
 */
function parseStartIoReport(jsonPayload) {
  if (!jsonPayload || !Array.isArray(jsonPayload.data)) {
    throw new Error("Unexpected Start.io API payload structure (missing data array).");
  }

  const records = [];
  for (const row of jsonPayload.data) {
    const appField = row.application ?? row.applicationId ?? row.appId ?? "";
    if (appField && !String(appField).includes(STARTIO_APP_ID)) {
      continue;
    }
    const reportDate = toIsoDate(row.date || row.day);
    const revenueUsd = toNonNegNumber(row.revenue);
    if (!reportDate || revenueUsd === null) continue;

    records.push({
      recordId: `api_startio_${reportDate}_${STARTIO_APP_ID}`,
      network: "START_IO",
      placementName: `App ${STARTIO_APP_ID} (320x50 Banner)`,
      reportDate,
      currency: "USD",
      revenueUsd,
      verificationStatus: "API_CONFIRMED",
      impressions: toNonNegInt(row.impressions),
      clicks: toNonNegInt(row.clicks),
      ecpmUsd: toNonNegNumber(row.cpm ?? row.ecpm),
      notes: "Synced from Start.io Publisher Reporting API v1.0",
    });
  }
  return records;
}

/**
 * Advertica Publisher API v1 saved report response:
 * { data: { rows: [...] } } or { data: [...] }
 */
function parseAdverticaReport(jsonPayload) {
  const rawRows = Array.isArray(jsonPayload?.data)
    ? jsonPayload.data
    : Array.isArray(jsonPayload?.data?.rows)
      ? jsonPayload.data.rows
      : Array.isArray(jsonPayload?.rows)
        ? jsonPayload.rows
        : null;

  if (!rawRows) {
    throw new Error("Unexpected Advertica API payload structure (missing data rows).");
  }

  const records = [];
  for (let i = 0; i < rawRows.length; i++) {
    const row = rawRows[i];
    const reportDate = toIsoDate(row.date || row.month || row.day);
    const revenueUsd = toNonNegNumber(row.earnings ?? row.revenue ?? row.payout);
    if (!reportDate || revenueUsd === null) continue;

    const placementRaw =
      (row.placement && typeof row.placement === "object" ? row.placement.name : row.placement) ||
      (row.ad_format && typeof row.ad_format === "object" ? row.ad_format.name : row.ad_format) ||
      "320x50 / Smartlink / Popup";
    const safePlacement = String(placementRaw).trim().slice(0, 140) || "Advertica Placement";
    const slug = safePlacement.toLowerCase().replace(/[^a-z0-9]+/g, "_").slice(0, 40) || `row_${i}`;

    records.push({
      recordId: `api_advertica_${reportDate}_${slug}`,
      network: "ADVERTICA",
      placementName: safePlacement,
      reportDate,
      currency: "USD",
      revenueUsd,
      verificationStatus: "API_CONFIRMED",
      impressions: toNonNegInt(row.impressions ?? row.visitors),
      clicks: toNonNegInt(row.clicks),
      ecpmUsd: toNonNegNumber(row.ecpm ?? row.rpm),
      notes: "Synced from Advertica Publisher API v1",
    });
  }
  return records;
}

/**
 * Adsterra Publisher API v3 stats.json response:
 * { items: [ { date, placement, impression, clicks, ctr, cpm, revenue } ] }
 */
function parseAdsterraStats(jsonPayload) {
  const items = Array.isArray(jsonPayload?.items)
    ? jsonPayload.items
    : Array.isArray(jsonPayload?.data)
      ? jsonPayload.data
      : null;

  if (!items) {
    throw new Error("Unexpected Adsterra API payload structure (missing items array).");
  }

  const records = [];
  for (const row of items) {
    const placementVal = String(row.placement ?? row.placement_id ?? ADSTERRA_PLACEMENT_ID);
    if (row.placement !== undefined && !placementVal.includes(ADSTERRA_PLACEMENT_ID)) {
      continue;
    }
    const reportDate = toIsoDate(row.date || row.day);
    const revenueUsd = toNonNegNumber(row.revenue);
    if (!reportDate || revenueUsd === null) continue;

    records.push({
      recordId: `api_adsterra_${reportDate}_${ADSTERRA_PLACEMENT_ID}`,
      network: "ADSTERRA",
      placementName: `Smartlink_2 (ID ${ADSTERRA_PLACEMENT_ID})`,
      reportDate,
      currency: "USD",
      revenueUsd,
      verificationStatus: "API_CONFIRMED",
      impressions: toNonNegInt(row.impression ?? row.impressions),
      clicks: toNonNegInt(row.clicks),
      ecpmUsd: toNonNegNumber(row.cpm ?? row.ecpm),
      notes: "Synced from Adsterra Publisher API v3 stats.json",
    });
  }
  return records;
}

module.exports = {
  STARTIO_APP_ID,
  ADSTERRA_PLACEMENT_ID,
  parseStartIoReport,
  parseAdverticaReport,
  parseAdsterraStats,
  toIsoDate,
  toNonNegNumber,
  toNonNegInt,
};
