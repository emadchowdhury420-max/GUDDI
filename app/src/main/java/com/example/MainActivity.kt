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
import com.example.admin.AdminAuthClient
import com.example.admin.AdminAuthResult
import com.example.admin.AdminPanelScreen
import com.example.admin.AdminPasswordLoginDialog
import com.example.admin.OwnerAccounts
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import com.example.ads.AdEligibilityState
import com.example.ads.AdSettingsConfig
import com.example.auth.AuthRepository
import com.example.auth.findActivity
import com.example.notifications.GuddiNotificationItem
import com.example.data.GuddiCatalogRepository
import com.example.data.GuddiFirestoreRepository
import com.example.data.PlatformSyncManager
import com.example.ads.MandatoryAdFlowModal
import com.example.ads.MandatoryAdFlowPurpose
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
import com.example.profile.ProfileManagementModal
import com.example.profile.SupportSettingsConfig
import com.example.profile.UserProfilePreferences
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
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    private val latestDeepLinkUri = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureDeepLinkIntent(intent)
        setContent {
            GuddiTheme {
                GuddiApp(incomingDeepLinkUri = latestDeepLinkUri.value)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLinkIntent(intent)
    }

    private fun captureDeepLinkIntent(intent: Intent?) {
        val extraDeepLink = intent?.getStringExtra("EXTRA_DEEP_LINK")
        val dataUri = intent?.dataString
        val effectiveUri = extraDeepLink ?: dataUri
        if (!effectiveUri.isNullOrBlank()) {
            latestDeepLinkUri.value = effectiveUri
        }
    }
}

@Composable
fun GuddiApp(incomingDeepLinkUri: String? = null) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val auth = remember { FirebaseAuth.getInstance() }
    var firebaseUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { instance ->
            firebaseUser = instance.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val effectiveUserId = firebaseUser?.uid ?: "guest_viewer"
    val effectiveProfile = remember(firebaseUser) {
        val currentFirebaseUser = firebaseUser
        if (currentFirebaseUser != null) {
            UserProfile(
                id = currentFirebaseUser.uid,
                userId = currentFirebaseUser.uid,
                displayName = currentFirebaseUser.displayName?.ifBlank { "GUDDI Owner" } ?: "GUDDI Owner",
                email = currentFirebaseUser.email ?: ""
            )
        } else {
            UserProfile(
                id = "guest_viewer",
                userId = "guest_viewer",
                displayName = "GUDDI Streamer",
                email = ""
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
            firebaseUser = firebaseUser,
            snackbarHostState = snackbarHostState,
            incomingDeepLink = incomingDeepLinkUri,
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
    supportUserId: String,
    isAccountSurfaceActive: Boolean,
    firestoreRepo: GuddiFirestoreRepository,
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
        val notificationPreferences by notificationRepo.observeNotificationPreferences(userId)
            .collectAsStateWithLifecycle(initialValue = NotificationPreferenceRecord(userId = userId))

        val watchHistoryEntries by if (isAccountSurfaceActive) {
            firestoreRepo.observeWatchHistory(userId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val supportTickets by if (isAccountSurfaceActive) {
            supportRepo.observeMyTickets(supportUserId).collectAsStateWithLifecycle(initialValue = emptyList())
        } else {
            remember { mutableStateOf(emptyList()) }
        }
        val supportNotifications by if (isAccountSurfaceActive) {
            supportRepo.observeUserSupportNotifications(supportUserId).collectAsStateWithLifecycle(initialValue = emptyList())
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
    firebaseUser: FirebaseUser? = null,
    snackbarHostState: SnackbarHostState,
    incomingDeepLink: String? = null,
    onRefreshProfile: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firestoreRepo = remember { GuddiFirestoreRepository(context) }
    val supportRepo = remember { com.example.support.SupportRepository(context) }
    val downloadManager = remember { GuddiDownloadManager.getInstance(context) }
    val notificationRepo = remember { NotificationRepository(context) }
    val bhootAudioRepo = remember { com.example.audio.BhootAudioRepository(context) }
    val bhootPlayerManager = remember { com.example.audio.BhootAudioPlayerManager.getInstance(context) }
    val sportsRepo = remember { com.example.sports.SportsRepository(context) }
    val platformSyncManager = remember { PlatformSyncManager(context) }
    val platformSettings by platformSyncManager.platformSettings.collectAsStateWithLifecycle()
    val managedAdNetworks by platformSyncManager.adNetworks.collectAsStateWithLifecycle()

    DisposableEffect(platformSyncManager) {
        platformSyncManager.start()
        onDispose { platformSyncManager.stop() }
    }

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
    var showAdminPanel by remember { mutableStateOf(false) }
    var showAdminPasswordDialog by remember { mutableStateOf(false) }
    var isAdminPreviewMode by remember { mutableStateOf(false) }
    var adminLoginNotice by remember { mutableStateOf<String?>(null) }
    var showProfileModal by remember { mutableStateOf(false) }
    var showLibraryModal by remember { mutableStateOf(false) }
    var devicesSettingsModalTab by remember { mutableStateOf<Int?>(null) }
    var supportLegalModalTab by remember { mutableStateOf<Int?>(null) }
    var showNotificationsModal by remember { mutableStateOf(false) }
    var showBhootAudioHub by remember { mutableStateOf(false) }
    var showSportsZoneHub by remember { mutableStateOf(false) }
    var sportsHubInitialSport by remember { mutableStateOf(com.example.sports.SportCategory.FOOTBALL) }
    var sportsHubInitialTab by remember { mutableStateOf(com.example.sports.SportsSubTab.LIVE) }
    var activeSportsPlayerTitle by remember { mutableStateOf<String?>(null) }
    var activeSportsPlayerBadge by remember { mutableStateOf("LIVE") }
    var activeSportsPlayerPoster by remember { mutableStateOf("") }
    var activeSportsPlayerContentId by remember { mutableStateOf("") }
    var activeSportsPlayerServers by remember { mutableStateOf<List<com.example.sports.SportsStreamServer>>(emptyList()) }
    var pendingPreWatchPlayback by remember { mutableStateOf<PendingPreWatchPlayback?>(null) }
    var pendingDownloadRequest by remember { mutableStateOf<PendingDownloadRequest?>(null) }

    val adminRepo = remember { com.example.admin.AdminRepository(context) }
    val currentEmail = userProfile?.email ?: firebaseUser?.email ?: ""
    val supportGuestId = remember(context) { com.example.support.SupportClientIdStore(context).getOrCreateClientId() }
    val supportUserId = firebaseUser?.uid ?: supportGuestId

    var isVerifiedAdminUser by remember {
        mutableStateOf(
            AdminAuthClient.currentSession?.let { !it.isExpired() } == true
        )
    }
    var isVerifyingAdminAccess by remember { mutableStateOf(false) }
    LaunchedEffect(firebaseUser?.uid) {
        val activeSession = AdminAuthClient.currentSession
        if (firebaseUser == null || activeSession == null || activeSession.isExpired()) {
            if (activeSession?.isExpired() == true) {
                AdminAuthClient.clearSession()
            }
            isVerifiedAdminUser = false
            isVerifyingAdminAccess = false
        } else {
            isVerifyingAdminAccess = true
            val backendValid = AdminAuthClient.verifySession(activeSession.sessionToken)
            val ruleAuthorized = if (backendValid is AdminAuthResult.Success && backendValid.data) {
                adminRepo.verifyAdminAccess()
            } else {
                false
            }
            isVerifiedAdminUser = ruleAuthorized
            isVerifyingAdminAccess = false
        }
    }

    val isCurrentUserAdmin = isVerifiedAdminUser

    // Periodically validate expiring admin session & detect password changes from Web.
    LaunchedEffect(showAdminPanel, isCurrentUserAdmin) {
        while (showAdminPanel && isCurrentUserAdmin) {
            val session = AdminAuthClient.currentSession
            if (session == null || session.isExpired()) {
                AdminAuthClient.clearSession()
                runCatching { FirebaseAuth.getInstance().signOut() }
                isVerifiedAdminUser = false
                showAdminPanel = false
                adminLoginNotice = "Your admin session expired. Please enter your password to continue."
                showAdminPasswordDialog = true
                break
            }
            delay(60_000L)
            val check = AdminAuthClient.verifySession(session.sessionToken)
            if (check is AdminAuthResult.Failure && check.httpCode == 401) {
                AdminAuthClient.clearSession()
                runCatching { FirebaseAuth.getInstance().signOut() }
                isVerifiedAdminUser = false
                showAdminPanel = false
                adminLoginNotice = check.message.ifBlank { "Admin session ended. Please sign in again." }
                showAdminPasswordDialog = true
                break
            }
        }
    }

    LaunchedEffect(isCurrentUserAdmin, isAdminPreviewMode, isVerifyingAdminAccess, showAdminPanel) {
        if (!isVerifyingAdminAccess && !isCurrentUserAdmin && !isAdminPreviewMode && showAdminPanel) {
            showAdminPanel = false
        }
    }

    LaunchedEffect(firebaseUser?.uid) {
        if (firebaseUser == null) {
            showAdminPanel = false
        }
    }

    val isAccountSurfaceActive = currentTab == NavigationTab.MY_GUDDI ||
        showProfileModal ||
        showLibraryModal ||
        devicesSettingsModalTab != null ||
        supportLegalModalTab != null ||
        showNotificationsModal

    // Public catalog observers (safe for unauthenticated guest browsing)
    val publishedContent by firestoreRepo.observePublishedContent()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val firestoreGenres by firestoreRepo.observeGenres()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val firestoreLanguages by firestoreRepo.observeLanguages()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val bhootStories by bhootAudioRepo.observePublishedStories()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val bhootArtists by bhootAudioRepo.observeArtists()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val audioPlaybackState by bhootPlayerManager.state.collectAsStateWithLifecycle()
    val sportsMatches by sportsRepo.observeVisibleMatches()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val sportsHighlights by sportsRepo.observeVisibleHighlights()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    // Support config attaches for public community channels & Help/Support modal
    val supportSettings by if (currentTab == NavigationTab.HOME || currentTab == NavigationTab.MY_GUDDI || supportLegalModalTab != null) {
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

    // UID-scoped personal observers + login-free support observer
    val authData = rememberAuthenticatedUserData(
        userId = userId,
        supportUserId = supportUserId,
        isAccountSurfaceActive = isAccountSurfaceActive,
        firestoreRepo = firestoreRepo,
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
            showAdminPanel = false
            showProfileModal = false
            showLibraryModal = false
            devicesSettingsModalTab = null
            supportLegalModalTab = null
            showNotificationsModal = false
            pendingPreWatchPlayback = null
        }
    }

    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun startOnlinePlaybackNow(playback: PendingPreWatchPlayback) {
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

        // Always enforce Mandatory 2-Ad pre-playback flow for every Movie/Episode request (no daily unlock)
        platformSyncManager.trackEvent(
            eventType = if (episode != null) "EPISODE_VIEW" else if (item.contentTypeTag.equals("SERIES", true)) "SERIES_VIEW" else "MOVIE_VIEW",
            contentId = item.id,
            contentTitle = titleText,
            categoryName = item.genres.firstOrNull().orEmpty()
        )
        pendingPreWatchPlayback = playback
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
                    platformSyncManager.trackEvent(
                        eventType = "DOWNLOAD_COMPLETED",
                        contentId = item.id,
                        contentTitle = item.title,
                        categoryName = item.genres.firstOrNull().orEmpty()
                    )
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
        val path = entity.localFilePath.trim()
        val resolvedPlaybackTarget: String? = when {
            VideoPlayerUrlValidator.isSafeMediaStoreUri(path) -> {
                val exists = runCatching {
                    context.contentResolver.openAssetFileDescriptor(android.net.Uri.parse(path), "r")?.use {
                        it.length > 0L || it.parcelFileDescriptor.statSize > 0L
                    } ?: false
                }.getOrDefault(false)
                if (exists) path else null
            }
            else -> {
                val file = File(path)
                val allowedRoots = listOfNotNull(
                    File(context.filesDir, "guddi_downloads"),
                    context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                )
                if (allowedRoots.any { root -> VideoPlayerUrlValidator.isSafeOfflineFile(file, root) }) {
                    file.canonicalPath
                } else {
                    null
                }
            }
        }
        if (resolvedPlaybackTarget == null) {
            scope.launch {
                snackbarHostState.showSnackbar("Offline video file not found in Phone Storage. Please retry the download.")
            }
            return
        }
        val intent = VideoPlayerActivity.createIntent(
            context = context,
            contentId = entity.contentId,
            title = if (entity.subtitle.isNotBlank()) "${entity.title} • ${entity.subtitle}" else entity.title,
            videoUrl = resolvedPlaybackTarget,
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
        showAdminPanel ||
        showProfileModal ||
        showLibraryModal ||
        devicesSettingsModalTab != null ||
        supportLegalModalTab != null ||
        showBrandHubModal ||
        showCastDialog ||
        showNotificationsModal ||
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
            showAdminPanel -> showAdminPanel = false
            showProfileModal -> showProfileModal = false
            showLibraryModal -> showLibraryModal = false
            devicesSettingsModalTab != null -> devicesSettingsModalTab = null
            supportLegalModalTab != null -> supportLegalModalTab = null
            showBrandHubModal -> showBrandHubModal = false
            showCastDialog -> showCastDialog = false
            showNotificationsModal -> showNotificationsModal = false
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

    val openAdminPanel: () -> Unit = {
        isAdminPreviewMode = true
        showAdminPanel = true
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
            Column(modifier = Modifier.fillMaxWidth()) {
                com.example.audio.BhootAudioMiniPlayer(
                    state = audioPlaybackState,
                    onTogglePlayPause = bhootPlayerManager::togglePlayPause,
                    onSkipNext = { bhootPlayerManager.skipNext(autoAdvance = false) },
                    onOpenHub = { showBhootAudioHub = true },
                    onClose = bhootPlayerManager::stop
                )
                GuddiBottomNavigation(
                    selectedTab = currentTab,
                    onTabSelected = { newTab ->
                        currentTab = newTab
                    }
                )
            }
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
                            onTelegramChannelClick = {
                                com.example.profile.TelegramCommunityHelper.openOfficialTelegramUrl(
                                    context = context,
                                    url = com.example.profile.TelegramCommunityHelper.OFFICIAL_CHANNEL_URL,
                                    onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            },
                            onTelegramCommunityClick = {
                                com.example.profile.TelegramCommunityHelper.openOfficialTelegramUrl(
                                    context = context,
                                    url = com.example.profile.TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL,
                                    onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            },
                            watchlist = authData.watchlist,
                            publishedContent = publishedContent,
                            firestoreGenres = firestoreGenres,
                            firestoreLanguages = firestoreLanguages,
                            continueWatchingMap = authData.continueWatchingMap,
                            adSettings = authData.adSettings,
                            adEligibility = authData.adEligibility,
                            bhootStories = bhootStories,
                            bhootArtists = bhootArtists,
                            audioPlaybackState = audioPlaybackState,
                            onPlayBhootStory = { story ->
                                platformSyncManager.trackEvent(
                                    eventType = "AUDIO_PLAY",
                                    contentId = story.storyId,
                                    contentTitle = story.title,
                                    categoryName = "Bhoot Audio"
                                )
                                bhootPlayerManager.play(story, bhootStories)
                            },
                            onOpenBhootHub = { showBhootAudioHub = true },
                            sportsMatches = sportsMatches,
                            sportsHighlights = sportsHighlights,
                            onOpenSportsHub = { sport, tab ->
                                sportsHubInitialSport = sport
                                sportsHubInitialTab = tab
                                showSportsZoneHub = true
                            },
                            onWatchSportsLive = { match ->
                                val servers = com.example.sports.SportsHelper.getOrderedActiveServers(match)
                                if (servers.isNotEmpty()) {
                                    activeSportsPlayerTitle = "${match.matchTitle} (LIVE)"
                                    activeSportsPlayerBadge = "LIVE"
                                    activeSportsPlayerPoster = match.matchBannerUrl.ifBlank { match.teamALogoUrl.ifBlank { match.teamBLogoUrl } }
                                    activeSportsPlayerContentId = "sports_live_${match.matchId}"
                                    activeSportsPlayerServers = servers
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("No authorized live stream source linked for this match yet.")
                                    }
                                }
                            },
                            onOpenAdminPanel = openAdminPanel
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
                            onOpenDevicesTab = { tabIdx -> devicesSettingsModalTab = tabIdx },
                            onOpenSupportTab = { tabIdx -> supportLegalModalTab = tabIdx },
                            onOpenNotifications = { showNotificationsModal = true },
                            unreadNotificationsCount = unreadNotificationsCount,
                            isAdmin = isCurrentUserAdmin,
                            onOpenBrandHub = { showBrandHubModal = true },
                            onOpenAdminPanel = openAdminPanel,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (showBhootAudioHub) {
        com.example.audio.BhootAudioHubModal(
            stories = bhootStories,
            artists = bhootArtists,
            playbackState = audioPlaybackState,
            onPlayStory = { story, queue ->
                platformSyncManager.trackEvent(
                    eventType = "AUDIO_PLAY",
                    contentId = story.storyId,
                    contentTitle = story.title,
                    categoryName = "Bhoot Audio"
                )
                bhootPlayerManager.play(story, queue)
            },
            onTogglePlayPause = bhootPlayerManager::togglePlayPause,
            onSeekTo = bhootPlayerManager::seekTo,
            onSeekBy = bhootPlayerManager::seekBy,
            onSkipNext = { bhootPlayerManager.skipNext(autoAdvance = false) },
            onSkipPrevious = bhootPlayerManager::skipPrevious,
            onDismiss = { showBhootAudioHub = false }
        )
    }

    if (showSportsZoneHub) {
        com.example.sports.SportsZoneHubModal(
            matches = sportsMatches,
            highlights = sportsHighlights,
            initialSport = sportsHubInitialSport,
            initialSubTab = sportsHubInitialTab,
            onWatchLive = { match ->
                val servers = com.example.sports.SportsHelper.getOrderedActiveServers(match)
                if (servers.isNotEmpty()) {
                    activeSportsPlayerTitle = "${match.matchTitle} (LIVE)"
                    activeSportsPlayerBadge = "LIVE"
                    activeSportsPlayerPoster = match.matchBannerUrl.ifBlank { match.teamALogoUrl.ifBlank { match.teamBLogoUrl } }
                    activeSportsPlayerContentId = "sports_live_${match.matchId}"
                    activeSportsPlayerServers = servers
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar("No authorized live stream source linked for this match yet.")
                    }
                }
            },
            onWatchHighlight = { hl ->
                val srv = com.example.sports.SportsHelper.getHighlightServer(hl)
                if (srv != null) {
                    activeSportsPlayerTitle = hl.title
                    activeSportsPlayerBadge = "HIGHLIGHT"
                    activeSportsPlayerPoster = hl.thumbnailUrl
                    activeSportsPlayerContentId = "sports_hl_${hl.highlightId}"
                    activeSportsPlayerServers = listOf(srv)
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar("Authorized highlight video link is unavailable.")
                    }
                }
            },
            onDismiss = { showSportsZoneHub = false }
        )
    }

    activeSportsPlayerTitle?.let { playerTitle ->
        com.example.sports.SportsPlayerModal(
            title = playerTitle,
            badgeText = activeSportsPlayerBadge,
            posterUrl = activeSportsPlayerPoster,
            contentId = activeSportsPlayerContentId,
            servers = activeSportsPlayerServers,
            onDismiss = { activeSportsPlayerTitle = null }
        )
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
                platformSyncManager.trackEvent(
                    eventType = "DOWNLOAD_CLICK",
                    contentId = item.id,
                    contentTitle = if (ep != null) "${item.title} • E${ep.episodeNumber}" else item.title,
                    categoryName = item.genres.firstOrNull().orEmpty()
                )
                val dlAds = platformSettings.downloadAdCount.coerceIn(0, 5)
                if (dlAds > 0) {
                    pendingDownloadRequest = PendingDownloadRequest(
                        activeUid = userId ?: "guest_viewer",
                        item = item,
                        episode = ep,
                        quality = quality
                    )
                } else {
                    enqueueDownloadForUser(userId ?: "guest_viewer", item, ep, quality)
                }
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
        val resolvedContact = userProfile?.email?.ifBlank { userProfile.phoneNumber } ?: ""
        HelpSupportAndLegalModal(
            initialTab = initialSupportTab,
            userId = supportUserId,
            userDisplayName = userProfile?.displayName?.ifBlank { "GUDDI Viewer" } ?: "GUDDI Viewer",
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

    if (showAdminPasswordDialog) {
        AdminPasswordLoginDialog(
            initialNotice = adminLoginNotice,
            onAuthenticated = { session ->
                scope.launch {
                    isVerifyingAdminAccess = true
                    runCatching {
                        FirebaseAuth.getInstance()
                            .signInWithCustomToken(session.firebaseCustomToken)
                            .await()
                    }.onSuccess {
                        adminLoginNotice = null
                        showAdminPasswordDialog = false
                        isVerifiedAdminUser = true
                        isVerifyingAdminAccess = false
                        showAdminPanel = true
                        snackbarHostState.showSnackbar(
                            if (session.requiresPasswordChange) {
                                "Admin unlocked. Please change the initial password in Security."
                            } else {
                                "Owner Admin Panel unlocked."
                            }
                        )
                    }.onFailure { err ->
                        AdminAuthClient.clearSession()
                        isVerifiedAdminUser = false
                        isVerifyingAdminAccess = false
                        adminLoginNotice = null
                        snackbarHostState.showSnackbar(
                            "Could not establish secure admin session: ${err.localizedMessage ?: "Unknown error"}"
                        )
                    }
                }
            },
            onOpenReadOnlyPreview = {
                adminLoginNotice = null
                showAdminPasswordDialog = false
                isAdminPreviewMode = true
                showAdminPanel = true
            },
            onDismiss = {
                showAdminPasswordDialog = false
                adminLoginNotice = null
            }
        )
    }

    if (showAdminPanel && (isCurrentUserAdmin || isAdminPreviewMode)) {
        when {
            isCurrentUserAdmin || isAdminPreviewMode -> {
                val previewOnly = isAdminPreviewMode && !isCurrentUserAdmin
                AdminPanelScreen(
                    currentUserId = userId ?: "preview_guest",
                    isReadOnlyPreview = previewOnly,
                    onClose = {
                        showAdminPanel = false
                        isAdminPreviewMode = false
                    },
                    onExitAdmin = {
                        if (previewOnly) {
                            showAdminPanel = false
                            isAdminPreviewMode = false
                            scope.launch {
                                snackbarHostState.showSnackbar("Exited Read-Only Admin Preview.")
                            }
                        } else {
                            val token = AdminAuthClient.currentSession?.sessionToken
                            scope.launch {
                                AdminAuthClient.logout(token)
                                runCatching { FirebaseAuth.getInstance().signOut() }
                                isVerifiedAdminUser = false
                                isVerifyingAdminAccess = false
                                isAdminPreviewMode = false
                                showAdminPanel = false
                                snackbarHostState.showSnackbar("Exited Owner Admin session.")
                            }
                        }
                    },
                    onPasswordChanged = { message ->
                        scope.launch {
                            runCatching { FirebaseAuth.getInstance().signOut() }
                            isVerifiedAdminUser = false
                            isVerifyingAdminAccess = false
                            isAdminPreviewMode = false
                            showAdminPanel = false
                            adminLoginNotice = message
                            showAdminPasswordDialog = true
                        }
                    }
                )
            }
            isVerifyingAdminAccess -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(GuddiBlack),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = GuddiRedPrimary)
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(GuddiBlack)
                )
            }
        }
    }

    pendingPreWatchPlayback?.let { pending ->
        val androidCandidates = remember(managedAdNetworks) { platformSyncManager.activeAdCandidatesForAndroid() }
        MandatoryAdFlowModal(
            purpose = MandatoryAdFlowPurpose.VIDEO_PLAYBACK,
            requiredAdCount = 2,
            contentTitle = pending.titleText,
            activeNetworks = androidCandidates,
            onAdImpression = { net ->
                androidCandidates.firstOrNull { it.name == net }?.networkId?.let { platformSyncManager.recordAdNetworkShown(it) }
                platformSyncManager.trackEvent(eventType = "AD_IMPRESSION", contentTitle = "PLAYBACK: $net")
            },
            onAdClick = { net ->
                platformSyncManager.trackEvent(eventType = "AD_CLICK", contentTitle = "PLAYBACK: $net")
            },
            onAdCompleted = { step, net ->
                platformSyncManager.trackEvent(eventType = "AD_COMPLETION", contentTitle = "PLAYBACK_STEP_$step: $net")
            },
            onAllAdsCompleted = {
                pendingPreWatchPlayback = null
                startOnlinePlaybackNow(pending)
            },
            onDismiss = { pendingPreWatchPlayback = null }
        )
    }

    pendingDownloadRequest?.let { pendingDl ->
        val androidCandidates = remember(managedAdNetworks) { platformSyncManager.activeAdCandidatesForAndroid() }
        MandatoryAdFlowModal(
            purpose = MandatoryAdFlowPurpose.DOWNLOAD,
            requiredAdCount = platformSettings.downloadAdCount.coerceIn(0, 5),
            contentTitle = pendingDl.item.title,
            activeNetworks = androidCandidates,
            onAdImpression = { net ->
                androidCandidates.firstOrNull { it.name == net }?.networkId?.let { platformSyncManager.recordAdNetworkShown(it) }
                platformSyncManager.trackEvent(eventType = "AD_IMPRESSION", contentTitle = "DOWNLOAD: $net")
            },
            onAdClick = { net ->
                platformSyncManager.trackEvent(eventType = "AD_CLICK", contentTitle = "DOWNLOAD: $net")
            },
            onAdCompleted = { step, net ->
                platformSyncManager.trackEvent(eventType = "AD_COMPLETION", contentTitle = "DOWNLOAD_STEP_$step: $net")
            },
            onAllAdsCompleted = {
                pendingDownloadRequest = null
                enqueueDownloadForUser(pendingDl.activeUid, pendingDl.item, pendingDl.episode, pendingDl.quality)
            },
            onDismiss = { pendingDownloadRequest = null }
        )
    }

    if (platformSettings.maintenanceMode && !showAdminPanel && !showAdminPasswordDialog) {
        Surface(
            color = Color(0xEE111111),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp)
                .clip(RoundedCornerShape(12.dp))
                .testTag("maintenance_mode_banner")
        ) {
            Text(
                text = "Maintenance Mode is active — ${platformSettings.platformName} is undergoing updates. Some streams may be temporarily unavailable.",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = Color(0xFFFFB300),
                modifier = Modifier.padding(12.dp)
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

private data class PendingDownloadRequest(
    val activeUid: String,
    val item: MediaItem,
    val episode: EpisodeItem?,
    val quality: String
)

