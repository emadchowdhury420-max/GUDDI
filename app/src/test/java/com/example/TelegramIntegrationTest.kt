package com.example

import com.example.admin.AdminContentModel
import com.example.admin.AdminEpisodeModel
import com.example.admin.AdminSeasonModel
import com.example.admin.TelegramBackendClient
import com.example.admin.TelegramBackendResult
import com.example.admin.TelegramBstTimeHelper
import com.example.admin.TelegramConstants
import com.example.admin.TelegramEntityType
import com.example.admin.TelegramPreviewFormatter
import com.example.admin.TelegramSettingsConfig
import com.example.admin.TelegramUnpublishPolicy
import com.example.profile.TelegramCommunityHelper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramIntegrationTest {

    @Test
    fun `verify channel and official community destinations remain strictly separate`() {
        assertEquals("@GUDDIOfficial", TelegramConstants.OFFICIAL_CHANNEL_USERNAME)
        assertEquals("https://t.me/GUDDIOfficial", TelegramConstants.OFFICIAL_CHANNEL_URL)
        assertEquals("https://t.me/GUDDIOfficial_Community", TelegramConstants.OFFICIAL_COMMUNITY_URL)
        assertEquals("https://t.me/GUDDIOfficial_Community", TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL)
        assertNotEquals(TelegramConstants.OFFICIAL_CHANNEL_URL, TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL)

        assertEquals(
            "https://t.me/GUDDIOfficial_Community",
            TelegramCommunityHelper.sanitizeTelegramUrl("javascript:alert(1)")
        )
        assertEquals(
            "https://t.me/GUDDIOfficial_Community",
            TelegramCommunityHelper.sanitizeTelegramUrl("")
        )
        assertEquals(
            "https://t.me/GUDDIOfficial_Community",
            TelegramCommunityHelper.sanitizeTelegramUrl("https://t.me/GUDDIOfficial_Community")
        )
    }

    @Test
    fun `verify preview formatter omits missing metadata without guessing`() {
        val sparseMovie = AdminContentModel(
            contentId = "mov_sparse",
            title = "Midnight & <Shadows>",
            synopsis = "",
            posterUrl = "",
            bannerUrl = "",
            releaseYear = 0,
            durationMinutes = 0,
            contentType = "MOVIE",
            genres = emptyList(),
            languages = emptyList(),
            quality = "",
            maturityRating = ""
        )

        val preview = TelegramPreviewFormatter.formatPreview(
            entityType = TelegramEntityType.MOVIE,
            content = sparseMovie,
            settings = TelegramSettingsConfig()
        )

        assertEquals("TEXT", preview.mediaType)
        assertEquals("", preview.posterUrl)
        assertTrue(preview.captionHtml.contains("Midnight &amp; &lt;Shadows&gt;"))
        assertFalse(preview.captionHtml.contains("Genre:"))
        assertFalse(preview.captionHtml.contains("Language:"))
        assertFalse(preview.captionHtml.contains("Release Year:"))
        assertFalse(preview.captionHtml.contains("Runtime:"))
        assertFalse(preview.captionHtml.contains("Quality:"))
        assertFalse(preview.captionHtml.contains("Rating:"))
        // Only community button has a valid URL by default; unconfigured watch/details/app buttons are omitted
        assertEquals(1, preview.buttons.size)
        assertEquals("Join Community", preview.buttons.first().label)
        assertEquals("https://t.me/GUDDIOfficial_Community", preview.buttons.first().url)
    }

    @Test
    fun `verify preview formatter formats series season episode and deterministic IDs`() {
        val series = AdminContentModel(
            contentId = "ser_1",
            title = "Dhaka Crime Files",
            synopsis = "Investigative crime thriller set in Dhaka.",
            posterUrl = "https://cdn.example.com/dhaka.jpg",
            releaseYear = 2026,
            durationMinutes = 48,
            contentType = "SERIES",
            genres = listOf("Crime", "Thriller"),
            languages = listOf("Bangla"),
            quality = "4K UHD",
            maturityRating = "16+",
            seasonsCount = 2,
            episodesCount = 16
        )
        val season = AdminSeasonModel(
            seasonId = "s2",
            contentId = "ser_1",
            seasonNumber = 2,
            title = "Season 2: Monsoons"
        )
        val episode = AdminEpisodeModel(
            episodeId = "e5",
            seasonId = "s2",
            contentId = "ser_1",
            episodeNumber = 5,
            title = "Buriganga Signal",
            description = "An encrypted radio leads detectives downstream.",
            thumbnailUrl = "https://cdn.example.com/ep5.jpg",
            durationMinutes = 52,
            releaseDate = "2026-08-14"
        )

        val settings = TelegramSettingsConfig(
            watchUrlTemplate = "https://guddi.example.com/watch/{{CONTENT_ID}}?ep={{EPISODE_ID}}",
            detailsUrlTemplate = "https://guddi.example.com/title/{{CONTENT_ID}}"
        )

        val seriesPreview = TelegramPreviewFormatter.formatPreview(TelegramEntityType.SERIES, series, settings = settings)
        val seasonPreview = TelegramPreviewFormatter.formatPreview(TelegramEntityType.SEASON, series, season = season, settings = settings)
        val epPreview = TelegramPreviewFormatter.formatPreview(TelegramEntityType.EPISODE, series, season = season, episode = episode, settings = settings)

        assertEquals("PHOTO", seriesPreview.mediaType)
        assertTrue(seriesPreview.captionHtml.contains("Seasons:</b> 2"))
        assertTrue(seriesPreview.captionHtml.contains("Episodes:</b> 16"))
        assertEquals(3, seriesPreview.buttons.size)

        assertTrue(seasonPreview.captionHtml.contains("Season 2: Monsoons"))
        assertEquals("SEASON_ser_1_s2", TelegramPreviewFormatter.buildPostRecordId(TelegramEntityType.SEASON, "ser_1", seasonId = "s2"))

        assertEquals("https://cdn.example.com/ep5.jpg", epPreview.posterUrl)
        assertTrue(epPreview.captionHtml.contains("Episode 5 — Buriganga Signal"))
        assertTrue(epPreview.captionHtml.contains("An encrypted radio leads detectives downstream."))
        assertEquals("EPISODE_ser_1_e5", TelegramPreviewFormatter.buildPostRecordId(TelegramEntityType.EPISODE, "ser_1", episodeId = "e5"))
        assertEquals(epPreview.captionHash, TelegramPreviewFormatter.formatPreview(TelegramEntityType.EPISODE, series, season = season, episode = episode, settings = settings).captionHash)
    }

    @Test
    fun `verify long caption truncates within Telegram photo caption limit`() {
        val longSynopsis = "A".repeat(2500)
        val movie = AdminContentModel(
            contentId = "mov_long",
            title = "Epic Chronicle",
            synopsis = longSynopsis,
            posterUrl = "https://cdn.example.com/poster.jpg",
            contentType = "MOVIE"
        )
        val preview = TelegramPreviewFormatter.formatPreview(TelegramEntityType.MOVIE, movie)
        assertEquals("PHOTO", preview.mediaType)
        assertTrue("Photo caption must be <= 1024 chars", preview.captionHtml.length <= 1024)
    }

    @Test
    fun `verify BST Asia_Dhaka time parsing and formatting`() {
        val parsedMs = TelegramBstTimeHelper.parseBstDateTime("2026-12-20", "18:30")
        assertNotNull(parsedMs)
        val formatted = TelegramBstTimeHelper.formatBst(parsedMs!!)
        assertTrue(formatted.contains("2026-12-20"))
        assertTrue(formatted.contains("06:30 PM BST"))

        assertNull(TelegramBstTimeHelper.parseBstDateTime("2026/12/20", "18:30"))
        assertNull(TelegramBstTimeHelper.parseBstDateTime("2026-02-31", "25:99"))
    }

    @Test
    fun `verify TelegramSettingsConfig stores no bot token and defaults unpublish policy non-destructively`() {
        val fieldNames = TelegramSettingsConfig::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(fieldNames.any { it.contains("bottoken") || it.contains("bot_token") || it.contains("secret") })

        val defaults = TelegramSettingsConfig()
        assertEquals(TelegramUnpublishPolicy.KEEP_AS_IS, defaults.unpublishPolicy)
        assertTrue(defaults.backendEndpointUrl.startsWith("https://"))
    }

    @Test
    fun `verify TelegramBackendClient validates trusted HTTPS endpoint and Firebase token`() = runTest {
        val emptyEndpointResult = TelegramBackendClient.invokeAction("", "token", "TEST_CONNECTION")
        assertTrue(emptyEndpointResult is TelegramBackendResult.NotConfigured)

        val insecureEndpointResult = TelegramBackendClient.invokeAction("http://127.0.0.1:5001/test", "token", "TEST_CONNECTION")
        assertTrue(insecureEndpointResult is TelegramBackendResult.Failure)

        val missingTokenResult = TelegramBackendClient.invokeAction(TelegramConstants.DEFAULT_BACKEND_ENDPOINT, "", "TEST_CONNECTION")
        assertTrue(missingTokenResult is TelegramBackendResult.Failure)
    }
}
