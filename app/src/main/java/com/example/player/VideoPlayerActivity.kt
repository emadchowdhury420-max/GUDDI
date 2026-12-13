package com.example.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.GuddiFirestoreRepository
import com.example.downloads.GuddiDownloadManager
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedLight
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.GuddiTheme
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

class VideoPlayerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialConfig = PlayerLaunchConfig(
            contentId = intent.getStringExtra(EXTRA_CONTENT_ID) ?: "",
            episodeId = intent.getStringExtra(EXTRA_EPISODE_ID),
            downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID),
            title = intent.getStringExtra(EXTRA_TITLE) ?: "GUDDI Stream",
            posterUrl = intent.getStringExtra(EXTRA_POSTER_URL) ?: "",
            videoUrl = intent.getStringExtra(EXTRA_VIDEO_URL) ?: "",
            isOffline = intent.getBooleanExtra(EXTRA_IS_OFFLINE, false),
            isAdFree = intent.getBooleanExtra(EXTRA_IS_AD_FREE, false),
            resumePositionMs = intent.getLongExtra(EXTRA_RESUME_MS, 0L),
            nextEpisodeId = intent.getStringExtra(EXTRA_NEXT_EPISODE_ID),
            nextEpisodeTitle = intent.getStringExtra(EXTRA_NEXT_EPISODE_TITLE),
            nextEpisodeUrl = intent.getStringExtra(EXTRA_NEXT_EPISODE_URL)
        )

        setContent {
            GuddiTheme {
                VideoPlayerScreen(
                    initialConfig = initialConfig,
                    onBack = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_CONTENT_ID = "EXTRA_CONTENT_ID"
        const val EXTRA_EPISODE_ID = "EXTRA_EPISODE_ID"
        const val EXTRA_DOWNLOAD_ID = "EXTRA_DOWNLOAD_ID"
        const val EXTRA_TITLE = "EXTRA_TITLE"
        const val EXTRA_POSTER_URL = "EXTRA_POSTER_URL"
        const val EXTRA_VIDEO_URL = "EXTRA_VIDEO_URL"
        const val EXTRA_IS_OFFLINE = "EXTRA_IS_OFFLINE"
        const val EXTRA_IS_AD_FREE = "EXTRA_IS_AD_FREE"
        const val EXTRA_RESUME_MS = "EXTRA_RESUME_MS"
        const val EXTRA_NEXT_EPISODE_ID = "EXTRA_NEXT_EPISODE_ID"
        const val EXTRA_NEXT_EPISODE_TITLE = "EXTRA_NEXT_EPISODE_TITLE"
        const val EXTRA_NEXT_EPISODE_URL = "EXTRA_NEXT_EPISODE_URL"

        fun createIntent(
            context: Context,
            contentId: String,
            title: String,
            videoUrl: String,
            posterUrl: String = "",
            episodeId: String? = null,
            downloadId: String? = null,
            isOffline: Boolean = false,
            isAdFree: Boolean = false,
            resumePositionMs: Long = 0L,
            nextEpisodeId: String? = null,
            nextEpisodeTitle: String? = null,
            nextEpisodeUrl: String? = null
        ): Intent {
            return Intent(context, VideoPlayerActivity::class.java).apply {
                putExtra(EXTRA_CONTENT_ID, contentId)
                putExtra(EXTRA_EPISODE_ID, episodeId)
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_POSTER_URL, posterUrl)
                putExtra(EXTRA_VIDEO_URL, videoUrl)
                putExtra(EXTRA_IS_OFFLINE, isOffline)
                putExtra(EXTRA_IS_AD_FREE, isAdFree)
                putExtra(EXTRA_RESUME_MS, resumePositionMs)
                putExtra(EXTRA_NEXT_EPISODE_ID, nextEpisodeId)
                putExtra(EXTRA_NEXT_EPISODE_TITLE, nextEpisodeTitle)
                putExtra(EXTRA_NEXT_EPISODE_URL, nextEpisodeUrl)
            }
        }
    }
}

data class PlayerLaunchConfig(
    val contentId: String,
    val episodeId: String?,
    val downloadId: String?,
    val title: String,
    val posterUrl: String,
    val videoUrl: String,
    val isOffline: Boolean,
    val isAdFree: Boolean,
    val resumePositionMs: Long,
    val nextEpisodeId: String? = null,
    val nextEpisodeTitle: String? = null,
    val nextEpisodeUrl: String? = null
)

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    initialConfig: PlayerLaunchConfig,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val persistScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val firestoreRepo = remember { GuddiFirestoreRepository(context) }
    val downloadManager = remember { GuddiDownloadManager.getInstance(context) }

    var activeConfig by remember { mutableStateOf(initialConfig) }

    val resolvedUri: Uri? = remember(activeConfig.videoUrl, activeConfig.isOffline) {
        val raw = activeConfig.videoUrl.trim()
        when {
            raw.isBlank() -> null
            activeConfig.isOffline -> {
                if (VideoPlayerUrlValidator.isSafeMediaStoreUri(raw)) {
                    Uri.parse(raw)
                } else if (raw.startsWith("/")) {
                    val candidate = File(raw)
                    val allowedRoots = listOfNotNull(
                        File(context.filesDir, "guddi_downloads"),
                        context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                    )
                    if (allowedRoots.any { root -> VideoPlayerUrlValidator.isSafeOfflineFile(candidate, root) }) {
                        Uri.fromFile(candidate.canonicalFile)
                    } else {
                        null
                    }
                } else {
                    null
                }
            }
            VideoPlayerUrlValidator.isValidRemoteStreamUrl(raw) -> Uri.parse(raw)
            else -> null
        }
    }

    if (resolvedUri == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GuddiBlack)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "STREAM UNAVAILABLE",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 26.sp,
                    color = GuddiRedPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (activeConfig.isOffline) {
                        "The downloaded video file is missing from device storage. Please retry the download."
                    } else {
                        "No valid streaming URL has been assigned to '${activeConfig.title}' yet. Assign a stream URL in Admin CMS."
                    },
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("GO BACK", fontFamily = BebasNeueFontFamily, fontSize = 16.sp)
                }
            }
        }
        return
    }

    val trackSelector = remember { DefaultTrackSelector(context) }
    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosMs by remember { mutableLongStateOf(0L) }

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var volumeLevel by remember { mutableFloatStateOf(1f) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var selectedQualityLabel by remember { mutableStateOf("Auto") }
    var selectedAudioLabel by remember { mutableStateOf("Default") }
    var selectedSubtitleLabel by remember { mutableStateOf("Off") }
    var showAdNotice by remember { mutableStateOf(!activeConfig.isAdFree && !activeConfig.isOffline) }

    var showQualityDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showVolumeBar by remember { mutableStateOf(false) }
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }

    // Load media & restore saved resume position
    LaunchedEffect(activeConfig.videoUrl) {
        playbackError = null
        isBuffering = true
        val startMs = if (activeConfig.resumePositionMs > 0L) {
            activeConfig.resumePositionMs
        } else if (!activeConfig.isOffline && activeConfig.contentId.isNotBlank()) {
            firestoreRepo.getResumePositionMs(activeConfig.contentId)
        } else {
            0L
        }

        val mediaItem = MediaItem.fromUri(resolvedUri)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        if (startMs > 2_000L) {
            exoPlayer.seekTo(startMs)
        }
        exoPlayer.playWhenReady = true
    }

    // Pause ExoPlayer automatically when app enters background (ON_STOP)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && exoPlayer.isPlaying) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    // Close open dialogs or exit fullscreen on back press before leaving player
    BackHandler(enabled = true) {
        when {
            showQualityDialog -> showQualityDialog = false
            showSpeedDialog -> showSpeedDialog = false
            showSubtitleDialog -> showSubtitleDialog = false
            showAudioDialog -> showAudioDialog = false
            showVolumeBar -> showVolumeBar = false
            isFullscreen -> isFullscreen = false
            else -> onBack()
        }
    }

    // Player listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = error.localizedMessage ?: "Playback failed. Check stream URL or internet connection."
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            val lastPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val totalDur = exoPlayer.duration.coerceAtLeast(0L)
            val cfg = activeConfig
            exoPlayer.removeListener(listener)
            exoPlayer.release()

            // Restore portrait/system bars when leaving player
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }

            if (lastPos > 1_000L) {
                persistScope.launch {
                    val dlId = cfg.downloadId
                    if (cfg.isOffline && !dlId.isNullOrBlank()) {
                        downloadManager.saveOfflineResumePosition(dlId, lastPos)
                    } else if (!cfg.isOffline && cfg.contentId.isNotBlank()) {
                        firestoreRepo.savePlaybackProgress(
                            contentId = cfg.contentId,
                            episodeId = cfg.episodeId,
                            title = cfg.title,
                            posterUrl = cfg.posterUrl,
                            positionMs = lastPos,
                            durationMs = totalDur
                        )
                    }
                }
            }
        }
    }

    // Poll progress & periodically checkpoint watch history
    LaunchedEffect(exoPlayer, activeConfig.contentId) {
        var tickCounter = 0
        while (true) {
            if (!isScrubbing) {
                currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            tickCounter++
            if (tickCounter % 10 == 0 && exoPlayer.isPlaying && currentPosMs > 2_000L) {
                val dlId = activeConfig.downloadId
                if (activeConfig.isOffline && !dlId.isNullOrBlank()) {
                    downloadManager.saveOfflineResumePosition(dlId, currentPosMs)
                } else if (!activeConfig.isOffline && activeConfig.contentId.isNotBlank()) {
                    firestoreRepo.savePlaybackProgress(
                        contentId = activeConfig.contentId,
                        episodeId = activeConfig.episodeId,
                        title = activeConfig.title,
                        posterUrl = activeConfig.posterUrl,
                        positionMs = currentPosMs,
                        durationMs = durationMs
                    )
                }
            }
            delay(500L)
        }
    }

    // Auto-hide controls while playing
    LaunchedEffect(showControls, isPlaying, isLocked) {
        if (showControls && isPlaying && !isLocked) {
            delay(4000L)
            showControls = false
            showVolumeBar = false
        }
    }

    // Toggle orientation & immersive system UI on fullscreen
    LaunchedEffect(isFullscreen) {
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                showControls = !showControls
            }
            .testTag("video_player_root")
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering Indicator
        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = GuddiRedPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Playback Error Overlay
        if (playbackError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GuddiSurface.copy(alpha = 0.94f))
                    .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PLAYBACK INTERRUPTED",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 22.sp,
                    color = GuddiRedPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = playbackError ?: "Unable to stream video.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = onBack) {
                        Text("Back", color = GuddiTextMuted, fontFamily = OutfitFontFamily)
                    }
                    Button(
                        onClick = {
                            playbackError = null
                            isBuffering = true
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                    ) {
                        Text("Retry", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Screen Lock Floating Pill when locked
        if (isLocked && showControls) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(GuddiSurface.copy(alpha = 0.9f))
                    .border(1.dp, GuddiRedPrimary, RoundedCornerShape(24.dp))
                    .clickable {
                        isLocked = false
                        showControls = true
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Unlock Screen",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Screen Locked • Tap to Unlock",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = Color.White
                )
            }
        }

        // Full OTT Overlay Controls (hidden when screen locked)
        AnimatedVisibility(
            visible = showControls && !isLocked && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                GuddiBlack.copy(alpha = 0.85f),
                                Color.Transparent,
                                GuddiBlack.copy(alpha = 0.90f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar: Back, Title, Badges, Screen Lock, Fullscreen
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GuddiBlack.copy(alpha = 0.55f))
                            .testTag("player_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeConfig.title,
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.guddi_logo_mark),
                                contentDescription = "GUDDI",
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = buildString {
                                    append(if (activeConfig.isOffline) "OFFLINE" else "STREAM")
                                    append(" • $selectedQualityLabel")
                                    if (activeConfig.isAdFree) append(" • AD-FREE")
                                },
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiRedPrimary
                            )
                        }
                    }

                    // Screen Lock button
                    IconButton(
                        onClick = { isLocked = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = "Lock Screen",
                            tint = Color.White
                        )
                    }

                    // Fullscreen toggle
                    IconButton(
                        onClick = { isFullscreen = !isFullscreen },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = "Toggle Fullscreen",
                            tint = Color.White
                        )
                    }
                }

                // Center Playback Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val newPos = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(newPos)
                            currentPosMs = newPos
                        },
                        modifier = Modifier.size(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(GuddiRedGradient)
                            .clickable {
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                } else {
                                    if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                        exoPlayer.seekTo(0L)
                                    }
                                    exoPlayer.play()
                                }
                            }
                            .testTag("player_play_pause_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                            val target = if (maxDur > 0L) {
                                (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                            } else {
                                exoPlayer.currentPosition + 10_000L
                            }
                            exoPlayer.seekTo(target)
                            currentPosMs = target
                        },
                        modifier = Modifier.size(54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // Bottom Timeline + Action Chips
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Subtle Free-tier Ad notice (only when !isAdFree && !isOffline; never blocks playback)
                    if (showAdNotice) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GuddiSurfaceVariant.copy(alpha = 0.85f))
                                .border(0.5.dp, GuddiBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Free Ad-Supported Stream • All titles unlocked for everyone.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                color = GuddiTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "HIDE",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 12.sp,
                                color = GuddiRedPrimary,
                                modifier = Modifier
                                    .clickable { showAdNotice = false }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Volume slider popover
                    if (showVolumeBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurface.copy(alpha = 0.9f))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    exoPlayer.volume = if (isMuted) 0f else volumeLevel
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMuted || volumeLevel == 0f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Slider(
                                value = if (isMuted) 0f else volumeLevel,
                                onValueChange = { vol ->
                                    volumeLevel = vol
                                    isMuted = vol == 0f
                                    exoPlayer.volume = vol
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = GuddiRedPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val displayedPos = if (isScrubbing) scrubPosMs else currentPosMs
                    val maxSlider = durationMs.coerceAtLeast(1L).toFloat()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(displayedPos),
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                        Text(
                            text = formatDurationMs(durationMs),
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextMuted
                        )
                    }

                    Slider(
                        value = displayedPos.toFloat().coerceIn(0f, maxSlider),
                        onValueChange = { newVal ->
                            isScrubbing = true
                            scrubPosMs = newVal.toLong()
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(scrubPosMs)
                            currentPosMs = scrubPosMs
                            isScrubbing = false
                        },
                        valueRange = 0f..maxSlider,
                        colors = SliderDefaults.colors(
                            thumbColor = GuddiRedLight,
                            activeTrackColor = GuddiRedPrimary,
                            inactiveTrackColor = Color(0xFF2D2D3C)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Bottom Control Bar: Volume, Speed, Quality, Audio, Subtitles, Next Episode
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerControlPill(
                                icon = if (isMuted || volumeLevel == 0f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                label = "Volume",
                                onClick = { showVolumeBar = !showVolumeBar }
                            )
                            PlayerControlPill(
                                icon = Icons.Default.Speed,
                                label = "${playbackSpeed}x",
                                onClick = { showSpeedDialog = true }
                            )
                            PlayerControlPill(
                                icon = Icons.Default.HighQuality,
                                label = selectedQualityLabel,
                                onClick = { showQualityDialog = true }
                            )
                            PlayerControlPill(
                                icon = Icons.Default.Audiotrack,
                                label = "Audio",
                                onClick = { showAudioDialog = true }
                            )
                            PlayerControlPill(
                                icon = Icons.Default.ClosedCaption,
                                label = "CC",
                                onClick = { showSubtitleDialog = true }
                            )
                        }

                        activeConfig.nextEpisodeUrl?.takeIf { it.isNotBlank() }?.let { nextUrl ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GuddiRedPrimary)
                                    .clickable {
                                        activeConfig = activeConfig.copy(
                                            episodeId = activeConfig.nextEpisodeId,
                                            title = activeConfig.nextEpisodeTitle ?: "Next Episode",
                                            videoUrl = nextUrl,
                                            resumePositionMs = 0L,
                                            nextEpisodeId = null,
                                            nextEpisodeTitle = null,
                                            nextEpisodeUrl = null
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "Next Episode",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Next Ep",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Speed Selection Dialog
    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        PlayerOptionDialog(
            title = "PLAYBACK SPEED",
            options = speeds.map { "${it}x" },
            selectedIndex = speeds.indexOfFirst { it == playbackSpeed }.coerceAtLeast(2),
            onSelect = { index ->
                playbackSpeed = speeds[index]
                exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
                showSpeedDialog = false
            },
            onDismiss = { showSpeedDialog = false }
        )
    }

    // Video Quality Selection Dialog (uses TrackSelectionParameters bitrate/size constraints)
    if (showQualityDialog) {
        val qualities = listOf(
            "Auto" to Int.MAX_VALUE,
            "480p" to 480,
            "720p" to 720,
            "1080p" to 1080,
            "4K" to 2160
        )
        PlayerOptionDialog(
            title = "VIDEO QUALITY",
            options = qualities.map { it.first },
            selectedIndex = qualities.indexOfFirst { it.first == selectedQualityLabel }.coerceAtLeast(0),
            onSelect = { idx ->
                val (label, maxHeight) = qualities[idx]
                selectedQualityLabel = label
                val paramsBuilder = trackSelector.buildUponParameters()
                if (maxHeight == Int.MAX_VALUE) {
                    paramsBuilder.clearVideoSizeConstraints()
                } else {
                    paramsBuilder.setMaxVideoSize(Int.MAX_VALUE, maxHeight)
                }
                trackSelector.parameters = paramsBuilder.build()
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false }
        )
    }

    // Audio Language Selection Dialog (reads live ExoPlayer audio track groups)
    if (showAudioDialog) {
        val audioLanguages = remember(currentTracks) {
            currentTracks.groups
                .filter { it.type == C.TRACK_TYPE_AUDIO }
                .flatMap { group ->
                    (0 until group.length).mapNotNull { i ->
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language ?: fmt.label ?: return@mapNotNull null
                        lang.uppercase(Locale.US)
                    }
                }
                .distinct()
                .ifEmpty { listOf("Default") }
        }
        PlayerOptionDialog(
            title = "AUDIO LANGUAGE",
            options = audioLanguages,
            selectedIndex = audioLanguages.indexOfFirst { it.equals(selectedAudioLabel, ignoreCase = true) }.coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = audioLanguages[idx]
                selectedAudioLabel = chosen
                val paramsBuilder = trackSelector.buildUponParameters()
                if (chosen == "Default") {
                    paramsBuilder.setPreferredAudioLanguage(null)
                } else {
                    paramsBuilder.setPreferredAudioLanguage(chosen.lowercase(Locale.US))
                }
                trackSelector.parameters = paramsBuilder.build()
                showAudioDialog = false
            },
            onDismiss = { showAudioDialog = false }
        )
    }

    // Subtitle Selection Dialog
    if (showSubtitleDialog) {
        val textLanguages = remember(currentTracks) {
            val found = currentTracks.groups
                .filter { it.type == C.TRACK_TYPE_TEXT }
                .flatMap { group ->
                    (0 until group.length).mapNotNull { i ->
                        val fmt = group.getTrackFormat(i)
                        (fmt.label ?: fmt.language)?.uppercase(Locale.US)
                    }
                }
                .distinct()
            listOf("Off") + found
        }
        PlayerOptionDialog(
            title = "SUBTITLES",
            options = textLanguages,
            selectedIndex = textLanguages.indexOfFirst { it.equals(selectedSubtitleLabel, ignoreCase = true) }.coerceAtLeast(0),
            onSelect = { idx ->
                val chosen = textLanguages[idx]
                selectedSubtitleLabel = chosen
                val paramsBuilder = trackSelector.buildUponParameters()
                if (chosen == "Off") {
                    paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                } else {
                    paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    paramsBuilder.setPreferredTextLanguage(chosen.lowercase(Locale.US))
                }
                trackSelector.parameters = paramsBuilder.build()
                showSubtitleDialog = false
            },
            onDismiss = { showSubtitleDialog = false }
        )
    }
}

@Composable
private fun PlayerControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(GuddiSurfaceVariant.copy(alpha = 0.78f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = Color.White
        )
    }
}

@Composable
private fun PlayerOptionDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = title,
                fontFamily = BebasNeueFontFamily,
                fontSize = 20.sp,
                color = Color.White
            )
        },
        text = {
            Column {
                options.forEachIndexed { idx, opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(idx) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = idx == selectedIndex,
                            onClick = { onSelect(idx) },
                            colors = RadioButtonDefaults.colors(selectedColor = GuddiRedPrimary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = opt,
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            color = Color.White
                        )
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

private fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

object VideoPlayerUrlValidator {
    fun isValidRemoteStreamUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return false
        return runCatching {
            val uri = java.net.URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US)
            (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun isSafeOfflineFile(candidate: File, allowedRootDir: File): Boolean {
        return runCatching {
            val rootCanonical = allowedRootDir.canonicalFile
            val candidateCanonical = candidate.canonicalFile
            val rootPath = rootCanonical.path
            val candidatePath = candidateCanonical.path
            val insideRoot = candidatePath.startsWith("$rootPath${File.separator}")
            insideRoot && candidateCanonical.exists() && candidateCanonical.isFile && candidateCanonical.length() > 0L
        }.getOrDefault(false)
    }

    fun isSafeMediaStoreUri(rawUri: String): Boolean {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty() || trimmed.length > 1024) return false
        return runCatching {
            val uri = java.net.URI(trimmed)
            uri.scheme.equals("content", ignoreCase = true) &&
                uri.host.equals("media", ignoreCase = true) &&
                !uri.path.isNullOrBlank() &&
                !uri.path.contains("..")
        }.getOrDefault(false)
    }
}
