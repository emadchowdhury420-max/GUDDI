package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.notifications.DeepLinkTarget
import com.example.notifications.GuddiFirebaseMessagingService
import com.example.notifications.NotificationCenterModal
import com.example.notifications.NotificationFilterHelper
import com.example.notifications.NotificationPreferenceRecord
import com.example.notifications.NotificationRepository
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.admin.AdminPanelScreen
import com.example.ads.AdEligibilityState
import com.example.ads.AdSettingsConfig
import com.example.auth.AuthMode
import com.example.auth.AuthRepository
import com.example.auth.AuthUiState
import com.example.auth.AuthViewModel
import com.example.auth.GmailAuthPopupDialog
import com.example.auth.PendingAuthAction
import com.example.auth.findActivity
import com.example.notifications.GuddiNotificationItem
import com.example.data.GuddiCatalogRepository
import com.example.data.GuddiFirestoreRepository
import com.example.downloads.DownloadEntity
import com.example.downloads.DownloadStatus
import com.example.downloads.EnqueueDownloadResult
import com.example.downloads.GuddiDownloadManager
import com.example.downloads.StorageSummary
import com.example.model.EpisodeItem
import com.example.model.MediaItem
import com.example.model.NavigationTab
import com.example.model.UserProfile
import com.example.player.VideoPlayerActivity
import com.example.player.VideoPlayerUrlValidator
import com.example.profile.DevicesAndSettingsModal
import com.example.profile.HelpSupportAndLegalModal
import com.example.profile.MyLibraryModal
import com.example.profile.MyWalletAndSubscriptionModal
import com.example.profile.ProfileManagementModal
import com.example.profile.SupportSettingsConfig
import com.example.profile.UserProfilePreferences
import com.example.referral.PendingReferralStore
import com.example.referral.ReferralDashboardModal
import com.example.referral.ReferralRepository
import com.example.referral.ReferralSettingsConfig
import com.example.ui.components.GuddiBottomNavigation
import com.example.ui.components.MediaDetailModal
import com.example.ui.screens.BrandHubScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyGuddiScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.GuddiTheme
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    private val latestDeepLinkUri = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureReferralIntent(intent)
        setContent {
            GuddiTheme {
                GuddiApp(incomingReferralUri = latestDeepLinkUri.value)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureReferralIntent(intent)
    }

    private fun captureReferralIntent(intent: Intent?) {
        val extraDeepLink = intent?.getStringExtra("EXTRA_DEEP_LINK")
        val dataUri = intent?.dataString
        val effectiveUri = extraDeepLink ?: dataUri
        if (!effectiveUri.isNullOrBlank()) {
            PendingReferralStore(this).savePendingCode(effectiveUri)
            latestDeepLinkUri.value = effectiveUri
        }
    }
}

@Composable
fun GuddiApp(incomingReferralUri: String? = null) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val authRepository = remember { AuthRepository(context) }
    val referralRepository = remember { ReferralRepository(context) }
    val pendingReferralStore = remember { PendingReferralStore(context) }
    val authViewModel = remember {
        AuthViewModel(
            repository = authRepository,
            referralRepository = referralRepository,
            pendingReferralStore = pendingReferralStore
        )
    }

    LaunchedEffect(Unit) {
        authViewModel.attemptSilentAutoSignIn(activity)
    }

    LaunchedEffect(incomingReferralUri) {
        if (!incomingReferralUri.isNullOrBlank()) {
            authViewModel.applyPendingDeepLinkCode(incomingReferralUri)
        }
    }

    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(authState.isAuthenticated) {
        if (!authState.isAuthenticated) {
            authViewModel.onHomeScreenAppeared()
        }
    }

    LaunchedEffect(authState.referralStatusBanner, authState.successMessage, authState.isAuthenticated) {
        if (authState.isAuthenticated) {
            val banner = authState.referralStatusBanner
            val successMsg = authState.successMessage
            if (!banner.isNullOrBlank()) {
                snackbarHostState.showSnackbar(banner)
                authViewModel.clearMessages()
            } else if (!successMsg.isNullOrBlank()) {
                snackbarHostState.showSnackbar(successMsg)
                authViewModel.clearMessages()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack)
    ) {
        // Home Screen First: Render GUDDI main shell immediately for both guest browsing & signed-in users
        GuddiMainShell(
            userId = if (authState.isAuthenticated) authState.currentUserUid else null,
            userProfile = authState.currentUserProfile,
            authRepository = authRepository,
            authViewModel = authViewModel,
            authState = authState,
            snackbarHostState = snackbarHostState,
            incomingDeepLink = incomingReferralUri,
            onRefreshProfile = {
                authViewModel.refreshProfile()
                scope.launch {
                    snackbarHostState.showSnackbar("Profile & account synced.")
                }
            },
            onSignOut = {
                authViewModel.signOut()
                scope.launch {
                    snackbarHostState.showSnackbar("Signed out of GUDDI. Browsing as guest.")
                }
            }
        )

        if (authState.showAuthPopup && !authState.isAuthenticated) {
            GmailAuthPopupDialog(
                viewModel = authViewModel,
                onDismiss = { authViewModel.dismissAuthPopup() }
            )
        }
    }
}

private data class AuthenticatedUserData(
    val watchlist: Set<String> = emptySet(),
    val continueWatchingMap: Map<String, com.example.model.ContinueWatchingEntry> = emptyMap(),
    val adEligibility: AdEligibilityState = AdEligibilityState(),
    val adSettings: AdSettingsConfig = AdSettingsConfig(),
    val downloads: List<DownloadEntity> = emptyList(),
    val referralData: com.example.referral.ReferralDataSummary? = null,
    val myReferrals: List<com.example.referral.ReferralRecord> = emptyList(),
    val myWallet: com.example.referral.ReferralWalletRecord = com.example.referral.ReferralWalletRecord(),
    val myReferralTransactions: List<com.example.referral.ReferralTransactionRecord> = emptyList(),
    val myWithdrawals: List<com.example.referral.WithdrawalRequestRecord> = emptyList(),
    val myMilestoneClaims: List<com.example.referral.MilestoneClaimRecord> = emptyList(),
    val rewardedAdSettings: com.example.referral.RewardedAdSettingsConfig = com.example.referral.RewardedAdSettingsConfig(),
    val rewardedAdCreditsCount: Int = 0,
    val myReferralNotifications: List<com.example.referral.ReferralNotificationItem> = emptyList(),
    val referralSettings: ReferralSettingsConfig = ReferralSettingsConfig(),
    val userPreferences: UserProfilePreferences = UserProfilePreferences(),
    val watchlistEntries: List<com.example.profile.WatchlistEntryItem> = emptyList(),
    val watchHistoryEntries: List<com.example.profile.WatchHistoryEntryItem> = emptyList(),
    val subscriptionDetails: List<com.example.profile.SubscriptionDetailsItem> = emptyList(),
    val paymentHistory: List<com.example.profile.PaymentHistoryItem> = emptyList(),
    val supportTickets: List<com.example.support.SupportTicketRecord> = emptyList(),
    val supportNotifications: List<com.example.support.SupportNotificationRecord> = emptyList(),
    val deletionRequest: com.example.profile.AccountDeletionRequestRecord? = null,
    val userNotifications: List<GuddiNotificationItem> = emptyList(),
    val notificationPreferences: NotificationPreferenceRecord = NotificationPreferenceRecord(),
    val paymentSettings: com.example.payment.PaymentSettingsConfig = com.example.payment.PaymentSettingsConfig()
)

@Composable
private fun rememberAuthenticatedUserData(
    userId: String?,
    isAccountSurfaceActive: Boolean,
    firestoreRepo: GuddiFirestoreRepository,
    referralRepo: ReferralRepository,
    supportRepo: com.example.support.SupportRepository,
    downloadManager: GuddiDownloadManager,
    notificationRepo: NotificationRepository
): AuthenticatedUserData {
    if (userId == null) {
        return AuthenticatedUserData()
    }

    val context = LocalContext.current

    return key(userId) {
        LaunchedEffect(userId) {
            val cachedToken = GuddiFirebaseMessagingService.getCachedToken(context)
            if (!cachedToken.isNullOrBlank()) {
                notificationRepo.registerDeviceToken(
                    userId = userId,
                    token = cachedToken,
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
                )
            }
        }

        LaunchedEffect(userId) {
            referralRepo.ensureUserReferralCode(userId)
            referralRepo.recordDailyLoginActivity(userId)
        }

        val watchlistEntries by firestoreRepo.observeWatchlistItems(userId)
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val watchlist = remember(watchlistEntries) {
            watchlistEntries.mapTo(mutableSetOf()) { it.contentId }
        }
        val continueWatchingMap by firestoreRepo.observeContinueWatching(userId)
            .collectAsStateWithLifecycle(initialValue = emptyMap())
        val adEligibility by firestoreRepo.observeAdEligibility(userId)
            .collectAsStateWithLifecycle(initialValue = AdEligibilityState())
        val adSettings by firestoreRepo.observeAdSettings()
            .collectAsStateWithLifecycle(initialValue = AdSettingsConfig())
        val paymentSettings by firestoreRepo.observePaymentSettings()
            .collectAsStateWithLifecycle(initialValue = com.example.payment.PaymentSettingsConfig())
        val downloads by downloadManager.observeDownloads(userId)
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val userPreferences by firestoreRepo.observeUserPreferences(userId)
            .collectAsStateWithLifecycle(initialValue = UserProfilePreferences(userId = userId))
        val userNotifications by notificationRepo.observeUserNotifications(userId)
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val myReferralNotifications = remember(userNotifications) {
            userNotifications.filter { it.type.startsWith("REFERRAL") }.map { item ->
                com.example.referral.ReferralNotificationItem(
                    notificationId = item.id,
                    userId = item.userId,
                    title = item.title,
                    message = item.message,
                    type = item.type,
                    referralId = item.referralId.orEmpty(),
                    status = item.status,
                    amountBdt = item.amountBdt,
                    isRead = item.isRead,
                    createdAtMillis = item.createdAt
                )
            }
        }
        val notificationPreferences by notificationRepo.observeNotificationPreferences(userId)
            .collectAsStateWithLifecycle(initialValue = NotificationPreferenceRecord(userId = userId))

        // Account, wallet, history & support detail streams attach lazily when My GUDDI or an account modal is open
        val referralData by if (isAccountSurfaceActive) {
            referralRepo.observeMyReferralData(userId).collectAsStateWithLifecycle(initialValue = null)
        } else {
            remember { mutableStateOf(null) }
        }
        val myReferrals by if (isAccountSurfaceActive) {
            referralRepo.observeMyReferrals(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val myWallet by if (isAccountSurfaceActive) {
            referralRepo.observeMyWallet(userId)
                .collectAsStateWithLifecycle(initialValue = com.example.referral.ReferralWalletRecord(userId = userId))
        } else {
            remember(userId) { mutableStateOf(com.example.referral.ReferralWalletRecord(userId = userId)) }
        }
        val myReferralTransactions by if (isAccountSurfaceActive) {
            referralRepo.observeMyTransactions(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val myWithdrawals by if (isAccountSurfaceActive) {
            referralRepo.observeMyWithdrawals(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val myMilestoneClaims by if (isAccountSurfaceActive) {
            referralRepo.observeMyMilestoneClaims(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val rewardedAdSettings by if (isAccountSurfaceActive) {
            referralRepo.observeRewardedAdSettings().collectAsStateWithLifecycle(initialValue = com.example.referral.RewardedAdSettingsConfig())
        } else {
            remember { mutableStateOf(com.example.referral.RewardedAdSettingsConfig()) }
        }
        val rewardedAdCreditsCount by if (isAccountSurfaceActive) {
            referralRepo.observeMyRewardedAdCreditsCount(userId).collectAsStateWithLifecycle(initialValue = 0)
        } else {
            remember { mutableStateOf(0) }
        }
        val referralSettings by if (isAccountSurfaceActive) {
            referralRepo.observeReferralSettings().collectAsStateWithLifecycle(initialValue = ReferralSettingsConfig())
        } else {
            remember { mutableStateOf(ReferralSettingsConfig()) }
        }
        val watchHistoryEntries by if (isAccountSurfaceActive) {
            firestoreRepo.observeWatchHistory(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val subscriptionDetails by if (isAccountSurfaceActive) {
            firestoreRepo.observeSubscriptionDetails(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val paymentHistory by if (isAccountSurfaceActive) {
            firestoreRepo.observePaymentHistory(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val supportTickets by if (isAccountSurfaceActive) {
            supportRepo.observeMyTickets(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val supportNotifications by if (isAccountSurfaceActive) {
            supportRepo.observeUserSupportNotifications(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val deletionRequest by if (isAccountSurfaceActive) {
            firestoreRepo.observeAccountDeletionRequest(userId).collectAsStateWithLifecycle(initialValue = null)
        } else {
            remember { mutableStateOf(null) }
        }

        LaunchedEffect(
            userPreferences.videoQualityPreference,
            userPreferences.preferredLanguage,
            userPreferences.downloadQuality
        ) {
            val localPrefs = context.getSharedPreferences("guddi_user_prefs", android.content.Context.MODE_PRIVATE)
            localPrefs.edit()
                .putString("pref_quality", userPreferences.videoQualityPreference)
                .putString("pref_audio", userPreferences.preferredLanguage)
                .putString("pref_download_quality", userPreferences.downloadQuality)
                .apply()
        }

        AuthenticatedUserData(
            watchlist = watchlist,
            continueWatchingMap = continueWatchingMap,
            adEligibility = adEligibility,
            adSettings = adSettings,
            downloads = downloads,
            referralData = referralData,
            myReferrals = myReferrals,
            myWallet = myWallet,
            myReferralTransactions = myReferralTransactions,
            myWithdrawals = myWithdrawals,
            myMilestoneClaims = myMilestoneClaims,
            rewardedAdSettings = rewardedAdSettings,
            rewardedAdCreditsCount = rewardedAdCreditsCount,
            myReferralNotifications = myReferralNotifications,
            referralSettings = referralSettings,
            userPreferences = userPreferences,
            watchlistEntries = watchlistEntries,
            watchHistoryEntries = watchHistoryEntries,
            subscriptionDetails = subscriptionDetails,
            paymentHistory = paymentHistory,
            supportTickets = supportTickets,
            supportNotifications = supportNotifications,
            deletionRequest = deletionRequest,
            userNotifications = userNotifications,
            notificationPreferences = notificationPreferences,
            paymentSettings = paymentSettings
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuddiMainShell(
    userId: String?,
    userProfile: UserProfile?,
    authRepository: AuthRepository,
    authViewModel: AuthViewModel,
    authState: AuthUiState,
    snackbarHostState: SnackbarHostState,
    incomingDeepLink: String? = null,
    onRefreshProfile: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firestoreRepo = remember { GuddiFirestoreRepository(context) }
    val referralRepo = remember { ReferralRepository(context) }
    val supportRepo = remember { com.example.support.SupportRepository(context) }
    val downloadManager = remember { GuddiDownloadManager.getInstance(context) }
    val notificationRepo = remember { NotificationRepository(context) }

    // Android 13+ POST_NOTIFICATIONS runtime permission launcher
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val perm = android.Manifest.permission.POST_NOTIFICATIONS
            if (ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(perm)
            }
        }
    }

    var isSplashVisible by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(NavigationTab.HOME) }
    var selectedMediaDetail by remember { mutableStateOf<MediaItem?>(null) }
    var showSubscribeSheet by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    var showBrandHubModal by remember { mutableStateOf(false) }
    var showReferralModal by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var showProfileModal by remember { mutableStateOf(false) }
    var showLibraryModal by remember { mutableStateOf(false) }
    var walletModalTab by remember { mutableStateOf<Int?>(null) }
    var devicesSettingsModalTab by remember { mutableStateOf<Int?>(null) }
    var supportLegalModalTab by remember { mutableStateOf<Int?>(null) }
    var showNotificationsModal by remember { mutableStateOf(false) }
    var showStaffPortalModal by remember { mutableStateOf(false) }
    var activeStaffRole by remember { mutableStateOf<String?>(null) }
    var activeStaffId by remember { mutableStateOf("") }
    var pendingPreWatchPlayback by remember { mutableStateOf<PendingPreWatchPlayback?>(null) }
    val staffViewModel: com.example.staff.StaffViewModel = viewModel()
    val staffState by staffViewModel.uiState.collectAsStateWithLifecycle()

    val employeeAppRepo = remember { com.example.staff.EmployeeApplicationRepository(com.example.data.FirestoreProvider.getDatabase(context)) }
    val userEmployeeApplication by remember(userId) {
        if (userId != null) employeeAppRepo.observeUserApplication(userId)
        else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    var showEmployeeApplicationModal by remember { mutableStateOf(false) }

    val adminRepo = remember { com.example.admin.AdminRepository(context) }
    val firebaseCurrentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    val currentEmail = userProfile?.email ?: firebaseCurrentUser?.email ?: ""
    var isVerifiedAdminUser by remember(userId, currentEmail) { mutableStateOf(false) }
    LaunchedEffect(userId, currentEmail, firebaseCurrentUser?.isEmailVerified) {
        isVerifiedAdminUser = if (userId != null) adminRepo.verifyAdminAccess() else false
    }
    val isCurrentUserAdmin = isVerifiedAdminUser

    val sanitizedStaffIdForUser = remember(userId) {
        userId?.let { "staff_${it.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(12)}" }
    }
    val currentStaffMember = remember(staffState.staffList, userId, currentEmail, sanitizedStaffIdForUser) {
        staffState.staffList.find { staff ->
            staff.active && (
                (currentEmail.isNotBlank() && staff.email.equals(currentEmail, ignoreCase = true)) ||
                (userId != null && (staff.staffId == sanitizedStaffIdForUser || staff.staffId == userId))
            )
        }
    }
    val isCurrentStaff = currentStaffMember != null && !isCurrentUserAdmin

    LaunchedEffect(isCurrentUserAdmin, showAdminPanel) {
        if (!isCurrentUserAdmin && showAdminPanel) {
            showAdminPanel = false
        }
    }

    LaunchedEffect(userId, showStaffPortalModal, activeStaffRole) {
        if (userId != null) {
            staffViewModel.ensureLoaded(userId, includeAdminAuditLogs = isCurrentUserAdmin)
        }
    }

    LaunchedEffect(userId) {
        if (userId == null) {
            showAdminPanel = false
            showStaffPortalModal = false
            activeStaffRole = null
            activeStaffId = ""
            showProfileModal = false
            showLibraryModal = false
            walletModalTab = null
            devicesSettingsModalTab = null
            supportLegalModalTab = null
            showReferralModal = false
            showNotificationsModal = false
            showEmployeeApplicationModal = false
            if (currentTab == NavigationTab.MY_GUDDI) {
                currentTab = NavigationTab.HOME
            }
        }
    }

    // Phase 20 Bhoot.com Audio Platform state
    var showBhootHomeScreen by remember { mutableStateOf(false) }
    var showBhootPlayerModal by remember { mutableStateOf(false) }
    var activeBhootStory by remember { mutableStateOf<com.example.bhoot.BhootAudioStory?>(null) }
    var isBhootPlaying by remember { mutableStateOf(false) }
    var isBhootBuffering by remember { mutableStateOf(false) }
    var isBhootPrepared by remember { mutableStateOf(false) }
    var shouldAutoPlayBhoot by remember { mutableStateOf(false) }
    var bhootAudioError by remember { mutableStateOf<String?>(null) }
    var bhootPositionMs by remember { mutableStateOf(0L) }
    var bhootDurationMs by remember { mutableStateOf(180_000L) }

    val bhootRepository = remember { com.example.bhoot.BhootRepository(firestoreRepo.firestore) }
    val bhootStories by if (showBhootHomeScreen) {
        bhootRepository.observePublishedStories().collectAsStateWithLifecycle(initialValue = com.example.bhoot.BhootRepository.sampleStories)
    } else {
        remember { mutableStateOf(com.example.bhoot.BhootRepository.sampleStories) }
    }
    val bhootArtists by if (showBhootHomeScreen) {
        bhootRepository.observeArtists().collectAsStateWithLifecycle(initialValue = com.example.bhoot.BhootRepository.sampleArtists)
    } else {
        remember { mutableStateOf(com.example.bhoot.BhootRepository.sampleArtists) }
    }

    val mediaPlayer = remember {
        android.media.MediaPlayer().apply {
            setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .build()
            )
        }
    }

    DisposableEffect(mediaPlayer) {
        mediaPlayer.setOnPreparedListener { mp ->
            isBhootBuffering = false
            isBhootPrepared = true
            bhootAudioError = null
            val realDuration = runCatching { mp.duration }.getOrDefault(0)
            if (realDuration > 0) {
                bhootDurationMs = realDuration.toLong()
            }
            if (shouldAutoPlayBhoot) {
                runCatching {
                    mp.start()
                    isBhootPlaying = true
                }.onFailure {
                    isBhootPlaying = false
                    bhootAudioError = "Playback could not start. Tap Retry."
                }
            }
        }
        mediaPlayer.setOnCompletionListener {
            isBhootPlaying = false
            shouldAutoPlayBhoot = false
            bhootPositionMs = 0L
        }
        mediaPlayer.setOnErrorListener { _, _, _ ->
            isBhootBuffering = false
            isBhootPlaying = false
            isBhootPrepared = false
            shouldAutoPlayBhoot = false
            bhootAudioError = "Audio stream unavailable. Check connection and retry."
            true
        }
        onDispose {
            runCatching { mediaPlayer.release() }
        }
    }

    LaunchedEffect(isBhootPlaying, isBhootPrepared, activeBhootStory) {
        while (isBhootPlaying && isBhootPrepared) {
            runCatching {
                if (mediaPlayer.isPlaying) {
                    bhootPositionMs = mediaPlayer.currentPosition.toLong().coerceAtLeast(0L)
                }
            }
            kotlinx.coroutines.delay(500L)
        }
    }

    val playBhootStory: (com.example.bhoot.BhootAudioStory) -> Unit = { story ->
        activeBhootStory = story
        bhootDurationMs = (story.durationSeconds * 1000L).coerceAtLeast(10_000L)
        bhootPositionMs = 0L
        bhootAudioError = null
        isBhootPrepared = false

        val audioUrl = story.audioUrl.trim()
        if (!com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl(audioUrl)) {
            isBhootBuffering = false
            isBhootPlaying = false
            shouldAutoPlayBhoot = false
            bhootAudioError = "Invalid or missing audio stream URL."
        } else {
            isBhootBuffering = true
            isBhootPlaying = false
            shouldAutoPlayBhoot = true
            try {
                mediaPlayer.reset()
                if (audioUrl.startsWith("content://", ignoreCase = true)) {
                    mediaPlayer.setDataSource(context, android.net.Uri.parse(audioUrl))
                } else {
                    mediaPlayer.setDataSource(audioUrl)
                }
                mediaPlayer.prepareAsync()
            } catch (e: Exception) {
                isBhootBuffering = false
                isBhootPlaying = false
                isBhootPrepared = false
                shouldAutoPlayBhoot = false
                bhootPositionMs = 0L
                bhootAudioError = "Unable to load audio story right now."
            }
        }
    }

    val toggleBhootPlayPause: () -> Unit = {
        val current = activeBhootStory
        when {
            current == null -> Unit
            !isBhootPrepared || bhootAudioError != null -> {
                if (isBhootBuffering) {
                    shouldAutoPlayBhoot = !shouldAutoPlayBhoot
                } else {
                    playBhootStory(current)
                }
            }
            else -> {
                runCatching {
                    if (mediaPlayer.isPlaying) {
                        mediaPlayer.pause()
                        isBhootPlaying = false
                        shouldAutoPlayBhoot = false
                    } else {
                        if (bhootPositionMs >= bhootDurationMs - 500L) {
                            mediaPlayer.seekTo(0)
                            bhootPositionMs = 0L
                        }
                        mediaPlayer.start()
                        isBhootPlaying = true
                        shouldAutoPlayBhoot = true
                    }
                }.onFailure {
                    isBhootPlaying = false
                    isBhootPrepared = false
                    bhootAudioError = "Playback interrupted. Tap Retry."
                }
            }
        }
    }

    val seekBhoot: (Float) -> Unit = { fraction ->
        val clamped = fraction.coerceIn(0f, 1f)
        val targetMs = (clamped * bhootDurationMs).toLong()
        bhootPositionMs = targetMs
        if (isBhootPrepared) {
            runCatching { mediaPlayer.seekTo(targetMs.toInt()) }
        }
    }

    val closeBhootHomeScreen: () -> Unit = {
        if (runCatching { mediaPlayer.isPlaying }.getOrDefault(false)) {
            runCatching { mediaPlayer.pause() }
        }
        isBhootPlaying = false
        shouldAutoPlayBhoot = false
        showBhootPlayerModal = false
        showBhootHomeScreen = false
    }

    val isAccountSurfaceActive = currentTab == NavigationTab.MY_GUDDI ||
        showProfileModal ||
        showLibraryModal ||
        walletModalTab != null ||
        devicesSettingsModalTab != null ||
        supportLegalModalTab != null ||
        showReferralModal ||
        showNotificationsModal

    // Public catalog observers (safe for unauthenticated guest browsing)
    val publishedContent by firestoreRepo.observePublishedContent()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val firestoreGenres by firestoreRepo.observeGenres()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val firestoreLanguages by firestoreRepo.observeLanguages()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    // Support config attaches for public community channels & Help/Support modal
    val supportSettings by if (currentTab == NavigationTab.HOME || supportLegalModalTab != null) {
        firestoreRepo.observeSupportSettings()
            .collectAsStateWithLifecycle(initialValue = SupportSettingsConfig())
    } else {
        remember { mutableStateOf(SupportSettingsConfig()) }
    }
    val publishedFaqs by if (supportLegalModalTab != null) {
        supportRepo.observePublishedFaqs()
            .collectAsStateWithLifecycle(initialValue = com.example.support.SupportDefaultFaqs.INITIAL_FAQS)
    } else {
        remember { mutableStateOf(com.example.support.SupportDefaultFaqs.INITIAL_FAQS) }
    }

    // UID-scoped personal observers (only active when userId != null)
    val authData = rememberAuthenticatedUserData(
        userId = userId,
        isAccountSurfaceActive = isAccountSurfaceActive,
        firestoreRepo = firestoreRepo,
        referralRepo = referralRepo,
        supportRepo = supportRepo,
        downloadManager = downloadManager,
        notificationRepo = notificationRepo
    )

    // Strict business rule: Subscription verification comes solely from backend adEligibility
    val isAdFree = !authData.adEligibility.shouldShowAds
    val downloadedKeys = remember(authData.downloads) {
        authData.downloads.filter { it.downloadStatus == DownloadStatus.COMPLETED }
            .map { "${it.contentId}_${it.episodeId ?: "movie"}" }
            .toSet()
    }
    val storageSummary by produceState(
        initialValue = StorageSummary(totalDeviceBytes = 0L, availableBytes = 0L, guddiDownloadsBytes = 0L),
        key1 = authData.downloads,
        key2 = userId
    ) {
        value = withContext(Dispatchers.IO) {
            downloadManager.getStorageSummary(userId ?: "")
        }
    }
    val unreadNotificationsCount = remember(authData.userNotifications) {
        authData.userNotifications.count { !it.isRead }
    }

    // Ensure logged-out users never stay stranded inside My GUDDI or account modals
    LaunchedEffect(userId) {
        if (userId == null) {
            if (currentTab == NavigationTab.MY_GUDDI) {
                currentTab = NavigationTab.HOME
            }
            showSubscribeSheet = false
            showReferralModal = false
            showAdminPanel = false
            showProfileModal = false
            showLibraryModal = false
            walletModalTab = null
            devicesSettingsModalTab = null
            supportLegalModalTab = null
            showNotificationsModal = false
            showStaffPortalModal = false
            activeStaffRole = null
            pendingPreWatchPlayback = null
        }
    }

    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val subscribeSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun startOnlinePlaybackNow(playback: PendingPreWatchPlayback) {
        scope.launch {
            referralRepo.recordDramaOrSeriesActivity(
                userId = playback.activeUid,
                contentTitle = playback.item.title,
                contentTypeTag = playback.item.contentTypeTag,
                seasonsCount = playback.item.seasonsCount,
                episodeId = playback.episode?.episodeId
            )
        }
        val resumeMs = authData.continueWatchingMap[playback.item.id]?.positionMs ?: playback.item.resumePositionMs
        val nextUrl = playback.nextEpisode?.videoUrl?.takeIf { VideoPlayerUrlValidator.isValidRemoteStreamUrl(it) }
        val intent = VideoPlayerActivity.createIntent(
            context = context,
            contentId = playback.item.id,
            title = playback.titleText,
            videoUrl = playback.streamUrl,
            posterUrl = playback.item.posterUrl,
            episodeId = playback.episode?.episodeId,
            isOffline = false,
            isAdFree = isAdFree,
            resumePositionMs = resumeMs,
            nextEpisodeId = playback.nextEpisode?.episodeId,
            nextEpisodeTitle = playback.nextEpisode?.let { "${playback.item.title} • E${it.episodeNumber}: ${it.title}" },
            nextEpisodeUrl = nextUrl
        )
        runCatching { context.startActivity(intent) }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Unable to open video player right now.") }
        }
    }

    fun launchOnlinePlayback(
        activeUid: String,
        item: MediaItem,
        episode: EpisodeItem?,
        nextEpisode: EpisodeItem?
    ) {
        val streamUrl = (episode?.videoUrl?.ifBlank { item.videoUrl } ?: item.videoUrl).trim()
        if (!VideoPlayerUrlValidator.isValidRemoteStreamUrl(streamUrl)) {
            scope.launch {
                snackbarHostState.showSnackbar("No stream URL configured for '${item.title}' yet. Assign one in Admin CMS.")
            }
            return
        }
        val titleText = if (episode != null) "${item.title} • E${episode.episodeNumber}: ${episode.title}" else item.title
        val playback = PendingPreWatchPlayback(
            activeUid = activeUid,
            item = item,
            episode = episode,
            nextEpisode = nextEpisode,
            streamUrl = streamUrl,
            titleText = titleText
        )

        val preWatchFormat = authData.adSettings.placementFormat(com.example.ads.AdPlacement.PRE_WATCH_INTERSTITIAL)
        val hasPreWatchProvider = com.example.ads.AdProviderSelector.resolvePlacementSequence(
            placement = com.example.ads.AdPlacement.PRE_WATCH_INTERSTITIAL,
            config = authData.adSettings,
            eligibility = authData.adEligibility
        ).isNotEmpty()
        val canShowPreWatch = !isAdFree &&
            hasPreWatchProvider &&
            com.example.ads.AdFrequencyCapManager.canTrigger(
                format = preWatchFormat,
                config = authData.adSettings,
                eligibility = authData.adEligibility
            )

        if (canShowPreWatch) {
            pendingPreWatchPlayback = playback
        } else {
            startOnlinePlaybackNow(playback)
        }
    }

    fun launchTrailer(item: MediaItem) {
        val trailerUrl = item.trailerUrl.trim()
        if (!VideoPlayerUrlValidator.isValidRemoteStreamUrl(trailerUrl)) {
            scope.launch {
                snackbarHostState.showSnackbar("No trailer stream URL configured for '${item.title}' yet.")
            }
            return
        }
        val intent = VideoPlayerActivity.createIntent(
            context = context,
            contentId = item.id,
            title = "${item.title} (Official Trailer)",
            videoUrl = trailerUrl,
            posterUrl = item.posterUrl,
            isOffline = false,
            isAdFree = isAdFree
        )
        runCatching { context.startActivity(intent) }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Unable to open trailer player right now.") }
        }
    }

    fun enqueueDownloadForUser(
        activeUid: String,
        item: MediaItem,
        ep: EpisodeItem?,
        quality: String
    ) {
        val url = (ep?.videoUrl?.ifBlank { item.videoUrl } ?: item.videoUrl).trim()
        val subtitle = if (ep != null) "E${ep.episodeNumber} • ${ep.title}" else "${item.releaseYear}"
        scope.launch {
            when (
                val res = downloadManager.enqueueDownload(
                    userId = activeUid,
                    contentId = item.id,
                    episodeId = ep?.episodeId,
                    title = item.title,
                    subtitle = subtitle,
                    posterUrl = item.posterUrl,
                    videoUrl = url,
                    quality = quality,
                    contentTypeTag = item.contentTypeTag,
                    seasonsCount = item.seasonsCount
                )
            ) {
                is EnqueueDownloadResult.Started -> {
                    snackbarHostState.showSnackbar("Download started (${item.title} • $quality)")
                }
                is EnqueueDownloadResult.Duplicate -> {
                    snackbarHostState.showSnackbar(res.message)
                }
                is EnqueueDownloadResult.Rejected -> {
                    snackbarHostState.showSnackbar(res.message)
                }
            }
        }
    }

    fun executeToggleWatchlist(item: MediaItem) {
        val willAdd = !authData.watchlist.contains(item.id)
        scope.launch {
            firestoreRepo.toggleWatchlist(item, willAdd)
                .onSuccess {
                    snackbarHostState.showSnackbar(
                        if (willAdd) "Added to My List" else "Removed from My List"
                    )
                }
                .onFailure {
                    snackbarHostState.showSnackbar("Failed to update My List.")
                }
        }
    }

    fun executeSubmitRating(item: MediaItem, rating: Int) {
        scope.launch {
            firestoreRepo.submitRating(item.id, rating)
                .onSuccess {
                    snackbarHostState.showSnackbar("Rated '${item.title}' $rating/10")
                }
                .onFailure {
                    snackbarHostState.showSnackbar("Unable to submit rating right now.")
                }
        }
    }

    fun requireAuthOrRun(
        pendingAction: PendingAuthAction,
        reason: String,
        preferredMode: AuthMode = AuthMode.GMAIL_SIGN_IN,
        onAuthorized: (String) -> Unit
    ) {
        if (userId != null) {
            onAuthorized(userId)
        } else {
            authViewModel.requestAuthForAction(
                action = pendingAction,
                reason = reason,
                preferredMode = preferredMode
            )
        }
    }

    // Automatically resume the exact gated intent (Watch movie/series, My GUDDI, etc.) once Gmail login completes
    LaunchedEffect(userId, authState.pendingAuthAction) {
        if (userId != null && authState.pendingAuthAction != null) {
            when (val action = authViewModel.consumePendingAction()) {
                is PendingAuthAction.PlayMedia -> launchOnlinePlayback(userId, action.item, action.episode, action.nextEpisode)
                is PendingAuthAction.PlayTrailer -> launchTrailer(action.item)
                is PendingAuthAction.DownloadMedia -> enqueueDownloadForUser(userId, action.item, action.episode, action.quality)
                is PendingAuthAction.ToggleWatchlist -> executeToggleWatchlist(action.item)
                is PendingAuthAction.RateMedia -> executeSubmitRating(action.item, action.rating)
                PendingAuthAction.OpenMyGuddi -> currentTab = NavigationTab.MY_GUDDI
                PendingAuthAction.OpenSubscribeSheet -> showSubscribeSheet = true
                PendingAuthAction.OpenNotifications -> showNotificationsModal = true
                null -> Unit
            }
        }
    }

    fun handleDeepLinkTarget(target: DeepLinkTarget) {
        when (target) {
            is DeepLinkTarget.Content -> {
                val item = publishedContent.find { it.id == target.contentId }
                    ?: GuddiCatalogRepository.getAllMediaItems().find { it.id == target.contentId }
                if (item != null) {
                    selectedMediaDetail = item
                } else {
                    scope.launch { snackbarHostState.showSnackbar("Content '${target.contentId}' not found.") }
                }
            }
            is DeepLinkTarget.SubscriptionWallet -> {
                requireAuthOrRun(
                    PendingAuthAction.OpenMyGuddi,
                    "Sign in with Gmail to view your wallet & subscriptions."
                ) {
                    currentTab = NavigationTab.MY_GUDDI
                    walletModalTab = 1
                }
            }
            is DeepLinkTarget.ReferralDashboard -> {
                requireAuthOrRun(
                    PendingAuthAction.OpenMyGuddi,
                    "Sign in with Gmail to open your Referral Dashboard."
                ) {
                    currentTab = NavigationTab.MY_GUDDI
                    showReferralModal = true
                }
            }
            is DeepLinkTarget.SupportTicket -> {
                requireAuthOrRun(
                    PendingAuthAction.OpenMyGuddi,
                    "Sign in with Gmail to view support tickets."
                ) {
                    currentTab = NavigationTab.MY_GUDDI
                    supportLegalModalTab = 0
                }
            }
            is DeepLinkTarget.Downloads -> {
                currentTab = NavigationTab.DOWNLOADS
            }
            is DeepLinkTarget.Unknown -> Unit
        }
    }

    LaunchedEffect(incomingDeepLink) {
        if (!incomingDeepLink.isNullOrBlank()) {
            val parsed = NotificationFilterHelper.parseDeepLink(incomingDeepLink)
            if (parsed != null) {
                handleDeepLinkTarget(parsed)
            }
        }
    }

    fun launchOfflinePlayback(entity: DownloadEntity) {
        val file = File(entity.localFilePath)
        val allowedRoot = File(context.filesDir, "guddi_downloads")
        if (!VideoPlayerUrlValidator.isSafeOfflineFile(file, allowedRoot)) {
            scope.launch {
                snackbarHostState.showSnackbar("Offline video file not found. Please retry the download.")
            }
            return
        }
        val intent = VideoPlayerActivity.createIntent(
            context = context,
            contentId = entity.contentId,
            title = if (entity.subtitle.isNotBlank()) "${entity.title} • ${entity.subtitle}" else entity.title,
            videoUrl = file.canonicalPath,
            posterUrl = entity.posterUrl,
            episodeId = entity.episodeId,
            downloadId = entity.downloadId,
            isOffline = true,
            isAdFree = true,
            resumePositionMs = entity.resumePositionMs
        )
        runCatching { context.startActivity(intent) }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("Unable to play offline video right now.") }
        }
    }

    fun shareItem(item: MediaItem) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "Watch '${item.title}' on GUDDI Streaming Network!")
            type = "text/plain"
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Share Title"))
        }.onFailure {
            scope.launch { snackbarHostState.showSnackbar("No sharing app available on this device.") }
        }
    }

    val hasActiveOverlayOrNonHomeTab = pendingPreWatchPlayback != null ||
        showBhootPlayerModal ||
        showBhootHomeScreen ||
        activeStaffRole != null ||
        showStaffPortalModal ||
        showAdminPanel ||
        showProfileModal ||
        showLibraryModal ||
        walletModalTab != null ||
        devicesSettingsModalTab != null ||
        supportLegalModalTab != null ||
        showReferralModal ||
        showBrandHubModal ||
        showSubscribeSheet ||
        showCastDialog ||
        showNotificationsModal ||
        showEmployeeApplicationModal ||
        selectedMediaDetail != null ||
        currentTab != NavigationTab.HOME

    BackHandler(enabled = hasActiveOverlayOrNonHomeTab) {
        when {
            pendingPreWatchPlayback != null -> {
                val target = pendingPreWatchPlayback
                pendingPreWatchPlayback = null
                if (target != null) {
                    com.example.ads.AdFrequencyCapManager.recordShown(
                        authData.adSettings.placementFormat(com.example.ads.AdPlacement.PRE_WATCH_INTERSTITIAL)
                    )
                    startOnlinePlaybackNow(target)
                }
            }
            showBhootPlayerModal -> showBhootPlayerModal = false
            showBhootHomeScreen -> closeBhootHomeScreen()
            activeStaffRole != null -> activeStaffRole = null
            showStaffPortalModal -> showStaffPortalModal = false
            showAdminPanel -> showAdminPanel = false
            showProfileModal -> showProfileModal = false
            showLibraryModal -> showLibraryModal = false
            walletModalTab != null -> walletModalTab = null
            devicesSettingsModalTab != null -> devicesSettingsModalTab = null
            supportLegalModalTab != null -> supportLegalModalTab = null
            showReferralModal -> showReferralModal = false
            showBrandHubModal -> showBrandHubModal = false
            showSubscribeSheet -> showSubscribeSheet = false
            showCastDialog -> showCastDialog = false
            showNotificationsModal -> showNotificationsModal = false
            showEmployeeApplicationModal -> showEmployeeApplicationModal = false
            selectedMediaDetail != null -> {
                scope.launch {
                    detailSheetState.hide()
                    selectedMediaDetail = null
                }
            }
            currentTab != NavigationTab.HOME -> {
                currentTab = NavigationTab.HOME
            }
        }
    }

    if (isSplashVisible) {
        SplashScreen(onSplashFinished = { isSplashVisible = false })
        return
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack),
        containerColor = GuddiBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            GuddiBottomNavigation(
                selectedTab = currentTab,
                onTabSelected = { newTab ->
                    if (newTab == NavigationTab.MY_GUDDI && userId == null) {
                        authViewModel.requestAuthForAction(
                            action = PendingAuthAction.OpenMyGuddi,
                            reason = "Sign in with Gmail to access My GUDDI, Watchlist & Account."
                        )
                    } else {
                        currentTab = newTab
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "main_tab_crossfade") { tab ->
                when (tab) {
                    NavigationTab.HOME -> {
                        HomeScreen(
                            onMediaClick = { item -> selectedMediaDetail = item },
                            onPlayClick = { item ->
                                requireAuthOrRun(
                                    pendingAction = PendingAuthAction.PlayMedia(item),
                                    reason = "Sign in with Gmail to watch '${item.title}'."
                                ) { uid ->
                                    launchOnlinePlayback(uid, item, null, null)
                                }
                            },
                            onWatchlistToggle = { item ->
                                requireAuthOrRun(
                                    pendingAction = PendingAuthAction.ToggleWatchlist(item),
                                    reason = "Sign in with Gmail to save '${item.title}' to My List."
                                ) {
                                    executeToggleWatchlist(item)
                                }
                            },
                            onCastClick = { showCastDialog = true },
                            onSubscribeClick = {
                                requireAuthOrRun(
                                    pendingAction = PendingAuthAction.OpenSubscribeSheet,
                                    reason = "Sign in with Gmail to manage your Ad-Free Pass."
                                ) {
                                    showSubscribeSheet = true
                                }
                            },
                            onNotificationClick = {
                                requireAuthOrRun(
                                    pendingAction = PendingAuthAction.OpenNotifications,
                                    reason = "Sign in with Gmail to view notifications."
                                ) {
                                    showNotificationsModal = true
                                }
                            },
                            unreadNotificationCount = unreadNotificationsCount,
                            onShareClick = { item -> shareItem(item) },
                            onFacebookClick = {
                                val fbUrl = com.example.profile.SupportUrlHelper.sanitizeConfiguredChannelUrl(supportSettings.facebookGroupLink)
                                if (fbUrl != null) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(fbUrl)))
                                    }.onFailure {
                                        scope.launch { snackbarHostState.showSnackbar("Unable to open community link.") }
                                    }
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Community channel URL not set by Admin yet.")
                                    }
                                }
                            },
                            onTelegramClick = {
                                val tgUrl = com.example.profile.SupportUrlHelper.sanitizeConfiguredChannelUrl(supportSettings.telegramLink)
                                if (tgUrl != null) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(tgUrl)))
                                    }.onFailure {
                                        scope.launch { snackbarHostState.showSnackbar("Unable to open Telegram link.") }
                                    }
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Telegram channel URL not set by Admin yet.")
                                    }
                                }
                            },
                            watchlist = authData.watchlist,
                            publishedContent = publishedContent,
                            firestoreGenres = firestoreGenres,
                            firestoreLanguages = firestoreLanguages,
                            continueWatchingMap = authData.continueWatchingMap,
                            adSettings = authData.adSettings,
                            adEligibility = authData.adEligibility,
                            onBhootClick = {
                                if (!showBhootHomeScreen) {
                                    showBhootHomeScreen = true
                                }
                            }
                        )
                    }
                    NavigationTab.DOWNLOADS -> {
                        DownloadsScreen(
                            userId = userId ?: "",
                            downloads = authData.downloads,
                            onPlayOffline = { entity -> launchOfflinePlayback(entity) },
                            adSettings = authData.adSettings,
                            adEligibility = authData.adEligibility
                        )
                    }
                    NavigationTab.MY_GUDDI -> {
                        if (userId != null) {
                            MyGuddiScreen(
                                userProfile = userProfile,
                                userPreferences = authData.userPreferences,
                                adEligibility = authData.adEligibility,
                                isAdFree = isAdFree,
                                referralSummary = authData.referralData,
                                referralsCount = authData.myReferrals.size,
                                walletApprovedBdt = authData.myWallet.approvedRewardsBdt,
                                walletPendingBdt = authData.myWallet.pendingRewardsBdt,
                                unreadReferralNotifications = authData.myReferralNotifications.count { !it.isRead },
                                openSupportTicketsCount = authData.supportTickets.count {
                                    it.status != com.example.support.SupportTicketStatus.CLOSED &&
                                        it.status != com.example.support.SupportTicketStatus.REJECTED
                                },
                                unreadSupportNotifications = authData.supportNotifications.count { !it.isRead },
                                watchlistCount = authData.watchlistEntries.size,
                                continueCount = authData.continueWatchingMap.size,
                                downloadsCount = authData.downloads.count { it.downloadStatus == DownloadStatus.COMPLETED },
                                downloadsStorageLabel = GuddiDownloadManager.formatBytes(storageSummary.guddiDownloadsBytes),
                                onRefreshProfile = onRefreshProfile,
                                onOpenProfileManagement = { showProfileModal = true },
                                onOpenLibrary = { showLibraryModal = true },
                                onOpenDownloadsTab = { currentTab = NavigationTab.DOWNLOADS },
                                onOpenWalletTab = { tabIdx -> walletModalTab = tabIdx },
                                onOpenAdFreeSheet = { showSubscribeSheet = true },
                                onOpenReferralDashboard = { showReferralModal = true },
                                onOpenDevicesTab = { tabIdx -> devicesSettingsModalTab = tabIdx },
                                onOpenSupportTab = { tabIdx -> supportLegalModalTab = tabIdx },
                                onOpenNotifications = { showNotificationsModal = true },
                                unreadNotificationsCount = unreadNotificationsCount,
                                isAdmin = isCurrentUserAdmin,
                                isStaff = isCurrentStaff,
                                staffRoleTitle = currentStaffMember?.role?.title,
                                employeeApplication = userEmployeeApplication,
                                onOpenBecomeEmployee = { showEmployeeApplicationModal = true },
                                onOpenBrandHub = { showBrandHubModal = true },
                                onOpenAdminPanel = {
                                    if (isCurrentUserAdmin) {
                                        showAdminPanel = true
                                    }
                                },
                                onOpenStaffPortal = {
                                    if (isCurrentUserAdmin) {
                                        showStaffPortalModal = true
                                    } else if (isCurrentStaff && currentStaffMember != null) {
                                        val role = if (currentStaffMember.role == com.example.staff.StaffRole.MANAGER) "MANAGER" else "STAFF_${currentStaffMember.role.name}"
                                        staffViewModel.loginAsUser(currentEmail, role, currentStaffMember.staffId)
                                        activeStaffRole = role
                                        activeStaffId = currentStaffMember.staffId
                                    }
                                },
                                onSignOut = onSignOut
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(GuddiBackground)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "SIGN IN FOR MY GUDDI",
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 22.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Sign in with your Google (Gmail) account to view your profile, library, and role dashboard.",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 13.sp,
                                        color = GuddiTextSecondary
                                    )
                                    Button(
                                        onClick = {
                                            authViewModel.requestAuthForAction(
                                                action = PendingAuthAction.OpenMyGuddi,
                                                reason = "Sign in with Gmail to access My GUDDI."
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("CONTINUE WITH GOOGLE", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Content Details Sheet (Free browsing for guests; watching/downloading requires Gmail login)
    if (selectedMediaDetail != null) {
        val currentDetail = selectedMediaDetail!!
        val relatedPool = remember(publishedContent, currentDetail.id) {
            (publishedContent.filter { !it.isAdult18Plus } + GuddiCatalogRepository.getAllMediaItems())
                .distinctBy { it.id }
                .filter { it.id != currentDetail.id }
                .take(8)
        }
        val enrichedDetail = currentDetail.copy(
            resumePositionMs = authData.continueWatchingMap[currentDetail.id]?.positionMs ?: currentDetail.resumePositionMs
        )

        MediaDetailModal(
            item = enrichedDetail,
            sheetState = detailSheetState,
            onDismiss = { selectedMediaDetail = null },
            onPlayClick = { item, ep, nextEp ->
                requireAuthOrRun(
                    pendingAction = PendingAuthAction.PlayMedia(item, ep, nextEp),
                    reason = if (ep != null) {
                        "Sign in with Gmail to watch '${item.title}' (E${ep.episodeNumber})."
                    } else {
                        "Sign in with Gmail to watch '${item.title}'."
                    }
                ) { uid ->
                    launchOnlinePlayback(uid, item, ep, nextEp)
                }
            },
            onTrailerClick = { item ->
                requireAuthOrRun(
                    pendingAction = PendingAuthAction.PlayTrailer(item),
                    reason = "Sign in with Gmail to watch the trailer for '${item.title}'."
                ) {
                    launchTrailer(item)
                }
            },
            onDownloadRequest = { item, ep, quality ->
                requireAuthOrRun(
                    pendingAction = PendingAuthAction.DownloadMedia(item, ep, quality),
                    reason = "Sign in with Gmail to download '${item.title}'."
                ) { uid ->
                    enqueueDownloadForUser(uid, item, ep, quality)
                }
            },
            onWatchlistToggle = { item ->
                requireAuthOrRun(
                    pendingAction = PendingAuthAction.ToggleWatchlist(item),
                    reason = "Sign in with Gmail to save '${item.title}' to My List."
                ) {
                    executeToggleWatchlist(item)
                }
            },
            onShareClick = { item -> shareItem(item) },
            onRateSubmit = { item, rating ->
                requireAuthOrRun(
                    pendingAction = PendingAuthAction.RateMedia(item, rating),
                    reason = "Sign in with Gmail to rate '${item.title}'."
                ) {
                    executeSubmitRating(item, rating)
                }
            },
            isWatchlisted = authData.watchlist.contains(currentDetail.id),
            downloadedContentKeys = downloadedKeys,
            onRelatedItemClick = { relatedItem -> selectedMediaDetail = relatedItem },
            relatedItems = relatedPool,
            adSettings = authData.adSettings,
            adEligibility = authData.adEligibility
        )
    }

    // Ad-Free Pass Sheet (All content always accessible free; pass removes ads only)
    if (showSubscribeSheet && userId != null) {
        ModalBottomSheet(
            onDismissRequest = { showSubscribeSheet = false },
            sheetState = subscribeSheetState,
            containerColor = GuddiBackground,
            dragHandle = null
        ) {
            SubscribeSheetContent(
                isAdFree = isAdFree,
                paymentSettings = authData.paymentSettings,
                onDismiss = { showSubscribeSheet = false },
                onSubscribeConfirmed = {
                    scope.launch {
                        firestoreRepo.activateAdFreeTrial()
                            .onSuccess {
                                showSubscribeSheet = false
                                snackbarHostState.showSnackbar("GUDDI Ad-Free Pass activated!")
                            }
                            .onFailure {
                                showSubscribeSheet = false
                                snackbarHostState.showSnackbar("Failed to activate Ad-Free Pass. Please try again.")
                            }
                    }
                },
                onSubmitManualPayment = { planName, amountBdt, method, trxId, screenshotUrl ->
                    scope.launch {
                        firestoreRepo.submitPaymentRequest(
                            planName = planName,
                            amount = amountBdt,
                            method = method,
                            transactionId = trxId,
                            screenshotUrl = screenshotUrl
                        ).onSuccess {
                            showSubscribeSheet = false
                            snackbarHostState.showSnackbar("$method request submitted for Admin verification. Check Wallet -> Payments.")
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to submit payment request.")
                        }
                    }
                }
            )
        }
    }

    if (showCastDialog) {
        CastSystemSettingsDialog(
            onOpenCastSettings = {
                showCastDialog = false
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                }.onFailure {
                    scope.launch {
                        snackbarHostState.showSnackbar("Open Android Display -> Cast in system settings.")
                    }
                }
            },
            onDismiss = { showCastDialog = false }
        )
    }

    if (showBrandHubModal) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GuddiBackground)
        ) {
            BrandHubScreen(
                onReplaySplash = {
                    showBrandHubModal = false
                    isSplashVisible = true
                }
            )
            IconButton(
                onClick = { showBrandHubModal = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(GuddiSurface)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close Brand Hub",
                    tint = Color.White
                )
            }
        }
    }

    if (showReferralModal && userId != null) {
        ReferralDashboardModal(
            referralData = authData.referralData,
            referrals = authData.myReferrals,
            wallet = authData.myWallet,
            transactions = authData.myReferralTransactions,
            notifications = authData.myReferralNotifications,
            settings = authData.referralSettings,
            milestoneClaims = authData.myMilestoneClaims,
            onClaimMilestone = { tier ->
                scope.launch {
                    referralRepo.claimReferralMilestone(userId, tier)
                        .onSuccess { days ->
                            snackbarHostState.showSnackbar("Milestone claimed! $days days of Ad-Free Pass activated.")
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "Unable to claim milestone.")
                        }
                }
            },
            onMarkNotificationRead = { notificationId ->
                scope.launch { referralRepo.markNotificationRead(notificationId) }
            },
            onClose = { showReferralModal = false }
        )
    }

    if (showProfileModal && userId != null) {
        ProfileManagementModal(
            userId = userId,
            userProfile = userProfile,
            userPreferences = authData.userPreferences,
            deletionRequest = authData.deletionRequest,
            onSaveProfile = { newName, newAvatar, newBio ->
                scope.launch {
                    authRepository.updateDisplayNameAndProfile(userId, newName, newAvatar, newBio)
                        .onSuccess {
                            onRefreshProfile()
                            snackbarHostState.showSnackbar("Profile saved successfully.")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar("Unable to save profile right now.")
                        }
                }
            },
            onSubmitDeletionRequest = { reason ->
                scope.launch {
                    firestoreRepo.submitAccountDeletionRequest(reason)
                        .onSuccess {
                            snackbarHostState.showSnackbar("Account deletion request submitted (Pending Admin review).")
                        }
                        .onFailure {
                            snackbarHostState.showSnackbar("Could not submit deletion request.")
                        }
                }
            },
            onCancelDeletionRequest = {
                scope.launch {
                    firestoreRepo.cancelAccountDeletionRequest()
                        .onSuccess {
                            snackbarHostState.showSnackbar("Account deletion request cancelled.")
                        }
                }
            },
            onClose = { showProfileModal = false }
        )
    }

    if (showLibraryModal && userId != null) {
        MyLibraryModal(
            watchlistItems = authData.watchlistEntries,
            continueWatchingMap = authData.continueWatchingMap,
            watchHistory = authData.watchHistoryEntries,
            publishedContent = publishedContent,
            onOpenMedia = { mediaItem ->
                showLibraryModal = false
                selectedMediaDetail = mediaItem
            },
            onRemoveWatchlist = { mediaItem ->
                scope.launch {
                    firestoreRepo.toggleWatchlist(mediaItem, false)
                        .onSuccess { snackbarHostState.showSnackbar("Removed '${mediaItem.title}' from Watchlist.") }
                }
            },
            onClose = { showLibraryModal = false }
        )
    }

    if (walletModalTab != null && userId != null) {
        MyWalletAndSubscriptionModal(
            initialTab = walletModalTab!!,
            wallet = authData.myWallet,
            transactions = authData.myReferralTransactions,
            withdrawals = authData.myWithdrawals,
            rewardedAdSettings = authData.rewardedAdSettings,
            rewardedAdCreditsCount = authData.rewardedAdCreditsCount,
            adEligibility = authData.adEligibility,
            subscriptions = authData.subscriptionDetails,
            paymentHistory = authData.paymentHistory,
            onPurchaseMonthlyWithWallet = {
                scope.launch {
                    referralRepo.purchaseMonthlyPremiumWithWallet(userId)
                        .onSuccess {
                            snackbarHostState.showSnackbar("Monthly Ad-Free Pass (30d) activated via Referral Wallet!")
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "Wallet purchase failed.")
                        }
                }
            },
            onSubmitWithdrawal = { amountBdt, method, account ->
                scope.launch {
                    referralRepo.submitWithdrawalRequest(userId, amountBdt, method, account)
                        .onSuccess { wdrId ->
                            snackbarHostState.showSnackbar("Withdrawal request ($wdrId) submitted for Admin review.")
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to submit withdrawal request.")
                        }
                }
            },
            onVerifyRewardedAd = { adNetwork ->
                scope.launch {
                    val token = runCatching {
                        com.google.firebase.auth.FirebaseAuth.getInstance()
                            .currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                    }.getOrDefault("")
                    val nonce = java.util.UUID.randomUUID().toString().replace("-", "")
                    com.example.admin.FinanceBackendClient.verifyRewardedAdCredit(
                        endpointUrl = authData.rewardedAdSettings.verificationEndpointUrl,
                        firebaseIdToken = token,
                        adNetwork = adNetwork,
                        nonce = nonce
                    ).onSuccess { outcome ->
                        val msg = if (outcome.shouldGrantAdFreeAccess) {
                            "Rewarded ad verified! ${outcome.grantedHours}h Ad-Free access activated."
                        } else {
                            "Rewarded ad verified (${outcome.progressInCycle}/${outcome.requiredAdsCount})."
                        }
                        snackbarHostState.showSnackbar(msg)
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Rewarded-ad verification unavailable.")
                    }
                }
            },
            onOpenReferralDashboard = {
                walletModalTab = null
                showReferralModal = true
            },
            onOpenAdFreeSheet = {
                walletModalTab = null
                showSubscribeSheet = true
            },
            onClose = { walletModalTab = null }
        )
    }

    if (devicesSettingsModalTab != null && userId != null) {
        val deviceInfo = remember(userId, devicesSettingsModalTab) {
            authRepository.getDeviceSessionInfo()
        }
        DevicesAndSettingsModal(
            initialTab = devicesSettingsModalTab!!,
            deviceSession = deviceInfo,
            preferences = authData.userPreferences,
            onRefreshSession = {
                scope.launch {
                    authRepository.refreshAuthSession()
                        .onSuccess { snackbarHostState.showSnackbar("Firebase session token refreshed.") }
                        .onFailure { snackbarHostState.showSnackbar("Unable to refresh session right now.") }
                }
            },
            onSignOutThisDevice = {
                devicesSettingsModalTab = null
                onSignOut()
            },
            onUpdatePreferences = { updatedPrefs ->
                scope.launch {
                    firestoreRepo.saveUserPreferences(userId, updatedPrefs)
                        .onSuccess { snackbarHostState.showSnackbar("Preferences saved.") }
                        .onFailure { snackbarHostState.showSnackbar("Failed to save preferences.") }
                }
            },
            onClose = { devicesSettingsModalTab = null }
        )
    }

    if (supportLegalModalTab != null && userId != null) {
        val resolvedContact = userProfile?.email?.ifBlank { userProfile.phoneNumber } ?: ""
        HelpSupportAndLegalModal(
            initialTab = supportLegalModalTab!!,
            userId = userId,
            userDisplayName = userProfile?.displayName?.ifBlank { "GUDDI User" } ?: "GUDDI User",
            userContact = resolvedContact,
            supportSettings = supportSettings,
            supportTickets = authData.supportTickets,
            supportNotifications = authData.supportNotifications,
            publishedFaqs = publishedFaqs,
            supportRepository = supportRepo,
            onShowMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onClose = { supportLegalModalTab = null }
        )
    }

    if (showAdminPanel && userId != null) {
        if (isCurrentUserAdmin) {
            AdminPanelScreen(
                currentUserId = userId,
                onClose = { showAdminPanel = false }
            )
        } else {
            showAdminPanel = false
        }
    }

    if (showEmployeeApplicationModal && userId != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showEmployeeApplicationModal = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            com.example.staff.EmployeeApplicationScreen(
                currentUserId = userId,
                userProfile = userProfile,
                existingApplication = userEmployeeApplication,
                onSubmitApplication = { app -> employeeAppRepo.submitApplication(app) },
                onClose = { showEmployeeApplicationModal = false }
            )
        }
    }

    if (showStaffPortalModal && userId != null && isCurrentUserAdmin) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showStaffPortalModal = false }
        ) {
            com.example.staff.StaffLoginModal(
                staffList = staffState.staffList,
                isOwner = isCurrentUserAdmin,
                onLogin = { email, role, staffId ->
                    staffViewModel.loginAsUser(email, role, staffId)
                    activeStaffRole = role
                    activeStaffId = staffId
                    showStaffPortalModal = false
                    if (role == "OWNER" && isCurrentUserAdmin) {
                        showAdminPanel = true
                    }
                },
                onDismiss = { showStaffPortalModal = false }
            )
        }
    }

    if (activeStaffRole != null && activeStaffRole != "OWNER" && userId != null && (isCurrentStaff || isCurrentUserAdmin)) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { activeStaffRole = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GuddiBlack)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                color = GuddiBlack
            ) {
                if (activeStaffRole == "MANAGER") {
                    com.example.staff.ManagerDashboardScreen(
                        state = staffState,
                        onUpdateSubmission = { subId, status, comment -> staffViewModel.updateSubmission(subId, status, comment) },
                        onAssignTask = { title, staffId, desc, priority, targetQty -> staffViewModel.assignTask(title, staffId, desc, priority, targetQty) },
                        onUpdateTicketStatus = { ticketId, status, assignedStaffId, adminNote ->
                            staffViewModel.updateTicketStatus(ticketId, status, assignedStaffId, adminNote)
                        },
                        onLogout = { activeStaffRole = null }
                    )
                } else {
                    com.example.staff.StaffDashboardScreen(
                        state = staffState,
                        onCheckIn = { staffViewModel.checkIn() },
                        onSubmitContent = { title, type, desc, poster -> staffViewModel.submitContent(title, type, desc, poster) },
                        onUpdateTaskStatus = { task, newStatus, qty -> staffViewModel.updateTaskStatus(task, newStatus, qty) },
                        onCreateTicket = { userName, category, subject, message ->
                            staffViewModel.createSupportTicket(userName, category, subject, message)
                        },
                        onUpdateTicketStatus = { ticketId, status, assignedStaffId, adminNote ->
                            staffViewModel.updateTicketStatus(ticketId, status, assignedStaffId, adminNote)
                        },
                        onSubmitSocialReport = { platform, postTitle, metrics, newUsers ->
                            staffViewModel.submitSocialCampaignReport(platform, postTitle, metrics, newUsers)
                        },
                        onLogout = { activeStaffRole = null }
                    )
                }
            }
        }
    }

    if (showBhootHomeScreen) {
        val bhootProgress = if (bhootDurationMs > 0L) {
            (bhootPositionMs.toFloat() / bhootDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(com.example.bhoot.BhootBackground)
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            color = com.example.bhoot.BhootBackground
        ) {
            com.example.bhoot.BhootHomeScreen(
                onBack = closeBhootHomeScreen,
                onStoryClick = { story -> playBhootStory(story) },
                stories = bhootStories,
                artists = bhootArtists,
                activePlayingStory = activeBhootStory,
                isPlaying = isBhootPlaying,
                playbackProgress = bhootProgress,
                onTogglePlayPause = toggleBhootPlayPause,
                onSeek = seekBhoot,
                onOpenPlayerModal = { story ->
                    if (activeBhootStory?.storyId != story.storyId || (!isBhootPrepared && bhootAudioError != null)) {
                        playBhootStory(story)
                    }
                    showBhootPlayerModal = true
                },
                adSettings = authData.adSettings,
                adEligibility = authData.adEligibility,
                isBuffering = isBhootBuffering,
                audioError = bhootAudioError,
                onRetryAudio = { activeBhootStory?.let(playBhootStory) }
            )
        }
    }

    pendingPreWatchPlayback?.let { pending ->
        com.example.ads.PreWatchInterstitialAdDialog(
            title = pending.titleText,
            adSettings = authData.adSettings,
            eligibility = authData.adEligibility,
            onContinueToVideo = {
                com.example.ads.AdFrequencyCapManager.recordShown(
                    authData.adSettings.placementFormat(com.example.ads.AdPlacement.PRE_WATCH_INTERSTITIAL)
                )
                pendingPreWatchPlayback = null
                startOnlinePlaybackNow(pending)
            },
            onUpgradeAdFree = {
                pendingPreWatchPlayback = null
                showSubscribeSheet = true
            }
        )
    }

    if (showBhootPlayerModal && activeBhootStory != null) {
        val currentStory = activeBhootStory!!
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(com.example.bhoot.BhootBackground)
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            color = com.example.bhoot.BhootBackground
        ) {
            com.example.bhoot.BhootPlayerModal(
                story = currentStory,
                isPlaying = isBhootPlaying,
                currentPositionMs = bhootPositionMs,
                durationMs = bhootDurationMs,
                onTogglePlayPause = toggleBhootPlayPause,
                onSeek = seekBhoot,
                onSkipForward = {
                    val nextMs = (bhootPositionMs + 15_000L).coerceAtMost(bhootDurationMs)
                    bhootPositionMs = nextMs
                    if (isBhootPrepared) {
                        runCatching { mediaPlayer.seekTo(nextMs.toInt()) }
                    }
                },
                onSkipBackward = {
                    val prevMs = (bhootPositionMs - 15_000L).coerceAtLeast(0L)
                    bhootPositionMs = prevMs
                    if (isBhootPrepared) {
                        runCatching { mediaPlayer.seekTo(prevMs.toInt()) }
                    }
                },
                onDismiss = { showBhootPlayerModal = false },
                isBuffering = isBhootBuffering,
                audioError = bhootAudioError,
                onRetry = { playBhootStory(currentStory) }
            )
        }
    }

    if (showNotificationsModal && userId != null) {
        NotificationCenterModal(
            notifications = authData.userNotifications,
            unreadCount = unreadNotificationsCount,
            preferences = authData.notificationPreferences,
            onDismiss = { showNotificationsModal = false },
            onMarkAsRead = { notifId ->
                scope.launch { notificationRepo.markAsRead(notifId) }
            },
            onMarkAllAsRead = {
                val unreadIds = authData.userNotifications.filter { !it.isRead }.map { it.id }
                scope.launch { notificationRepo.markAllAsRead(userId, unreadIds) }
            },
            onDeleteNotification = { notifId ->
                scope.launch { notificationRepo.deleteNotification(notifId) }
            },
            onSavePreferences = { prefs ->
                scope.launch {
                    notificationRepo.saveNotificationPreferences(userId, prefs)
                        .onSuccess { snackbarHostState.showSnackbar("Notification preferences saved.") }
                        .onFailure { snackbarHostState.showSnackbar("Failed to save preferences.") }
                }
            },
            onNavigateToTarget = { target ->
                handleDeepLinkTarget(target)
            }
        )
    }
}

@Composable
fun SubscribeSheetContent(
    isAdFree: Boolean,
    onDismiss: () -> Unit,
    onSubscribeConfirmed: () -> Unit,
    paymentSettings: com.example.payment.PaymentSettingsConfig = com.example.payment.PaymentSettingsConfig(),
    onSubmitManualPayment: (planName: String, amountBdt: Double, method: String, transactionId: String, screenshotUrl: String) -> Unit = { _, _, _, _, _ -> }
) {
    com.example.payment.FullPaymentSectionContent(
        isAdFree = isAdFree,
        paymentSettings = paymentSettings,
        onDismiss = onDismiss,
        onSubscribeConfirmed = onSubscribeConfirmed,
        onSubmitManualPayment = onSubmitManualPayment
    )
}

@Composable
fun CastSystemSettingsDialog(
    onOpenCastSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Cast,
                    contentDescription = "Cast",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "WIRELESS CASTING",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
            }
        },
        text = {
            Text(
                text = "Mirror GUDDI playback to your Chromecast or smart TV via Android Wireless Display & Cast settings.",
                fontFamily = OutfitFontFamily,
                fontSize = 13.sp,
                color = GuddiTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenCastSettings,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("OPEN CAST SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
            }
        }
    )
}

private data class PendingPreWatchPlayback(
    val activeUid: String,
    val item: MediaItem,
    val episode: EpisodeItem?,
    val nextEpisode: EpisodeItem?,
    val streamUrl: String,
    val titleText: String
)

