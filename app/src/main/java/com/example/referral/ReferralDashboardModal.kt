package com.example.referral

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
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
fun ReferralDashboardModal(
    referralData: ReferralDataSummary?,
    referrals: List<ReferralRecord>,
    wallet: ReferralWalletRecord,
    transactions: List<ReferralTransactionRecord>,
    notifications: List<ReferralNotificationItem>,
    settings: ReferralSettingsConfig,
    milestoneClaims: List<MilestoneClaimRecord> = emptyList(),
    onClaimMilestone: (MilestoneTier) -> Unit = {},
    onMarkNotificationRead: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val code = referralData?.referralCode.orEmpty().ifBlank { "GENERATING..." }
    val link = referralData?.referralLink.orEmpty().ifBlank {
        if (referralData?.referralCode.isNullOrBlank()) "" else ReferralCodeGenerator.buildReferralLink(code)
    }

    val totalCount = referrals.size
    val pendingCount = referrals.count { it.status == ReferralStatus.PENDING || it.status == ReferralStatus.QUALIFIED }
    val successfulCount = referrals.count { it.status == ReferralStatus.APPROVED }
    val rejectedCount = referrals.count { it.status == ReferralStatus.REJECTED }
    val pendingBdt = pendingCount * REFERRAL_REWARD_BDT

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("referral_dashboard_modal")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CardGiftcard, contentDescription = "Referral Rewards", tint = GuddiRedPrimary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "REFER FRIENDS • EARN ৳10 BDT",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Invite once per qualified friend • Wallet tracks referral earnings",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_referral_dashboard_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Referral Code & Link Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiRedDark.copy(alpha = 0.35f))
                        .border(1.dp, GuddiBorderRed, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "YOUR UNIQUE REFERRAL CODE",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 15.sp,
                        letterSpacing = 1.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = code,
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 30.sp,
                        letterSpacing = 2.sp,
                        color = Color.White,
                        modifier = Modifier.testTag("referral_code_value")
                    )
                    if (link.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = link,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (referralData?.referralCode?.isNotBlank() == true) {
                                    clipboard.setText(AnnotatedString(code))
                                    Toast.makeText(context, "Referral code copied: $code", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = referralData?.referralCode?.isNotBlank() == true,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copy_referral_code_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Code", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                        }

                        OutlinedButton(
                            onClick = {
                                if (link.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(link))
                                    Toast.makeText(context, "Referral link copied!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = link.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copy_referral_link_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Link", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (link.isNotBlank()) {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join GUDDI OTT to stream Dramas & Web Series free! Use my referral code $code or open $link"
                                    )
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share GUDDI Referral"))
                            }
                        },
                        enabled = link.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("share_referral_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("SHARE REFERRAL LINK", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, letterSpacing = 1.sp)
                    }
                }
            }

            // 2. Referral Metrics Grid
            item {
                Text(
                    text = "REFERRAL PERFORMANCE",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 17.sp,
                    color = Color.White
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReferralStatTile("Total", "$totalCount", Color.White, Modifier.weight(1f))
                    ReferralStatTile("Pending", "$pendingCount", Color(0xFFFFB300), Modifier.weight(1f))
                    ReferralStatTile("Successful", "$successfulCount", GuddiGreen, Modifier.weight(1f))
                    ReferralStatTile("Rejected", "$rejectedCount", Color(0xFFFF5252), Modifier.weight(1f))
                }
            }

            // 3. Dedicated Referral Wallet (Separate from Subscription Payments)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                        .testTag("referral_wallet_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Referral Wallet", tint = GuddiGreen)
                        Spacer(Modifier.width(8.dp))
                        Text("REFERRAL REWARD WALLET", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WalletMetricBox("Total Earned", com.example.admin.FinanceCalculator.formatBdtExact(wallet.totalEarnedBdt), Color.White, Modifier.weight(1f))
                        WalletMetricBox("Pending", "৳$pendingBdt", Color(0xFFFFB300), Modifier.weight(1f))
                        WalletMetricBox("Available", com.example.admin.FinanceCalculator.formatBdtExact(wallet.approvedRewardsBdt), GuddiGreen, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Reward policy: Cash rewards are tracked in your Referral Wallet separately from subscription billing. You can buy Monthly Ad-Free Pass (৳99) or request a withdrawal (min ৳500).",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = GuddiTextMuted
                    )
                }
            }

            // 3b. Referral Premium Milestones (Strictly separate from cash rewards)
            item {
                val effectiveSuccessful = maxOf(successfulCount, wallet.totalSuccessfulReferrals)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp)
                        .testTag("referral_milestones_card")
                ) {
                    Text(
                        text = "REFERRAL AD-FREE MILESTONES",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Reach verified referral targets for one-time bonus Ad-Free Pass days (separate from cash wallet rewards).",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    MilestoneTier.entries.forEach { tier ->
                        val claimed = milestoneClaims.any { it.milestoneCount == tier.requiredReferrals }
                        val eligible = wallet.totalSuccessfulReferrals >= tier.requiredReferrals && !claimed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tier.title} → ${tier.rewardDays} Days Ad-Free",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "Progress: ${effectiveSuccessful.coerceAtMost(tier.requiredReferrals)} / ${tier.requiredReferrals}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = if (claimed || eligible) GuddiGreen else GuddiTextMuted
                                )
                            }
                            if (claimed) {
                                Text(
                                    text = "CLAIMED",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 14.sp,
                                    color = GuddiGreen
                                )
                            } else {
                                Button(
                                    onClick = { onClaimMilestone(tier) },
                                    enabled = eligible,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GuddiGreen,
                                        disabledContainerColor = GuddiSurface
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("claim_milestone_${tier.requiredReferrals}_btn")
                                ) {
                                    Text(
                                        text = if (eligible) "CLAIM ${tier.rewardDays}D" else "LOCKED",
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 13.sp,
                                        color = if (eligible) Color.Black else GuddiTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Eligibility Rules & Unresolved 2-Day Rule Notice
            item {
                val isUnresolved = settings.twoDayRuleMode == TwoDayQualificationRule.UNRESOLVED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isUnresolved) Color(0xFF2B2108) else GuddiSurfaceVariant)
                        .border(1.dp, if (isUnresolved) Color(0xFFFFB300) else GuddiBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Qualification Rules",
                        tint = if (isUnresolved) Color(0xFFFFB300) else GuddiRedPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isUnresolved) "2-DAY QUALIFICATION RULE PENDING OWNER CLARIFICATION" else "ELIGIBILITY CONDITIONS",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (isUnresolved) Color(0xFFFFE082) else Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isUnresolved) {
                                "1) Friend must register with your code & log in.\n" +
                                    "2) Friend must watch or download at least 1 Drama or Web Series (Movies do not qualify).\n" +
                                    "3) 2-day period rule is currently UNRESOLVED (awaiting owner rule: consecutive days vs any 2 active days vs 48h wait). No ৳10 rewards are credited until finalized."
                            } else {
                                "1) Referred friend logs in.\n2) Watches or downloads at least 1 Drama or Web Series.\n3) Completes ${settings.twoDayRuleMode.label}."
                            },
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }
            }

            // 5. Invited Friends & Qualification Progress
            item {
                Text(
                    text = "INVITED USERS (${referrals.size})",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 17.sp,
                    color = Color.White
                )
            }
            if (referrals.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GuddiSurface)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "No referred friends yet. Share your code $code to start earning ৳10 BDT per qualified referral!",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                    }
                }
            } else {
                items(referrals, key = { it.referralId }) { record ->
                    ReferralProgressCard(record = record, settings = settings)
                }
            }

            // 6. Reward Transaction History
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "REWARD TRANSACTIONS (${transactions.size})",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 17.sp,
                    color = Color.White
                )
            }
            if (transactions.isEmpty()) {
                item {
                    Text(
                        text = "No approved ৳10 reward credits yet.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                }
            } else {
                items(transactions, key = { it.txId }) { tx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.description, fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color.White)
                            Text("${tx.status} • ${formatReferralDate(tx.createdAtMillis)}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                        }
                        val isCredit = tx.amountBdt >= 0.0
                        val formattedAmt = com.example.admin.FinanceCalculator.formatBdtExact(kotlin.math.abs(tx.amountBdt))
                        Text(
                            text = if (isCredit) "+$formattedAmt" else "-$formattedAmt",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            color = if (isCredit) GuddiGreen else Color(0xFFFFB300)
                        )
                    }
                }
            }

            // 7. Referral Notifications
            item {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "REFERRAL NOTIFICATIONS (${notifications.size})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 17.sp,
                        color = Color.White
                    )
                }
            }
            if (notifications.isEmpty()) {
                item {
                    Text(
                        text = "No referral updates yet.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                }
            } else {
                items(notifications, key = { it.notificationId }) { notif ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (notif.isRead) GuddiSurface else GuddiSurfaceVariant)
                            .border(1.dp, if (notif.isRead) GuddiBorder else GuddiRedPrimary.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .clickable {
                                if (!notif.isRead) onMarkNotificationRead(notif.notificationId)
                            }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(notif.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                            if (!notif.isRead) {
                                Text("NEW", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = GuddiRedPrimary)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(notif.message, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReferralStatTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = accent)
        Text(label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
    }
}

@Composable
private fun WalletMetricBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = accent)
        Text(label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextSecondary)
    }
}

@Composable
private fun ReferralProgressCard(record: ReferralRecord, settings: ReferralSettingsConfig) {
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
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.referredDisplayName.ifBlank { "GUDDI User" },
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White
                )
                Text(
                    text = "Joined ${formatReferralDate(record.registeredAtMillis)} • Reward: ৳${record.rewardAmountBdt}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeColor.copy(alpha = 0.18f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = record.status.label.uppercase(Locale.US),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = badgeColor
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ConditionPill("Login", check.hasLoggedIn)
            ConditionPill("Drama/Series", check.hasDramaOrSeriesActivity)
            ConditionPill(
                if (settings.twoDayRuleMode == TwoDayQualificationRule.UNRESOLVED) "2-Day Rule: Pending Spec" else "2-Day Rule",
                check.twoDayConditionMet
            )
        }
        if (record.status == ReferralStatus.REJECTED && record.rejectionReason.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Reason: ${record.rejectionReason}",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = Color(0xFFFF8A80)
            )
        }
    }
}

@Composable
private fun ConditionPill(label: String, met: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = label,
            tint = if (met) GuddiGreen else GuddiTextMuted,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 10.sp,
            color = if (met) Color.White else GuddiTextMuted
        )
    }
}

private fun formatReferralDate(millis: Long): String {
    if (millis <= 0L) return "Recent"
    return SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(millis))
}
