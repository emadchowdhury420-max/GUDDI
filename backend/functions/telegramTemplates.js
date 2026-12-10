const crypto = require("node:crypto");

const OFFICIAL_CHANNEL_USERNAME = "@GUDDIOfficial";
const OFFICIAL_CHANNEL_URL = "https://t.me/GUDDIOfficial";
const OFFICIAL_COMMUNITY_URL = "https://t.me/GUDDIOfficial_Community";

const ENTITY_TYPES = new Set(["MOVIE", "SERIES", "SEASON", "EPISODE"]);
const UNPUBLISH_POLICIES = new Set(["KEEP_AS_IS", "MARK_UNAVAILABLE_NOTICE", "MANUAL_ONLY"]);
const EDIT_FALLBACK_POLICIES = new Set(["RESEND_IF_EDIT_FAILS", "FAIL_WITHOUT_DUPLICATE"]);

const DEFAULT_SETTINGS = Object.freeze({
  configId: "global_config",
  autoPublishEnabled: true,
  autoUpdateEnabled: true,
  channelUsername: OFFICIAL_CHANNEL_USERNAME,
  channelUrl: OFFICIAL_CHANNEL_URL,
  communityUrl: OFFICIAL_COMMUNITY_URL,
  backendEndpointUrl: "",
  unpublishPolicy: "KEEP_AS_IS",
  editFallbackPolicy: "FAIL_WITHOUT_DUPLICATE",
  includePoster: true,
  includeInlineButtons: true,
  brandHeader: "🎬 <b>GUDDI OFFICIAL</b> • <i>Stream Now</i>",
  brandFooter: "━━━━━━━━━━━━━━\n🔥 <b>GUDDI</b> • Watch Anytime on Mobile",
  movieTemplate: "{{HEADER}}\n\n🎥 <b>{{TITLE}}</b> ({{BADGE}})\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}",
  seriesTemplate: "{{HEADER}}\n\n📺 <b>{{TITLE}}</b> ({{BADGE}})\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}",
  seasonTemplate: "{{HEADER}}\n\n📚 <b>{{SERIES_TITLE}}</b> — <b>{{SEASON_TITLE}}</b>\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}",
  episodeTemplate: "{{HEADER}}\n\n▶️ <b>{{SERIES_TITLE}}</b>\n📌 <b>{{SEASON_TITLE}} • {{EPISODE_LABEL}}</b>\n{{META_LINES}}\n\n{{DESCRIPTION}}\n\n{{FOOTER}}",
  watchButtonLabel: "Watch on GUDDI",
  detailsButtonLabel: "View Details",
  appButtonLabel: "Open GUDDI App",
  communityButtonLabel: "Join Community",
  watchUrlTemplate: "",
  detailsUrlTemplate: "",
  openAppUrl: "",
});

function escapeHtml(value) {
  return String(value == null ? "" : value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function isValidHttpUrl(raw) {
  if (typeof raw !== "string") return false;
  const trimmed = raw.trim();
  if (!trimmed) return false;
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === "https:" || parsed.protocol === "http:";
  } catch {
    return false;
  }
}

function formatBstTimestamp(ms) {
  if (typeof ms !== "number" || !Number.isFinite(ms) || ms <= 0) {
    return "";
  }
  const bstMs = ms + 6 * 60 * 60 * 1000;
  const d = new Date(bstMs);
  const year = d.getUTCFullYear();
  const month = String(d.getUTCMonth() + 1).padStart(2, "0");
  const day = String(d.getUTCDate()).padStart(2, "0");
  let hours = d.getUTCHours();
  const minutes = String(d.getUTCMinutes()).padStart(2, "0");
  const ampm = hours >= 12 ? "PM" : "AM";
  hours = hours % 12 || 12;
  return `${year}-${month}-${day} ${String(hours).padStart(2, "0")}:${minutes} ${ampm} BST`;
}

function normalizeEntityType(entityType, content) {
  const upper = String(entityType || "").trim().toUpperCase();
  if (ENTITY_TYPES.has(upper)) return upper;
  const contentType = String(content?.contentType || "").trim().toUpperCase();
  if (contentType === "SERIES" || contentType === "DRAMA") return "SERIES";
  return "MOVIE";
}

function buildPostRecordId({ entityType, contentId, seasonId, episodeId }) {
  const cleanType = normalizeEntityType(entityType);
  const cleanContentId = String(contentId || "").trim();
  if (cleanType === "SEASON" && seasonId) {
    return `SEASON_${cleanContentId}_${String(seasonId).trim()}`;
  }
  if (cleanType === "EPISODE" && episodeId) {
    return `EPISODE_${cleanContentId}_${String(episodeId).trim()}`;
  }
  return `${cleanType}_${cleanContentId}`;
}

function mergeSettings(rawSettings) {
  const merged = { ...DEFAULT_SETTINGS };
  if (!rawSettings || typeof rawSettings !== "object") {
    return merged;
  }
  for (const key of Object.keys(DEFAULT_SETTINGS)) {
    if (rawSettings[key] !== undefined && rawSettings[key] !== null) {
      merged[key] = rawSettings[key];
    }
  }
  if (!UNPUBLISH_POLICIES.has(merged.unpublishPolicy)) {
    merged.unpublishPolicy = DEFAULT_SETTINGS.unpublishPolicy;
  }
  if (!EDIT_FALLBACK_POLICIES.has(merged.editFallbackPolicy)) {
    merged.editFallbackPolicy = DEFAULT_SETTINGS.editFallbackPolicy;
  }
  if (!String(merged.channelUsername || "").trim()) {
    merged.channelUsername = OFFICIAL_CHANNEL_USERNAME;
  }
  if (!String(merged.channelUrl || "").trim()) {
    merged.channelUrl = OFFICIAL_CHANNEL_URL;
  }
  if (!String(merged.communityUrl || "").trim()) {
    merged.communityUrl = OFFICIAL_COMMUNITY_URL;
  }
  return merged;
}

function expandUrlTemplate(template, vars) {
  const raw = String(template || "").trim();
  if (!raw) return "";
  const replaced = raw
    .replace(/\{\{CONTENT_ID\}\}/g, encodeURIComponent(vars.contentId || ""))
    .replace(/\{\{SEASON_ID\}\}/g, encodeURIComponent(vars.seasonId || ""))
    .replace(/\{\{EPISODE_ID\}\}/g, encodeURIComponent(vars.episodeId || ""))
    .replace(/\{\{ENTITY_TYPE\}\}/g, encodeURIComponent(vars.entityType || ""));
  return isValidHttpUrl(replaced) ? replaced : "";
}

function buildMetaLines({ entityType, content, season, episode }) {
  const lines = [];
  const c = content || {};

  if (Array.isArray(c.genres) && c.genres.length > 0) {
    const cleanGenres = c.genres.map((g) => String(g || "").trim()).filter(Boolean);
    if (cleanGenres.length > 0) {
      lines.push(`🎭 <b>Genre:</b> ${escapeHtml(cleanGenres.join(", "))}`);
    }
  }

  if (Array.isArray(c.languages) && c.languages.length > 0) {
    const cleanLangs = c.languages.map((l) => String(l || "").trim()).filter(Boolean);
    if (cleanLangs.length > 0) {
      lines.push(`🌐 <b>Language:</b> ${escapeHtml(cleanLangs.join(", "))}`);
    }
  }

  if (typeof c.releaseYear === "number" && c.releaseYear > 1900) {
    lines.push(`📅 <b>Release Year:</b> ${c.releaseYear}`);
  }

  if (entityType === "SERIES") {
    if (typeof c.seasonsCount === "number" && c.seasonsCount > 0) {
      lines.push(`📚 <b>Seasons:</b> ${c.seasonsCount}`);
    }
    if (typeof c.episodesCount === "number" && c.episodesCount > 0) {
      lines.push(`🎞️ <b>Episodes:</b> ${c.episodesCount}`);
    }
  }

  if (entityType === "SEASON" && season) {
    if (typeof season.seasonNumber === "number" && season.seasonNumber > 0) {
      lines.push(`🗂️ <b>Season:</b> Season ${season.seasonNumber}`);
    }
  }

  if (entityType === "EPISODE" && episode) {
    const durationMin =
      typeof episode.durationMinutes === "number" && episode.durationMinutes > 0
        ? episode.durationMinutes
        : null;
    if (durationMin) {
      lines.push(`⏱️ <b>Runtime:</b> ${durationMin} min`);
    }
    if (typeof episode.releaseDate === "string" && episode.releaseDate.trim()) {
      lines.push(`📅 <b>Released:</b> ${escapeHtml(episode.releaseDate.trim())}`);
    }
  } else if (typeof c.durationMinutes === "number" && c.durationMinutes > 0) {
    lines.push(`⏱️ <b>Runtime:</b> ${c.durationMinutes} min`);
  }

  if (typeof c.quality === "string" && c.quality.trim()) {
    lines.push(`✨ <b>Quality:</b> ${escapeHtml(c.quality.trim())}`);
  }

  if (typeof c.maturityRating === "string" && c.maturityRating.trim()) {
    lines.push(`🔞 <b>Rating:</b> ${escapeHtml(c.maturityRating.trim())}`);
  }

  return lines.join("\n");
}

function selectTemplate(entityType, settings) {
  switch (entityType) {
    case "SERIES":
      return settings.seriesTemplate || DEFAULT_SETTINGS.seriesTemplate;
    case "SEASON":
      return settings.seasonTemplate || DEFAULT_SETTINGS.seasonTemplate;
    case "EPISODE":
      return settings.episodeTemplate || DEFAULT_SETTINGS.episodeTemplate;
    case "MOVIE":
    default:
      return settings.movieTemplate || DEFAULT_SETTINGS.movieTemplate;
  }
}

function renderTelegramPost({
  entityType,
  content,
  season = null,
  episode = null,
  settings: rawSettings = null,
  unavailableNotice = false,
}) {
  const settings = mergeSettings(rawSettings);
  const normalizedType = normalizeEntityType(entityType, content);
  const c = content || {};

  const seriesTitle = String(c.title || "").trim();
  const seasonNum =
    season && typeof season.seasonNumber === "number" && season.seasonNumber > 0
      ? `Season ${season.seasonNumber}`
      : "";
  const seasonTitle = String(season?.title || seasonNum || "").trim();
  const epNum =
    episode && typeof episode.episodeNumber === "number" && episode.episodeNumber > 0
      ? `Episode ${episode.episodeNumber}`
      : "";
  const epTitlePart = String(episode?.title || "").trim();
  const episodeLabel = [epNum, epTitlePart].filter(Boolean).join(" — ");

  const displayTitle =
    normalizedType === "EPISODE"
      ? [seriesTitle, episodeLabel].filter(Boolean).join(" • ") || epTitlePart || seriesTitle || "Untitled Episode"
      : normalizedType === "SEASON"
        ? [seriesTitle, seasonTitle].filter(Boolean).join(" — ") || seasonTitle || seriesTitle || "Untitled Season"
        : seriesTitle || "Untitled";

  const badge =
    normalizedType === "MOVIE"
      ? "Movie"
      : normalizedType === "SERIES"
        ? String(c.contentType || "").toUpperCase() === "DRAMA"
          ? "Drama Series"
          : "Web Series"
        : normalizedType === "SEASON"
          ? "New Season"
          : "New Episode";

  const rawDescription =
    normalizedType === "EPISODE" && typeof episode?.description === "string" && episode.description.trim()
      ? episode.description.trim()
      : typeof c.synopsis === "string" && c.synopsis.trim()
        ? c.synopsis.trim()
        : "";

  const metaLines = buildMetaLines({
    entityType: normalizedType,
    content: c,
    season,
    episode,
  });

  // Choose poster URL without guessing
  let candidatePoster = "";
  if (settings.includePoster) {
    if (normalizedType === "EPISODE") {
      candidatePoster = episode?.thumbnailUrl || c.posterUrl || c.bannerUrl || "";
    } else {
      candidatePoster = c.posterUrl || c.bannerUrl || "";
    }
  }
  const posterUrl = isValidHttpUrl(candidatePoster) ? candidatePoster.trim() : "";
  const mediaType = posterUrl ? "PHOTO" : "TEXT";
  const maxLen = mediaType === "PHOTO" ? 1024 : 4096;

  const template = selectTemplate(normalizedType, settings);
  const assembleCaption = (descText) => {
    const noticeBlock = unavailableNotice
      ? "⚠️ <b>Notice:</b> <i>This title is currently unavailable on GUDDI.</i>\n\n"
      : "";
    const formattedDesc = descText ? `📝 ${escapeHtml(descText)}` : "";
    const rendered = template
      .replace(/\{\{HEADER\}\}/g, String(settings.brandHeader || "").trim())
      .replace(/\{\{TITLE\}\}/g, escapeHtml(displayTitle))
      .replace(/\{\{SERIES_TITLE\}\}/g, escapeHtml(seriesTitle))
      .replace(/\{\{SEASON_TITLE\}\}/g, escapeHtml(seasonTitle))
      .replace(/\{\{EPISODE_LABEL\}\}/g, escapeHtml(episodeLabel))
      .replace(/\{\{BADGE\}\}/g, escapeHtml(badge))
      .replace(/\{\{META_LINES\}\}/g, metaLines)
      .replace(/\{\{DESCRIPTION\}\}/g, formattedDesc)
      .replace(/\{\{FOOTER\}\}/g, String(settings.brandFooter || "").trim());

    const collapsed = rendered
      .replace(/\n{3,}/g, "\n\n")
      .trim();

    return `${noticeBlock}${collapsed}`.trim();
  };

  let descriptionToUse = rawDescription;
  let captionText = assembleCaption(descriptionToUse);
  if (captionText.length > maxLen && descriptionToUse.length > 0) {
    const excess = captionText.length - maxLen;
    const targetLen = Math.max(0, descriptionToUse.length - excess - 4);
    descriptionToUse = targetLen > 12 ? `${descriptionToUse.slice(0, targetLen).trim()}...` : "";
    captionText = assembleCaption(descriptionToUse);
  }
  if (captionText.length > maxLen) {
    captionText = captionText.slice(0, maxLen - 3).trimEnd() + "...";
  }

  // Inline keyboard buttons (omit any link that is not configured/valid HTTP(S))
  const inlineKeyboardRows = [];
  if (settings.includeInlineButtons) {
    const vars = {
      contentId: String(c.contentId || ""),
      seasonId: String(season?.seasonId || ""),
      episodeId: String(episode?.episodeId || ""),
      entityType: normalizedType,
    };

    const row1 = [];
    const watchUrl = expandUrlTemplate(settings.watchUrlTemplate, vars);
    if (watchUrl && String(settings.watchButtonLabel || "").trim()) {
      row1.push({ text: String(settings.watchButtonLabel).trim(), url: watchUrl });
    }
    const detailsUrl = expandUrlTemplate(settings.detailsUrlTemplate, vars);
    if (detailsUrl && String(settings.detailsButtonLabel || "").trim()) {
      row1.push({ text: String(settings.detailsButtonLabel).trim(), url: detailsUrl });
    }
    if (row1.length > 0) {
      inlineKeyboardRows.push(row1);
    }

    const row2 = [];
    const appUrl = expandUrlTemplate(settings.openAppUrl, vars);
    if (appUrl && String(settings.appButtonLabel || "").trim()) {
      row2.push({ text: String(settings.appButtonLabel).trim(), url: appUrl });
    }
    const commUrl = isValidHttpUrl(settings.communityUrl) ? settings.communityUrl.trim() : "";
    if (commUrl && String(settings.communityButtonLabel || "").trim()) {
      row2.push({ text: String(settings.communityButtonLabel).trim(), url: commUrl });
    }
    if (row2.length > 0) {
      inlineKeyboardRows.push(row2);
    }
  }

  const replyMarkup = inlineKeyboardRows.length > 0 ? { inline_keyboard: inlineKeyboardRows } : null;

  const captionHash = crypto
    .createHash("sha256")
    .update(
      JSON.stringify({
        captionText,
        posterUrl,
        mediaType,
        replyMarkup,
        unavailableNotice: Boolean(unavailableNotice),
      })
    )
    .digest("hex");

  return {
    entityType: normalizedType,
    title: displayTitle,
    captionText,
    captionHash,
    posterUrl,
    mediaType,
    replyMarkup,
    inlineButtonsJson: replyMarkup ? JSON.stringify(replyMarkup) : "",
    parseMode: "HTML",
  };
}

module.exports = {
  OFFICIAL_CHANNEL_USERNAME,
  OFFICIAL_CHANNEL_URL,
  OFFICIAL_COMMUNITY_URL,
  DEFAULT_SETTINGS,
  escapeHtml,
  isValidHttpUrl,
  formatBstTimestamp,
  normalizeEntityType,
  buildPostRecordId,
  mergeSettings,
  renderTelegramPost,
};
