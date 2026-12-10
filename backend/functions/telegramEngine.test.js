const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  OFFICIAL_CHANNEL_USERNAME,
  OFFICIAL_COMMUNITY_URL,
  formatBstTimestamp,
  buildPostRecordId,
  renderTelegramPost,
} = require("./telegramTemplates");
const {
  TelegramApiError,
  TelegramService,
  redactBotToken,
} = require("./telegramPublisher");

function createFakeFirestore() {
  const collections = new Map();
  let seq = 0;

  function ensureCol(name) {
    if (!collections.has(name)) collections.set(name, new Map());
    return collections.get(name);
  }

  function docHandle(colName, id) {
    return {
      id,
      async get() {
        const col = ensureCol(colName);
        if (!col.has(id)) return { exists: false, id, data: () => undefined };
        const data = structuredClone(col.get(id));
        return { exists: true, id, data: () => data };
      },
      async set(data, opts = {}) {
        const col = ensureCol(colName);
        if (opts.merge && col.has(id)) {
          col.set(id, { ...col.get(id), ...structuredClone(data) });
        } else {
          col.set(id, structuredClone(data));
        }
      },
      async update(patch) {
        const col = ensureCol(colName);
        if (!col.has(id)) throw new Error(`Missing doc ${colName}/${id}`);
        col.set(id, { ...col.get(id), ...structuredClone(patch) });
      },
    };
  }

  return {
    collections,
    collection(name) {
      const col = ensureCol(name);
      return {
        doc(id) {
          const docId = id || `auto_${++seq}`;
          return docHandle(name, docId);
        },
        async get() {
          const docs = Array.from(col.entries()).map(([id, data]) => ({
            id,
            data: () => structuredClone(data),
          }));
          return { docs };
        },
        where(field, op, value) {
          return {
            async get() {
              const docs = Array.from(col.entries())
                .filter(([, data]) => op === "==" && data[field] === value)
                .map(([id, data]) => ({
                  id,
                  data: () => structuredClone(data),
                }));
              return { docs };
            },
          };
        },
      };
    },
    async runTransaction(fn) {
      const tx = {
        async get(ref) {
          return ref.get();
        },
        update(ref, patch) {
          return ref.update(patch);
        },
      };
      return fn(tx);
    },
  };
}

test("renderTelegramPost formats Movie, Series, Season, Episode & enforces Zero-Guessing rule", () => {
  const sparseMovie = renderTelegramPost({
    entityType: "MOVIE",
    content: {
      contentId: "m_sparse",
      title: "Midnight Dhaka <2026> & Beyond",
      contentType: "MOVIE",
    },
  });

  assert.equal(sparseMovie.mediaType, "TEXT");
  assert.ok(sparseMovie.captionText.includes("Midnight Dhaka &lt;2026&gt; &amp; Beyond"));
  assert.ok(!sparseMovie.captionText.includes("Release Year"));
  assert.ok(!sparseMovie.captionText.includes("Genre"));
  assert.ok(!sparseMovie.captionText.includes("Runtime"));
  assert.ok(!sparseMovie.captionText.includes("N/A"));
  // Community button is valid HTTPS -> included; Watch/Details unconfigured -> omitted
  assert.equal(sparseMovie.replyMarkup.inline_keyboard.length, 1);
  assert.equal(sparseMovie.replyMarkup.inline_keyboard[0][0].url, OFFICIAL_COMMUNITY_URL);

  const fullEpisode = renderTelegramPost({
    entityType: "EPISODE",
    content: {
      contentId: "s_1",
      title: "Karagar",
      contentType: "SERIES",
      genres: ["Mystery", "Thriller"],
      languages: ["Bangla"],
      posterUrl: "https://cdn.guddi.app/karagar.jpg",
    },
    season: {
      seasonId: "sn_1",
      seasonNumber: 1,
      title: "Season 1",
    },
    episode: {
      episodeId: "ep_2",
      episodeNumber: 2,
      title: "Cell 145",
      description: "The prisoner speaks after fifty years.",
      thumbnailUrl: "https://cdn.guddi.app/ep2.jpg",
      durationMinutes: 48,
      releaseDate: "2026-12-10",
    },
    settings: {
      watchUrlTemplate: "https://guddi.app/watch/{{CONTENT_ID}}/{{EPISODE_ID}}",
      detailsUrlTemplate: "https://guddi.app/title/{{CONTENT_ID}}",
    },
  });

  assert.equal(fullEpisode.mediaType, "PHOTO");
  assert.equal(fullEpisode.posterUrl, "https://cdn.guddi.app/ep2.jpg");
  assert.ok(fullEpisode.captionText.includes("Season 1 • Episode 2 — Cell 145"));
  assert.ok(fullEpisode.captionText.includes("Mystery, Thriller"));
  assert.ok(fullEpisode.captionText.includes("48 min"));
  assert.equal(fullEpisode.replyMarkup.inline_keyboard.length, 2);
});

test("BST UTC+6 formatting and bot token redaction never leak tokens", () => {
  const ms = Date.UTC(2026, 11, 10, 12, 30, 0); // 12:30 UTC -> 06:30 PM BST
  assert.equal(formatBstTimestamp(ms), "2026-12-10 06:30 PM BST");

  const leaked = "Failed calling https://api.telegram.org/bot123456789:AAH_SecretTokenExample999999/sendPhoto";
  const safe = redactBotToken(leaked, "123456789:AAH_SecretTokenExample999999");
  assert.ok(!safe.includes("AAH_SecretTokenExample"));
  assert.ok(safe.includes("[REDACTED_BOT_TOKEN]"));
});

test("TelegramService publishes once, prevents duplicates, edits on update, falls back on poster error & retries safely", async () => {
  const db = createFakeFirestore();
  let nextMsgId = 100;
  const calls = [];
  let failPhotoOnce = false;
  let failTransient = false;

  const mockBot = {
    async getMe() { return { id: 1, username: "GuddiPublishBot" }; },
    async getChat() { return { id: -1001, title: "GUDDI Official" }; },
    async getChatMember() { return { status: "administrator" }; },
    async sendPhoto(args) {
      calls.push({ fn: "sendPhoto", ...args });
      if (failTransient) throw new TelegramApiError("Rate limited", { statusCode: 429, retryAfterSec: 12 });
      if (failPhotoOnce) {
        failPhotoOnce = false;
        throw new TelegramApiError("wrong file identifier/HTTP URL specified", { statusCode: 400, mediaFetchFailed: true });
      }
      return { message_id: ++nextMsgId };
    },
    async sendMessage(args) {
      calls.push({ fn: "sendMessage", ...args });
      return { message_id: ++nextMsgId };
    },
    async editMessageCaption(args) {
      calls.push({ fn: "editMessageCaption", ...args });
      return { message_id: args.messageId };
    },
    async editMessageMedia(args) {
      calls.push({ fn: "editMessageMedia", ...args });
      return { message_id: args.messageId };
    },
    async editMessageText(args) {
      calls.push({ fn: "editMessageText", ...args });
      return { message_id: args.messageId };
    },
    async deleteMessage(args) {
      calls.push({ fn: "deleteMessage", ...args });
      return true;
    },
  };

  let fakeNow = 1_700_000_000_000;
  const service = new TelegramService({
    db,
    botClient: mockBot,
    serverTimestampFn: () => new Date(fakeNow),
    nowFn: () => fakeNow,
  });

  await db.collection("content").doc("m_1").set({
    contentId: "m_1",
    title: "Dhaka Noir",
    contentType: "MOVIE",
    posterUrl: "https://cdn.guddi.app/dhaka.jpg",
    synopsis: "Original synopsis",
    isPublished: true,
  });

  // 1. Idempotent queue deduplication
  const q1 = await service.enqueuePublishEvent({
    entityType: "MOVIE",
    contentId: "m_1",
    title: "Dhaka Noir",
    actionType: "AUTO_PUBLISH",
    idempotencyKey: "AUTO_PUBLISH_MOVIE_m_1_v1",
  });
  const qDup = await service.enqueuePublishEvent({
    entityType: "MOVIE",
    contentId: "m_1",
    title: "Dhaka Noir",
    actionType: "AUTO_PUBLISH",
    idempotencyKey: "AUTO_PUBLISH_MOVIE_m_1_v1",
  });
  assert.equal(q1.deduplicated, false);
  assert.equal(qDup.deduplicated, true);
  assert.equal(qDup.eventId, q1.eventId);

  // 2. First publish via sendPhoto
  const pubRes = await service.processEvent(q1.eventId, { actorEmail: "emadchowdhury420@gmail.com" });
  assert.equal(pubRes.ok, true);
  assert.equal(pubRes.telegramMessageId, 101);
  assert.equal(calls.filter((c) => c.fn === "sendPhoto").length, 1);

  // 3. Edit title/synopsis -> calls editMessageCaption on #101 (never duplicates post!)
  await db.collection("content").doc("m_1").update({
    title: "Dhaka Noir (Director Cut)",
    synopsis: "Updated synopsis",
  });
  const qEdit = await service.enqueuePublishEvent({
    entityType: "MOVIE",
    contentId: "m_1",
    title: "Dhaka Noir (Director Cut)",
    actionType: "SYNC_UPDATE",
    idempotencyKey: "SYNC_MOVIE_m_1_v2",
  });
  const editRes = await service.processEvent(qEdit.eventId);
  assert.equal(editRes.ok, true);
  assert.equal(editRes.telegramMessageId, 101);
  assert.equal(calls.filter((c) => c.fn === "editMessageCaption").length, 1);
  assert.equal(calls.filter((c) => c.fn === "sendPhoto").length, 1);

  // 4. Poster change -> calls editMessageMedia
  await db.collection("content").doc("m_1").update({
    posterUrl: "https://cdn.guddi.app/dhaka_new.jpg",
  });
  const qPoster = await service.enqueuePublishEvent({
    entityType: "MOVIE",
    contentId: "m_1",
    title: "Dhaka Noir (Director Cut)",
    actionType: "SYNC_UPDATE",
    idempotencyKey: "SYNC_MOVIE_m_1_v3",
  });
  await service.processEvent(qPoster.eventId);
  assert.equal(calls.filter((c) => c.fn === "editMessageMedia").length, 1);

  // 5. Unpublish policy KEEP_AS_IS -> NEVER calls deleteMessage
  const qUnpub = await service.enqueuePublishEvent({
    entityType: "MOVIE",
    contentId: "m_1",
    title: "Dhaka Noir (Director Cut)",
    actionType: "UNPUBLISH_POLICY",
    idempotencyKey: "UNPUB_MOVIE_m_1",
  });
  await service.processEvent(qUnpub.eventId);
  assert.equal(calls.filter((c) => c.fn === "deleteMessage").length, 0);

  // 6. Scheduled future job + cancel
  const futureTime = fakeNow + 600_000;
  const qSched = await service.enqueuePublishEvent({
    entityType: "MOVIE",
    contentId: "m_1",
    title: "Dhaka Noir (Director Cut)",
    actionType: "SCHEDULED_PUBLISH",
    scheduledAtMs: futureTime,
    idempotencyKey: "SCHED_m_1",
  });
  assert.equal(qSched.status, "SCHEDULED");
  const dueNow = await service.processDueQueue();
  assert.equal(dueNow.processedCount, 0);
  await service.cancelScheduledEvent({ eventId: qSched.eventId });
  const schedSnap = await db.collection("telegram_queue").doc(qSched.eventId).get();
  assert.equal(schedSnap.data().status, "CANCELLED");

  // 7. Poster fallback to sendMessage + transient retry backoff
  await db.collection("content").doc("m_2").set({
    contentId: "m_2",
    title: "Fallback Film",
    contentType: "MOVIE",
    posterUrl: "https://blocked.example.com/poster.jpg",
    isPublished: true,
  });
  failTransient = true;
  const qRetry = await service.enqueuePublishEvent({
    entityType: "MOVIE",
    contentId: "m_2",
    title: "Fallback Film",
    actionType: "MANUAL_PUBLISH",
    idempotencyKey: "PUB_m_2",
  });
  const failedAttempt = await service.processEvent(qRetry.eventId);
  assert.equal(failedAttempt.ok, false);
  assert.equal(failedAttempt.status, "PENDING");
  assert.equal(failedAttempt.retryCount, 1);

  failTransient = false;
  failPhotoOnce = true;
  const retryRes = await service.processEvent(qRetry.eventId);
  assert.equal(retryRes.ok, true);
  assert.equal(calls.filter((c) => c.fn === "sendMessage").length, 1);
  assert.equal(buildPostRecordId({ entityType: "SERIES", contentId: "s1" }), "SERIES_s1");
  assert.equal(OFFICIAL_CHANNEL_USERNAME, "@GUDDIOfficial");
});
