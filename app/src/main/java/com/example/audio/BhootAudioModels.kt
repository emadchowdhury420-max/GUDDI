package com.example.audio

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import java.util.Locale

/**
 * Bhoot.com horror audio story record aligned 1:1 with firebase-blueprint.json
 * (/bhoot_audio_stories/{storyId}). Accessible to normal users without login when published.
 */
@Keep
@IgnoreExtraProperties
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
    val copyrightInfo: String = "© Bhoot.com & GUDDI",
    @get:PropertyName("isFeatured")
    @PropertyName("isFeatured")
    val isFeatured: Boolean = false,
    @get:PropertyName("isPublished")
    @PropertyName("isPublished")
    val isPublished: Boolean = false,
    val viewCount: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

/**
 * Bhoot.com horror audio narrator profile aligned 1:1 with firebase-blueprint.json
 * (/bhoot_artists/{artistId}).
 */
@Keep
@IgnoreExtraProperties
data class BhootArtist(
    val artistId: String = "",
    val name: String = "",
    val imageUrl: String = "",
    val bio: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class BhootPlaybackState(
    val currentStory: BhootAudioStory? = null,
    val queue: List<BhootAudioStory> = emptyList(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
) {
    val hasActiveTrack: Boolean get() = currentStory != null
    val progressFraction: Float
        get() {
            val total = durationMs.takeIf { it > 0L }
                ?: ((currentStory?.durationSeconds ?: 0) * 1000L)
            return if (total > 0L) (positionMs.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
        }
}

object BhootAudioHelper {
    private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

    fun isValidStreamUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) return false
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    fun isValidFirestoreId(id: String): Boolean {
        return id.length in 1..128 && ID_REGEX.matches(id)
    }

    fun generateId(prefix: String, title: String): String {
        val slug = title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "item" }
        val suffix = (System.currentTimeMillis() % 100_000L).toString()
        return "${prefix}_${slug}_$suffix".take(120)
    }

    fun formatDurationSeconds(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationMs(durationMs: Long): String {
        return formatDurationSeconds((durationMs / 1000L).toInt().coerceAtLeast(0))
    }

    fun filterStories(
        stories: List<BhootAudioStory>,
        searchQuery: String,
        onlyFeatured: Boolean,
        selectedArtist: String?
    ): List<BhootAudioStory> {
        val q = searchQuery.trim().lowercase(Locale.US)
        return stories.filter { story ->
            val matchesFeatured = !onlyFeatured || story.isFeatured
            val matchesArtist = selectedArtist.isNullOrBlank() ||
                story.artistName.equals(selectedArtist, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                story.title.lowercase(Locale.US).contains(q) ||
                story.artistName.lowercase(Locale.US).contains(q) ||
                story.synopsis.lowercase(Locale.US).contains(q)
            matchesFeatured && matchesArtist && matchesQuery
        }
    }
}
