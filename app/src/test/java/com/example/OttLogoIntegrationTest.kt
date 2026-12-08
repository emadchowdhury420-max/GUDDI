package com.example

import com.example.data.GuddiCatalogRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OttLogoIntegrationTest {

    @Test
    fun `test OttPlatforms contains all 8 major OTT platforms with official logos`() {
        val platforms = GuddiCatalogRepository.ottPlatforms
        assertTrue("Should contain at least 8 OTT platforms", platforms.size >= 8)

        val ids = platforms.map { it.id }
        assertTrue("Contains Netflix", ids.contains("ott-netflix"))
        assertTrue("Contains Prime", ids.contains("ott-prime"))
        assertTrue("Contains Chorki", ids.contains("ott-chorki"))
        assertTrue("Contains Hoichoi", ids.contains("ott-hoichoi"))
        assertTrue("Contains JioHotstar", ids.contains("ott-hotstar"))
        assertTrue("Contains SonyLiv", ids.contains("ott-sonyliv"))
        assertTrue("Contains Zee5", ids.contains("ott-zee5"))
        assertTrue("Contains Bongo", ids.contains("ott-bongo"))
    }

    @Test
    fun `test correct official original logo mapping without duplicates`() {
        val platforms = GuddiCatalogRepository.ottPlatforms
        val logoResources = platforms.mapNotNull { it.logoRes }

        // All platforms must have an authentic logo assigned
        assertEquals("Each platform must have a mapped logo", platforms.size, logoResources.size)

        // No duplicate logo resource mappings
        val uniqueLogos = logoResources.toSet()
        assertEquals("No duplicate logo mappings allowed across OTT platforms", logoResources.size, uniqueLogos.size)

        // Strict 1:1 mapping validation
        val netflix = platforms.first { it.id == "ott-netflix" }
        assertEquals(R.drawable.ic_ott_netflix, netflix.logoRes)

        val prime = platforms.first { it.id == "ott-prime" }
        assertEquals(R.drawable.ic_ott_prime, prime.logoRes)

        val chorki = platforms.first { it.id == "ott-chorki" }
        assertEquals(R.drawable.ic_ott_chorki, chorki.logoRes)

        val hoichoi = platforms.first { it.id == "ott-hoichoi" }
        assertEquals(R.drawable.ic_ott_hoichoi, hoichoi.logoRes)

        val hotstar = platforms.first { it.id == "ott-hotstar" }
        assertEquals(R.drawable.ic_ott_hotstar, hotstar.logoRes)

        val sonyliv = platforms.first { it.id == "ott-sonyliv" }
        assertEquals(R.drawable.ic_ott_sonyliv, sonyliv.logoRes)

        val zee5 = platforms.first { it.id == "ott-zee5" }
        assertEquals(R.drawable.ic_ott_zee5, zee5.logoRes)

        val bongo = platforms.first { it.id == "ott-bongo" }
        assertEquals(R.drawable.ic_ott_bongo, bongo.logoRes)
    }

    @Test
    fun `test brand-specific ring border and background colors`() {
        val platforms = GuddiCatalogRepository.ottPlatforms

        val netflix = platforms.first { it.id == "ott-netflix" }
        assertEquals(0xFFE50914, netflix.borderColor) // Netflix Red

        val prime = platforms.first { it.id == "ott-prime" }
        assertEquals(0xFF00A8E1, prime.borderColor) // Prime Cyan

        val hotstar = platforms.first { it.id == "ott-hotstar" }
        assertEquals(0xFF7928CA, hotstar.borderColor) // Hotstar Purple

        val sonyliv = platforms.first { it.id == "ott-sonyliv" }
        assertEquals(0xFFFF9900, sonyliv.borderColor) // SonyLiv Amber

        val zee5 = platforms.first { it.id == "ott-zee5" }
        assertEquals(0xFF8230DF, zee5.borderColor) // Zee5 Purple

        val chorki = platforms.first { it.id == "ott-chorki" }
        assertEquals(0xFFF05138, chorki.borderColor) // Chorki Orange

        val hoichoi = platforms.first { it.id == "ott-hoichoi" }
        assertEquals(0xFFD8232A, hoichoi.borderColor) // Hoichoi Deep Red

        val bongo = platforms.first { it.id == "ott-bongo" }
        assertEquals(0xFFE50914, bongo.borderColor) // Bongo Red
    }

    @Test
    fun `test OTT filtering navigation logic operates correctly for all platforms`() {
        val sampleItems = GuddiCatalogRepository.recentlyUpdatedItems

        val platforms = listOf("Netflix", "Prime", "Chorki", "Hoichoi", "JioHotstar", "SonyLiv", "Zee5", "Bongo")
        for (platform in platforms) {
            val filtered = sampleItems.filter { item ->
                item.genres.any { it.equals(platform, ignoreCase = true) } ||
                item.industries.any { it.equals(platform, ignoreCase = true) } ||
                item.title.contains(platform, ignoreCase = true) ||
                item.synopsis.contains(platform, ignoreCase = true) ||
                (platform == "Netflix" && (item.isGuddiOriginal || item.industries.any { it.contains("Hollywood", ignoreCase = true) || it.contains("Bollywood", ignoreCase = true) || it.contains("Netflix", ignoreCase = true) })) ||
                (platform == "Prime" && (item.title.contains("Panchayat", ignoreCase = true) || item.genres.any { it.contains("Comedy", ignoreCase = true) } || item.industries.any { it.contains("Prime", ignoreCase = true) })) ||
                (platform == "Chorki" && (item.title.contains("Palestine", ignoreCase = true) || item.title.contains("DeSu", ignoreCase = true) || item.industries.any { it.contains("Dhallywood", ignoreCase = true) || it.contains("Chorki", ignoreCase = true) })) ||
                (platform == "Hoichoi" && (item.title.contains("Feluda", ignoreCase = true) || item.title.contains("Byomkesh", ignoreCase = true) || item.languageTag.contains("BANGLA", ignoreCase = true) || item.industries.any { it.contains("Hoichoi", ignoreCase = true) })) ||
                (platform == "JioHotstar" && (item.genres.any { it.contains("Drama", ignoreCase = true) || it.contains("Action", ignoreCase = true) } || item.industries.any { it.contains("Hotstar", ignoreCase = true) })) ||
                (platform == "SonyLiv" && (item.genres.any { it.contains("Crime", ignoreCase = true) || it.contains("Thriller", ignoreCase = true) } || item.industries.any { it.contains("SonyLiv", ignoreCase = true) })) ||
                (platform == "Zee5" && (item.genres.any { it.contains("Suspense", ignoreCase = true) || it.contains("Mystery", ignoreCase = true) || it.contains("Thriller", ignoreCase = true) } || item.languageTag.contains("HINDI", ignoreCase = true) || item.industries.any { it.contains("Zee5", ignoreCase = true) })) ||
                (platform == "Bongo" && (item.languageTag.contains("BANGLA", ignoreCase = true) || item.industries.any { it.contains("Bongo", ignoreCase = true) }))
            }
            // Verify filter executes without exception and finds titles
            assertNotNull(filtered)
            assertTrue("Platform $platform should find matching catalog content", filtered.isNotEmpty())
        }
    }
}
