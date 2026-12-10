package com.example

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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import com.example.admin.AdminPinAuthClient
import com.example.admin.OwnerAccounts
import com.example.ads.AdEligibilityState
import com.example.ads.AdSettingsConfig
import com.example.auth.AuthRepository
import com.example.auth.GoogleSignInCancelledException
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
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.GuddiTheme
import com.example.ui.theme.OutfitFontFamily
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val pendingReferralStore = remember { PendingReferralStore(context) }

    val auth = remember { FirebaseAuth.getInstance() }
    var firebaseUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { instance ->
            firebaseUser = instance.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(incomingReferralUri) {
        if (!incomingReferralUri.isNullOrBlank()) {
            pendingReferralStore.savePendingCode(incomingReferralUri)
        }
    }

    val effectiveUserId = firebaseUser?.uid ?: "guest_viewer"
    val effectiveProfile = remember(firebaseUser) {
        val currentFirebaseUser = firebaseUser
        if (currentFirebaseUser != null) {
            UserProfile(
                id = currentFirebaseUser.uid,
                userId = currentFirebaseUser.uid,
                displayName = currentFirebaseUser.displayName?.ifBlank { "GUDDI Owner" } ?: "GUDDI Owner",
                email = currentFirebaseUser.email ?: "",
                subscriptionTier = "FREE"
            )
        } else {
            UserProfile(
                id = "guest_viewer",
                userId = "guest_viewer",
                displayName = "GUDDI Streamer",
                email = "",
                subscriptionTier = "FREE"
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack)
    ) {
        // Login-Free Mode: App launches directly onto Home Screen with zero login wall
        GuddiMainShell(
            userId = effectiveUserId,
            userProfile = effectiveProfile,
            snackbarHostState = snackbarHostState,
            incomingDeepLink = incomingReferralUri,
            onRefreshProfile = {
                scope.launch {
                    snackbarHostState.showSnackbar("GUDDI content catalog synced.")
                }
            },
            onSignOut = {
                auth.signOut()
                scope.launch {
                    snackbarHostState.showSnackbar("Exited Owner Admin session.")
                }
            }
        )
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
    val myReferralNotifications: List<com.example.referral.ReferralNotificationItem> = emptyList(),
    val referralSettings: ReferralSettingsConfig = ReferralSettingsConfig(),
    val userPreferences: UserProfilePreferences = UserProfilePreferences(),
    val watchlistEntries: List<com.example.profile.WatchlistEntryItem> = emptyList(),
    val watchHistoryEntries: List<com.example.profile.WatchHistoryEntryItem> = emptyList(),
    val supportTickets: List<com.example.support.SupportTicketRecord> = emptyList(),
    val supportNotifications: List<com.example.support.SupportNotificationRecord> = emptyList(),
    val deletionRequest: com.example.profile.AccountDeletionRequestRecord? = null,
    val userNotifications: List<GuddiNotificationItem> = emptyList(),
    val notificationPreferences: NotificationPreferenceRecord = NotificationPreferenceRecord()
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
    val hasFirebaseSession = FirebaseAuth.getInstance().currentUser?.uid == userId

    return key(userId) {
        LaunchedEffect(userId, hasFirebaseSession) {
            if (hasFirebaseSession) {
                val cachedToken = GuddiFirebaseMessagingService.getCachedToken(context)
                if (!cachedToken.isNullOrBlank()) {
                    notificationRepo.registerDeviceToken(
                        userId = userId,
                        token = cachedToken,
                        deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
                    )
                }
                referralRepo.ensureUserReferralCode(userId)
                referralRepo.recordDailyLoginActivity(userId)
            }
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
            myReferralNotifications = myReferralNotifications,
            referralSettings = referralSettings,
            userPreferences = userPreferences,
            watchlistEntries = watchlistEntries,
            watchHistoryEntries = watchHistoryEntries,
            supportTickets = supportTickets,
            supportNotifications = supportNotifications,
            deletionRequest = deletionRequest,
            userNotifications = userNotifications,
            notificationPreferences = notificationPreferences
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuddiMainShell(
    userId: String?,
    userProfile: UserProfile?,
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
    val firebaseCurrentUser = FirebaseAuth.getInstance().currentUser
    val currentEmail = userProfile?.email ?: firebaseCurrentUser?.email ?: ""
    var isVerifiedAdminUser by remember(userId, firebaseCurrentUser?.uid, currentEmail) { mutableStateOf(false) }
    LaunchedEffect(userId, firebaseCurrentUser?.uid, currentEmail, firebaseCurrentUser?.isEmailVerified) {
        isVerifiedAdminUser = if (firebaseCurrentUser != null) adminRepo.verifyAdminAccess() else false
    }

    var showAdminPinDialog by remember { mutableStateOf(false) }
    var adminPinInput by remember { mutableStateOf("") }
    var isVerifyingAdminPin by remember { mutableStateOf(false) }
    var adminPinErrorMessage by remember { mutableStateOf<String?>(null) }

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

    // Always ad-supported for free streaming without subscription paywalls
    val isAdFree = false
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

    LaunchedEffect(userId) {
        if (userId == null) {
            if (currentTab == NavigationTab.MY_GUDDI) {
                currentTab = NavigationTab.HOME
            }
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
            is DeepLinkTarget.Wallet -> {
                currentTab = NavigationTab.MY_GUDDI
                walletModalTab = 0
            }
            is DeepLinkTarget.ReferralDashboard -> {
                currentTab = NavigationTab.MY_GUDDI
                showReferralModal = true
            }
            is DeepLinkTarget.SupportTicket -> {
                currentTab = NavigationTab.MY_GUDDI
                supportLegalModalTab = 0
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
                    currentTab = newTab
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
                                launchOnlinePlayback(userId ?: "guest_viewer", item, null, null)
                            },
                            onWatchlistToggle = { item ->
                                executeToggleWatchlist(item)
                            },
                            onCastClick = { showCastDialog = true },
                            onNotificationClick = {
                                showNotificationsModal = true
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
                                    ?: com.example.profile.TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL
                                com.example.profile.TelegramCommunityHelper.openOfficialTelegramUrl(
                                    context = context,
                                    url = tgUrl,
                                    onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            },
                            watchlist = authData.watchlist,
                            publishedContent = publishedContent,
                            firestoreGenres = firestoreGenres,
                            firestoreLanguages = firestoreLanguages,
                            continueWatchingMap = authData.continueWatchingMap,
                            adSettings = authData.adSettings,
                            adEligibility = authData.adEligibility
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
                        MyGuddiScreen(
                            userProfile = userProfile,
                            userPreferences = authData.userPreferences,
                            adEligibility = authData.adEligibility,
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
                                } else {
                                    adminPinInput = ""
                                    adminPinErrorMessage = null
                                    showAdminPinDialog = true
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
                    }
                }
            }
        }
    }

    // Content Details Sheet (Open access for all viewers)
    selectedMediaDetail?.let { currentDetail ->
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
                launchOnlinePlayback(userId ?: "guest_viewer", item, ep, nextEp)
            },
            onTrailerClick = { item ->
                launchTrailer(item)
            },
            onDownloadRequest = { item, ep, quality ->
                enqueueDownloadForUser(userId ?: "guest_viewer", item, ep, quality)
            },
            onWatchlistToggle = { item ->
                executeToggleWatchlist(item)
            },
            onShareClick = { item -> shareItem(item) },
            onRateSubmit = { item, rating ->
                executeSubmitRating(item, rating)
            },
            isWatchlisted = authData.watchlist.contains(currentDetail.id),
            downloadedContentKeys = downloadedKeys,
            onRelatedItemClick = { relatedItem -> selectedMediaDetail = relatedItem },
            relatedItems = relatedPool,
            adSettings = authData.adSettings,
            adEligibility = authData.adEligibility
        )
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
                    AuthRepository(context).updateDisplayNameAndProfile(userId, newName, newAvatar, newBio)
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

    walletModalTab?.let { initialWalletTab ->
        if (userId != null) {
            MyWalletAndSubscriptionModal(
                initialTab = initialWalletTab,
                wallet = authData.myWallet,
                transactions = authData.myReferralTransactions,
                withdrawals = authData.myWithdrawals,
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
                onOpenReferralDashboard = {
                    walletModalTab = null
                    showReferralModal = true
                },
                onClose = { walletModalTab = null }
            )
        }
    }

    devicesSettingsModalTab?.let { initialDevicesTab ->
        if (userId != null) {
            val deviceInfo = remember(userId, initialDevicesTab) {
                AuthRepository(context).getDeviceSessionInfo()
            }
            DevicesAndSettingsModal(
                initialTab = initialDevicesTab,
                deviceSession = deviceInfo,
                preferences = authData.userPreferences,
                isAdminSession = isCurrentUserAdmin,
                onRefreshSession = {
                    scope.launch {
                        AuthRepository(context).refreshAuthSession()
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
    }

    supportLegalModalTab?.let { initialSupportTab ->
        if (userId != null) {
            val resolvedContact = userProfile?.email?.ifBlank { userProfile.phoneNumber } ?: ""
            HelpSupportAndLegalModal(
                initialTab = initialSupportTab,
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
    }

    if (showAdminPanel && userId != null) {
        if (isCurrentUserAdmin) {
            AdminPanelScreen(
                currentUserId = userId,
                onClose = { showAdminPanel = false },
                onExitAdmin = {
                    FirebaseAuth.getInstance().signOut()
                    isVerifiedAdminUser = false
                    showAdminPanel = false
                    scope.launch {
                        snackbarHostState.showSnackbar("Exited Owner Admin session.")
                    }
                }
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
                currentOwnerEmail = currentEmail.ifBlank { OwnerAccounts.PRIMARY_OWNER_EMAIL },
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
            }
        )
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

    if (showAdminPinDialog) {
        val activity = remember(context) { context.findActivity() }
        AlertDialog(
            onDismissRequest = {
                if (!isVerifyingAdminPin) {
                    showAdminPinDialog = false
                }
            },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "OWNER ADMIN LOGIN",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter secure Owner Admin PIN to verify via backend, or sign in with an authorized Owner Gmail account:",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        color = GuddiTextSecondary
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = adminPinInput,
                        onValueChange = {
                            if (it.length <= 32) {
                                adminPinInput = it
                                adminPinErrorMessage = null
                            }
                        },
                        label = { Text("Enter Admin PIN") },
                        singleLine = true,
                        enabled = !isVerifyingAdminPin,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        isError = adminPinErrorMessage != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(color = GuddiTextMuted.copy(alpha = 0.2f))
                    OutlinedButton(
                        onClick = {
                            if (isVerifyingAdminPin) return@OutlinedButton
                            if (activity == null) {
                                adminPinErrorMessage = "Unable to launch Google Sign-In from current context."
                                return@OutlinedButton
                            }
                            isVerifyingAdminPin = true
                            adminPinErrorMessage = null
                            scope.launch {
                                val authRepo = AuthRepository(context)
                                val signInRes = authRepo.signInWithGoogleInteractive(activity)
                                signInRes.onSuccess { result ->
                                    val signedInUser = result.user
                                    val verifiedEmailRes = authRepo.ensureEmailVerifiedOrSendLink(signedInUser)
                                    val isEmailVerified = verifiedEmailRes.getOrNull() ?: signedInUser.isEmailVerified
                                    if (!isEmailVerified) {
                                        authRepo.signOut()
                                        isVerifyingAdminPin = false
                                        adminPinErrorMessage = if (verifiedEmailRes.isSuccess) {
                                            "Email verification required. Verification link sent to ${signedInUser.email ?: "your Gmail"}."
                                        } else {
                                            "Email verification required before accessing Owner Admin."
                                        }
                                        return@onSuccess
                                    }

                                    val authorized = adminRepo.verifyAdminAccess()
                                    if (authorized) {
                                        authRepo.loadOrCreateUserProfile(signedInUser)
                                        isVerifiedAdminUser = true
                                        adminPinInput = ""
                                        showAdminPinDialog = false
                                        showAdminPanel = true
                                    } else {
                                        authRepo.signOut()
                                        adminPinErrorMessage = "Access denied: this Gmail account is not an authorized Owner or Admin."
                                    }
                                    isVerifyingAdminPin = false
                                }.onFailure { err ->
                                    isVerifyingAdminPin = false
                                    if (err !is GoogleSignInCancelledException) {
                                        adminPinErrorMessage = err.localizedMessage ?: "Owner Gmail login failed."
                                    }
                                }
                            }
                        },
                        enabled = !isVerifyingAdminPin,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_gmail_login_btn")
                    ) {
                        Text(
                            text = if (isVerifyingAdminPin) "VERIFYING..." else "SIGN IN WITH OWNER GMAIL",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                    adminPinErrorMessage?.takeIf { it.isNotBlank() }?.let { errMsg ->
                        Text(
                            text = errMsg,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiRedPrimary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isVerifyingAdminPin) return@Button
                        isVerifyingAdminPin = true
                        adminPinErrorMessage = null
                        scope.launch {
                            val result = AdminPinAuthClient.verifyPinAndSignIn(adminPinInput)
                            isVerifyingAdminPin = false
                            result.onSuccess {
                                val verified = adminRepo.verifyAdminAccess()
                                if (verified) {
                                    isVerifiedAdminUser = true
                                    adminPinInput = ""
                                    showAdminPinDialog = false
                                    showAdminPanel = true
                                } else {
                                    adminPinErrorMessage = "Server token lacked verified Owner Admin claims."
                                }
                            }.onFailure { err ->
                                adminPinErrorMessage = err.localizedMessage ?: "Incorrect Admin PIN. Access denied."
                            }
                        }
                    },
                    enabled = !isVerifyingAdminPin && adminPinInput.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isVerifyingAdminPin) "VERIFYING..." else "UNLOCK ADMIN",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 14.sp
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAdminPinDialog = false },
                    enabled = !isVerifyingAdminPin
                ) {
                    Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }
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

