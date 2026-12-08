package com.example.bhoot

import androidx.annotation.Keep
import com.google.firebase.Timestamp

@Keep
data class BhootAudioStory(
    val storyId: String = "",
    val title: String = "",
    val synopsis: String = "",
    val artistName: String = "",
    val artistAvatarUrl: String = "",
    val coverUrl: String = "",
    val audioUrl: String = "",
    val durationSeconds: Int = 0,
    val releaseDate: String = "",
    val copyrightInfo: String = "© Bhoot.com & GUDDI OTT. All rights reserved.",
    val isFeatured: Boolean = false,
    val isPublished: Boolean = true,
    val viewCount: String = "14.2K",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class BhootArtist(
    val artistId: String = "",
    val name: String = "",
    val imageUrl: String = "",
    val bio: String = "Renowned Bengali horror storyteller and narrator.",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

object BhootAudioHelper {
    fun isValidAudioStreamUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase(java.util.Locale.US)
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return runCatching {
                val uri = java.net.URI(trimmed)
                !uri.host.isNullOrBlank()
            }.getOrDefault(false)
        }
        return lower.startsWith("content://") && trimmed.length > "content://".length
    }

    fun formatTimeMmSs(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSecs = safeMs / 1000L
        val minutes = totalSecs / 60L
        val seconds = totalSecs % 60L
        return String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }

    fun featuredStories(stories: List<BhootAudioStory>): List<BhootAudioStory> =
        stories.filter { it.isPublished && it.isFeatured }

    fun latestStories(
        stories: List<BhootAudioStory>,
        selectedArtistName: String? = null
    ): List<BhootAudioStory> {
        val published = stories.filter { it.isPublished }
        val filtered = if (selectedArtistName.isNullOrBlank()) {
            published
        } else {
            published.filter { it.artistName.equals(selectedArtistName, ignoreCase = true) }
        }
        return filtered.sortedByDescending { it.releaseDate }
    }
}

