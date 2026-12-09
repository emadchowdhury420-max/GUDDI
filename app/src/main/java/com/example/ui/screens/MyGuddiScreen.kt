package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.AdController
import com.example.ads.AdEligibilityState
import com.example.ads.SubscriptionAdStatus
import com.example.model.UserProfile
import com.example.profile.GuddiAppearancePreference
import com.example.profile.GuddiAvatarView
import com.example.profile.GuddiCompanyInfo
import com.example.profile.UserProfilePreferences
import com.example.referral.REFERRAL_REWARD_BDT
import com.example.referral.ReferralDataSummary
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiDivider
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MyGuddiScreen(
    userProfile: UserProfile?,
    userPreferences: UserProfilePreferences = UserProfilePreferences(),
    adEligibility: AdEligibilityState = AdEligibilityState(),
    isAdFree: Boolean = !adEligibility.shouldShowAds,
    referralSummary: ReferralDataSummary? = null,
    referralsCount: Int = 0,
    walletApprovedBdt: Double = 0.0,
    walletPendingBdt: Double = 0.0,
    unreadReferralNotifications: Int = 0,
    openSupportTicketsCount: Int = 0,
    unreadSupportNotifications: Int = 0,
    watchlistCount: Int = 0,
    continueCount: Int = 0,
    downloadsCount: Int = 0,
    downloadsStorageLabel: String = "0 MB",
    onRefreshProfile: () -> Unit = {},
    onOpenProfileManagement: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    onOpenDownloadsTab: () -> Unit = {},
    onOpenWalletTab: (Int) -> Unit = {},
    onOpenAdFreeSheet: () -> Unit = {},
    onOpenReferralDashboard: () -> Unit = {},
    onOpenDevicesTab: (Int) -> Unit = {},
    onOpenSupportTab: (Int) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    isAdmin: Boolean = false,
    isStaff: Boolean = false,
    staffRoleTitle: String? = null,
    employeeApplication: com.example.staff.EmployeeApplication? = null,
    onOpenBecomeEmployee: () -> Unit = {},
    onOpenBrandHub: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenStaffPortal: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("guddi_user_prefs", Context.MODE_PRIVATE) }

    var personalizedAds by remember { mutableStateOf(prefs.getBoolean("pref_personalized_ads", true)) }
    var showAdPrivacyDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmation by remember { mutableStateOf(false) }

    // Strict business rule: only verified backend AdEligibilityState suppresses ads
    val adFreeEffective = isAdFree && !adEligibility.shouldShowAds
    val canvasColor = if (userPreferences.appearancePreference == GuddiAppearancePreference.AMOLED_BLACK) {
        Color.Black
    } else {
        GuddiBackground
    }

    val memberSinceLabel = remember(userProfile?.createdAt) {
        val date = userProfile?.createdAt?.toDate()
        if (date != null) "Member since ${SimpleDateFormat("MMM yyyy", Locale.US).format(date)}" else "Verified Member"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(canvasColor)
            .statusBarsPadding()
            .testTag("my_guddi_screen_container"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    ) {
        // 1. User Profile Dashboard Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                    .clickable { onOpenProfileManagement() }
                    .padding(16.dp)
                    .testTag("my_guddi_profile_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GuddiAvatarView(
                    avatarUrl = userPreferences.avatarUrl,
                    size = 66.dp,
                    borderColor = GuddiRedPrimary
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = userProfile?.displayName?.ifBlank { "GUDDI STREAMER" } ?: "GUDDI STREAMER",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 22.sp,
                            letterSpacing = 0.8.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (adFreeEffective) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFFFD700))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("my_guddi_premium_vip_badge")
                            ) {
                                Text(
                                    text = "👑 VIP PREMIUM",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 11.sp,
                                    color = Color.Black
                                )
                            }
                        }
                    }
                    Text(
                        text = when {
                            !userProfile?.email.isNullOrBlank() && !userProfile?.phoneNumber.isNullOrBlank() ->
                                "${userProfile?.email} • ${userProfile?.phoneNumber}"
                            !userProfile?.email.isNullOrBlank() -> userProfile?.email ?: ""
                            !userProfile?.phoneNumber.isNullOrBlank() -> userProfile?.phoneNumber ?: ""
                            else -> "GUDDI Verified Account"
                        },
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (userPreferences.bio.isNotBlank()) {
                        Text(
                            text = userPreferences.bio,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = memberSinceLabel,
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiTextMuted
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (adFreeEffective) GuddiGreen.copy(alpha = 0.2f) else GuddiRedPrimary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("my_guddi_ad_status_badge")
                    ) {
                        val badgeText = when (adEligibility.subscriptionStatus) {
                            SubscriptionAdStatus.ACTIVE -> "AD-FREE PASS ACTIVE • 4K"
                            SubscriptionAdStatus.EXPIRED -> "PASS EXPIRED • ADS RESTORED"
                            SubscriptionAdStatus.PENDING_PAYMENT -> "PAYMENT PENDING • ADS ENABLED"
                            SubscriptionAdStatus.REJECTED_PAYMENT -> "PAYMENT DECLINED • ADS ENABLED"
                            SubscriptionAdStatus.FREE -> "FREE ALL-ACCESS • AD-SUPPORTED"
                        }
                        Text(
                            text = badgeText,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (adFreeEffective) GuddiGreen else Color.White
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Profile",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }

        // 2. Side-by-Side Referral Wallet & Subscription Summary Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Referral Wallet Summary Card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .clickable { onOpenWalletTab(0) }
                        .padding(14.dp)
                        .testTag("my_guddi_wallet_summary_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = "Referral Wallet",
                            tint = GuddiGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "REFERRAL WALLET",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${com.example.admin.FinanceCalculator.formatBdtExact(walletApprovedBdt)} BDT",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 24.sp,
                        color = GuddiGreen
                    )
                    Text(
                        text = "Pending: ${com.example.admin.FinanceCalculator.formatBdtExact(walletPendingBdt)} • $referralsCount invited",
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        color = GuddiTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Ad-Free Pass Card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiRedDark.copy(alpha = 0.38f))
                        .border(1.dp, GuddiBorderRed, RoundedCornerShape(14.dp))
                        .clickable { onOpenWalletTab(1) }
                        .padding(14.dp)
                        .testTag("my_guddi_subscription_summary_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Subscription",
                            tint = GuddiGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "AD-FREE PASS",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (adFreeEffective) "ACTIVE" else "FREE TIER",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 24.sp,
                        color = if (adFreeEffective) GuddiGreen else Color.White
                    )
                    Text(
                        text = if (adFreeEffective) "Ads Disabled • Tap History" else "Tap to remove banner ads",
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        color = GuddiTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // 3. Personal Dashboard: Library, Downloads, Referrals & Wallet
        item {
            Text(
                text = "MY ACCOUNT & LIBRARY",
                fontFamily = BebasNeueFontFamily,
                fontSize = 17.sp,
                letterSpacing = 0.8.sp,
                color = Color.White,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
            ) {
                ProfileOptionRow(
                    icon = Icons.Default.Person,
                    title = "Profile Management",
                    value = "Edit display name, avatar, bio & deletion request",
                    onClick = onOpenProfileManagement,
                    modifier = Modifier.testTag("row_profile_management")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.VideoLibrary,
                    title = "My Library (Watchlist & History)",
                    value = "$watchlistCount Saved • $continueCount Continue Watching",
                    onClick = onOpenLibrary,
                    modifier = Modifier.testTag("row_my_library")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.DownloadForOffline,
                    title = "My Downloads",
                    value = "$downloadsCount Offline items • $downloadsStorageLabel",
                    onClick = onOpenDownloadsTab,
                    modifier = Modifier.testTag("row_my_downloads")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.CardGiftcard,
                    title = "My Referrals (৳$REFERRAL_REWARD_BDT BDT / Referral)",
                    value = buildString {
                        append(referralSummary?.referralCode?.takeIf { it.isNotBlank() } ?: "Loading code...")
                        append(" • $referralsCount Invited")
                        if (unreadReferralNotifications > 0) append(" ($unreadReferralNotifications new)")
                    },
                    onClick = onOpenReferralDashboard,
                    modifier = Modifier.testTag("my_guddi_referral_row")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "My Wallet & Subscription Payments",
                    value = "Referral Wallet ${com.example.admin.FinanceCalculator.formatBdtExact(walletApprovedBdt)} • Withdrawals & Pass",
                    onClick = { onOpenWalletTab(1) },
                    modifier = Modifier.testTag("row_wallet_subscription")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.Notifications,
                    title = "Notification Center",
                    value = if (unreadNotificationsCount > 0) "$unreadNotificationsCount unread alerts • Tap to view" else "Notification history & preferences",
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("row_notification_center")
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // 4. Settings, Security, Support & Legal
        item {
            Text(
                text = "SETTINGS, SUPPORT & LEGAL",
                fontFamily = BebasNeueFontFamily,
                fontSize = 17.sp,
                letterSpacing = 0.8.sp,
                color = Color.White,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
            ) {
                ProfileOptionRow(
                    icon = Icons.Default.Devices,
                    title = "Devices & Account Sessions",
                    value = "Active device, auth provider & session refresh",
                    onClick = { onOpenDevicesTab(0) },
                    modifier = Modifier.testTag("row_devices_sessions")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.Settings,
                    title = "Notifications & Preferences",
                    value = "${userPreferences.videoQualityPreference} • ${userPreferences.preferredLanguage}",
                    onClick = { onOpenDevicesTab(1) },
                    modifier = Modifier.testTag("row_notifications_preferences")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.PrivacyTip,
                    title = "Ad Privacy & Consent",
                    value = if (personalizedAds) "Personalized 320x50 Banners" else "Non-Personalized Ads Only",
                    onClick = { showAdPrivacyDialog = true },
                    modifier = Modifier.testTag("row_ad_privacy")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    title = "Help & Support",
                    value = buildString {
                        append("11 Support Categories • FAQs & Tickets")
                        if (openSupportTicketsCount > 0) append(" ($openSupportTicketsCount open)")
                        if (unreadSupportNotifications > 0) append(" • $unreadSupportNotifications new")
                    },
                    onClick = { onOpenSupportTab(0) },
                    modifier = Modifier.testTag("row_help_support")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.Gavel,
                    title = "App Information & Legal Pages",
                    value = "About GUDDI, ${GuddiCompanyInfo.COMPANY_NAME}, Privacy & Terms",
                    onClick = { onOpenSupportTab(1) },
                    modifier = Modifier.testTag("row_legal_info")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.CloudDone,
                    title = "Sync Profile & Watch History",
                    value = "Refresh cloud account profile now",
                    onClick = onRefreshProfile,
                    modifier = Modifier.testTag("row_sync_profile")
                )
                HorizontalDivider(color = GuddiDivider)
                ProfileOptionRow(
                    icon = Icons.Default.Palette,
                    title = "Official Brand Identity Specs",
                    value = "GUDDI Visual Guidelines",
                    onClick = onOpenBrandHub
                )
                // ROLE-BASED ACCESS CONTROL: ADMIN vs STAFF vs NORMAL USER
                if (isAdmin) {
                    // 1. Exclusive Owner/Admin Access: Admin Panel and Owner Staff Control
                    HorizontalDivider(color = GuddiDivider)
                    ProfileOptionRow(
                        icon = Icons.Default.AdminPanelSettings,
                        title = "GUDDI Admin Panel & CMS",
                        value = "Exclusive Owner/Admin Control, Approvals & Settings",
                        onClick = onOpenAdminPanel,
                        modifier = Modifier.testTag("row_admin_panel")
                    )
                    HorizontalDivider(color = GuddiDivider)
                    ProfileOptionRow(
                        icon = Icons.Default.Person,
                        title = "GUDDI Staff & Salary Control Panel",
                        value = "Owner Staff Management & Payroll Dashboard",
                        onClick = onOpenStaffPortal,
                        modifier = Modifier.testTag("row_staff_portal")
                    )
                } else if (isStaff) {
                    // 2. Staff Member: Staff Portal only. Admin Panel is strictly omitted.
                    HorizontalDivider(color = GuddiDivider)
                    ProfileOptionRow(
                        icon = Icons.Default.Work,
                        title = "GUDDI Staff Portal (${staffRoleTitle ?: "Authorized Staff"})",
                        value = "Shift Tasks, Attendance & Content Management",
                        onClick = onOpenStaffPortal,
                        modifier = Modifier.testTag("row_staff_portal")
                    )
                } else {
                    // 3. Normal User: Become a GUDDI Employee. Admin Panel & Staff Portal strictly omitted.
                    HorizontalDivider(color = GuddiDivider)
                    val applicationStatusDesc = when (employeeApplication?.status) {
                        com.example.staff.ApplicationStatus.PENDING -> "Application Status: Under Admin Review (Tap to view)"
                        com.example.staff.ApplicationStatus.APPROVED -> "Application Status: Approved! (Tap to review)"
                        com.example.staff.ApplicationStatus.REJECTED -> "Application Status: Not Approved (Tap to re-apply)"
                        null -> "Apply for 5 available positions with weekly bKash payout"
                    }
                    ProfileOptionRow(
                        icon = Icons.Default.Badge,
                        title = "Become a GUDDI Employee",
                        value = applicationStatusDesc,
                        onClick = onOpenBecomeEmployee,
                        modifier = Modifier.testTag("row_become_employee")
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
        }

        // 5. Secure Logout Button + Copyright Footer
        item {
            OutlinedButton(
                onClick = { showLogoutConfirmation = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GuddiRedPrimary),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("my_guddi_logout_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Log Out",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "LOG OUT OF GUDDI",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 16.sp,
                    letterSpacing = 1.sp,
                    color = GuddiRedPrimary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "${GuddiCompanyInfo.COPYRIGHT_NOTICE}\n${GuddiCompanyInfo.COMPANY_ADDRESS}",
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                color = GuddiTextMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAdPrivacyDialog) {
        val options = listOf("Personalized Ads (Recommended)", "Non-Personalized Ads Only")
        val selectedLabel = if (personalizedAds) options[0] else options[1]
        PreferencePickerDialog(
            title = "AD PRIVACY & CONSENT",
            options = options,
            selected = selectedLabel,
            onSelect = { chosen ->
                val allowPersonalized = chosen == options[0]
                personalizedAds = allowPersonalized
                AdController.updateStartIoPrivacyConsent(context, allowPersonalized)
                showAdPrivacyDialog = false
            },
            onDismiss = { showAdPrivacyDialog = false }
        )
    }

    if (showLogoutConfirmation) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmation = false },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Log Out of GUDDI?",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Text(
                    text = "You will be securely signed out and returned to the Home screen. You can continue browsing freely or sign back in anytime with Gmail. Your downloaded offline videos and cloud library remain preserved.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmation = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("YES, LOG OUT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmation = false }) {
                    Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }
}

@Composable
private fun PreferencePickerDialog(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(title, fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = Color.White)
        },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(option) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = option == selected,
                            onClick = { onSelect(option) },
                            colors = RadioButtonDefaults.colors(selectedColor = GuddiRedPrimary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(option, fontFamily = OutfitFontFamily, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("CLOSE", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
            }
        }
    )
}

@Composable
fun ProfileOptionRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = GuddiRedPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White
                )
                Text(
                    text = value,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = "Navigate",
            tint = GuddiTextMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}
