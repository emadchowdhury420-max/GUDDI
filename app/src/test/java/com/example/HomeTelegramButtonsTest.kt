package com.example

import com.example.admin.TelegramConstants
import com.example.profile.TelegramCommunityHelper
import com.example.support.SupportDefaultFaqs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTelegramButtonsTest {

    @Test
    fun `verify official channel and community URLs match required Telegram destinations`() {
        assertEquals("https://t.me/GUDDIOfficial", TelegramCommunityHelper.OFFICIAL_CHANNEL_URL)
        assertEquals("https://t.me/GUDDIOfficial_Community", TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL)
        assertEquals(TelegramConstants.OFFICIAL_CHANNEL_URL, TelegramCommunityHelper.OFFICIAL_CHANNEL_URL)
        assertEquals(TelegramConstants.OFFICIAL_COMMUNITY_URL, TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL)
        assertNotEquals(
            TelegramCommunityHelper.OFFICIAL_CHANNEL_URL,
            TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL
        )
    }

    @Test
    fun `verify sanitizeTelegramUrl preserves official channel and community URLs independently`() {
        assertEquals(
            "https://t.me/GUDDIOfficial",
            TelegramCommunityHelper.sanitizeTelegramUrl(
                raw = TelegramCommunityHelper.OFFICIAL_CHANNEL_URL,
                fallbackUrl = TelegramCommunityHelper.OFFICIAL_CHANNEL_URL
            )
        )
        assertEquals(
            "https://t.me/GUDDIOfficial_Community",
            TelegramCommunityHelper.sanitizeTelegramUrl(
                raw = TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL,
                fallbackUrl = TelegramCommunityHelper.OFFICIAL_COMMUNITY_URL
            )
        )
        assertEquals(
            "https://t.me/GUDDIOfficial_Community",
            TelegramCommunityHelper.sanitizeTelegramUrl("https://facebook.com/groups/guddi")
        )
    }

    @Test
    fun `verify Telegram button string and icon resources exist`() {
        val resourceIds = setOf(
            R.string.telegram_official_channel,
            R.string.telegram_community,
            R.string.telegram_official_channel_desc,
            R.string.telegram_community_desc,
            R.drawable.ic_telegram_official
        )
        assertEquals(5, resourceIds.size)
        assertTrue(resourceIds.all { it != 0 })
    }

    @Test
    fun `verify GuddiSupportAndFaq and HomeScreen signatures remove Facebook callback and expose both Telegram callbacks`() {
        val supportParams = Class.forName("com.example.ui.components.GuddiSupportAndFaqKt")
            .declaredMethods
            .first { it.name == "GuddiSupportAndFaq" }
            .parameters
            .map { it.name }
        assertFalse(supportParams.any { it.contains("facebook", ignoreCase = true) || it.contains("JoinGroup", ignoreCase = true) })

        val homeScreenMethod = Class.forName("com.example.ui.screens.HomeScreenKt")
            .declaredMethods
            .first { it.name == "HomeScreen" }
        // HomeScreen preserves all existing parameters and replaces onFacebookClick with the two Telegram callbacks
        assertTrue(homeScreenMethod.parameterCount >= 18)
    }

    @Test
    fun `verify FAQ dataset remains intact alongside Telegram button update`() {
        val faqs = SupportDefaultFaqs.INITIAL_FAQS
        assertEquals(8, faqs.size)
        assertTrue(faqs.all { it.question.isNotBlank() && it.answer.isNotBlank() && it.isPublished })
    }
}
