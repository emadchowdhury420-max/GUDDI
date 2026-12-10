const {
  OFFICIAL_CHANNEL_USERNAME,
  DEFAULT_SETTINGS,
  buildPostRecordId,
  mergeSettings,
  renderTelegramPost,
  normalizeEntityType,
} = require("./telegramTemplates");

const TELEGRAM_API_BASE = "https://api.telegram.org";
const BACKOFF_SCHEDULE_MS = [30_000, 120_000, 600_000, 1_800_000, 3_600_000];

function redactBotToken(input, botToken = "") {
  let out = String(input == null ? "" : input);
  if (botToken) {
    out = out.split(botToken).join("[REDACTED_BOT_TOKEN]");
  }
  out = out.replace(/\b\d{6,}:[A-Za-z0-9_-]{20,}\b/g, "[REDACTED_BOT_TOKEN]");
  return out;
}

class TelegramApiError extends Error {
  constructor(message, { statusCode = 500, retryAfterSec = null, notModified = false, notFound = false, mediaFetchFailed = false } = {}) {
    super(redactBotToken(message));
    this.name = "TelegramApiError";
    this.statusCode = statusCode;
    this.retryAfterSec = retryAfterSec;
    this.notModified = notModified;
    this.notFound = notFound;
    this.mediaFetchFailed = mediaFetchFailed;
  }
}

function createTelegramBotClient({ fetchImpl = globalThis.fetch, botToken }) {
  if (typeof fetchImpl !== "function") {
    throw new Error("Global fetch implementation is unavailable.");
  }

  async function callApi(method, body) {
    const cleanToken = String(botToken || "").trim();
    if (!cleanToken) {
      throw new TelegramApiError("TELEGRAM_BOT_TOKEN secret is not configured on backend.", {
        statusCode: 503,
      });
    }
    const url = `${TELEGRAM_API_BASE}/bot${cleanToken}/${method}`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 15_000);
    try {
      const res = await fetchImpl(url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body || {}),
        signal: controller.signal,
      });
      const json = await res.json().catch(() => ({}));
      if (!res.ok || json.ok === false) {
        const desc = redactBotToken(json.description || `HTTP ${res.status} ${res.statusText}`, cleanToken);
        const lower = desc.toLowerCase();
        const retryAfterSec =
          typeof json.parameters?.retry_after === "number" ? json.parameters.retry_after : null;
        throw new TelegramApiError(`Telegram ${method} error: ${desc}`, {
          statusCode: json.error_code || res.status || 500,
          retryAfterSec,
          notModified: lower.includes("message is not modified"),
          notFound:
            lower.includes("message to edit not found") ||
            lower.includes("message to delete not found") ||
            lower.includes("message identifier is not specified"),
          mediaFetchFailed:
            lower.includes("wrong file identifier") ||
            lower.includes("failed to get http url content") ||
            lower.includes("wrong type of the web page content"),
        });
      }
      return json.result;
    } catch (err) {
      if (err instanceof TelegramApiError) {
        throw err;
      }
      const msg = redactBotToken(err?.message || err, cleanToken);
      throw new TelegramApiError(`Telegram network failure on ${method}: ${msg}`, {
        statusCode: 502,
      });
    } finally {
      clearTimeout(timer);
    }
  }

  return {
    getMe: () => callApi("getMe", {}),
    getChat: (chatId) => callApi("getChat", { chat_id: chatId }),
    getChatMember: (chatId, userId) => callApi("getChatMember", { chat_id: chatId, user_id: userId }),
    sendMessage: ({ chatId, text, parseMode = "HTML", replyMarkup = null }) => {
      const payload = { chat_id: chatId, text, parse_mode: parseMode };
      if (replyMarkup) payload.reply_markup = replyMarkup;
      return callApi("sendMessage", payload);
    },
    sendPhoto: ({ chatId, photo, caption, parseMode = "HTML", replyMarkup = null }) => {
      const payload = { chat_id: chatId, photo, caption, parse_mode: parseMode };
      if (replyMarkup) payload.reply_markup = replyMarkup;
      return callApi("sendPhoto", payload);
    },
    editMessageText: ({ chatId, messageId, text, parseMode = "HTML", replyMarkup = null }) => {
      const payload = { chat_id: chatId, message_id: messageId, text, parse_mode: parseMode };
      if (replyMarkup) payload.reply_markup = replyMarkup;
      return callApi("editMessageText", payload);
    },
    editMessageCaption: ({ chatId, messageId, caption, parseMode = "HTML", replyMarkup = null }) => {
      const payload = { chat_id: chatId, message_id: messageId, caption, parse_mode: parseMode };
      if (replyMarkup) payload.reply_markup = replyMarkup;
      return callApi("editMessageCaption", payload);
    },
    editMessageMedia: ({ chatId, messageId, photo, caption, parseMode = "HTML", replyMarkup = null }) => {
      const payload = {
        chat_id: chatId,
        message_id: messageId,
        media: {
          type: "photo",
          media: photo,
          caption,
          parse_mode: parseMode,
        },
      };
      if (replyMarkup) payload.reply_markup = replyMarkup;
      return callApi("editMessageMedia", payload);
    },
    deleteMessage: ({ chatId, messageId }) =>
      callApi("deleteMessage", { chat_id: chatId, message_id: messageId }),
  };
}

class TelegramService {
  constructor({ db, botClient, serverTimestampFn, nowFn = () => Date.now() }) {
    this.db = db;
    this.botClient = botClient;
    this.serverTimestampFn = serverTimestampFn;
    this.nowFn = nowFn;
  }

  async loadSettings() {
    const snap = await this.db.collection("telegram_settings").doc("global_config").get();
    return mergeSettings(snap.exists ? snap.data() : null);
  }

  async writeAuditLog(adminId, adminEmail, action, details) {
    const ref = this.db.collection("audit_logs").doc();
    await ref.set({
      logId: ref.id,
      adminId: adminId || "system_telegram",
      adminEmail: adminEmail || "system@guddi.app",
      action,
      details: redactBotToken(details).slice(0, 1900),
      createdAt: this.serverTimestampFn(),
    });
  }

  async writePublishLog(entry) {
    const ref = this.db.collection("telegram_publish_logs").doc();
    await ref.set({
      logId: ref.id,
      postRecordId: entry.postRecordId,
      contentId: entry.contentId,
      entityType: entry.entityType,
      title: String(entry.title || "").slice(0, 200),
      actionType: entry.actionType,
      status: entry.status,
      telegramChatId: entry.telegramChatId || OFFICIAL_CHANNEL_USERNAME,
      telegramMessageId: typeof entry.telegramMessageId === "number" ? entry.telegramMessageId : null,
      attemptNumber: typeof entry.attemptNumber === "number" ? entry.attemptNumber : 1,
      errorMessage: entry.errorMessage ? redactBotToken(entry.errorMessage).slice(0, 950) : null,
      details: entry.details ? redactBotToken(entry.details).slice(0, 1900) : null,
      actorEmail: entry.actorEmail || "system",
      createdAt: this.serverTimestampFn(),
    });
  }

  async refreshAnalytics({ lastSuccessTitle = null, lastErrorSummary = null, success = null } = {}) {
    const [postsSnap, queueSnap, analyticsSnap] = await Promise.all([
      this.db.collection("telegram_posts").get(),
      this.db.collection("telegram_queue").get(),
      this.db.collection("telegram_analytics").doc("summary").get(),
    ]);

    const posts = postsSnap.docs.map((d) => d.data() || {});
    const queue = queueSnap.docs.map((d) => d.data() || {});

    const totalPublished = posts.filter((p) =>
      ["PUBLISHED", "UPDATED", "UNAVAILABLE_MARKED"].includes(p.publishingStatus)
    ).length;
    const totalUpdated = posts.filter((p) => p.publishingStatus === "UPDATED").length;
    const pendingCount = queue.filter((q) => ["PENDING", "PUBLISHING"].includes(q.status)).length;
    const scheduledCount = queue.filter((q) => q.status === "SCHEDULED").length;
    const failedCount = queue.filter((q) => q.status === "FAILED").length;
    const cancelledCount = queue.filter((q) => q.status === "CANCELLED").length;

    const existing = analyticsSnap.exists ? analyticsSnap.data() : {};
    const now = this.serverTimestampFn();
    const payload = {
      summaryId: "summary",
      totalPublished,
      totalUpdated,
      pendingCount,
      scheduledCount,
      failedCount,
      cancelledCount,
      lastSuccessfulPublish: success === true ? now : existing.lastSuccessfulPublish || null,
      lastFailedPublish: success === false ? now : existing.lastFailedPublish || null,
      lastPublishedTitle: lastSuccessTitle || existing.lastPublishedTitle || "",
      lastErrorSummary: lastErrorSummary
        ? redactBotToken(lastErrorSummary).slice(0, 480)
        : existing.lastErrorSummary || "",
      createdAt: analyticsSnap.exists && existing.createdAt ? existing.createdAt : now,
      updatedAt: now,
    };
    await this.db.collection("telegram_analytics").doc("summary").set(payload, { merge: true });
    return payload;
  }

  async testConnection({ adminId = "owner", actorEmail = "owner", botTokenConfigured = true } = {}) {
    const settings = await this.loadSettings();
    const cfgRef = this.db.collection("telegram_settings").doc("global_config");
    const cfgSnap = await cfgRef.get();
    const now = this.serverTimestampFn();

    if (!botTokenConfigured) {
      const msg = "TELEGRAM_BOT_TOKEN secret is not configured in Firebase Functions Secrets.";
      await cfgRef.set(
        {
          ...settings,
          lastConnectionStatus: "TOKEN_MISSING",
          lastConnectionBotUsername: "",
          lastConnectionMessage: msg,
          lastConnectionCheckedAt: now,
          updatedBy: actorEmail,
          createdAt: cfgSnap.exists && cfgSnap.data()?.createdAt ? cfgSnap.data().createdAt : now,
          updatedAt: now,
        },
        { merge: true }
      );
      return { ok: false, status: "TOKEN_MISSING", message: msg };
    }

    try {
      const me = await this.botClient.getMe();
      const chat = await this.botClient.getChat(settings.channelUsername);
      const member = await this.botClient.getChatMember(settings.channelUsername, me.id);
      const isAdmin = ["administrator", "creator"].includes(member?.status);
      const status = isAdmin ? "CONNECTED" : "BOT_NOT_ADMIN";
      const message = isAdmin
        ? `Connected as @${me.username} to ${chat?.title || settings.channelUsername} (${member.status}).`
        : `Bot @${me.username} found ${settings.channelUsername}, but status is '${member?.status}'. Promote bot to channel Administrator with post/edit rights.`;

      await cfgRef.set(
        {
          ...settings,
          lastConnectionStatus: status,
          lastConnectionBotUsername: me.username ? `@${me.username}` : "",
          lastConnectionMessage: message,
          lastConnectionCheckedAt: now,
          updatedBy: actorEmail,
          createdAt: cfgSnap.exists && cfgSnap.data()?.createdAt ? cfgSnap.data().createdAt : now,
          updatedAt: now,
        },
        { merge: true }
      );
      await this.writeAuditLog(adminId, actorEmail, "TELEGRAM_TEST_CONNECTION", message);
      return {
        ok: isAdmin,
        status,
        botUsername: me.username ? `@${me.username}` : "",
        channelTitle: chat?.title || settings.channelUsername,
        memberStatus: member?.status || "",
        message,
      };
    } catch (err) {
      const safeErr = redactBotToken(err?.message || err);
      await cfgRef.set(
        {
          ...settings,
          lastConnectionStatus: "ERROR",
          lastConnectionMessage: safeErr.slice(0, 480),
          lastConnectionCheckedAt: now,
          updatedBy: actorEmail,
          createdAt: cfgSnap.exists && cfgSnap.data()?.createdAt ? cfgSnap.data().createdAt : now,
          updatedAt: now,
        },
        { merge: true }
      );
      return { ok: false, status: "ERROR", message: safeErr };
    }
  }

  async loadCatalogBundle({ entityType, contentId, seasonId = "", episodeId = "" }) {
    const contentSnap = await this.db.collection("content").doc(contentId).get();
    const content = contentSnap.exists ? { contentId: contentSnap.id, ...contentSnap.data() } : null;

    let season = null;
    if (seasonId) {
      const seasonSnap = await this.db.collection("seasons").doc(seasonId).get();
      if (seasonSnap.exists) {
        season = { seasonId: seasonSnap.id, ...seasonSnap.data() };
      }
    }

    let episode = null;
    if (episodeId) {
      const epSnap = await this.db.collection("episodes").doc(episodeId).get();
      if (epSnap.exists) {
        episode = { episodeId: epSnap.id, ...epSnap.data() };
        if (!season && episode.seasonId) {
          const sSnap = await this.db.collection("seasons").doc(episode.seasonId).get();
          if (sSnap.exists) {
            season = { seasonId: sSnap.id, ...sSnap.data() };
          }
        }
      }
    }

    return {
      entityType: normalizeEntityType(entityType, content),
      content,
      season,
      episode,
    };
  }

  async enqueuePublishEvent({
    entityType,
    contentId,
    seasonId = "",
    episodeId = "",
    title = "",
    actionType = "MANUAL_PUBLISH",
    scheduledAtMs = null,
    actorEmail = "system",
    idempotencyKey = null,
    maxRetries = 5,
  }) {
    const postRecordId = buildPostRecordId({ entityType, contentId, seasonId, episodeId });
    const nowMs = this.nowFn();
    const isScheduled =
      typeof scheduledAtMs === "number" && Number.isFinite(scheduledAtMs) && scheduledAtMs > nowMs + 1000;
    const status = isScheduled ? "SCHEDULED" : "PENDING";
    const resolvedAction = isScheduled && actionType === "MANUAL_PUBLISH" ? "SCHEDULED_PUBLISH" : actionType;
    const resolvedKey =
      idempotencyKey || `${resolvedAction}_${postRecordId}_${isScheduled ? scheduledAtMs : "active"}`;

    // Prevent duplicate active queue events for the same idempotencyKey
    const existingSnap = await this.db
      .collection("telegram_queue")
      .where("idempotencyKey", "==", resolvedKey)
      .get();

    const activeDup = existingSnap.docs.find((d) => {
      const st = d.data()?.status;
      return st === "PENDING" || st === "SCHEDULED" || st === "PUBLISHING";
    });
    if (activeDup) {
      return { deduplicated: true, eventId: activeDup.id, postRecordId, status: activeDup.data().status };
    }

    const settings = await this.loadSettings();
    const now = this.serverTimestampFn();
    const eventRef = this.db.collection("telegram_queue").doc();
    const cleanTitle = String(title || contentId).trim() || contentId;

    await eventRef.set({
      eventId: eventRef.id,
      idempotencyKey: resolvedKey,
      postRecordId,
      contentId,
      seasonId: seasonId || null,
      episodeId: episodeId || null,
      entityType: normalizeEntityType(entityType),
      title: cleanTitle.slice(0, 200),
      actionType: resolvedAction,
      status,
      scheduledAtMs: isScheduled ? scheduledAtMs : null,
      nextAttemptAtMs: isScheduled ? scheduledAtMs : nowMs,
      retryCount: 0,
      maxRetries,
      lastError: null,
      createdBy: actorEmail,
      lockedAt: null,
      completedAt: null,
      createdAt: now,
      updatedAt: now,
    });

    const postRef = this.db.collection("telegram_posts").doc(postRecordId);
    const postSnap = await postRef.get();
    if (!postSnap.exists) {
      await postRef.set({
        postRecordId,
        contentId,
        seasonId: seasonId || null,
        episodeId: episodeId || null,
        entityType: normalizeEntityType(entityType),
        title: cleanTitle.slice(0, 200),
        telegramChatId: settings.channelUsername,
        telegramMessageId: null,
        publishingStatus: status,
        retryCount: 0,
        scheduledAtMs: isScheduled ? scheduledAtMs : null,
        lastActionBy: actorEmail,
        createdAt: now,
        updatedAt: now,
      });
    } else if (isScheduled || !postSnap.data()?.telegramMessageId) {
      await postRef.update({
        publishingStatus: status,
        scheduledAtMs: isScheduled ? scheduledAtMs : null,
        lastActionBy: actorEmail,
        updatedAt: now,
      });
    }

    await this.writePublishLog({
      postRecordId,
      contentId,
      entityType: normalizeEntityType(entityType),
      title: cleanTitle,
      actionType: resolvedAction,
      status,
      telegramChatId: settings.channelUsername,
      attemptNumber: 0,
      details: isScheduled ? `Scheduled for ${scheduledAtMs}` : "Queued for immediate processing",
      actorEmail,
    });
    await this.refreshAnalytics();

    return { deduplicated: false, eventId: eventRef.id, postRecordId, status };
  }

  async cancelScheduledEvent({ eventId, adminId = "owner", actorEmail = "owner" }) {
    const ref = this.db.collection("telegram_queue").doc(eventId);
    const snap = await ref.get();
    if (!snap.exists) {
      throw new Error(`Queue event ${eventId} not found.`);
    }
    const item = snap.data();
    if (!["PENDING", "SCHEDULED"].includes(item.status)) {
      throw new Error(`Cannot cancel event in status '${item.status}'.`);
    }
    const now = this.serverTimestampFn();
    await ref.update({
      status: "CANCELLED",
      completedAt: now,
      updatedAt: now,
    });
    const postRef = this.db.collection("telegram_posts").doc(item.postRecordId);
    const postSnap = await postRef.get();
    if (postSnap.exists && !postSnap.data()?.telegramMessageId) {
      await postRef.update({
        publishingStatus: "CANCELLED",
        lastActionBy: actorEmail,
        updatedAt: now,
      });
    }
    await this.writePublishLog({
      postRecordId: item.postRecordId,
      contentId: item.contentId,
      entityType: item.entityType,
      title: item.title,
      actionType: item.actionType,
      status: "CANCELLED",
      attemptNumber: item.retryCount || 0,
      details: "Cancelled by Owner before execution.",
      actorEmail,
    });
    await this.writeAuditLog(adminId, actorEmail, "TELEGRAM_CANCEL_SCHEDULE", `Cancelled ${eventId}`);
    await this.refreshAnalytics();
    return { ok: true, eventId, status: "CANCELLED" };
  }

  async rescheduleEvent({ eventId, scheduledAtMs, adminId = "owner", actorEmail = "owner" }) {
    if (typeof scheduledAtMs !== "number" || !Number.isFinite(scheduledAtMs)) {
      throw new Error("Valid scheduledAtMs timestamp is required.");
    }
    const ref = this.db.collection("telegram_queue").doc(eventId);
    const snap = await ref.get();
    if (!snap.exists) {
      throw new Error(`Queue event ${eventId} not found.`);
    }
    const item = snap.data();
    if (!["SCHEDULED", "PENDING", "FAILED"].includes(item.status)) {
      throw new Error(`Cannot reschedule event in status '${item.status}'.`);
    }
    const now = this.serverTimestampFn();
    await ref.update({
      actionType: "SCHEDULED_PUBLISH",
      status: "SCHEDULED",
      scheduledAtMs,
      nextAttemptAtMs: scheduledAtMs,
      lastError: null,
      updatedAt: now,
    });
    const postRef = this.db.collection("telegram_posts").doc(item.postRecordId);
    const postSnap = await postRef.get();
    if (postSnap.exists && !postSnap.data()?.telegramMessageId) {
      await postRef.update({
        publishingStatus: "SCHEDULED",
        scheduledAtMs,
        lastActionBy: actorEmail,
        updatedAt: now,
      });
    }
    await this.writePublishLog({
      postRecordId: item.postRecordId,
      contentId: item.contentId,
      entityType: item.entityType,
      title: item.title,
      actionType: "SCHEDULED_PUBLISH",
      status: "SCHEDULED",
      attemptNumber: item.retryCount || 0,
      details: `Rescheduled to ${scheduledAtMs}`,
      actorEmail,
    });
    await this.writeAuditLog(adminId, actorEmail, "TELEGRAM_RESCHEDULE", `Rescheduled ${eventId} to ${scheduledAtMs}`);
    await this.refreshAnalytics();
    return { ok: true, eventId, status: "SCHEDULED", scheduledAtMs };
  }

  async retryEvent({ eventId, actorEmail = "owner" }) {
    const ref = this.db.collection("telegram_queue").doc(eventId);
    const snap = await ref.get();
    if (!snap.exists) {
      throw new Error(`Queue event ${eventId} not found.`);
    }
    const item = snap.data();
    const nowMs = this.nowFn();
    const now = this.serverTimestampFn();
    await ref.update({
      status: "PENDING",
      nextAttemptAtMs: nowMs,
      lastError: null,
      updatedAt: now,
    });
    await this.writePublishLog({
      postRecordId: item.postRecordId,
      contentId: item.contentId,
      entityType: item.entityType,
      title: item.title,
      actionType: item.actionType,
      status: "PENDING",
      attemptNumber: item.retryCount || 0,
      details: "Manual retry queued by Owner.",
      actorEmail,
    });
    return this.processEvent(eventId, { actorEmail });
  }

  async sendFreshTelegramPost(chatId, rendered) {
    if (rendered.mediaType === "PHOTO" && rendered.posterUrl) {
      try {
        const res = await this.botClient.sendPhoto({
          chatId,
          photo: rendered.posterUrl,
          caption: rendered.captionText,
          parseMode: rendered.parseMode,
          replyMarkup: rendered.replyMarkup,
        });
        return { messageId: res.message_id, actualMediaType: "PHOTO" };
      } catch (err) {
        if (err instanceof TelegramApiError && err.mediaFetchFailed) {
          // Graceful fallback to text post if external image host blocks Telegram fetch
          const fallbackRendered = { ...rendered, mediaType: "TEXT", posterUrl: "" };
          const textRes = await this.botClient.sendMessage({
            chatId,
            text: fallbackRendered.captionText,
            parseMode: fallbackRendered.parseMode,
            replyMarkup: fallbackRendered.replyMarkup,
          });
          return { messageId: textRes.message_id, actualMediaType: "TEXT", fallbackUsed: true };
        }
        throw err;
      }
    }
    const res = await this.botClient.sendMessage({
      chatId,
      text: rendered.captionText,
      parseMode: rendered.parseMode,
      replyMarkup: rendered.replyMarkup,
    });
    return { messageId: res.message_id, actualMediaType: "TEXT" };
  }

  async editExistingTelegramPost(existingPost, rendered, settings) {
    const chatId = existingPost.telegramChatId || settings.channelUsername;
    const messageId = existingPost.telegramMessageId;

    const tryEdit = async () => {
      const oldMediaType = existingPost.mediaType || (existingPost.posterUrl ? "PHOTO" : "TEXT");
      if (oldMediaType === "PHOTO" && rendered.mediaType === "PHOTO") {
        if ((existingPost.posterUrl || "") !== (rendered.posterUrl || "")) {
          await this.botClient.editMessageMedia({
            chatId,
            messageId,
            photo: rendered.posterUrl,
            caption: rendered.captionText,
            parseMode: rendered.parseMode,
            replyMarkup: rendered.replyMarkup,
          });
          return { messageId, actualMediaType: "PHOTO", edited: true };
        }
        await this.botClient.editMessageCaption({
          chatId,
          messageId,
          caption: rendered.captionText,
          parseMode: rendered.parseMode,
          replyMarkup: rendered.replyMarkup,
        });
        return { messageId, actualMediaType: "PHOTO", edited: true };
      }
      if (oldMediaType === "PHOTO" && rendered.mediaType === "TEXT") {
        await this.botClient.editMessageCaption({
          chatId,
          messageId,
          caption: rendered.captionText,
          parseMode: rendered.parseMode,
          replyMarkup: rendered.replyMarkup,
        });
        return { messageId, actualMediaType: "PHOTO", edited: true };
      }
      // Existing message is TEXT
      await this.botClient.editMessageText({
        chatId,
        messageId,
        text: rendered.captionText,
        parseMode: rendered.parseMode,
        replyMarkup: rendered.replyMarkup,
      });
      return { messageId, actualMediaType: "TEXT", edited: true };
    };

    try {
      return await tryEdit();
    } catch (err) {
      if (err instanceof TelegramApiError && err.notModified) {
        return { messageId, actualMediaType: existingPost.mediaType || rendered.mediaType, skippedNotModified: true };
      }
      if (err instanceof TelegramApiError && err.notFound) {
        if (settings.editFallbackPolicy === "RESEND_IF_EDIT_FAILS") {
          const fresh = await this.sendFreshTelegramPost(chatId, rendered);
          return { ...fresh, resentAfterNotFound: true };
        }
        throw new TelegramApiError(
          "Original Telegram post no longer exists in channel; duplicate resend blocked by policy (FAIL_WITHOUT_DUPLICATE).",
          { statusCode: 404, notFound: true }
        );
      }
      throw err;
    }
  }

  async processEvent(eventId, { actorEmail = null } = {}) {
    const queueRef = this.db.collection("telegram_queue").doc(eventId);
    const now = this.serverTimestampFn();

    // Transactional lock prevents concurrent workers or double clicks from double-posting
    const lockedItem = await this.db.runTransaction(async (tx) => {
      const snap = await tx.get(queueRef);
      if (!snap.exists) return null;
      const data = snap.data();
      if (!["PENDING", "SCHEDULED"].includes(data.status)) {
        return null;
      }
      tx.update(queueRef, {
        status: "PUBLISHING",
        lockedAt: now,
        updatedAt: now,
      });
      return data;
    });

    if (!lockedItem) {
      return { skipped: true, eventId };
    }

    const effectiveActor = actorEmail || lockedItem.createdBy || "system";
    const settings = await this.loadSettings();
    const postRef = this.db.collection("telegram_posts").doc(lockedItem.postRecordId);
    const postSnap = await postRef.get();
    const existingPost = postSnap.exists ? postSnap.data() : null;
    const chatId = existingPost?.telegramChatId || settings.channelUsername;

    try {
      // 1. Explicit Owner Manual Delete ONLY
      if (lockedItem.actionType === "MANUAL_DELETE") {
        if (existingPost?.telegramMessageId) {
          try {
            await this.botClient.deleteMessage({
              chatId,
              messageId: existingPost.telegramMessageId,
            });
          } catch (err) {
            if (!(err instanceof TelegramApiError && err.notFound)) {
              throw err;
            }
          }
        }
        await postRef.set(
          {
            postRecordId: lockedItem.postRecordId,
            contentId: lockedItem.contentId,
            seasonId: lockedItem.seasonId || null,
            episodeId: lockedItem.episodeId || null,
            entityType: lockedItem.entityType,
            title: lockedItem.title || existingPost?.title || lockedItem.contentId,
            telegramChatId: chatId,
            telegramMessageId: null,
            publishingStatus: "DELETED_MANUALLY",
            lastActionBy: effectiveActor,
            lastUpdatedAt: now,
            createdAt: existingPost?.createdAt || now,
            updatedAt: now,
          },
          { merge: true }
        );
        await queueRef.update({ status: "UPDATED", completedAt: now, updatedAt: now });
        await this.writePublishLog({
          postRecordId: lockedItem.postRecordId,
          contentId: lockedItem.contentId,
          entityType: lockedItem.entityType,
          title: lockedItem.title || "",
          actionType: "MANUAL_DELETE",
          status: "UPDATED",
          telegramChatId: chatId,
          attemptNumber: (lockedItem.retryCount || 0) + 1,
          details: "Telegram post manually removed by Owner.",
          actorEmail: effectiveActor,
        });
        await this.refreshAnalytics();
        return { ok: true, status: "DELETED_MANUALLY", eventId };
      }

      const bundle = await this.loadCatalogBundle(lockedItem);

      // 2. Unpublish / Deleted-in-CMS Policy (NEVER auto-deletes Telegram post!)
      if (lockedItem.actionType === "UNPUBLISH_POLICY") {
        if (settings.unpublishPolicy === "MARK_UNAVAILABLE_NOTICE" && existingPost?.telegramMessageId && bundle.content) {
          const renderedNotice = renderTelegramPost({
            entityType: lockedItem.entityType,
            content: bundle.content,
            season: bundle.season,
            episode: bundle.episode,
            settings,
            unavailableNotice: true,
          });
          await this.editExistingTelegramPost(existingPost, renderedNotice, settings);
          await postRef.set(
            {
              publishingStatus: "UNAVAILABLE_MARKED",
              captionText: renderedNotice.captionText,
              captionHash: renderedNotice.captionHash,
              lastUpdatedAt: now,
              lastActionBy: effectiveActor,
              updatedAt: now,
            },
            { merge: true }
          );
        }
        await queueRef.update({ status: "UPDATED", completedAt: now, updatedAt: now });
        await this.writePublishLog({
          postRecordId: lockedItem.postRecordId,
          contentId: lockedItem.contentId,
          entityType: lockedItem.entityType,
          title: lockedItem.title || existingPost?.title || "",
          actionType: "UNPUBLISH_POLICY",
          status: "UPDATED",
          telegramChatId: chatId,
          telegramMessageId: existingPost?.telegramMessageId || null,
          attemptNumber: (lockedItem.retryCount || 0) + 1,
          details: `Applied unpublish policy '${settings.unpublishPolicy}' without auto-deleting Telegram post.`,
          actorEmail: effectiveActor,
        });
        await this.refreshAnalytics();
        return { ok: true, policy: settings.unpublishPolicy, eventId };
      }

      // 3. Normal Publish / Scheduled Publish / Edit Sync
      if (!bundle.content) {
        throw new Error(`Content '${lockedItem.contentId}' no longer exists in Firestore.`);
      }
      if (lockedItem.actionType === "AUTO_PUBLISH" && bundle.content.isPublished !== true) {
        await queueRef.update({ status: "CANCELLED", completedAt: now, updatedAt: now });
        await this.writePublishLog({
          postRecordId: lockedItem.postRecordId,
          contentId: lockedItem.contentId,
          entityType: lockedItem.entityType,
          title: bundle.content.title,
          actionType: lockedItem.actionType,
          status: "CANCELLED",
          details: "Skipped auto-publish because content is unpublished/draft.",
          actorEmail: effectiveActor,
        });
        await this.refreshAnalytics();
        return { skipped: true, reason: "CONTENT_UNPUBLISHED", eventId };
      }

      const rendered = renderTelegramPost({
        entityType: lockedItem.entityType,
        content: bundle.content,
        season: bundle.season,
        episode: bundle.episode,
        settings,
        unavailableNotice: false,
      });

      let finalMessageId = existingPost?.telegramMessageId || null;
      let finalPostStatus = "PUBLISHED";
      let finalQueueStatus = "PUBLISHED";
      let logDetails = "";
      let finalMediaType = rendered.mediaType;

      if (finalMessageId) {
        if (
          existingPost.captionHash === rendered.captionHash &&
          existingPost.publishingStatus !== "UNAVAILABLE_MARKED" &&
          existingPost.publishingStatus !== "FAILED"
        ) {
          finalPostStatus = "UPDATED";
          finalQueueStatus = "UPDATED";
          logDetails = "Content unchanged (captionHash match); skipped redundant Telegram edit.";
        } else {
          const editRes = await this.editExistingTelegramPost(existingPost, rendered, settings);
          finalMessageId = editRes.messageId;
          finalMediaType = editRes.actualMediaType;
          finalPostStatus = "UPDATED";
          finalQueueStatus = "UPDATED";
          logDetails = editRes.resentAfterNotFound
            ? `Original message missing; published replacement message #${finalMessageId}.`
            : `Synchronized existing Telegram post #${finalMessageId}.`;
        }
      } else {
        const sent = await this.sendFreshTelegramPost(chatId, rendered);
        finalMessageId = sent.messageId;
        finalMediaType = sent.actualMediaType;
        finalPostStatus = "PUBLISHED";
        finalQueueStatus = "PUBLISHED";
        logDetails = sent.fallbackUsed
          ? `Published text post #${finalMessageId} (poster fallback applied).`
          : `Published post #${finalMessageId} to ${chatId}.`;
      }

      await postRef.set(
        {
          postRecordId: lockedItem.postRecordId,
          contentId: lockedItem.contentId,
          seasonId: lockedItem.seasonId || null,
          episodeId: lockedItem.episodeId || null,
          entityType: rendered.entityType,
          title: rendered.title.slice(0, 200),
          telegramChatId: chatId,
          telegramMessageId: finalMessageId,
          publishingStatus: finalPostStatus,
          captionText: rendered.captionText,
          captionHash: rendered.captionHash,
          posterUrl: finalMediaType === "PHOTO" ? rendered.posterUrl : "",
          mediaType: finalMediaType,
          inlineButtonsJson: rendered.inlineButtonsJson,
          retryCount: lockedItem.retryCount || 0,
          scheduledAtMs: null,
          lastError: null,
          lastActionBy: effectiveActor,
          lastPublishedAt: existingPost?.lastPublishedAt || now,
          lastUpdatedAt: now,
          createdAt: existingPost?.createdAt || now,
          updatedAt: now,
        },
        { merge: true }
      );

      await queueRef.update({
        status: finalQueueStatus,
        lastError: null,
        completedAt: now,
        updatedAt: now,
      });

      await this.writePublishLog({
        postRecordId: lockedItem.postRecordId,
        contentId: lockedItem.contentId,
        entityType: rendered.entityType,
        title: rendered.title,
        actionType: lockedItem.actionType,
        status: finalQueueStatus,
        telegramChatId: chatId,
        telegramMessageId: finalMessageId,
        attemptNumber: (lockedItem.retryCount || 0) + 1,
        details: logDetails,
        actorEmail: effectiveActor,
      });

      await this.refreshAnalytics({
        lastSuccessTitle: rendered.title,
        success: true,
      });

      return {
        ok: true,
        eventId,
        postRecordId: lockedItem.postRecordId,
        telegramMessageId: finalMessageId,
        status: finalPostStatus,
      };
    } catch (err) {
      const safeError = redactBotToken(err?.message || err).slice(0, 950);
      const nextRetry = (lockedItem.retryCount || 0) + 1;
      const maxRetries = lockedItem.maxRetries || 5;
      const hasMoreRetries = nextRetry < maxRetries;
      const retryAfterMs =
        err instanceof TelegramApiError && err.retryAfterSec
          ? err.retryAfterSec * 1000
          : BACKOFF_SCHEDULE_MS[Math.min(nextRetry - 1, BACKOFF_SCHEDULE_MS.length - 1)];

      const nextStatus = hasMoreRetries ? "PENDING" : "FAILED";
      await queueRef.update({
        status: nextStatus,
        retryCount: nextRetry,
        nextAttemptAtMs: this.nowFn() + retryAfterMs,
        lastError: safeError,
        updatedAt: now,
      });

      if (!hasMoreRetries || !existingPost?.telegramMessageId) {
        await postRef.set(
          {
            postRecordId: lockedItem.postRecordId,
            contentId: lockedItem.contentId,
            seasonId: lockedItem.seasonId || null,
            episodeId: lockedItem.episodeId || null,
            entityType: lockedItem.entityType,
            title: lockedItem.title || existingPost?.title || lockedItem.contentId,
            telegramChatId: chatId,
            publishingStatus: hasMoreRetries ? "PENDING" : "FAILED",
            retryCount: nextRetry,
            lastError: safeError,
            lastActionBy: effectiveActor,
            createdAt: existingPost?.createdAt || now,
            updatedAt: now,
          },
          { merge: true }
        );
      }

      await this.writePublishLog({
        postRecordId: lockedItem.postRecordId,
        contentId: lockedItem.contentId,
        entityType: lockedItem.entityType,
        title: lockedItem.title || existingPost?.title || "",
        actionType: lockedItem.actionType,
        status: "FAILED",
        telegramChatId: chatId,
        telegramMessageId: existingPost?.telegramMessageId || null,
        attemptNumber: nextRetry,
        errorMessage: safeError,
        details: hasMoreRetries
          ? `Retry #${nextRetry} scheduled after ${Math.round(retryAfterMs / 1000)}s.`
          : "Exhausted all retry attempts.",
        actorEmail: effectiveActor,
      });

      await this.refreshAnalytics({
        lastErrorSummary: safeError,
        success: false,
      });

      return {
        ok: false,
        eventId,
        status: nextStatus,
        retryCount: nextRetry,
        error: safeError,
      };
    }
  }

  async processDueQueue({ limit = 15, actorEmail = "scheduler" } = {}) {
    const nowMs = this.nowFn();
    const [pendingSnap, scheduledSnap] = await Promise.all([
      this.db.collection("telegram_queue").where("status", "==", "PENDING").get(),
      this.db.collection("telegram_queue").where("status", "==", "SCHEDULED").get(),
    ]);

    const dueItems = [...pendingSnap.docs, ...scheduledSnap.docs]
      .map((d) => ({ id: d.id, ...d.data() }))
      .filter((item) => {
        const targetTime = item.nextAttemptAtMs || item.scheduledAtMs || 0;
        return targetTime <= nowMs;
      })
      .sort((a, b) => (a.nextAttemptAtMs || 0) - (b.nextAttemptAtMs || 0))
      .slice(0, limit);

    const results = [];
    for (const item of dueItems) {
      results.push(await this.processEvent(item.id, { actorEmail }));
    }
    return { processedCount: results.length, results };
  }
}

module.exports = {
  TelegramApiError,
  redactBotToken,
  createTelegramBotClient,
  TelegramService,
  DEFAULT_SETTINGS,
};
