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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.referral.MIN_WITHDRAWAL_AMOUNT_BDT
import com.example.referral.OfficialBkashLogo
import com.example.referral.OfficialNagadLogo
import com.example.referral.ReferralTransactionRecord
import com.example.referral.ReferralWalletRecord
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
    @Suppress("UNUSED_PARAMETER") initialTab: Int = 0,
    wallet: ReferralWalletRecord,
    transactions: List<ReferralTransactionRecord>,
    withdrawals: List<WithdrawalRequestRecord> = emptyList(),
    onSubmitWithdrawal: (amountBdt: Double, method: String, accountNumber: String) -> Unit = { _, _, _ -> },
    onOpenReferralDashboard: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var withdrawMethod by remember { mutableStateOf("bKash") }
    var withdrawAccount by remember { mutableStateOf("") }
    var withdrawAmountInput by remember { mutableStateOf("") }

    val parsedWithdrawAmount = withdrawAmountInput.trim().toDoubleOrNull() ?: 0.0
    val canSubmitWithdrawal = parsedWithdrawAmount >= MIN_WITHDRAWAL_AMOUNT_BDT &&
        parsedWithdrawAmount <= wallet.approvedRewardsBdt &&
        withdrawAccount.trim().length in 11..32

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
                    text = "REFERRAL WALLET",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
                Text(
                    text = "Referral Wallet balance & cash withdrawals (bKash / Nagad)",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                        text = "Pending Rewards: ${FinanceCalculator.formatBdtExact(wallet.pendingRewardsBdt)} • Withdrawn: ${FinanceCalculator.formatBdtExact(wallet.withdrawnBdt)}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                        Text("OPEN REFERRAL DASHBOARD", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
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
                                        OfficialNagadLogo(width = 36, height = 24)
                                    } else {
                                        OfficialBkashLogo(width = 36, height = 24)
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
        }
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
