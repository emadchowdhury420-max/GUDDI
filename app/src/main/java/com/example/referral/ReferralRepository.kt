package com.example.referral

import android.content.Context
import android.util.Log
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ReferralRepository(
    private val firestore: FirebaseFirestore
) {
    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    private fun isActiveAuthenticatedUser(userId: String): Boolean {
        if (userId.isBlank() || userId == "guest_viewer") return false
        return FirebaseAuth.getInstance().currentUser?.uid == userId
    }

    /**
     * Ensures the authenticated user owns a unique referral code & link in `referral_codes` and `referral_data`.
     */
    suspend fun ensureUserReferralCode(userId: String): ReferralDataSummary? {
        if (!isActiveAuthenticatedUser(userId)) return null
        val dataPath = "referral_data/$userId"
        return try {
            val existingData = firestore.collection("referral_data").document(userId).get().await()
            if (existingData.exists()) {
                val existingCode = existingData.getString("referralCode").orEmpty()
                val existingLink = existingData.getString("referralLink")
                    ?.takeIf { it.isNotBlank() }
                    ?: ReferralCodeGenerator.buildReferralLink(existingCode)
                if (existingCode.isNotBlank()) {
                    return ReferralDataSummary(
                        userId = userId,
                        referralCode = existingCode,
                        referralLink = existingLink,
                        invitedCount = (existingData.get("invitedCount") as? Number)?.toInt() ?: 0
                    )
                }
            }

            var assignedCode = ""
            for (salt in 0..8) {
                val candidate = ReferralCodeGenerator.generateDeterministicCode(userId, salt)
                val codeDocRef = firestore.collection("referral_codes").document(candidate)
                val codeSnap = codeDocRef.get().await()
                if (!codeSnap.exists()) {
                    val link = ReferralCodeGenerator.buildReferralLink(candidate)
                    codeDocRef.set(
                        mapOf(
                            "code" to candidate,
                            "ownerUserId" to userId,
                            "referralLink" to link,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    assignedCode = candidate
                    break
                } else if (codeSnap.getString("ownerUserId") == userId) {
                    assignedCode = candidate
                    break
                }
            }

            if (assignedCode.isBlank()) {
                return null
            }

            val link = ReferralCodeGenerator.buildReferralLink(assignedCode)
            firestore.collection("referral_data").document(userId).set(
                mapOf(
                    "userId" to userId,
                    "referralCode" to assignedCode,
                    "referralLink" to link,
                    "invitedCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            ReferralDataSummary(
                userId = userId,
                referralCode = assignedCode,
                referralLink = link,
                invitedCount = 0
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, dataPath)
            null
        }
    }

    /**
     * Validates a referral code or deep link and attributes the newly created user once (`referrals/{referredUid}`).
     * Prevents self-referrals, invalid codes, and duplicate attributions.
     */
    suspend fun attributeNewUserWithReferral(
        referredUserId: String,
        referredDisplayName: String,
        referredContact: String,
        rawCodeOrLink: String
    ): ReferralAttributionResult {
        val code = ReferralCodeGenerator.extractCodeFromDeepLink(rawCodeOrLink)
            ?: ReferralCodeGenerator.normalizeCode(rawCodeOrLink)
        if (code.isBlank()) return ReferralAttributionResult.NoCodeProvided

        if (!ReferralCodeGenerator.isValidCodeFormat(code)) {
            return ReferralAttributionResult.Rejected("Referral code format is invalid.")
        }

        val referralRef = firestore.collection("referrals").document(referredUserId)
        val path = "referrals/$referredUserId"

        return try {
            // Prevent duplicate attribution or post-registration referrer modification
            val existingReferral = referralRef.get().await()
            if (existingReferral.exists()) {
                return ReferralAttributionResult.Rejected("Referral attribution is already locked for this account.")
            }

            val codeDoc = firestore.collection("referral_codes").document(code).get().await()
            if (!codeDoc.exists()) {
                return ReferralAttributionResult.Rejected("Referral code '$code' was not found.")
            }

            val referrerUserId = codeDoc.getString("ownerUserId").orEmpty()
            if (referrerUserId.isBlank()) {
                return ReferralAttributionResult.Rejected("Referral code '$code' has no valid owner.")
            }
            if (referrerUserId == referredUserId) {
                return ReferralAttributionResult.Rejected("Self-referrals are not permitted.")
            }

            val cleanName = referredDisplayName.trim().ifBlank { "GUDDI Streamer" }.take(120)
            val cleanContact = referredContact.trim().take(160)
            val todayKey = ReferralQualificationEvaluator.formatDateKey(System.currentTimeMillis())

            val payload = mutableMapOf<String, Any>(
                "referralId" to referredUserId,
                "referrerUserId" to referrerUserId,
                "referredUserId" to referredUserId,
                "referralCode" to code,
                "referredDisplayName" to cleanName,
                "status" to ReferralStatus.PENDING.name,
                "hasLoggedIn" to true,
                "hasDramaOrSeriesActivity" to false,
                "activeDateKeys" to listOf(todayKey),
                "twoDayConditionMet" to false,
                "rewardGranted" to false,
                "rewardAmountBdt" to REFERRAL_REWARD_BDT,
                "registeredAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanContact.isNotBlank()) {
                payload["referredContact"] = cleanContact
            }

            // Must commit referrals/{uid} BEFORE creating the notifications so security rules' exists() check succeeds
            referralRef.set(payload).await()

            // Create initial notifications sequentially (best-effort)
            runCatching {
                firestore.collection("notifications")
                    .document("ref_reg_$referredUserId")
                    .set(
                        mapOf(
                            "notificationId" to "ref_reg_$referredUserId",
                            "userId" to referrerUserId,
                            "title" to "New Referral Joined!",
                            "message" to "$cleanName joined GUDDI using your code $code. Status: Pending qualification (৳$REFERRAL_REWARD_BDT on eligibility).",
                            "type" to "REFERRAL_REGISTERED",
                            "referralId" to referredUserId,
                            "status" to ReferralStatus.PENDING.name,
                            "amountBdt" to REFERRAL_REWARD_BDT,
                            "isRead" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            runCatching {
                firestore.collection("notifications")
                    .document("ref_pending_$referredUserId")
                    .set(
                        mapOf(
                            "notificationId" to "ref_pending_$referredUserId",
                            "userId" to referredUserId,
                            "title" to "Referral Applied ($code)",
                            "message" to "Your referral is currently Pending qualification (login + Drama/Web Series activity + 2-day rule).",
                            "type" to "REFERRAL_PENDING",
                            "referralId" to referredUserId,
                            "status" to ReferralStatus.PENDING.name,
                            "amountBdt" to REFERRAL_REWARD_BDT,
                            "isRead" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }

            ReferralAttributionResult.Applied(code = code, referrerUserId = referrerUserId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            ReferralAttributionResult.Rejected(e.localizedMessage ?: "Unable to verify referral code right now.")
        }
    }

    /**
     * Records active date & login telemetry on `referrals/{userId}` if the user was referred and is PENDING.
     */
    suspend fun recordDailyLoginActivity(userId: String) {
        if (!isActiveAuthenticatedUser(userId)) return
        val docRef = firestore.collection("referrals").document(userId)
        try {
            val snap = docRef.get().await()
            if (!snap.exists()) return
            if (snap.getString("status") != ReferralStatus.PENDING.name) return

            val todayKey = ReferralQualificationEvaluator.formatDateKey(System.currentTimeMillis())
            @Suppress("UNCHECKED_CAST")
            val currentDays = (snap.get("activeDateKeys") as? List<String>).orEmpty()
            val updatedDays = (currentDays + todayKey).distinct().take(60)

            val updates = mutableMapOf<String, Any>(
                "hasLoggedIn" to true,
                "activeDateKeys" to updatedDays,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "recordDailyLoginActivity skipped: ${e.message}")
        }
    }

    /**
     * Records Drama or Web Series watch/download telemetry on `referrals/{userId}` if applicable.
     * Strictly ignores Movies and Shorts. Does NOT grant ৳10 or change twoDayConditionMet.
     */
    suspend fun recordDramaOrSeriesActivity(
        userId: String,
        contentTitle: String,
        contentTypeTag: String?,
        seasonsCount: Int? = null,
        episodeId: String? = null
    ) {
        if (!isActiveAuthenticatedUser(userId)) return
        if (!ReferralQualificationEvaluator.isDramaOrSeriesContent(contentTypeTag, seasonsCount, episodeId)) {
            return
        }
        val docRef = firestore.collection("referrals").document(userId)
        try {
            val snap = docRef.get().await()
            if (!snap.exists()) return
            if (snap.getString("status") != ReferralStatus.PENDING.name) return

            val todayKey = ReferralQualificationEvaluator.formatDateKey(System.currentTimeMillis())
            @Suppress("UNCHECKED_CAST")
            val currentDays = (snap.get("activeDateKeys") as? List<String>).orEmpty()
            val updatedDays = (currentDays + todayKey).distinct().take(60)

            docRef.update(
                mapOf(
                    "hasLoggedIn" to true,
                    "hasDramaOrSeriesActivity" to true,
                    "qualifyingContentTitle" to contentTitle.trim().take(200),
                    "activeDateKeys" to updatedDays,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "recordDramaOrSeriesActivity skipped: ${e.message}")
        }
    }

    fun observeMyReferralData(userId: String): Flow<ReferralDataSummary?> = callbackFlow {
        if (!isActiveAuthenticatedUser(userId)) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = firestore.collection("referral_data").document(userId)
            .addSnapshotListener { doc, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "referral_data/$userId")
                    return@addSnapshotListener
                }
                if (doc != null && doc.exists()) {
                    val code = doc.getString("referralCode").orEmpty()
                    val link = doc.getString("referralLink")?.takeIf { it.isNotBlank() }
                        ?: ReferralCodeGenerator.buildReferralLink(code)
                    trySend(
                        ReferralDataSummary(
                            userId = userId,
                            referralCode = code,
                            referralLink = link,
                            invitedCount = (doc.get("invitedCount") as? Number)?.toInt() ?: 0
                        )
                    )
                } else {
                    trySend(null)
                }
            }
        awaitClose { listener.remove() }
    }

    fun observeMyReferrals(referrerUserId: String): Flow<List<ReferralRecord>> = callbackFlow {
        if (!isActiveAuthenticatedUser(referrerUserId)) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = firestore.collection("referrals")
            .whereEqualTo("referrerUserId", referrerUserId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "referrals")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { fromReferralDoc(it) }
                    ?.sortedByDescending { it.registeredAtMillis }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeMyWallet(userId: String): Flow<ReferralWalletRecord> = callbackFlow {
        if (!isActiveAuthenticatedUser(userId)) {
            trySend(ReferralWalletRecord(userId = userId))
            awaitClose { }
            return@callbackFlow
        }
        val listener = firestore.collection("referral_wallets").document(userId)
            .addSnapshotListener { doc, err ->
                if (err != null) {
                    trySend(ReferralWalletRecord(userId = userId))
                    return@addSnapshotListener
                }
                if (doc != null && doc.exists()) {
                    trySend(
                        ReferralWalletRecord(
                            userId = userId,
                            totalEarnedBdt = (doc.get("totalEarnedBdt") as? Number)?.toDouble() ?: 0.0,
                            pendingRewardsBdt = (doc.get("pendingRewardsBdt") as? Number)?.toDouble() ?: 0.0,
                            approvedRewardsBdt = (doc.get("approvedRewardsBdt") as? Number)?.toDouble() ?: 0.0,
                            pendingWithdrawalBdt = (doc.get("pendingWithdrawalBdt") as? Number)?.toDouble() ?: 0.0,
                            withdrawnBdt = (doc.get("withdrawnBdt") as? Number)?.toDouble() ?: 0.0,
                            totalSuccessfulReferrals = (doc.get("totalSuccessfulReferrals") as? Number)?.toInt() ?: 0
                        )
                    )
                } else {
                    trySend(ReferralWalletRecord(userId = userId))
                }
            }
        awaitClose { listener.remove() }
    }

    fun observeMyTransactions(userId: String): Flow<List<ReferralTransactionRecord>> = callbackFlow {
        if (!isActiveAuthenticatedUser(userId)) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = firestore.collection("referral_transactions")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.map { doc ->
                    val ts = doc.get("createdAt") as? Timestamp
                    ReferralTransactionRecord(
                        txId = doc.getString("txId") ?: doc.id,
                        userId = doc.getString("userId") ?: userId,
                        referralId = doc.getString("referralId") ?: "",
                        referredUserId = doc.getString("referredUserId") ?: "",
                        profitRewardId = doc.getString("profitRewardId") ?: "",
                        withdrawalId = doc.getString("withdrawalId") ?: "",
                        type = doc.getString("type") ?: "REFERRAL_REWARD_CREDIT",
                        amountBdt = (doc.get("amountBdt") as? Number)?.toDouble() ?: REFERRAL_REWARD_BDT.toDouble(),
                        status = doc.getString("status") ?: "APPROVED",
                        description = doc.getString("description") ?: "Referral reward credited",
                        createdBy = doc.getString("createdBy") ?: "",
                        createdAtMillis = ts?.toDate()?.time ?: 0L
                    )
                }?.sortedByDescending { it.createdAtMillis } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeMyWithdrawals(userId: String): Flow<List<WithdrawalRequestRecord>> = callbackFlow {
        if (!isActiveAuthenticatedUser(userId)) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = firestore.collection("withdrawal_requests")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.map { doc ->
                    val createdTs = doc.get("createdAt") as? Timestamp
                    val reviewedTs = doc.get("reviewedAt") as? Timestamp
                    WithdrawalRequestRecord(
                        withdrawalId = doc.getString("withdrawalId") ?: doc.id,
                        userId = doc.getString("userId") ?: userId,
                        amountBdt = (doc.get("amountBdt") as? Number)?.toDouble() ?: 0.0,
                        method = doc.getString("method") ?: "bKash",
                        accountNumber = doc.getString("accountNumber") ?: "",
                        status = WithdrawalStatus.fromRaw(doc.getString("status")),
                        payoutReference = doc.getString("payoutReference") ?: "",
                        rejectionReason = doc.getString("rejectionReason") ?: "",
                        reviewedBy = doc.getString("reviewedBy") ?: "",
                        reviewedAtMillis = reviewedTs?.toDate()?.time ?: 0L,
                        createdAtMillis = createdTs?.toDate()?.time ?: 0L
                    )
                }?.sortedByDescending { it.createdAtMillis } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Submits a bKash/Nagad cash withdrawal request >= ৳500 BDT and holds the amount atomically.
     */
    suspend fun submitWithdrawalRequest(
        userId: String,
        amountBdt: Double,
        method: String,
        accountNumber: String
    ): Result<String> {
        if (!isActiveAuthenticatedUser(userId)) {
            return Result.failure(IllegalArgumentException("Available after verified wallet balance is active."))
        }
        val cleanMethod = method.trim()
        val cleanAccount = accountNumber.trim()
        if (cleanMethod !in listOf("bKash", "Nagad")) {
            return Result.failure(IllegalArgumentException("Withdrawal method must be bKash or Nagad."))
        }
        if (cleanAccount.length !in 8..32) {
            return Result.failure(IllegalArgumentException("Enter a valid $cleanMethod wallet number (8-32 chars)."))
        }
        if (amountBdt < MIN_WITHDRAWAL_AMOUNT_BDT) {
            return Result.failure(IllegalArgumentException("Minimum withdrawal amount is ৳500 BDT."))
        }

        val roundedAmount = kotlin.math.round(amountBdt * 100.0) / 100.0
        val withdrawalId = "wdr_${userId.take(16)}_${System.currentTimeMillis()}"
        val txId = "wdr_req_$withdrawalId"
        val walletRef = firestore.collection("referral_wallets").document(userId)
        val wdrRef = firestore.collection("withdrawal_requests").document(withdrawalId)
        val txRef = firestore.collection("referral_transactions").document(txId)

        return try {
            firestore.runTransaction { tx ->
                val walletSnap = tx.get(walletRef)
                if (!walletSnap.exists()) {
                    throw IllegalStateException("No Referral Wallet balance found.")
                }
                val approved = (walletSnap.get("approvedRewardsBdt") as? Number)?.toDouble() ?: 0.0
                if (approved < roundedAmount) {
                    throw IllegalStateException("Insufficient approved balance for ৳$roundedAmount withdrawal.")
                }
                val prevPendingWdr = (walletSnap.get("pendingWithdrawalBdt") as? Number)?.toDouble() ?: 0.0
                val nowServerTs = FieldValue.serverTimestamp()

                tx.update(
                    walletRef,
                    mapOf(
                        "approvedRewardsBdt" to (approved - roundedAmount),
                        "pendingWithdrawalBdt" to (prevPendingWdr + roundedAmount),
                        "updatedAt" to nowServerTs
                    )
                )

                tx.set(
                    wdrRef,
                    mapOf(
                        "withdrawalId" to withdrawalId,
                        "userId" to userId,
                        "amountBdt" to roundedAmount,
                        "method" to cleanMethod,
                        "accountNumber" to cleanAccount,
                        "status" to WithdrawalStatus.PENDING.name,
                        "createdAt" to nowServerTs,
                        "updatedAt" to nowServerTs
                    )
                )

                tx.set(
                    txRef,
                    mapOf(
                        "txId" to txId,
                        "userId" to userId,
                        "withdrawalId" to withdrawalId,
                        "type" to "WITHDRAWAL_REQUEST",
                        "amountBdt" to -roundedAmount,
                        "status" to "PENDING",
                        "description" to "Withdrawal request via $cleanMethod ($cleanAccount) held pending review",
                        "createdBy" to userId,
                        "createdAt" to nowServerTs
                    )
                )
            }.await()
            Result.success(withdrawalId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "withdrawal_requests/$withdrawalId")
            Result.failure(e)
        }
    }

    fun observeMyReferralNotifications(userId: String): Flow<List<ReferralNotificationItem>> = callbackFlow {
        if (!isActiveAuthenticatedUser(userId)) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = firestore.collection("notifications")
            .whereEqualTo("userId", userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    // Fallback query without orderBy in case composite index isn't deployed yet
                    firestore.collection("notifications")
                        .whereEqualTo("userId", userId)
                        .get()
                        .addOnSuccessListener { fallbackSnap ->
                            val items = fallbackSnap.documents.map { doc -> toNotificationItem(doc) }
                                .filter { it.type.startsWith("REFERRAL") }
                                .sortedByDescending { it.createdAtMillis }
                            trySend(items)
                        }
                        .addOnFailureListener {
                            trySend(emptyList())
                        }
                    return@addSnapshotListener
                }
                val items = snap?.documents?.map { doc -> toNotificationItem(doc) }
                    ?.filter { it.type.startsWith("REFERRAL") }
                    ?: emptyList()
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    fun observeReferralSettings(): Flow<ReferralSettingsConfig> = callbackFlow {
        val listener = firestore.collection("referral_settings").document(REFERRAL_SETTINGS_DOC_ID)
            .addSnapshotListener { doc, err ->
                if (err != null || doc == null || !doc.exists()) {
                    trySend(ReferralSettingsConfig())
                    return@addSnapshotListener
                }
                trySend(
                    ReferralSettingsConfig(
                        configId = doc.getString("configId") ?: doc.id,
                        rewardAmountBdt = (doc.get("rewardAmountBdt") as? Number)?.toInt() ?: REFERRAL_REWARD_BDT,
                        qualificationDaysRequired = (doc.get("qualificationDaysRequired") as? Number)?.toInt() ?: 2,
                        twoDayRuleMode = TwoDayQualificationRule.fromRaw(doc.getString("twoDayRuleMode")),
                        requireLogin = doc.getBoolean("requireLogin") ?: true,
                        requireDramaOrSeries = doc.getBoolean("requireDramaOrSeries") ?: true,
                        updatedBy = doc.getString("updatedBy") ?: ""
                    )
                )
            }
        awaitClose { listener.remove() }
    }

    suspend fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        runCatching {
            firestore.collection("notifications").document(notificationId)
                .update(mapOf("isRead" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }
    }

    companion object {
        private const val TAG = "ReferralRepository"

        fun fromReferralDoc(doc: com.google.firebase.firestore.DocumentSnapshot): ReferralRecord? {
            if (!doc.exists()) return null
            val regTs = doc.get("registeredAt") as? Timestamp ?: doc.get("createdAt") as? Timestamp
            val qualTs = doc.get("qualifiedAt") as? Timestamp
            val revTs = doc.get("reviewedAt") as? Timestamp
            @Suppress("UNCHECKED_CAST")
            val activeKeys = (doc.get("activeDateKeys") as? List<String>).orEmpty()
            @Suppress("UNCHECKED_CAST")
            val flags = (doc.get("suspiciousFlags") as? List<String>).orEmpty()

            return ReferralRecord(
                referralId = doc.getString("referralId") ?: doc.id,
                referrerUserId = doc.getString("referrerUserId") ?: "",
                referredUserId = doc.getString("referredUserId") ?: doc.id,
                referralCode = doc.getString("referralCode") ?: "",
                referrerDisplayName = doc.getString("referrerDisplayName") ?: "",
                referredDisplayName = doc.getString("referredDisplayName") ?: "GUDDI User",
                referredContact = doc.getString("referredContact") ?: "",
                status = ReferralStatus.fromRaw(doc.getString("status")),
                hasLoggedIn = doc.getBoolean("hasLoggedIn") ?: false,
                hasDramaOrSeriesActivity = doc.getBoolean("hasDramaOrSeriesActivity") ?: false,
                qualifyingContentTitle = doc.getString("qualifyingContentTitle") ?: "",
                activeDateKeys = activeKeys,
                twoDayConditionMet = doc.getBoolean("twoDayConditionMet") ?: false,
                suspiciousFlags = flags,
                rejectionReason = doc.getString("rejectionReason") ?: "",
                rewardGranted = doc.getBoolean("rewardGranted") ?: false,
                rewardAmountBdt = (doc.get("rewardAmountBdt") as? Number)?.toInt() ?: REFERRAL_REWARD_BDT,
                registeredAtMillis = regTs?.toDate()?.time ?: 0L,
                qualifiedAtMillis = qualTs?.toDate()?.time ?: 0L,
                reviewedAtMillis = revTs?.toDate()?.time ?: 0L,
                reviewedBy = doc.getString("reviewedBy") ?: "",
                createdAt = doc.get("createdAt") as? Timestamp,
                updatedAt = doc.get("updatedAt") as? Timestamp
            )
        }

        private fun toNotificationItem(doc: com.google.firebase.firestore.DocumentSnapshot): ReferralNotificationItem {
            val ts = doc.get("createdAt") as? Timestamp
            return ReferralNotificationItem(
                notificationId = doc.getString("notificationId") ?: doc.id,
                userId = doc.getString("userId") ?: "",
                title = doc.getString("title") ?: "",
                message = doc.getString("message") ?: "",
                type = doc.getString("type") ?: "",
                referralId = doc.getString("referralId") ?: "",
                status = doc.getString("status") ?: "",
                amountBdt = (doc.get("amountBdt") as? Number)?.toInt(),
                isRead = doc.getBoolean("isRead") ?: false,
                createdAtMillis = ts?.toDate()?.time ?: 0L
            )
        }
    }
}
