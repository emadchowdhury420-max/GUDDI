# GUDDI OFFICIAL — PHASE 12 OWNER HANDOVER DOCUMENTATION PACKAGE

**Legal Project Owner:** Emad Chowdhury Tahsin  
**Primary Authorized Owner Email:** `emadchowdhury420@gmail.com`  
**Secondary Authorized Owner Email:** `emadchowdhury2824@gmail.com`  
**Android Application ID:** `com.aistudio.guddi.ottstream`  
**Firebase Project ID:** `ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403`  
**Firestore Named Database ID:** `ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403`  
**Cloud Functions Region:** `asia-southeast1`

---

## 1. Project Overview & Unified Architecture

GUDDI Official operates as a single unified entertainment platform connecting two frontends to one central backend, shared Cloud Firestore database, and Owner-only Admin Panel:

```
┌───────────────────────────────────────────────────────────────┐
│        CENTRAL OWNER-ONLY ADMIN PANEL (Android & Web)         │
│  Web Secret URL: /_sec_adm_8f1e9c4b72d0a36e5917fc82_vault     │
│  Android Entry:  5-tap GUDDI Logo Mark (header, <= 2.5s/tap)  │
└───────────────────────────────┬───────────────────────────────┘
                                │ Verified Owner Google Sign-In
                                ▼
┌───────────────────────────────────────────────────────────────┐
│            SHARED FIREBASE BACKEND (asia-southeast1)          │
│  • Firebase Auth (Google OAuth2, email_verified == true)      │
│  • Cloud Firestore (Named DB + Zero-Trust firestore.rules)    │
│  • Cloud Functions V2 (/backend/functions/index.js)           │
└───────────────┬───────────────────────────────┬───────────────┘
                │ Real-time Listeners           │ Real-time Listeners
                ▼                               ▼
┌───────────────────────────────┐ ┌─────────────────────────────┐
│     GUDDI ANDROID APP         │ │    GUDDI OFFICIAL WEBSITE   │
│ com.aistudio.guddi.ottstream  │ │     /public/index.html      │
│ Kotlin + Jetpack Compose +    │ │ Responsive Single-Page App  │
│ Media3 ExoPlayer + Start.io   │ │ Firebase Hosting Target     │
└───────────────────────────────┘ └─────────────────────────────┘
```

---

## 2. Secret Owner Admin Access Handover (Zero-PIN Enforced)

Both secret entry mechanisms enforce the exact same Owner whitelist (`emadchowdhury420@gmail.com` and `emadchowdhury2824@gmail.com` with `email_verified == true`). **No Admin PIN is used or required in either UI.**

### A. Website Secret Admin URL
- **Exact Secret Route:** `/_sec_adm_8f1e9c4b72d0a36e5917fc82_vault` (also accessible via hash `#/_sec_adm_8f1e9c4b72d0a36e5917fc82_vault` or discreet 5-click trigger within 1.5 seconds on the footer copyright text `#footer-copyright-text`).
- **Authentication Flow:** Opens the Owner Gate (`#admin-gate-view`), requiring Google Sign-In (`executeOwnerGoogleSignIn()`). Both `public/index.html` (`isVerifiedOwner`) and `firestore.rules` enforce `email_verified == true` and Owner email whitelist membership.
- **Session & Logout:** Click **Sign Out** in the Admin Workspace (`executeOwnerSignOut()`), which signs out of Firebase Auth and resets location to `/`.
- **Account Recovery:** Controlled through Google Account 2FA/Passkey recovery for the two Owner Gmail accounts; no hardcoded master password or bypass exists.

### B. Android Hidden Admin Entry
- **Exact Gesture:** Tap the circular **GUDDI Logo Mark** (`R.drawable.guddi_logo_mark`) in the top header (`GuddiHeader.kt`) **5 times consecutively**, with **<= 2,500 ms (2.5 seconds)** between taps. (Secondary hidden trigger: long-press the copyright footer inside **My GUDDI**.)
- **Authentication Flow:** Triggers `openAdminPanel` in `MainActivity.kt`, launching Jetpack Credential Manager Google Sign-In (`AuthRepository.signInWithGoogleInteractive`), verifying email verification status and `OwnerAccounts.isVerifiedOwner(user)`, and validating `adminRepo.verifyAdminAccess()`.
- **Non-Owner & Staff Blocking:** Unverified accounts, Normal Users, and Staff (`STAFF`, `MANAGER`) are immediately signed out/rejected with `"Access denied: Account is not an authorized GUDDI Owner."`

---

## 3. Android Application Release & Build Details

- **Application ID:** `com.aistudio.guddi.ottstream`
- **Version:** `versionCode = 1`, `versionName = "1.0"` (`minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`)
- **Verified Debug Artifact Built:** `app/build/outputs/apk/debug/app-debug.apk` (Size: ~35.7 MB / 37,468,493 bytes)
- **Release Signing Requirement (Owner Action Required):** `app/build.gradle.kts` expects `KEYSTORE_PATH` (or `my-upload-key.jks` at project root) with `STORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. No production `.jks` keystore is stored in source control. Use CI secret `KEYSTORE_BASE64` in `.github/workflows/android.yml` or supply a local keystore to run `./gradlew assembleRelease`.
- **Firebase Config Requirement (Owner Action Required):** The workspace `app/google-services.json` contains an AI Studio initialization placeholder API key. Before releasing to production users, replace `app/google-services.json` (and set `GOOGLE_SERVICES_JSON_BASE64` in GitHub Secrets) with the production `google-services.json` downloaded from Firebase Console (including SHA-1/SHA-256 fingerprints of your release keystore).

---

## 4. Official Website Deployment Details

- **Source Directory:** `/public/index.html` + `/public/assets/`
- **Firebase Hosting Configuration:** `firebase.json` maps `"public": "public"` with SPA rewrite `** -> /index.html`.
- **Deployment & Config Requirements (Owner Action Required):**
  1. Add your Web app's `apiKey` (and verified `appId`) from Firebase Console into `firebaseConfig` in `public/index.html`.
  2. Deploy via `firebase deploy --only hosting` and bind your custom domain + SSL certificate in the Firebase Hosting console.

---

## 5. Advertising Configuration Handover

| Network | Platform | Placement / Identifier | Status |
| :--- | :--- | :--- | :--- |
| **Advertica** | Android & Web | Banner 320×50, Smartlink (`6a3c32485a`), Direct Smartlink (`placementName=GUDDI`), Popup script, Redirect script (`bonepa.com`) | Configured in `AdController.kt` & `AdModels.kt`; Web slot synced via `ad_settings/global_config` |
| **Start.io** | Android | App ID `211277591`; Banner (`GuddiBannerAdSlot.kt`) & Pre-watch Interstitial (`AdController.showStartIoInterstitial`) | SDK integrated; requires `STARTIO_PARTNER_ID` & `STARTIO_API_TOKEN` Cloud Function secrets for revenue sync |
| **Adsterra** | Web / Smartlink | Smartlink_2 ID `32678615` | Placement ID configured; requires valid HTTPS Adsterra Smartlink URL in Admin Panel & `ADSTERRA_API_TOKEN` secret for revenue sync |

---

## 6. Telegram Bot & Channel Handover

- **Official Channel:** `https://t.me/GUDDIOfficial` (`@GUDDIOfficial`)
- **Official Community:** `https://t.me/GUDDIOfficial_Community` (`@GUDDIOfficial_Community`)
- **Backend Implementation:** `/backend/functions/telegramPublisher.js`, `/backend/functions/telegramTemplates.js`, Firestore triggers (`onTelegramContentWritten`, `onTelegramSeasonWritten`, `onTelegramEpisodeWritten`), HTTPS manager (`telegramManage`), and scheduled queue processor (`telegramProcessQueueCron`).
- **Owner Action Required:** Set `TELEGRAM_BOT_TOKEN` in Firebase Functions Secret Manager (`firebase functions:secrets:set TELEGRAM_BOT_TOKEN`), deploy functions (`firebase deploy --only functions`), and make the bot an Administrator of `@GUDDIOfficial`.

---

## 7. Backup, Rollback & 30-Day Post-Handover Support

- **Backup & Rollback:** Always retain an offline copy of `firestore.rules`, `/backend/functions/`, `/public/`, `/app/`, and Firestore scheduled exports in Google Cloud Console before modifying rules or deploying updates.
- **30-Day Post-Handover Support Window:**
  - **Start Date:** 2026-12-11 (upon Owner acceptance)
  - **End Date:** 2027-01-10
  - **Scope:** Deployment bug fixes, regression fixes on delivered Phase 01–12 scope, APK build/signing assistance, Owner Admin access troubleshooting, and Firebase/Telegram secret configuration guidance.
