package com.example.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.admin.FinanceCalculator
import com.example.ads.AdEligibilityState
import com.example.ads.SubscriptionAdStatus
import com.example.referral.MIN_WITHDRAWAL_AMOUNT_BDT
import com.example.referral.ReferralTransactionRecord
import com.example.referral.ReferralWalletRecord
import com.example.referral.RewardedAdSettingsConfig
import com.example.referral.WALLET_MONTHLY_PREMIUM_PRICE_BDT
import com.example.referral.WithdrawalRequestRecord
import com.example.referral.WithdrawalStatus
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MyWalletAndSubscriptionModal(
    initialTab: Int = 0,
    wallet: ReferralWalletRecord,
    transactions: List<ReferralTransactionRecord>,
    withdrawals: List<WithdrawalRequestRecord> = emptyList(),
    rewardedAdSettings: RewardedAdSettingsConfig = RewardedAdSettingsConfig(),
    rewardedAdCreditsCount: Int = 0,
    adEligibility: AdEligibilityState,
    subscriptions: List<SubscriptionDetailsItem>,
    paymentHistory: List<PaymentHistoryItem>,
    onPurchaseMonthlyWithWallet: () -> Unit = {},
    onSubmitWithdrawal: (amountBdt: Double, method: String, accountNumber: String) -> Unit = { _, _, _ -> },
    onVerifyRewardedAd: (adNetwork: String) -> Unit = {},
    onOpenReferralDashboard: () -> Unit,
    onOpenAdFreeSheet: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var showConfirmWalletPurchase by remember { mutableStateOf(false) }

    var withdrawMethod by remember { mutableStateOf("bKash") }
    var withdrawAccount by remember { mutableStateOf("") }
    var withdrawAmountInput by remember { mutableStateOf("") }

    val parsedWithdrawAmount = withdrawAmountInput.trim().toDoubleOrNull() ?: 0.0
    val canPurchasePremium = wallet.approvedRewardsBdt >= WALLET_MONTHLY_PREMIUM_PRICE_BDT
    val canSubmitWithdrawal = parsedWithdrawAmount >= MIN_WITHDRAWAL_AMOUNT_BDT &&
        parsedWithdrawAmount <= wallet.approvedRewardsBdt &&
        withdrawAccount.trim().length in 11..32

    val latestSub = subscriptions.firstOrNull()
    val formatter = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .statusBarsPadding()
            .testTag("wallet_subscription_modal")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiBlack)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WALLET & SUBSCRIPTION",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
                Text(
                    text = "Referral Wallet balance, withdrawals, pass redemption & Ad-Free billing",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = GuddiSurface,
            contentColor = Color.White,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = GuddiRedPrimary
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text("REFERRAL WALLET", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text("SUBSCRIPTION & REWARDS", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
                }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedTab == 0) {
                // 1. Wallet Overview Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = GuddiGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "REFERRAL REWARD WALLET (BDT)",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 19.sp,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WalletMetricTile(
                                label = "Available",
                                value = FinanceCalculator.formatBdtExact(wallet.approvedRewardsBdt),
                                accent = GuddiGreen,
                                modifier = Modifier.weight(1f)
                            )
                            WalletMetricTile(
                                label = "On Hold (Wdr)",
                                value = FinanceCalculator.formatBdtExact(wallet.pendingWithdrawalBdt),
                                accent = GuddiGold,
                                modifier = Modifier.weight(1f)
                            )
                            WalletMetricTile(
                                label = "Total Earned",
                                value = FinanceCalculator.formatBdtExact(wallet.totalEarnedBdt),
                                accent = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Pending Rewards: ${FinanceCalculator.formatBdtExact(wallet.pendingRewardsBdt)} • Withdrawn: ${FinanceCalculator.formatBdtExact(wallet.withdrawnBdt)} • Spent on Pass: ${FinanceCalculator.formatBdtExact(wallet.spentOnPremiumBdt)}",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Purchase Monthly Ad-Free Pass (৳99) with Wallet
                        Button(
                            onClick = { showConfirmWalletPurchase = true },
                            enabled = canPurchasePremium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GuddiGreen,
                                disabledContainerColor = GuddiSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wallet_buy_premium_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (canPurchasePremium) Color.Black else GuddiTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (canPurchasePremium) {
                                    "BUY MONTHLY AD-FREE PASS (৳99 FROM WALLET)"
                                } else {
                                    "NEED ৳99 AVAILABLE FOR AD-FREE PASS"
                                },
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 14.sp,
                                color = if (canPurchasePremium) Color.Black else GuddiTextMuted
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = onOpenReferralDashboard,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GuddiRedPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = null,
                                tint = GuddiRedPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("OPEN REFERRALS & MILESTONES", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                        }
                    }
                }

                // 2. Cash Withdrawal Form (bKash / Nagad, Min ৳500)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = GuddiGold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "CASH WITHDRAWAL (MIN ৳500 BDT)",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Approved Referral Wallet rewards can be withdrawn to bKash or Nagad once your available balance reaches ৳500 BDT. Requests require Admin payout verification.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("bKash", "Nagad").forEach { m ->
                                val isSelected = withdrawMethod == m
                                val isNagad = m.equals("Nagad", ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) GuddiRedDark.copy(alpha = 0.4f) else GuddiSurfaceVariant)
                                        .border(if (isSelected) 1.5.dp else 1.dp, if (isSelected) GuddiRedPrimary else GuddiBorder, RoundedCornerShape(10.dp))
                                        .clickable { withdrawMethod = m }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("withdraw_method_${m.lowercase(Locale.US)}"),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isNagad) {
                                            com.example.payment.OfficialNagadLogo(width = 36, height = 24)
                                        } else {
                                            com.example.payment.OfficialBkashLogo(width = 36, height = 24)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = m,
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = withdrawAccount,
                            onValueChange = { if (it.length <= 32) withdrawAccount = it },
                            label = { Text("$withdrawMethod Wallet Number (11 digits)", fontFamily = OutfitFontFamily) },
                            placeholder = { Text("01XXXXXXXXX", fontFamily = OutfitFontFamily) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdraw_account_input")
                        )

                        Spacer(Modifier.height(8.dp))

                        OutlinedTextField(
                            value = withdrawAmountInput,
                            onValueChange = { withdrawAmountInput = it },
                            label = { Text("Withdrawal Amount (BDT, min 500)", fontFamily = OutfitFontFamily) },
                            placeholder = { Text("500", fontFamily = OutfitFontFamily) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdraw_amount_input")
                        )

                        if (parsedWithdrawAmount > 0.0 && parsedWithdrawAmount < MIN_WITHDRAWAL_AMOUNT_BDT) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Minimum withdrawal amount is ৳500 BDT.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xFFFF8A80)
                            )
                        } else if (parsedWithdrawAmount > wallet.approvedRewardsBdt) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Requested amount exceeds available wallet balance (${FinanceCalculator.formatBdtExact(wallet.approvedRewardsBdt)}).",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xFFFF8A80)
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Button(
                            onClick = {
                                onSubmitWithdrawal(parsedWithdrawAmount, withdrawMethod, withdrawAccount.trim())
                                withdrawAmountInput = ""
                            },
                            enabled = canSubmitWithdrawal,
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_withdrawal_btn")
                        ) {
                            Text(
                                text = "REQUEST $withdrawMethod WITHDRAWAL",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                        }
                    }
                }

                // 3. Withdrawal History
                if (withdrawals.isNotEmpty()) {
                    item {
                        Text(
                            text = "WITHDRAWAL REQUESTS (${withdrawals.size})",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                    }
                    items(withdrawals, key = { it.withdrawalId }) { req ->
                        val statusColor = when (req.status) {
                            WithdrawalStatus.PAID, WithdrawalStatus.APPROVED -> GuddiGreen
                            WithdrawalStatus.REJECTED -> Color(0xFFFF5252)
                            WithdrawalStatus.PENDING -> GuddiGold
                        }
                        val dateLabel = if (req.createdAtMillis > 0L) formatter.format(Date(req.createdAtMillis)) else "Recent"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${req.method} (${req.accountNumber})",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "${FinanceCalculator.formatBdtExact(req.amountBdt)} • ${req.status.name}",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = statusColor
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Requested $dateLabel" +
                                    if (req.payoutReference.isNotBlank()) " • Ref: ${req.payoutReference}" else "",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextMuted
                            )
                            if (req.status == WithdrawalStatus.REJECTED && req.rejectionReason.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Rejected: ${req.rejectionReason} (refunded to wallet)",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = Color(0xFFFF8A80)
                                )
                            }
                        }
                    }
                }

                // 4. Referral Wallet Transactions Ledger
                item {
                    Text(
                        text = "WALLET TRANSACTIONS (${transactions.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 17.sp,
                        color = Color.White
                    )
                }

                if (transactions.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No wallet transactions yet.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = GuddiTextMuted
                            )
                        }
                    }
                } else {
                    items(transactions, key = { it.txId }) { tx ->
                        val isPositive = tx.amountBdt >= 0.0
                        val formattedAmt = FinanceCalculator.formatBdtExact(kotlin.math.abs(tx.amountBdt))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description.ifBlank { "Wallet Entry" },
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "${tx.status} • ${tx.type} • ${tx.txId.take(14)}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = GuddiTextMuted
                                )
                            }
                            Text(
                                text = if (isPositive) "+$formattedAmt" else "-$formattedAmt",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 18.sp,
                                color = if (isPositive) GuddiGreen else GuddiGold
                            )
                        }
                    }
                }
            } else {
                // Subscription, Rewarded Ads & Payments Tab
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiRedDark.copy(alpha = 0.3f))
                            .border(1.dp, GuddiRedPrimary.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = GuddiGold, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AD-FREE SUBSCRIPTION STATUS",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 19.sp,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val statusTitle = when (adEligibility.subscriptionStatus) {
                            SubscriptionAdStatus.ACTIVE -> "ACTIVE (${adEligibility.planName})"
                            SubscriptionAdStatus.EXPIRED -> "EXPIRED (${adEligibility.planName})"
                            SubscriptionAdStatus.PENDING_PAYMENT -> "PAYMENT PENDING VERIFICATION"
                            SubscriptionAdStatus.REJECTED_PAYMENT -> "LAST PAYMENT REJECTED"
                            SubscriptionAdStatus.FREE -> "FREE AD-SUPPORTED ACCOUNT"
                        }
                        Text(
                            text = statusTitle,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (!adEligibility.shouldShowAds) GuddiGreen else GuddiGold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val startText = latestSub?.startAtMillis?.let { formatter.format(Date(it)) } ?: "—"
                        val expiryText = (adEligibility.expiresAtMillis ?: latestSub?.expiresAtMillis)?.let {
                            formatter.format(Date(it))
                        } ?: if (adEligibility.subscriptionStatus == SubscriptionAdStatus.ACTIVE) "Trial / Unlimited" else "—"

                        Text(
                            text = "Package: ${latestSub?.planName ?: adEligibility.planName}",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextSecondary
                        )
                        Text(
                            text = "Start Date: $startText  •  Expiry Date: $expiryText",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Important: All movies, dramas, and web series are open to every user. Subscriptions, milestones, and rewarded ads remove advertisements only.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = onOpenAdFreeSheet,
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("wallet_manage_subscription_btn")
                        ) {
                            Text(
                                text = if (!adEligibility.shouldShowAds) "VIEW PASS OR SUBMIT BKASH RENEWAL" else "ACTIVATE AD-FREE PASS / SUBMIT BKASH",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                // Rewarded Ads for Temporary Ad-Free Access ONLY (Never counts as revenue/sales)
                item {
                    val reqCount = rewardedAdSettings.requiredAdsCount.coerceAtLeast(1)
                    val progressInCycle = rewardedAdCreditsCount % reqCount
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PlayCircleOutline, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "REWARDED ADS (TEMPORARY AD-FREE)",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (rewardedAdSettings.isEnabled) {
                                "Watch $reqCount server-verified rewarded ads to remove ads for ${rewardedAdSettings.rewardDurationHours} hours. Never unlocks paid content or counts as sales revenue."
                            } else {
                                "Rewarded-ad temporary ad removal is currently paused by Admin."
                            },
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Verified Progress: $progressInCycle / $reqCount ads completed ($rewardedAdCreditsCount total verified)",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = GuddiGreen
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { onVerifyRewardedAd("START_IO") },
                            enabled = rewardedAdSettings.isEnabled,
                            border = BorderStroke(1.dp, GuddiGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("verify_rewarded_ad_btn")
                        ) {
                            Text(
                                text = "VERIFY REWARDED AD COMPLETION",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "SUBSCRIPTION PAYMENT HISTORY (${paymentHistory.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 17.sp,
                        color = Color.White
                    )
                }

                if (paymentHistory.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No bKash or Ad-Free payment requests submitted yet.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = GuddiTextMuted
                            )
                        }
                    }
                } else {
                    items(paymentHistory, key = { it.paymentId }) { payment ->
                        val statusColor = when (payment.status.uppercase()) {
                            "APPROVED" -> GuddiGreen
                            "REJECTED" -> GuddiRedPrimary
                            else -> GuddiGold
                        }
                        val dateLabel = if (payment.createdAtMillis > 0L) formatter.format(Date(payment.createdAtMillis)) else "Recent"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isNagad = payment.method.contains("Nagad", ignoreCase = true)
                                val methodLabel = if (isNagad) "Nagad Send Money" else "bKash Payment"
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isNagad) {
                                        com.example.payment.OfficialNagadLogo(width = 38, height = 24)
                                    } else {
                                        com.example.payment.OfficialBkashLogo(width = 38, height = 24)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = payment.planName,
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = Color.White
                                        )
                                        Text(
                                            text = methodLabel,
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 10.sp,
                                            color = if (isNagad) GuddiGold else GuddiRedPrimary
                                        )
                                    }
                                }
                                Text(
                                    text = payment.status,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = statusColor
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Amount: ৳${payment.amount.toInt()} BDT • TrxID: ${payment.transactionId} • $dateLabel",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextMuted
                            )
                            if (payment.status.equals("REJECTED", ignoreCase = true) && payment.rejectionReason.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Rejection reason: ${payment.rejectionReason}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiRedPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmWalletPurchase) {
        AlertDialog(
            onDismissRequest = { showConfirmWalletPurchase = false },
            containerColor = GuddiSurface,
            title = {
                Text("Buy Monthly Ad-Free Pass?", fontFamily = BebasNeueFontFamily, color = Color.White)
            },
            text = {
                Text(
                    text = "Deduct ৳99 BDT from your available Referral Wallet (${FinanceCalculator.formatBdtExact(wallet.approvedRewardsBdt)}) to activate 30 days of Ad-Free streaming?",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmWalletPurchase = false
                        onPurchaseMonthlyWithWallet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen)
                ) {
                    Text("CONFIRM ৳99 PURCHASE", fontFamily = BebasNeueFontFamily, color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmWalletPurchase = false }) {
                    Text("CANCEL", color = GuddiTextMuted)
                }
            }
        )
    }
}

@Composable
private fun WalletMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = accent)
        Text(text = label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
    }
}
