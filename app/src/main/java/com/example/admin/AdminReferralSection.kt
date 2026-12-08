package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.referral.REFERRAL_REWARD_BDT
import com.example.referral.ReferralQualificationEvaluator
import com.example.referral.ReferralRecord
import com.example.referral.ReferralSettingsConfig
import com.example.referral.ReferralStatus
import com.example.referral.ReferralTransactionRecord
import com.example.referral.TwoDayQualificationRule
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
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
fun AdminReferralSection(
    referrals: List<ReferralRecord>,
    settings: ReferralSettingsConfig,
    transactions: List<ReferralTransactionRecord>,
    onApproveReward: (ReferralRecord) -> Unit,
    onRejectReferral: (ReferralRecord, String) -> Unit,
    onRefresh: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var rejectingTarget by remember { mutableStateOf<ReferralRecord?>(null) }
    var rejectionReasonInput by remember { mutableStateOf("") }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd MMM dd", Locale.US) }

    val filtered = remember(referrals, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isBlank()) {
            referrals
        } else {
            referrals.filter { rec ->
                val dateStr = if (rec.registeredAtMillis > 0L) dateFormat.format(Date(rec.registeredAtMillis)).lowercase(Locale.US) else ""
                rec.referralCode.lowercase(Locale.US).contains(q) ||
                    rec.referrerUserId.lowercase(Locale.US).contains(q) ||
                    rec.referrerDisplayName.lowercase(Locale.US).contains(q) ||
                    rec.referredUserId.lowercase(Locale.US).contains(q) ||
                    rec.referredDisplayName.lowercase(Locale.US).contains(q) ||
                    rec.referredContact.lowercase(Locale.US).contains(q) ||
                    dateStr.contains(q)
            }
        }
    }

    val approvedTotalBdt = referrals.count { it.status == ReferralStatus.APPROVED && it.rewardGranted } * REFERRAL_REWARD_BDT
    val pendingLiabilityBdt = referrals.count { it.status == ReferralStatus.PENDING || it.status == ReferralStatus.QUALIFIED } * REFERRAL_REWARD_BDT
    val flaggedCount = referrals.count { it.suspiciousFlags.isNotEmpty() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_referral_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header & Refresh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = GuddiRedPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("REFERRAL & ৳10 REWARDS MANAGER", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Referrals", tint = Color.White)
                }
            }
        }

        // 2. Unresolved 2-Day Rule Status Banner
        item {
            val isUnresolved = settings.twoDayRuleMode == TwoDayQualificationRule.UNRESOLVED
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isUnresolved) Color(0xFF2B2108) else GuddiSurface)
                    .border(1.dp, if (isUnresolved) Color(0xFFFFB300) else GuddiBorder, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = if (isUnresolved) Color(0xFFFFB300) else GuddiGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "2-Day Qualification Rule: ${settings.twoDayRuleMode.label}",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isUnresolved) Color(0xFFFFE082) else Color.White
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = settings.twoDayRuleMode.description,
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                }
            }
        }

        // 3. Liabilities & Overview Metrics
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiabilityTile("Total Referrals", "${referrals.size}", Color.White, Modifier.weight(1f))
                LiabilityTile("Pending Liability", "৳$pendingLiabilityBdt", Color(0xFFFFB300), Modifier.weight(1f))
                LiabilityTile("Approved Paid", "৳$approvedTotalBdt", GuddiGreen, Modifier.weight(1f))
                LiabilityTile("Flagged", "$flaggedCount", Color(0xFFFF5252), Modifier.weight(1f))
            }
        }

        // 4. Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search by user, code, contact, or date", fontFamily = OutfitFontFamily) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = GuddiRedPrimary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GuddiSurfaceVariant,
                    unfocusedContainerColor = GuddiSurface,
                    focusedBorderColor = GuddiRedPrimary,
                    unfocusedBorderColor = GuddiBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_referral_search_input")
            )
        }

        // 5. Referrals List
        item {
            Text("REFERRAL RECORDS (${filtered.size})", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = GuddiTextMuted)
        }

        if (filtered.isEmpty()) {
            item {
                Text(
                    text = "No referral records match the current filter.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextMuted
                )
            }
        } else {
            items(filtered, key = { it.referralId }) { rec ->
                AdminReferralCard(
                    record = rec,
                    settings = settings,
                    onApprove = { onApproveReward(rec) },
                    onRejectRequest = {
                        rejectingTarget = rec
                        rejectionReasonInput = ""
                    }
                )
            }
        }

        // 6. Reward Transaction History
        item {
            Spacer(Modifier.height(6.dp))
            Text("REWARD TRANSACTION LEDGER (${transactions.size})", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
        }
        if (transactions.isEmpty()) {
            item {
                Text("No referral reward disbursements yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
            }
        } else {
            items(transactions, key = { it.txId }) { tx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.description, fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color.White)
                        Text("User: ${tx.userId} • Approved by ${tx.createdBy.ifBlank { "admin" }}", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                    }
                    val isCredit = tx.amountBdt >= 0
                    val absFormatted = FinanceCalculator.formatBdtExact(kotlin.math.abs(tx.amountBdt))
                    Text(
                        text = if (isCredit) "+$absFormatted" else "-$absFormatted",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = if (isCredit) GuddiGreen else Color(0xFFFFB300)
                    )
                }
            }
        }
    }

    rejectingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingTarget = null },
            containerColor = GuddiSurface,
            title = { Text("Reject Referral?", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = {
                Column {
                    Text(
                        text = "Mark referral for '${target.referredDisplayName.ifBlank { target.referredUserId }}' (code ${target.referralCode}) as Rejected.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = { rejectionReasonInput = it },
                        label = { Text("Rejection reason (optional)", fontFamily = OutfitFontFamily) },
                        placeholder = { Text("e.g. Suspected duplicate/abuse pattern", fontFamily = OutfitFontFamily) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        rejectingTarget = null
                        onRejectReferral(target, rejectionReasonInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("REJECT REFERRAL", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingTarget = null }) {
                    Text("CANCEL", color = GuddiTextMuted)
                }
            }
        )
    }
}

@Composable
private fun LiabilityTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = BebasNeueFontFamily, fontSize = 19.sp, color = accent)
        Text(label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
    }
}

@Composable
private fun AdminReferralCard(
    record: ReferralRecord,
    settings: ReferralSettingsConfig,
    onApprove: () -> Unit,
    onRejectRequest: () -> Unit
) {
    val check = ReferralQualificationEvaluator.evaluate(record, settings)
    val badgeColor = when (record.status) {
        ReferralStatus.APPROVED -> GuddiGreen
        ReferralStatus.QUALIFIED -> Color(0xFF40C4FF)
        ReferralStatus.PENDING -> Color(0xFFFFB300)
        ReferralStatus.REJECTED -> Color(0xFFFF5252)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurface)
            .border(1.dp, if (record.suspiciousFlags.isNotEmpty()) Color(0xFFFFB300) else GuddiBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Code: ${record.referralCode} • Reward: ৳${record.rewardAmountBdt}",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White
                )
                Text(
                    text = "Referrer: ${record.referrerDisplayName.ifBlank { record.referrerUserId }}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextSecondary
                )
                Text(
                    text = "Referred: ${record.referredDisplayName.ifBlank { record.referredUserId }} (${record.referredContact.ifBlank { record.referredUserId }})",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeColor.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(record.status.label.uppercase(Locale.US), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = badgeColor)
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Progress: Login=${if (check.hasLoggedIn) "Yes" else "No"} • Drama/Series=${if (check.hasDramaOrSeriesActivity) "Yes (${record.qualifyingContentTitle})" else "No"} • Active Days=${record.activeDateKeys.distinct().size} • 2-Day=${if (check.twoDayConditionMet) "Met" else if (settings.twoDayRuleMode == TwoDayQualificationRule.UNRESOLVED) "Unresolved" else "Pending"}",
            fontFamily = OutfitFontFamily,
            fontSize = 11.sp,
            color = GuddiTextSecondary
        )

        if (record.suspiciousFlags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Review Flag(s): ${record.suspiciousFlags.joinToString(", ")}",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = Color(0xFFFFB300)
            )
        }

        if (record.status == ReferralStatus.REJECTED && record.rejectionReason.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("Rejection: ${record.rejectionReason}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color(0xFFFF8A80))
        }

        if (record.status != ReferralStatus.APPROVED && record.status != ReferralStatus.REJECTED) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApprove,
                    enabled = check.isEligibleForReward && !record.rewardGranted,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.Black)
                    Spacer(Modifier.width(4.dp))
                    Text("APPROVE ৳10", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.Black)
                }
                OutlinedButton(
                    onClick = onRejectRequest,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5252)),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFFF5252))
                    Spacer(Modifier.width(4.dp))
                    Text("REJECT", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color(0xFFFF5252))
                }
            }
        }
    }
}
