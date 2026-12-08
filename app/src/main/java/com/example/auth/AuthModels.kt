package com.example.auth

import com.example.model.EpisodeItem
import com.example.model.MediaItem

enum class AuthMode {
    GMAIL_SIGN_IN,
    GMAIL_SIGN_UP
}

/**
 * Represents a gated user intent that paused for Gmail authentication and will
 * automatically resume immediately after authentication succeeds.
 */
sealed class PendingAuthAction {
    data class PlayMedia(
        val item: MediaItem,
        val episode: EpisodeItem? = null,
        val nextEpisode: EpisodeItem? = null
    ) : PendingAuthAction()

    data class PlayTrailer(val item: MediaItem) : PendingAuthAction()

    data class DownloadMedia(
        val item: MediaItem,
        val episode: EpisodeItem? = null,
        val quality: String
    ) : PendingAuthAction()

    data class ToggleWatchlist(val item: MediaItem) : PendingAuthAction()

    data class RateMedia(val item: MediaItem, val rating: Int) : PendingAuthAction()

    data object OpenMyGuddi : PendingAuthAction()

    data object OpenSubscribeSheet : PendingAuthAction()

    data object OpenNotifications : PendingAuthAction()
}
