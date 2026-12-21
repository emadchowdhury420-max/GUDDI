package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Shared Media3 ExoPlayer audio controller for Bhoot.com horror audio stories.
 * Works for all viewers without login or subscription gates.
 */
class BhootAudioPlayerManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(BhootPlaybackState())
    val state: StateFlow<BhootPlaybackState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null) return existing
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        return ExoPlayer.Builder(appContext)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player ->
                player.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                        if (isPlaying) startProgressPolling() else stopProgressPolling()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> {
                                _state.update { it.copy(isBuffering = true, errorMessage = null) }
                            }
                            Player.STATE_READY -> {
                                val resolvedDuration = player.duration.takeIf { it > 0L }
                                    ?: ((_state.value.currentStory?.durationSeconds ?: 0) * 1000L)
                                _state.update {
                                    it.copy(
                                        isBuffering = false,
                                        durationMs = resolvedDuration,
                                        positionMs = player.currentPosition.coerceAtLeast(0L),
                                        errorMessage = null
                                    )
                                }
                            }
                            Player.STATE_ENDED -> {
                                stopProgressPolling()
                                _state.update { it.copy(isPlaying = false, isBuffering = false) }
                                skipNext(autoAdvance = true)
                            }
                            Player.STATE_IDLE -> {
                                _state.update { it.copy(isBuffering = false) }
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        stopProgressPolling()
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                errorMessage = "Unable to stream this audio track. Please verify the URL or try again."
                            )
                        }
                    }
                })
                exoPlayer = player
            }
    }

    fun play(story: BhootAudioStory, queue: List<BhootAudioStory> = emptyList()) {
        val cleanUrl = story.audioUrl.trim()
        val effectiveQueue = if (queue.isNotEmpty()) queue else listOf(story)
        if (!BhootAudioHelper.isValidStreamUrl(cleanUrl)) {
            _state.update {
                it.copy(
                    currentStory = story,
                    queue = effectiveQueue,
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Invalid or missing audio stream URL for '${story.title}'."
                )
            }
            return
        }

        val current = _state.value.currentStory
        if (current?.storyId == story.storyId && exoPlayer != null && _state.value.errorMessage == null) {
            togglePlayPause()
            return
        }

        val player = ensurePlayer()
        val metadata = MediaMetadata.Builder()
            .setTitle(story.title)
            .setArtist(story.artistName.ifBlank { "Bhoot.com Audio" })
            .apply {
                if (story.coverUrl.isNotBlank()) {
                    setArtworkUri(Uri.parse(story.coverUrl.trim()))
                }
            }
            .build()
        val mediaItem = Media3Item.Builder()
            .setMediaId(story.storyId)
            .setUri(Uri.parse(cleanUrl))
            .setMediaMetadata(metadata)
            .build()

        _state.update {
            it.copy(
                currentStory = story,
                queue = effectiveQueue,
                isPlaying = false,
                isBuffering = true,
                positionMs = 0L,
                durationMs = (story.durationSeconds * 1000L).coerceAtLeast(0L),
                errorMessage = null
            )
        }
        player.setMediaItem(mediaItem)
        player.prepare()
        player.playWhenReady = true
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val maxDuration = player.duration.takeIf { it > 0L }
            ?: ((_state.value.currentStory?.durationSeconds ?: 0) * 1000L)
        val target = if (maxDuration > 0L) positionMs.coerceIn(0L, maxDuration) else positionMs.coerceAtLeast(0L)
        player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        seekTo(player.currentPosition + deltaMs)
    }

    fun skipNext(autoAdvance: Boolean = false) {
        val snap = _state.value
        val current = snap.currentStory ?: return
        val idx = snap.queue.indexOfFirst { it.storyId == current.storyId }
        if (idx >= 0 && idx + 1 < snap.queue.size) {
            play(snap.queue[idx + 1], snap.queue)
        } else if (!autoAdvance && snap.queue.isNotEmpty()) {
            play(snap.queue.first(), snap.queue)
        }
    }

    fun skipPrevious() {
        val snap = _state.value
        val current = snap.currentStory ?: return
        if (snap.positionMs > 4_000L) {
            seekTo(0L)
            return
        }
        val idx = snap.queue.indexOfFirst { it.storyId == current.storyId }
        if (idx > 0) {
            play(snap.queue[idx - 1], snap.queue)
        } else {
            seekTo(0L)
        }
    }

    fun stop() {
        stopProgressPolling()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _state.value = BhootPlaybackState()
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null) {
                    val dur = player.duration.takeIf { it > 0L }
                        ?: ((_state.value.currentStory?.durationSeconds ?: 0) * 1000L)
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = dur
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    companion object {
        @Volatile
        private var instance: BhootAudioPlayerManager? = null

        fun getInstance(context: Context): BhootAudioPlayerManager {
            return instance ?: synchronized(this) {
                instance ?: BhootAudioPlayerManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
