# GUDDI Android OTT Application — Telegram Automation Handover Guide

This document is prepared for professional developers or DevOps engineers setting up the GUDDI Telegram Automation and Official Community Integration backend.

## 1. Architecture Overview
- **Backend Runtime:** Node.js 20 Cloud Functions (V2) located in `/backend/functions/`.
- **Database:** Cloud Firestore (Named Database ID: `ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403`).
- **Client App:** Kotlin & Jetpack Compose Android OTT App with Admin CMS (`AdminTelegramSection.kt`).
- **Security:** Secrets managed via Firebase Cloud Functions Secret Manager (`defineSecret("TELEGRAM_BOT_TOKEN")`). No secrets are stored in the Android APK or repository.

---

## 2. Professional Setup Instructions for Deployment

To hand this over to a professional or execute it yourself later, follow these precise steps:

### Step 1: Clone Repository & Install Dependencies
```bash
git clone https://github.com/emadchowdhury420-max/GUDDI.git
cd GUDDI/backend/functions
npm install
```

### Step 2: Set Firebase Secret for Telegram Bot Token
Instruct the professional to set the Telegram Bot API token in Firebase Cloud Functions Secrets:
```bash
firebase functions:secrets:set TELEGRAM_BOT_TOKEN
```
*(Paste your private BotFather token securely into Firebase Functions Secret Manager when prompted; never commit or store it in source files.)*

### Step 3: Deploy Firestore Rules, Indexes & Cloud Functions
```bash
firebase deploy --only firestore,functions
```

### Step 4: Telegram Channel Administrator Setup
1. Add the Telegram Bot as an **Administrator** on the official channel `@GUDDIOfficial`.
2. Required permissions: **Post Messages** and **Edit Messages of Others**.

### Step 5: Verify via Admin CMS
1. Open the GUDDI Android App, tap the circular **GUDDI Logo Mark** in the top header **5 times within 2.5 seconds** (or long-press the copyright footer in My GUDDI), and authenticate via **Google Sign-In** with an authorized Owner account (`emadchowdhury420@gmail.com` or `emadchowdhury2824@gmail.com`).
2. Navigate to the **Telegram** tab.
3. Tap **TEST BOT CONNECTION** to verify successful API connectivity and admin status.
