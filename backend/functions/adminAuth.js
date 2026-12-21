const crypto = require("node:crypto");

const OWNER_ADMIN_UID = "guddi_owner_admin";
const AUTH_CONFIG_COLLECTION = "admin_auth_config";
const AUTH_CONFIG_DOC_ID = "owner_password";
const SESSIONS_COLLECTION = "admin_sessions";
const RATE_LIMIT_COLLECTION = "admin_login_rate_limits";
const AUDIT_LOGS_COLLECTION = "audit_logs";

const SCRYPT_KEYLEN = 64;
const SCRYPT_PARAMS = { N: 16384, r: 8, p: 1 };
const SESSION_TTL_MS = 2 * 60 * 60 * 1000; // 2 hours
const RATE_WINDOW_MS = 15 * 60 * 1000; // 15 minutes
const MAX_IP_FAILED_ATTEMPTS = 5;
const MAX_GLOBAL_FAILED_ATTEMPTS = 20;
const MIN_PASSWORD_LENGTH = 8;
const MAX_PASSWORD_LENGTH = 128;

const DEFAULT_ALLOWED_ORIGINS = new Set([
  "https://ais-dev-5eb2jrhdgw6alhewkrcxdv-291948383856.asia-southeast1.run.app",
  "https://ais-pre-5eb2jrhdgw6alhewkrcxdv-291948383856.asia-southeast1.run.app",
  "https://ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403.web.app",
  "https://ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403.firebaseapp.com",
]);

function getAllowedOrigins(envValue = process.env.ADMIN_AUTH_ALLOWED_ORIGINS) {
  const origins = new Set(DEFAULT_ALLOWED_ORIGINS);
  if (typeof envValue === "string" && envValue.trim()) {
    envValue
      .split(",")
      .map((s) => s.trim())
      .filter((s) => s.startsWith("https://"))
      .forEach((s) => origins.add(s));
  }
  return origins;
}

function hashPassword(password) {
  if (typeof password !== "string" || password.length === 0) {
    throw new Error("Password must be a non-empty string.");
  }
  const salt = crypto.randomBytes(16);
  const derived = crypto.scryptSync(password, salt, SCRYPT_KEYLEN, SCRYPT_PARAMS);
  return `scrypt$${salt.toString("hex")}$${derived.toString("hex")}`;
}

function verifyPasswordHash(password, storedHash) {
  if (typeof password !== "string" || typeof storedHash !== "string") {
    return false;
  }
  const parts = storedHash.split("$");
  if (parts.length !== 3 || parts[0] !== "scrypt") {
    return false;
  }
  const saltHex = parts[1];
  const expectedHex = parts[2];
  if (!/^[0-9a-f]+$/i.test(saltHex) || !/^[0-9a-f]+$/i.test(expectedHex)) {
    return false;
  }
  const salt = Buffer.from(saltHex, "hex");
  const expected = Buffer.from(expectedHex, "hex");
  if (expected.length === 0) {
    return false;
  }
  const actual = crypto.scryptSync(password, salt, expected.length, SCRYPT_PARAMS);
  if (actual.length !== expected.length) {
    return false;
  }
  return crypto.timingSafeEqual(actual, expected);
}

function timingSafeCompareText(candidate, secret) {
  if (typeof candidate !== "string" || typeof secret !== "string") {
    return false;
  }
  const a = crypto.createHash("sha256").update(candidate, "utf8").digest();
  const b = crypto.createHash("sha256").update(secret, "utf8").digest();
  return crypto.timingSafeEqual(a, b);
}

function hashToken(token) {
  return crypto.createHash("sha256").update(String(token || ""), "utf8").digest("hex");
}

function generateSessionToken() {
  return crypto.randomBytes(32).toString("base64url");
}

function normalizePlatform(raw) {
  const clean = String(raw || "UNKNOWN").trim().toUpperCase();
  if (clean === "ANDROID" || clean === "WEB") return clean;
  return "UNKNOWN";
}

function validateNewPasswordInput({ currentPassword, newPassword, confirmPassword }) {
  if (typeof currentPassword !== "string" || currentPassword.length === 0) {
    return "Current password is required.";
  }
  if (typeof newPassword !== "string" || newPassword.length < MIN_PASSWORD_LENGTH) {
    return `New password must be at least ${MIN_PASSWORD_LENGTH} characters long.`;
  }
  if (newPassword.length > MAX_PASSWORD_LENGTH) {
    return `New password must be ${MAX_PASSWORD_LENGTH} characters or fewer.`;
  }
  if (newPassword.trim().length < MIN_PASSWORD_LENGTH) {
    return "New password cannot rely on leading or trailing spaces.";
  }
  if (typeof confirmPassword === "string" && confirmPassword !== newPassword) {
    return "New password and confirmation do not match.";
  }
  if (newPassword === currentPassword) {
    return "New password must be different from the current password.";
  }
  return null;
}

function createAuthError(statusCode, message) {
  const err = new Error(message);
  err.statusCode = statusCode;
  return err;
}

function computeLockoutRemainingMs(bucketData, nowMs) {
  if (!bucketData) return 0;
  const lockedUntilMs = Number(bucketData.lockedUntilMs || 0);
  return lockedUntilMs > nowMs ? lockedUntilMs - nowMs : 0;
}

function formatRetryMinutes(remainingMs) {
  return Math.max(1, Math.ceil(remainingMs / 60000));
}

class AdminAuthService {
  constructor({
    db,
    authAdmin,
    initialPasswordProvider = () => "",
    nowFn = () => Date.now(),
    serverTimestampFn = () => new Date(),
    sessionTtlMs = SESSION_TTL_MS,
  }) {
    this.db = db;
    this.authAdmin = authAdmin;
    this.initialPasswordProvider = initialPasswordProvider;
    this.nowFn = nowFn;
    this.serverTimestampFn = serverTimestampFn;
    this.sessionTtlMs = sessionTtlMs;
  }

  _configRef() {
    return this.db.collection(AUTH_CONFIG_COLLECTION).doc(AUTH_CONFIG_DOC_ID);
  }

  _sessionRef(sessionIdHash) {
    return this.db.collection(SESSIONS_COLLECTION).doc(sessionIdHash);
  }

  _rateRef(bucketId) {
    return this.db.collection(RATE_LIMIT_COLLECTION).doc(bucketId);
  }

  _resolveInitialEnvPassword() {
    try {
      const value = this.initialPasswordProvider();
      return typeof value === "string" ? value : "";
    } catch {
      return "";
    }
  }

  async _readActiveCredential() {
    const snap = await this._configRef().get();
    if (snap.exists) {
      const data = snap.data() || {};
      if (typeof data.passwordHash === "string" && data.passwordHash.startsWith("scrypt$")) {
        return {
          configured: true,
          source: "FIRESTORE",
          passwordHash: data.passwordHash,
          passwordVersion: Number(data.passwordVersion || 1),
        };
      }
    }
    const envInitial = this._resolveInitialEnvPassword();
    if (envInitial.length > 0) {
      return {
        configured: true,
        source: "ENV",
        envPassword: envInitial,
        passwordVersion: 0,
      };
    }
    return {
      configured: false,
      source: "NONE",
      passwordVersion: 0,
    };
  }

  _matchesCredential(password, cred) {
    if (!cred.configured) return false;
    if (cred.source === "FIRESTORE") {
      return verifyPasswordHash(password, cred.passwordHash);
    }
    if (cred.source === "ENV") {
      return timingSafeCompareText(password, cred.envPassword);
    }
    return false;
  }

  async _writeAudit(action, details, platform) {
    const ref = this.db.collection(AUDIT_LOGS_COLLECTION).doc();
    await ref.set({
      logId: ref.id,
      adminId: OWNER_ADMIN_UID,
      adminEmail: "owner_password_auth",
      action,
      details: `[${platform}] ${details}`.slice(0, 500),
      createdAt: this.serverTimestampFn(),
    });
  }

  async getStatus() {
    const cred = await this._readActiveCredential();
    return {
      ok: true,
      configured: cred.configured,
      requiresPasswordChange: cred.configured && cred.source === "ENV",
      passwordVersion: cred.passwordVersion,
      sessionTtlMinutes: Math.round(this.sessionTtlMs / 60000),
    };
  }

  async _checkRateLimit(bucketId, nowMs) {
    const [ipSnap, globalSnap] = await Promise.all([
      this._rateRef(bucketId).get(),
      this._rateRef("global_owner").get(),
    ]);
    const ipData = ipSnap.exists ? ipSnap.data() : null;
    const globalData = globalSnap.exists ? globalSnap.data() : null;
    const ipRemaining = computeLockoutRemainingMs(ipData, nowMs);
    const globalRemaining = computeLockoutRemainingMs(globalData, nowMs);
    const maxRemaining = Math.max(ipRemaining, globalRemaining);
    if (maxRemaining > 0) {
      throw createAuthError(
        429,
        `Too many failed login attempts. Please wait ${formatRetryMinutes(maxRemaining)} minute(s) before trying again.`
      );
    }
  }

  async _recordFailedAttempt(bucketId, maxAttempts, nowMs) {
    const ref = this._rateRef(bucketId);
    await this.db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      const data = snap.exists ? snap.data() || {} : {};
      const windowStartMs = Number(data.windowStartMs || 0);
      const inWindow = windowStartMs > 0 && nowMs - windowStartMs < RATE_WINDOW_MS;
      const failedCount = inWindow ? Number(data.failedCount || 0) + 1 : 1;
      const nextWindowStartMs = inWindow ? windowStartMs : nowMs;
      const lockedUntilMs = failedCount >= maxAttempts ? nowMs + RATE_WINDOW_MS : 0;
      tx.set(ref, {
        failedCount,
        windowStartMs: nextWindowStartMs,
        lockedUntilMs,
        updatedAtMs: nowMs,
      });
    });
  }

  async _clearRateBucket(bucketId) {
    await this._rateRef(bucketId).delete().catch(() => {});
  }

  async _revokeAllSessions(reason, nowMs) {
    const activeSnap = await this.db
      .collection(SESSIONS_COLLECTION)
      .where("revoked", "==", false)
      .get();
    if (!activeSnap.empty) {
      const batch = this.db.batch();
      activeSnap.docs.forEach((doc) => {
        batch.update(doc.ref, {
          revoked: true,
          revokedReason: reason,
          revokedAtMs: nowMs,
        });
      });
      await batch.commit();
    }
  }

  async login({ password, callerBucket = "ip_unknown", platform = "UNKNOWN" }) {
    const nowMs = this.nowFn();
    const cleanPlatform = normalizePlatform(platform);
    const safeBucket = /^[a-zA-Z0-9_-]{4,80}$/.test(String(callerBucket))
      ? String(callerBucket)
      : "ip_unknown";

    await this._checkRateLimit(safeBucket, nowMs);

    const cred = await this._readActiveCredential();
    if (!cred.configured) {
      throw createAuthError(
        503,
        "Admin password is not configured on the backend yet. Set ADMIN_INITIAL_PASSWORD securely via Firebase Functions Secrets."
      );
    }

    if (typeof password !== "string" || password.length === 0 || password.length > MAX_PASSWORD_LENGTH) {
      await Promise.all([
        this._recordFailedAttempt(safeBucket, MAX_IP_FAILED_ATTEMPTS, nowMs),
        this._recordFailedAttempt("global_owner", MAX_GLOBAL_FAILED_ATTEMPTS, nowMs),
      ]);
      throw createAuthError(401, "Incorrect admin password. Access denied.");
    }

    const valid = this._matchesCredential(password, cred);
    if (!valid) {
      await Promise.all([
        this._recordFailedAttempt(safeBucket, MAX_IP_FAILED_ATTEMPTS, nowMs),
        this._recordFailedAttempt("global_owner", MAX_GLOBAL_FAILED_ATTEMPTS, nowMs),
      ]);
      await this._writeAudit("OWNER_LOGIN_FAILED", "Rejected invalid password attempt.", cleanPlatform).catch(
        () => {}
      );
      throw createAuthError(401, "Incorrect admin password. Access denied.");
    }

    await this._clearRateBucket(safeBucket);

    const sessionToken = generateSessionToken();
    const sessionIdHash = hashToken(sessionToken);
    const expiresAtMs = nowMs + this.sessionTtlMs;

    await this._sessionRef(sessionIdHash).set({
      uid: OWNER_ADMIN_UID,
      role: "OWNER",
      passwordVersion: cred.passwordVersion,
      platform: cleanPlatform,
      createdAtMs: nowMs,
      expiresAtMs,
      lastVerifiedAtMs: nowMs,
      revoked: false,
      revokedReason: null,
      revokedAtMs: null,
    });

    const firebaseCustomToken = await this.authAdmin.createCustomToken(OWNER_ADMIN_UID, {
      admin: true,
      role: "OWNER",
      adminSessionId: sessionIdHash,
      adminAuthVersion: cred.passwordVersion,
      adminSessionExpMs: expiresAtMs,
    });

    await this._writeAudit("OWNER_PASSWORD_LOGIN", "Owner unlocked Admin Panel.", cleanPlatform).catch(
      () => {}
    );

    return {
      ok: true,
      sessionToken,
      firebaseCustomToken,
      expiresAtMs,
      passwordVersion: cred.passwordVersion,
      requiresPasswordChange: cred.source === "ENV",
      uid: OWNER_ADMIN_UID,
      role: "OWNER",
    };
  }

  async verifySession({ sessionToken }) {
    if (typeof sessionToken !== "string" || sessionToken.trim().length < 16) {
      throw createAuthError(401, "Missing or invalid admin session.");
    }
    const nowMs = this.nowFn();
    const sessionIdHash = hashToken(sessionToken.trim());
    const [sessionSnap, cred] = await Promise.all([
      this._sessionRef(sessionIdHash).get(),
      this._readActiveCredential(),
    ]);

    if (!sessionSnap.exists) {
      throw createAuthError(401, "Admin session not found. Please sign in again.");
    }
    const session = sessionSnap.data() || {};
    if (session.revoked === true) {
      throw createAuthError(401, "Admin session has been revoked. Please sign in again.");
    }
    if (Number(session.expiresAtMs || 0) <= nowMs) {
      await this._sessionRef(sessionIdHash).update({
        revoked: true,
        revokedReason: "EXPIRED",
        revokedAtMs: nowMs,
      }).catch(() => {});
      throw createAuthError(401, "Admin session has expired. Please sign in again.");
    }
    if (Number(session.passwordVersion ?? -1) !== cred.passwordVersion) {
      throw createAuthError(401, "Admin password was updated. Please sign in again.");
    }

    return {
      ok: true,
      valid: true,
      uid: session.uid || OWNER_ADMIN_UID,
      role: session.role || "OWNER",
      expiresAtMs: Number(session.expiresAtMs),
      passwordVersion: cred.passwordVersion,
      sessionIdHash,
    };
  }

  async verifyCustomTokenSession({ adminSessionId, adminAuthVersion }) {
    if (!adminSessionId || typeof adminSessionId !== "string") {
      return false;
    }
    const nowMs = this.nowFn();
    const [sessionSnap, cred] = await Promise.all([
      this._sessionRef(adminSessionId).get(),
      this._readActiveCredential(),
    ]);
    if (!sessionSnap.exists) return false;
    const session = sessionSnap.data() || {};
    if (session.revoked === true) return false;
    if (Number(session.expiresAtMs || 0) <= nowMs) return false;
    if (Number(session.passwordVersion ?? -1) !== cred.passwordVersion) return false;
    if (adminAuthVersion !== undefined && Number(adminAuthVersion) !== cred.passwordVersion) return false;
    return true;
  }

  async changePassword({
    sessionToken,
    currentPassword,
    newPassword,
    confirmPassword,
    platform = "UNKNOWN",
  }) {
    const cleanPlatform = normalizePlatform(platform);
    await this.verifySession({ sessionToken });

    const validationError = validateNewPasswordInput({
      currentPassword,
      newPassword,
      confirmPassword,
    });
    if (validationError) {
      throw createAuthError(400, validationError);
    }

    const nowMs = this.nowFn();
    const newHash = hashPassword(newPassword);
    let nextVersion = 1;

    await this.db.runTransaction(async (tx) => {
      const configRef = this._configRef();
      const snap = await tx.get(configRef);
      const existingData = snap.exists ? snap.data() || {} : null;

      let cred;
      if (existingData && typeof existingData.passwordHash === "string" && existingData.passwordHash.startsWith("scrypt$")) {
        cred = {
          configured: true,
          source: "FIRESTORE",
          passwordHash: existingData.passwordHash,
          passwordVersion: Number(existingData.passwordVersion || 1),
        };
      } else {
        const envInitial = this._resolveInitialEnvPassword();
        if (!envInitial) {
          throw createAuthError(503, "Admin password is not configured on the backend.");
        }
        cred = {
          configured: true,
          source: "ENV",
          envPassword: envInitial,
          passwordVersion: 0,
        };
      }

      if (!this._matchesCredential(currentPassword, cred)) {
        throw createAuthError(401, "Current password is incorrect.");
      }

      nextVersion = cred.passwordVersion + 1;
      tx.set(configRef, {
        passwordHash: newHash,
        passwordVersion: nextVersion,
        updatedAtMs: nowMs,
        updatedByPlatform: cleanPlatform,
        updatedAt: this.serverTimestampFn(),
      });
    });

    await this._revokeAllSessions("PASSWORD_CHANGED", nowMs);
    if (this.authAdmin && typeof this.authAdmin.revokeRefreshTokens === "function") {
      await this.authAdmin.revokeRefreshTokens(OWNER_ADMIN_UID).catch(() => {});
    }

    await this._writeAudit(
      "OWNER_PASSWORD_CHANGED",
      `Password updated (version ${nextVersion}). All previous sessions invalidated.`,
      cleanPlatform
    ).catch(() => {});

    return {
      ok: true,
      passwordVersion: nextVersion,
      sessionsInvalidated: true,
      message: "Admin password updated. Please sign in again with your new password on Android and Web.",
    };
  }

  async logout({ sessionToken, platform = "UNKNOWN" }) {
    const cleanPlatform = normalizePlatform(platform);
    const nowMs = this.nowFn();
    if (typeof sessionToken === "string" && sessionToken.trim().length >= 16) {
      const sessionIdHash = hashToken(sessionToken.trim());
      await this._sessionRef(sessionIdHash)
        .update({
          revoked: true,
          revokedReason: "LOGOUT",
          revokedAtMs: nowMs,
        })
        .catch(() => {});
    }
    await this._writeAudit("OWNER_ADMIN_LOGOUT", "Owner exited Admin Panel session.", cleanPlatform).catch(
      () => {}
    );
    return { ok: true, message: "Signed out of Admin Panel." };
  }
}

module.exports = {
  OWNER_ADMIN_UID,
  AUTH_CONFIG_COLLECTION,
  AUTH_CONFIG_DOC_ID,
  SESSIONS_COLLECTION,
  RATE_LIMIT_COLLECTION,
  SESSION_TTL_MS,
  RATE_WINDOW_MS,
  MAX_IP_FAILED_ATTEMPTS,
  MAX_GLOBAL_FAILED_ATTEMPTS,
  MIN_PASSWORD_LENGTH,
  MAX_PASSWORD_LENGTH,
  getAllowedOrigins,
  hashPassword,
  verifyPasswordHash,
  hashToken,
  validateNewPasswordInput,
  AdminAuthService,
};
