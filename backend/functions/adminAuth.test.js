const test = require("node:test");
const assert = require("node:assert/strict");
const {
  OWNER_ADMIN_UID,
  AUTH_CONFIG_COLLECTION,
  AUTH_CONFIG_DOC_ID,
  SESSIONS_COLLECTION,
  RATE_LIMIT_COLLECTION,
  SESSION_TTL_MS,
  RATE_WINDOW_MS,
  MAX_IP_FAILED_ATTEMPTS,
  hashPassword,
  verifyPasswordHash,
  hashToken,
  validateNewPasswordInput,
  AdminAuthService,
  getAllowedOrigins,
} = require("./adminAuth");

function createFakeFirestore() {
  const store = new Map();
  let autoId = 1;

  const docKey = (col, id) => `${col}/${id}`;
  const clone = (v) => (v === undefined ? undefined : structuredClone(v));

  function makeDocRef(col, id) {
    const key = docKey(col, id);
    return {
      id,
      _col: col,
      _key: key,
      async get() {
        const exists = store.has(key);
        const data = exists ? clone(store.get(key)) : undefined;
        return { id, exists, ref: this, data: () => data };
      },
      async set(data) {
        store.set(key, clone(data));
      },
      async update(patch) {
        if (!store.has(key)) throw new Error(`Document not found: ${key}`);
        store.set(key, { ...clone(store.get(key)), ...clone(patch) });
      },
      async delete() {
        store.delete(key);
      },
    };
  }

  return {
    _store: store,
    collection(col) {
      return {
        doc(id) {
          const finalId = id || `auto_${autoId++}`;
          return makeDocRef(col, finalId);
        },
        where(field, op, value) {
          return {
            async get() {
              const docs = [];
              for (const [key, data] of store.entries()) {
                if (!key.startsWith(`${col}/`)) continue;
                if (op === "==" && data[field] === value) {
                  const id = key.slice(col.length + 1);
                  const ref = makeDocRef(col, id);
                  docs.push({ id, ref, data: () => clone(data) });
                }
              }
              return { empty: docs.length === 0, docs };
            },
          };
        },
      };
    },
    async runTransaction(fn) {
      const writes = [];
      const tx = {
        async get(ref) {
          return ref.get();
        },
        set(ref, data) {
          writes.push(() => store.set(ref._key, clone(data)));
        },
      };
      const result = await fn(tx);
      for (const apply of writes) apply();
      return result;
    },
    batch() {
      const ops = [];
      return {
        update(ref, patch) {
          ops.push(() => {
            if (!store.has(ref._key)) return;
            store.set(ref._key, { ...clone(store.get(ref._key)), ...clone(patch) });
          });
        },
        async commit() {
          for (const op of ops) op();
        },
      };
    },
  };
}

function createTestHarness(initialPassword = "InitialTestPassword!2026") {
  let nowMs = 1_760_000_000_000;
  const db = createFakeFirestore();
  const mintedTokens = [];
  let revokedRefreshCount = 0;

  const authAdmin = {
    async createCustomToken(uid, claims) {
      const token = `custom_tok_${mintedTokens.length + 1}`;
      mintedTokens.push({ uid, claims, token });
      return token;
    },
    async revokeRefreshTokens(uid) {
      assert.equal(uid, OWNER_ADMIN_UID);
      revokedRefreshCount++;
    },
  };

  const service = new AdminAuthService({
    db,
    authAdmin,
    initialPasswordProvider: () => initialPassword,
    nowFn: () => nowMs,
    serverTimestampFn: () => new Date(nowMs),
  });

  return {
    db,
    service,
    mintedTokens,
    getRevokedRefreshCount: () => revokedRefreshCount,
    advanceMs: (ms) => {
      nowMs += ms;
    },
    getNow: () => nowMs,
  };
}

test("hashPassword produces unique salted scrypt hashes and verifies safely", () => {
  const sample = "SampleStrongPass#99";
  const h1 = hashPassword(sample);
  const h2 = hashPassword(sample);
  assert.ok(h1.startsWith("scrypt$"));
  assert.notEqual(h1, h2);
  assert.equal(verifyPasswordHash(sample, h1), true);
  assert.equal(verifyPasswordHash(sample, h2), true);
  assert.equal(verifyPasswordHash("wrong", h1), false);
  assert.equal(verifyPasswordHash(sample, "plaintext"), false);
});

test("unconfigured backend rejects login with 503", async () => {
  const { service } = createTestHarness("");
  const status = await service.getStatus();
  assert.equal(status.configured, false);
  await assert.rejects(
    () => service.login({ password: "anything", callerBucket: "ip_a", platform: "WEB" }),
    (err) => err.statusCode === 503
  );
});

test("correct initial password logs in both Android & Web with owner custom claims", async () => {
  const initialPw = "InitSecret!2026";
  const { service, mintedTokens, db } = createTestHarness(initialPw);

  const webLogin = await service.login({
    password: initialPw,
    callerBucket: "ip_web",
    platform: "WEB",
  });
  assert.equal(webLogin.ok, true);
  assert.equal(webLogin.requiresPasswordChange, true);
  assert.equal(webLogin.role, "OWNER");
  assert.equal(mintedTokens[0].claims.admin, true);
  assert.equal(mintedTokens[0].claims.role, "OWNER");

  const androidLogin = await service.login({
    password: initialPw,
    callerBucket: "ip_android",
    platform: "ANDROID",
  });
  assert.equal(androidLogin.ok, true);

  // Raw session token and raw password must never be stored in Firestore.
  const dump = JSON.stringify([...db._store.entries()]);
  assert.equal(dump.includes(initialPw), false);
  assert.equal(dump.includes(webLogin.sessionToken), false);
  assert.equal(dump.includes(androidLogin.sessionToken), false);
});

test("incorrect password rejected and rate limited after 5 attempts", async () => {
  const { service, advanceMs } = createTestHarness("CorrectPass!2026");

  for (let i = 0; i < MAX_IP_FAILED_ATTEMPTS; i++) {
    await assert.rejects(
      () => service.login({ password: "bad_password", callerBucket: "ip_brute", platform: "WEB" }),
      (err) => err.statusCode === 401
    );
  }

  // 6th attempt even with correct password is locked out with 429.
  await assert.rejects(
    () => service.login({ password: "CorrectPass!2026", callerBucket: "ip_brute", platform: "WEB" }),
    (err) => err.statusCode === 429
  );

  // After lockout window expires, valid login works and clears rate limit.
  advanceMs(RATE_WINDOW_MS + 1000);
  const ok = await service.login({
    password: "CorrectPass!2026",
    callerBucket: "ip_brute",
    platform: "WEB",
  });
  assert.equal(ok.ok, true);
});

test("change password invalidates old password and ALL active Android & Web sessions immediately", async () => {
  const initialPw = "OldSetupPass!1";
  const newPw = "BrandNewOwnerPass#99";
  const { service, db, mintedTokens, getRevokedRefreshCount } = createTestHarness(initialPw);

  const webSession = await service.login({ password: initialPw, callerBucket: "ip_w", platform: "WEB" });
  const androidSession = await service.login({ password: initialPw, callerBucket: "ip_a", platform: "ANDROID" });

  // Validation checks
  await assert.rejects(
    () =>
      service.changePassword({
        sessionToken: webSession.sessionToken,
        currentPassword: "wrong_current",
        newPassword: newPw,
        confirmPassword: newPw,
        platform: "WEB",
      }),
    (err) => err.statusCode === 401
  );
  assert.ok(validateNewPasswordInput({ currentPassword: "a", newPassword: "short", confirmPassword: "short" }));
  assert.ok(validateNewPasswordInput({ currentPassword: "a", newPassword: newPw, confirmPassword: "mismatch" }));
  assert.ok(validateNewPasswordInput({ currentPassword: newPw, newPassword: newPw, confirmPassword: newPw }));

  // Change password from Web
  const changeRes = await service.changePassword({
    sessionToken: webSession.sessionToken,
    currentPassword: initialPw,
    newPassword: newPw,
    confirmPassword: newPw,
    platform: "WEB",
  });
  assert.equal(changeRes.ok, true);
  assert.equal(changeRes.passwordVersion, 1);
  assert.equal(changeRes.sessionsInvalidated, true);
  assert.equal(getRevokedRefreshCount(), 1);

  // Old password rejected immediately on both platforms
  await assert.rejects(
    () => service.login({ password: initialPw, callerBucket: "ip_w2", platform: "WEB" }),
    (err) => err.statusCode === 401
  );
  await assert.rejects(
    () => service.login({ password: initialPw, callerBucket: "ip_a2", platform: "ANDROID" }),
    (err) => err.statusCode === 401
  );

  // Both existing sessions revoked immediately
  await assert.rejects(() => service.verifySession({ sessionToken: webSession.sessionToken }), (e) => e.statusCode === 401);
  await assert.rejects(() => service.verifySession({ sessionToken: androidSession.sessionToken }), (e) => e.statusCode === 401);

  // Existing custom tokens rejected by verifyCustomTokenSession
  const oldWebTokenValid = await service.verifyCustomTokenSession({
    adminSessionId: mintedTokens[0].claims.adminSessionId,
    adminAuthVersion: mintedTokens[0].claims.adminAuthVersion,
  });
  assert.equal(oldWebTokenValid, false);

  // New password works immediately on both Android & Web
  const newAndroid = await service.login({ password: newPw, callerBucket: "ip_a2", platform: "ANDROID" });
  const newWeb = await service.login({ password: newPw, callerBucket: "ip_w2", platform: "WEB" });
  assert.equal(newAndroid.ok, true);
  assert.equal(newWeb.ok, true);
  assert.equal(newAndroid.requiresPasswordChange, false);

  // Password hash stored, plaintext passwords never stored
  const storedCfg = db._store.get(`${AUTH_CONFIG_COLLECTION}/${AUTH_CONFIG_DOC_ID}`);
  assert.ok(storedCfg.passwordHash.startsWith("scrypt$"));
  const dump = JSON.stringify([...db._store.entries()]);
  assert.equal(dump.includes(initialPw), false);
  assert.equal(dump.includes(newPw), false);
});

test("admin session expires automatically after TTL and logout revokes session", async () => {
  const { service, advanceMs } = createTestHarness("ValidOwnerPass!2026");

  const s1 = await service.login({ password: "ValidOwnerPass!2026", callerBucket: "ip_1", platform: "ANDROID" });
  const check1 = await service.verifySession({ sessionToken: s1.sessionToken });
  assert.equal(check1.valid, true);

  await service.logout({ sessionToken: s1.sessionToken, platform: "ANDROID" });
  await assert.rejects(() => service.verifySession({ sessionToken: s1.sessionToken }), (e) => e.statusCode === 401);

  const s2 = await service.login({ password: "ValidOwnerPass!2026", callerBucket: "ip_2", platform: "WEB" });
  advanceMs(SESSION_TTL_MS + 1000);
  await assert.rejects(() => service.verifySession({ sessionToken: s2.sessionToken }), (e) => e.statusCode === 401);
});

test("CORS allowlist rejects wildcard and unauthorized origins", () => {
  const allowed = getAllowedOrigins("");
  assert.equal(allowed.has("*"), false);
  assert.equal(allowed.has("https://evil.example.com"), false);
  assert.equal(
    allowed.has("https://ais-pre-5eb2jrhdgw6alhewkrcxdv-291948383856.asia-southeast1.run.app"),
    true
  );
  assert.equal(
    allowed.has("https://ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403.web.app"),
    true
  );
});

test("unauthorized password change call without session token is rejected", async () => {
  const { service } = createTestHarness("ValidOwnerPass!2026");
  await assert.rejects(
    () =>
      service.changePassword({
        sessionToken: "",
        currentPassword: "ValidOwnerPass!2026",
        newPassword: "NewStrongPassword!99",
        confirmPassword: "NewStrongPassword!99",
        platform: "WEB",
      }),
    (err) => err.statusCode === 401
  );
});
