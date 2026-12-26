package com.example.admin

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AdminContentModel(
    val contentId: String = "",
    val title: String = "",
    val originalTitle: String = "",
    val synopsis: String = "",
    val posterUrl: String = "",
    val bannerUrl: String = "",
    val videoUrl: String = "",
    val trailerUrl: String = "",
    val releaseYear: Int = 2026,
    val durationMinutes: Int = 120,
    val contentType: String = "MOVIE", // MOVIE, SERIES, DRAMA, SHORT
    val genres: List<String> = listOf("Drama"),
    val languages: List<String> = listOf("Bangla"),
    val countries: List<String> = listOf("Bangladesh"),
    val industries: List<String> = listOf("Dhallywood"),
    val cast: List<String> = emptyList(),
    val director: String = "",
    val quality: String = "4K UHD",
    val audioLanguage: String = "Bangla",
    val category: String = "",
    val imdbRating: Double = 0.0,
    val downloadUrl: String = "",
    val maturityRating: String = "U/A",
    @get:PropertyName("isPublished") @PropertyName("isPublished") val isPublished: Boolean = true,
    @get:PropertyName("isFeatured") @PropertyName("isFeatured") val isFeatured: Boolean = false,
    @get:PropertyName("isGuddiOriginal") @PropertyName("isGuddiOriginal") val isGuddiOriginal: Boolean = false,
    @get:PropertyName("isAdult18Plus") @PropertyName("isAdult18Plus") val isAdult18Plus: Boolean = false,
    val seasonsCount: Int = 1,
    val episodesCount: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toWriteMap(finalId: String, isCreate: Boolean): Map<String, Any> {
        val normalizedType = contentType.uppercase().let {
            if (it in listOf("MOVIE", "SERIES", "DRAMA", "SHORT")) it else "MOVIE"
        }
        val raw = mutableMapOf<String, Any?>(
            "contentId" to finalId,
            "title" to title.trim().ifBlank { "Untitled" }.take(200),
            "originalTitle" to originalTitle.trim().take(200),
            "synopsis" to synopsis.trim().take(4000),
            "posterUrl" to posterUrl.trim().take(1000),
            "bannerUrl" to bannerUrl.trim().take(1000),
            "videoUrl" to videoUrl.trim().take(1500),
            "trailerUrl" to trailerUrl.trim().take(1500),
            "releaseYear" to releaseYear,
            "durationMinutes" to durationMinutes,
            "contentType" to normalizedType,
            "genres" to genres.take(15),
            "languages" to languages.take(15),
            "countries" to countries.take(15),
            "industries" to industries.take(15),
            "cast" to cast.take(30),
            "director" to director.trim().take(120),
            "quality" to quality.trim().ifBlank { "HD" }.take(40),
            "audioLanguage" to audioLanguage.trim().take(60),
            "category" to category.trim().take(80),
            "imdbRating" to imdbRating.coerceIn(0.0, 10.0),
            "downloadUrl" to downloadUrl.trim().take(1500),
            "maturityRating" to maturityRating.trim().ifBlank { "U/A" }.take(20),
            "isPublished" to isPublished,
            "isFeatured" to isFeatured,
            "isGuddiOriginal" to isGuddiOriginal,
            "isAdult18Plus" to isAdult18Plus,
            "seasonsCount" to seasonsCount,
            "episodesCount" to episodesCount,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            raw["createdAt"] = FieldValue.serverTimestamp()
        }
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): AdminContentModel? {
            if (!doc.exists()) return null
            return AdminContentModel(
                contentId = doc.getString("contentId")?.ifBlank { doc.id } ?: doc.id,
                title = doc.getString("title") ?: "",
                originalTitle = doc.getString("originalTitle") ?: "",
                synopsis = doc.getString("synopsis") ?: "",
                posterUrl = doc.getString("posterUrl") ?: "",
                bannerUrl = doc.getString("bannerUrl") ?: "",
                videoUrl = doc.getString("videoUrl") ?: "",
                trailerUrl = doc.getString("trailerUrl") ?: "",
                releaseYear = (doc.get("releaseYear") as? Number)?.toInt() ?: 2026,
                durationMinutes = (doc.get("durationMinutes") as? Number)?.toInt() ?: 120,
                contentType = doc.getString("contentType") ?: "MOVIE",
                genres = (doc.get("genres") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                languages = (doc.get("languages") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                countries = (doc.get("countries") as? List<*>)?.mapNotNull { it as? String } ?: listOf("Bangladesh"),
                industries = (doc.get("industries") as? List<*>)?.mapNotNull { it as? String } ?: listOf("Dhallywood"),
                cast = (doc.get("cast") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                director = doc.getString("director") ?: "",
                quality = doc.getString("quality") ?: "4K UHD",
                audioLanguage = doc.getString("audioLanguage") ?: "",
                category = doc.getString("category") ?: "",
                imdbRating = (doc.get("imdbRating") as? Number)?.toDouble() ?: 0.0,
                downloadUrl = doc.getString("downloadUrl") ?: "",
                maturityRating = doc.getString("maturityRating") ?: "U/A",
                isPublished = doc.getBoolean("isPublished") ?: true,
                isFeatured = doc.getBoolean("isFeatured") ?: false,
                isGuddiOriginal = doc.getBoolean("isGuddiOriginal") ?: false,
                isAdult18Plus = doc.getBoolean("isAdult18Plus") ?: false,
                seasonsCount = (doc.get("seasonsCount") as? Number)?.toInt() ?: 1,
                episodesCount = (doc.get("episodesCount") as? Number)?.toInt() ?: 1,
                createdAt = doc.get("createdAt") as? Timestamp,
                updatedAt = doc.get("updatedAt") as? Timestamp
            )
        }
    }
}

data class AdminSeasonModel(
    val seasonId: String = "",
    val contentId: String = "",
    val seasonNumber: Int = 1,
    val title: String = "Season 1"
)

data class AdminEpisodeModel(
    val episodeId: String = "",
    val seasonId: String = "",
    val contentId: String = "",
    val episodeNumber: Int = 1,
    val title: String = "",
    val description: String = "",
    val thumbnailUrl: String = "",
    val durationMinutes: Int = 45,
    val releaseDate: String = "2026",
    val videoUrl: String = "",
    val downloadUrl: String = ""
)

data class AdminTaxonomyModel(
    val id: String = "",
    val name: String = "",
    val secondaryValue: String = "",
    val coverUrl: String = ""
)

data class AdminBannerModel(
    val bannerId: String = "",
    val contentId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val imageUrl: String = "",
    val isActive: Boolean = true,
    val priority: Int = 1
)

data class AdminUserOverview(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = ""
)

data class AuditLogEntry(
    val logId: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val details: String = "",
    val timestampLabel: String = ""
)
