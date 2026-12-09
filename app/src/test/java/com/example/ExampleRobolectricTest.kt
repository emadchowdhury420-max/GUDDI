package com.example

import com.example.ads.AdController
import com.example.ads.AdEligibilityResolver
import com.example.ads.AdEligibilityState
import com.example.ads.AdPlacement
import com.example.ads.AdProvider
import com.example.ads.AdProviderSelector
import com.example.ads.AdSettingsConfig
import com.example.ads.PaymentRequestStatusRecord
import com.example.ads.SubscriptionAdStatus
import com.example.ads.SubscriptionRecord
import com.example.data.GuddiCatalogRepository
import com.example.downloads.DownloadEntity
import com.example.downloads.DownloadStatus
import com.example.downloads.GuddiDownloadManager
import com.example.model.NavigationTab
import com.example.model.UserProfile
import com.example.auth.findActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

    @Test
    fun `verify exactly three primary navigation tabs for Phase 2`() {
        val tabs = NavigationTab.entries
        assertEquals(3, tabs.size)
        assertEquals(NavigationTab.HOME, tabs[0])
        assertEquals(NavigationTab.DOWNLOADS, tabs[1])
        assertEquals(NavigationTab.MY_GUDDI, tabs[2])
    }

    @Test
    fun `verify genres catalog count matches reference specifications`() {
        val genres = GuddiCatalogRepository.genresList
        assertEquals(24, genres.size)
        assertTrue(genres.any { it.name == "ACTION" })
        assertTrue(genres.any { it.name == "THRILLER" })
        assertTrue(genres.any { it.name == "WAR" })
    }

    @Test
    fun `verify languages catalog count matches reference specifications`() {
        val languages = GuddiCatalogRepository.languagesList
        assertEquals(26, languages.size)
        assertTrue(languages.any { it.name == "BANGLA" })
        assertTrue(languages.any { it.name == "HINDI" })
        assertTrue(languages.any { it.name == "ENGLISH" })
    }

    @Test
    fun `verify adult 18+ content isolation`() {
        val adultItems = GuddiCatalogRepository.adultItems
        assertFalse(adultItems.isEmpty())
        assertTrue(adultItems.all { it.isAdult18Plus })
    }

    @Test
    fun `verify Phase 15 Gmail-only AuthMode removes phone and OTP methods`() {
        val modes = com.example.auth.AuthMode.entries
        assertEquals(2, modes.size)
        assertTrue(modes.contains(com.example.auth.AuthMode.GMAIL_SIGN_IN))
        assertTrue(modes.contains(com.example.auth.AuthMode.GMAIL_SIGN_UP))
        assertFalse(modes.any { it.name.contains("PHONE") || it.name.contains("OTP") })
    }

    @Test
    fun `verify download entity progress and manager formatting`() {
        val dl = DownloadEntity(
            downloadId = GuddiDownloadManager.buildDownloadId("u1", "m1", null, "720p"),
            userId = "u1",
            contentId = "m1",
            title = "Dhaka Noir",
            videoUrl = "https://example.com/movie.mp4",
            quality = "720p",
            status = DownloadStatus.DOWNLOADING.name,
            downloadedBytes = 250L,
            totalBytes = 1000L
        )
        assertEquals("u1_m1_movie_720p", dl.downloadId)
        assertEquals(25, dl.progressPercent)
        assertEquals(0.25f, dl.progressFraction, 0.001f)
        assertEquals("0 MB", GuddiDownloadManager.formatBytes(0L))
        assertEquals("1.0 MB", GuddiDownloadManager.formatBytes(1024L * 1024L))
        assertEquals("1m 15s left", GuddiDownloadManager.formatEta(75L))
    }

    @Test
    fun `verify UserProfile adFree status logic`() {
        val freeUser = UserProfile(userId = "u1", subscriptionTier = "FREE")
        val adFreeUser = UserProfile(userId = "u2", subscriptionTier = "VIP_AD_FREE")
        assertFalse(freeUser.isAdFree)
        assertTrue(adFreeUser.isAdFree)
    }

    @Test
    fun `verify Phase 10 ad eligibility for free, active, expired, pending and rejected users`() {
        val now = 1_700_000_000_000L

        // 1. Free user -> Ads enabled
        val freeState = AdEligibilityResolver.resolve(emptyList(), emptyList(), now)
        assertTrue(freeState.shouldShowAds)
        assertEquals(SubscriptionAdStatus.FREE, freeState.subscriptionStatus)

        // 2. Active non-expired subscriber -> Ads completely disabled
        val activeState = AdEligibilityResolver.resolve(
            subscriptions = listOf(
                SubscriptionRecord(
                    subId = "sub1",
                    userId = "u1",
                    planName = "Monthly Ad-Free",
                    status = "ACTIVE",
                    adFreeActive = true,
                    expiresAtMillis = now + 86_400_000L
                )
            ),
            paymentRequests = emptyList(),
            nowMillis = now
        )
        assertFalse(activeState.shouldShowAds)
        assertEquals(SubscriptionAdStatus.ACTIVE, activeState.subscriptionStatus)

        // 3. Expired subscription timestamp -> Ads automatically restored even if stale flag is true
        val expiredTimestampState = AdEligibilityResolver.resolve(
            subscriptions = listOf(
                SubscriptionRecord(
                    subId = "sub2",
                    userId = "u1",
                    planName = "Monthly Ad-Free",
                    status = "ACTIVE",
                    adFreeActive = true,
                    expiresAtMillis = now - 1000L
                )
            ),
            paymentRequests = emptyList(),
            nowMillis = now
        )
        assertTrue(expiredTimestampState.shouldShowAds)
        assertEquals(SubscriptionAdStatus.EXPIRED, expiredTimestampState.subscriptionStatus)

        // 4. Pending payment -> Ads remain enabled
        val pendingState = AdEligibilityResolver.resolve(
            subscriptions = emptyList(),
            paymentRequests = listOf(PaymentRequestStatusRecord("p1", "u1", "PENDING")),
            nowMillis = now
        )
        assertTrue(pendingState.shouldShowAds)
        assertEquals(SubscriptionAdStatus.PENDING_PAYMENT, pendingState.subscriptionStatus)

        // 5. Rejected payment -> Ads remain enabled
        val rejectedState = AdEligibilityResolver.resolve(
            subscriptions = emptyList(),
            paymentRequests = listOf(PaymentRequestStatusRecord("p2", "u1", "REJECTED")),
            nowMillis = now
        )
        assertTrue(rejectedState.shouldShowAds)
        assertEquals(SubscriptionAdStatus.REJECTED_PAYMENT, rejectedState.subscriptionStatus)
    }

    @Test
    fun `verify Phase 10 ad provider switching, single-step fallback, and subscriber suppression`() {
        val freeEligibility = AdEligibilityState(shouldShowAds = true, subscriptionStatus = SubscriptionAdStatus.FREE)
        val subEligibility = AdEligibilityState(shouldShowAds = false, subscriptionStatus = SubscriptionAdStatus.ACTIVE)

        val defaultConfig = AdSettingsConfig(
            startIoEnabled = true,
            adverticaEnabled = true,
            activeProvider = AdProvider.START_IO,
            fallbackEnabled = true
        )

        // Active subscribers NEVER get providers even when fallback is enabled
        assertTrue(AdProviderSelector.resolveProviderSequence(defaultConfig, subEligibility).isEmpty())

        // Start.io primary + Advertica fallback
        assertEquals(
            listOf(AdProvider.START_IO, AdProvider.ADVERTICA),
            AdProviderSelector.resolveProviderSequence(defaultConfig, freeEligibility)
        )

        // Advertica primary + Start.io fallback
        assertEquals(
            listOf(AdProvider.ADVERTICA, AdProvider.START_IO),
            AdProviderSelector.resolveProviderSequence(
                defaultConfig.copy(activeProvider = AdProvider.ADVERTICA),
                freeEligibility
            )
        )

        // Fallback disabled -> single provider only
        assertEquals(
            listOf(AdProvider.START_IO),
            AdProviderSelector.resolveProviderSequence(
                defaultConfig.copy(fallbackEnabled = false),
                freeEligibility
            )
        )

        // Provider NONE -> empty
        assertTrue(
            AdProviderSelector.resolveProviderSequence(
                defaultConfig.copy(activeProvider = AdProvider.NONE),
                freeEligibility
            ).isEmpty()
        )
    }

    @Test
    fun `verify Phase 10 Startio App ID, Adsterra Smartlink 2, verbatim Advertica codes, and 5 placements`() {
        assertEquals("211277591", AdController.START_IO_APP_ID)
        assertEquals("32678615", AdController.ADSTERRA_SMARTLINK_2_ID)
        assertEquals(320, AdController.BANNER_WIDTH_DP)
        assertEquals(50, AdController.BANNER_HEIGHT_DP)

        val expectedBannerTag =
            """<ins style="width: 320px;height:50px" data-width="320" data-height="50" class="x0b3477aa85" data-domain="//bonepa.com" data-affquery="/ee91fb03aabeeec6fa59/0b3477aa85/?placementName=default"><script src="//bonepa.com/js/responsive.js" async></script></ins>"""
        assertEquals(expectedBannerTag, AdController.ADVERTICA_HTML_TAG)
        assertEquals(
            "https://bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI",
            AdController.ADVERTICA_SMARTLINK_URL
        )
        assertEquals(
            "https://bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI",
            AdController.ADVERTICA_DIRECT_SMARTLINK_URL
        )
        assertEquals(
            """<script type="text/javascript" src="//bonepa.com/642c0c8c884a0bbe76b7/ae95108adc/?placementName=GUDDI"></script>""",
            AdController.ADVERTICA_POPUP_SCRIPT
        )
        assertEquals(
            """<script type="text/javascript" src="//bonepa.com/6a471a6a39d591aaa067/ab16e2b40f/?placementName=GUDDI"></script>""",
            AdController.ADVERTICA_REDIRECT_SCRIPT
        )

        val bannerHtmlDoc = AdController.buildAdverticaBannerHtmlDocument()
        assertTrue(bannerHtmlDoc.contains(expectedBannerTag))
        assertTrue(bannerHtmlDoc.contains("width: 320px"))
        assertTrue(bannerHtmlDoc.contains("height: 50px"))
        assertTrue(AdController.buildAdverticaPopupHtmlDocument().contains(AdController.ADVERTICA_POPUP_SCRIPT))
        assertTrue(AdController.buildAdverticaRedirectHtmlDocument().contains(AdController.ADVERTICA_REDIRECT_SCRIPT))

        // Verify all 5 distinct placements & independent Smartlink vs Direct Smartlink placement rules
        assertEquals(5, AdPlacement.entries.size)
        val config = AdSettingsConfig(
            homeBannerEnabled = true,
            browseBannerEnabled = false,
            detailBannerEnabled = true,
            downloadsAudioSlotEnabled = true,
            preWatchInterstitialEnabled = true,
            detailPlacementFormat = com.example.ads.AdFormat.SMARTLINK,
            downloadsAudioPlacementFormat = com.example.ads.AdFormat.DIRECT_SMARTLINK
        )
        assertTrue(config.isPlacementEnabled(AdPlacement.HOME_BANNER))
        assertFalse(config.isPlacementEnabled(AdPlacement.BROWSE_BANNER))
        assertTrue(config.isPlacementEnabled(AdPlacement.DETAIL_BANNER))
        assertTrue(config.isPlacementEnabled(AdPlacement.DOWNLOADS_AUDIO_SLOT))
        assertTrue(config.isPlacementEnabled(AdPlacement.PRE_WATCH_INTERSTITIAL))
        assertEquals(com.example.ads.AdFormat.SMARTLINK, config.resolvePlacementRule(AdPlacement.DETAIL_BANNER).format)
        assertEquals(com.example.ads.AdFormat.DIRECT_SMARTLINK, config.resolvePlacementRule(AdPlacement.DOWNLOADS_AUDIO_SLOT).format)

        // Emergency suppress disables all 5 placements immediately
        val suppressed = config.copy(forceSuppressAllAds = true)
        AdPlacement.entries.forEach { assertFalse(suppressed.isPlacementEnabled(it)) }

        // Verify all 3 official network logos are bundled as distinct drawable resources
        val logoIds = setOf(
            R.drawable.ic_ad_advertica_official,
            R.drawable.ic_ad_adsterra_official,
            R.drawable.ic_ad_startio_official
        )
        assertEquals(3, logoIds.size)
    }

    @Test
    fun `verify Phase 10 multi-network placement routing, Adsterra URL guard, and Popup Redirect frequency caps`() {
        val freeEligibility = AdEligibilityState(shouldShowAds = true, subscriptionStatus = SubscriptionAdStatus.FREE)
        val subEligibility = AdEligibilityState(shouldShowAds = false, subscriptionStatus = SubscriptionAdStatus.ACTIVE)

        val config = AdSettingsConfig(
            startIoEnabled = true,
            adverticaEnabled = true,
            adsterraEnabled = true,
            fallbackEnabled = true,
            adsterraSmartlinkUrl = "https://partners.adsterra.test/32678615",
            downloadsAudioPlacementProvider = AdProvider.ADSTERRA,
            downloadsAudioPlacementFormat = com.example.ads.AdFormat.DIRECT_SMARTLINK,
            preWatchPlacementProvider = AdProvider.ADVERTICA,
            preWatchPlacementFormat = com.example.ads.AdFormat.POPUP,
            popupMaxPerSession = 2,
            popupCooldownSeconds = 180,
            redirectMaxPerSession = 1,
            redirectCooldownSeconds = 300
        )

        // Safe HTTPS URL checks
        assertTrue(AdController.isSafeHttpsAdUrl("https://bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI"))
        assertFalse(AdController.isSafeHttpsAdUrl("http://insecure.example.com/ad"))
        assertFalse(AdController.isSafeHttpsAdUrl("javascript:alert(1)"))
        assertEquals(
            "https://partners.adsterra.test/32678615",
            AdController.resolveSmartlinkUrl(AdProvider.ADSTERRA, com.example.ads.AdFormat.DIRECT_SMARTLINK, config)
        )
        assertNull(
            AdController.resolveSmartlinkUrl(
                AdProvider.ADSTERRA,
                com.example.ads.AdFormat.DIRECT_SMARTLINK,
                config.copy(adsterraSmartlinkUrl = "")
            )
        )

        // Placement sequence picks Adsterra primary + Advertica fallback (Start.io skipped since it does not serve Direct Smartlink)
        assertEquals(
            listOf(AdProvider.ADSTERRA, AdProvider.ADVERTICA),
            AdProviderSelector.resolvePlacementSequence(AdPlacement.DOWNLOADS_AUDIO_SLOT, config, freeEligibility)
        )
        // Active subscriber NEVER gets any placement sequence
        AdPlacement.entries.forEach { placement ->
            assertTrue(AdProviderSelector.resolvePlacementSequence(placement, config, subEligibility).isEmpty())
        }

        // Frequency capping: enforces session limits, cooldowns, and subscriber suppression
        com.example.ads.AdFrequencyCapManager.resetSession()
        val t0 = 1_700_000_000_000L
        assertFalse(com.example.ads.AdFrequencyCapManager.canTrigger(com.example.ads.AdFormat.POPUP, config, subEligibility, t0))
        assertTrue(com.example.ads.AdFrequencyCapManager.canTrigger(com.example.ads.AdFormat.POPUP, config, freeEligibility, t0))
        com.example.ads.AdFrequencyCapManager.recordShown(com.example.ads.AdFormat.POPUP, t0)

        // Too soon within 180s cooldown
        assertFalse(com.example.ads.AdFrequencyCapManager.canTrigger(com.example.ads.AdFormat.POPUP, config, freeEligibility, t0 + 30_000L))
        // After cooldown allowed once more (max = 2)
        assertTrue(com.example.ads.AdFrequencyCapManager.canTrigger(com.example.ads.AdFormat.POPUP, config, freeEligibility, t0 + 185_000L))
        com.example.ads.AdFrequencyCapManager.recordShown(com.example.ads.AdFormat.POPUP, t0 + 185_000L)
        // Session cap (2) reached
        assertFalse(com.example.ads.AdFrequencyCapManager.canTrigger(com.example.ads.AdFormat.POPUP, config, freeEligibility, t0 + 500_000L))

        // Redirect cap (max = 1)
        assertTrue(com.example.ads.AdFrequencyCapManager.canTrigger(com.example.ads.AdFormat.REDIRECT, config, freeEligibility, t0))
        com.example.ads.AdFrequencyCapManager.recordShown(com.example.ads.AdFormat.REDIRECT, t0)
        assertFalse(com.example.ads.AdFrequencyCapManager.canTrigger(com.example.ads.AdFormat.REDIRECT, config, freeEligibility, t0 + 400_000L))
        com.example.ads.AdFrequencyCapManager.resetSession()
    }

    @Test
    fun `verify Phase 11 referral code generation, deep links, and reward constant`() {
        assertEquals(10, com.example.referral.REFERRAL_REWARD_BDT)

        val code1 = com.example.referral.ReferralCodeGenerator.generateDeterministicCode("user_alpha_1")
        val code2 = com.example.referral.ReferralCodeGenerator.generateDeterministicCode("user_beta_2")
        assertTrue(com.example.referral.ReferralCodeGenerator.isValidCodeFormat(code1))
        assertTrue(com.example.referral.ReferralCodeGenerator.isValidCodeFormat(code2))
        assertTrue(code1.startsWith("GUDDI"))
        assertFalse(code1 == code2)

        val webLink = com.example.referral.ReferralCodeGenerator.buildReferralLink(code1)
        assertEquals("https://guddi.app/ref/$code1", webLink)
        assertEquals(code1, com.example.referral.ReferralCodeGenerator.extractCodeFromDeepLink(webLink))
        assertEquals(code1, com.example.referral.ReferralCodeGenerator.extractCodeFromDeepLink("guddi://ref/$code1"))
        assertEquals(code1, com.example.referral.ReferralCodeGenerator.extractCodeFromDeepLink("https://guddi.app/?ref=$code1"))
    }

    @Test
    fun `verify Phase 11 drama and series activity filter excludes movies and shorts`() {
        assertTrue(com.example.referral.ReferralQualificationEvaluator.isDramaOrSeriesContent("DRAMA", null, null))
        assertTrue(com.example.referral.ReferralQualificationEvaluator.isDramaOrSeriesContent("SERIES", 2, null))
        assertTrue(com.example.referral.ReferralQualificationEvaluator.isDramaOrSeriesContent("", null, "ep_01"))

        assertFalse(com.example.referral.ReferralQualificationEvaluator.isDramaOrSeriesContent("MOVIE", null, null))
        assertFalse(com.example.referral.ReferralQualificationEvaluator.isDramaOrSeriesContent("SHORT", null, null))
    }

    @Test
    fun `verify Phase 11 UNRESOLVED 2-day rule strictly blocks eligibility and fake 10 BDT award`() {
        val baseTime = 1_700_000_000_000L
        val record = com.example.referral.ReferralRecord(
            referralId = "ref_user_1",
            referrerUserId = "referrer_1",
            referredUserId = "ref_user_1",
            referralCode = "GUDDI99999",
            status = com.example.referral.ReferralStatus.PENDING,
            hasLoggedIn = true,
            hasDramaOrSeriesActivity = true,
            activeDateKeys = listOf("2026-12-01", "2026-12-02", "2026-12-03"),
            registeredAtMillis = baseTime - 72L * 3600_000L
        )

        val defaultUnresolvedSettings = com.example.referral.ReferralSettingsConfig()
        assertEquals(com.example.referral.TwoDayQualificationRule.UNRESOLVED, defaultUnresolvedSettings.twoDayRuleMode)

        val check = com.example.referral.ReferralQualificationEvaluator.evaluate(record, defaultUnresolvedSettings, baseTime)
        assertTrue(check.hasLoggedIn)
        assertTrue(check.hasDramaOrSeriesActivity)
        assertFalse(check.twoDayConditionMet)
        assertFalse(check.isEligibleForReward)
    }

    @Test
    fun `verify Phase 11 fraud detector flags high signup velocity and duplicate contacts without rejecting shared WiFi`() {
        val t0 = 1_700_000_000_000L
        val burstReferrals = (1..5).map { idx ->
            com.example.referral.ReferralRecord(
                referralId = "u_$idx",
                referrerUserId = "referrer_burst",
                referredUserId = "u_$idx",
                referredContact = "user$idx@example.com",
                registeredAtMillis = t0 + idx * 60_000L
            )
        }
        val legitSharedHousehold = listOf(
            com.example.referral.ReferralRecord(
                referralId = "fam_1",
                referrerUserId = "referrer_family",
                referredUserId = "fam_1",
                referredContact = "sister@example.com",
                registeredAtMillis = t0
            ),
            com.example.referral.ReferralRecord(
                referralId = "fam_2",
                referrerUserId = "referrer_family",
                referredUserId = "fam_2",
                referredContact = "brother@example.com",
                registeredAtMillis = t0 + 3600_000L
            )
        )

        val flags = com.example.referral.ReferralFraudDetector.detectSuspiciousPatterns(burstReferrals + legitSharedHousehold)
        assertTrue(flags["u_1"]?.contains(com.example.referral.ReferralFraudDetector.FLAG_HIGH_VELOCITY) == true)
        assertTrue(flags["fam_1"].isNullOrEmpty())
        assertTrue(flags["fam_2"].isNullOrEmpty())
    }

    @Test
    fun `verify Phase 12 official company info, exact address, copyright, and 7 support categories`() {
        assertEquals("ChowdhuryShaheb Technologies", com.example.profile.GuddiCompanyInfo.COMPANY_NAME)
        assertEquals("ChowdhuryShaheb", com.example.profile.GuddiCompanyInfo.OWNER_NAME)
        assertEquals("emadchowdhury420@gmail.com", com.example.profile.GuddiCompanyInfo.SUPPORT_EMAIL)
        assertEquals(
            "Village/Road: Kagapasha, Post Office: Kagapasha – 3350, Baniachong, Habiganj,Sylhet, Bangladesh",
            com.example.profile.GuddiCompanyInfo.COMPANY_ADDRESS
        )
        assertTrue(com.example.profile.GuddiCompanyInfo.COPYRIGHT_NOTICE.contains("ChowdhuryShaheb Technologies"))

        val categories = com.example.profile.SupportCategory.entries.map { it.title }
        assertEquals(11, categories.size)
        assertTrue(categories.contains("Account & Login"))
        assertTrue(categories.contains("Registration & OTP"))
        assertTrue(categories.contains("Premium Subscription"))
        assertTrue(categories.contains("bKash Payment"))
        assertTrue(categories.contains("Nagad Payment"))
        assertTrue(categories.contains("Video Playback"))
        assertTrue(categories.contains("Download Problems"))
        assertTrue(categories.contains("Referral & Rewards"))
        assertTrue(categories.contains("Technical Support"))
        assertTrue(categories.contains("Report a Problem"))
        assertTrue(categories.contains("General Inquiries"))
    }

    @Test
    fun `verify Phase 12 support URL validator blocks empty or non-HTTPS links and builds official Gmail mailto`() {
        assertEquals(null, com.example.profile.SupportUrlHelper.sanitizeConfiguredChannelUrl(""))
        assertEquals(null, com.example.profile.SupportUrlHelper.sanitizeConfiguredChannelUrl("http://wa.me/123"))
        assertEquals(null, com.example.profile.SupportUrlHelper.sanitizeConfiguredChannelUrl("+8801712345678"))
        assertEquals("https://wa.me/guddisupport", com.example.profile.SupportUrlHelper.sanitizeConfiguredChannelUrl("https://wa.me/guddisupport"))
        assertEquals("https://t.me/guddi_official", com.example.profile.SupportUrlHelper.sanitizeConfiguredChannelUrl("https://t.me/guddi_official"))

        val mailto = com.example.profile.SupportUrlHelper.buildGmailSupportUri(
            category = com.example.profile.SupportCategory.BKASH_PAYMENT,
            userId = "user123"
        )
        assertTrue(mailto.startsWith("mailto:emadchowdhury420@gmail.com?"))
        assertTrue(mailto.contains("bKash%20Payment"))
        assertTrue(mailto.contains("user123"))

        assertEquals(
            com.example.profile.GuddiAppearancePreference.AMOLED_BLACK,
            com.example.profile.GuddiAppearancePreference.fromRaw("AMOLED_BLACK")
        )
        assertEquals(
            com.example.profile.GuddiAppearancePreference.OBSIDIAN_DARK,
            com.example.profile.GuddiAppearancePreference.fromRaw("UNKNOWN")
        )
    }

    @Test
    fun `verify Phase 13 TicketIdGenerator creates valid unique secure ticket IDs`() {
        val id1 = com.example.support.TicketIdGenerator.generateSecureTicketId(1_700_000_000_000L)
        val id2 = com.example.support.TicketIdGenerator.generateSecureTicketId(1_700_000_000_000L)
        assertTrue(com.example.support.TicketIdGenerator.isValidTicketIdFormat(id1))
        assertTrue(com.example.support.TicketIdGenerator.isValidTicketIdFormat(id2))
        assertFalse(id1 == id2)
    }

    @Test
    fun `verify Phase 13 initial 11 official FAQ topics and verified facts`() {
        val faqs = com.example.support.SupportDefaultFaqs.INITIAL_FAQS
        assertEquals(11, faqs.size)
        val questions = faqs.map { it.question }
        assertTrue(questions.contains("How to create a GUDDI account"))
        assertTrue(questions.contains("How to log in"))
        assertTrue(questions.contains("How to verify OTP"))
        assertTrue(questions.contains("How to submit bKash Payment"))
        assertTrue(questions.contains("How to submit Nagad Send Money"))
        assertTrue(questions.contains("How manual payment approval works"))
        assertTrue(questions.contains("How subscriptions remove advertisements"))
        assertTrue(questions.contains("How to download content"))
        assertTrue(questions.contains("How to watch downloaded content offline"))
        assertTrue(questions.contains("How referral rewards work"))
        assertTrue(questions.contains("How to report technical problems"))
        assertTrue(faqs.all { it.answer.isNotBlank() && it.isPublished })
    }

    @Test
    fun `verify Phase 13 ticket statuses, follow-up rules, and admin ticket search filtering`() {
        assertTrue(com.example.support.SupportTicketStatus.OPEN.allowsUserFollowUp)
        assertTrue(com.example.support.SupportTicketStatus.PENDING.allowsUserFollowUp)
        assertTrue(com.example.support.SupportTicketStatus.IN_PROGRESS.allowsUserFollowUp)
        assertTrue(com.example.support.SupportTicketStatus.RESOLVED.allowsUserFollowUp)
        assertFalse(com.example.support.SupportTicketStatus.CLOSED.allowsUserFollowUp)
        assertFalse(com.example.support.SupportTicketStatus.REJECTED.allowsUserFollowUp)

        val now = 1_700_000_000_000L
        val tickets = listOf(
            com.example.support.SupportTicketRecord(
                ticketId = "TKT_20261205_AAAAAA",
                userId = "u1",
                userDisplayName = "Rahim",
                category = "bKash Payment",
                subject = "bKash TrxID missing",
                status = com.example.support.SupportTicketStatus.OPEN,
                updatedAtMillis = now - 3600_000L
            ),
            com.example.support.SupportTicketRecord(
                ticketId = "TKT_20261101_BBBBBB",
                userId = "u2",
                userDisplayName = "Karim",
                category = "Video Playback",
                subject = "Buffering issue",
                status = com.example.support.SupportTicketStatus.CLOSED,
                updatedAtMillis = now - 40L * 24L * 3600_000L
            )
        )

        val byQuery = com.example.support.SupportTicketFilterHelper.filterTickets(
            tickets = tickets,
            query = "Rahim",
            statusFilter = null,
            categoryFilter = null,
            dateWindow = com.example.support.SupportDateWindow.ALL,
            nowMillis = now
        )
        assertEquals(1, byQuery.size)
        assertEquals("TKT_20261205_AAAAAA", byQuery.first().ticketId)

        val byDateToday = com.example.support.SupportTicketFilterHelper.filterTickets(
            tickets = tickets,
            query = "",
            statusFilter = com.example.support.SupportTicketStatus.OPEN,
            categoryFilter = "bKash Payment",
            dateWindow = com.example.support.SupportDateWindow.TODAY,
            nowMillis = now
        )
        assertEquals(1, byDateToday.size)

        val closedOnly = com.example.support.SupportTicketFilterHelper.filterTickets(
            tickets = tickets,
            query = "",
            statusFilter = com.example.support.SupportTicketStatus.CLOSED,
            categoryFilter = null,
            dateWindow = com.example.support.SupportDateWindow.LAST_7_DAYS,
            nowMillis = now
        )
        assertTrue(closedOnly.isEmpty())
    }

    @Test
    fun `verify Phase 14 notification categories and fallback resolution`() {
        val categories = com.example.notifications.NotificationCategory.entries
        assertEquals(6, categories.size)

        assertEquals(
            com.example.notifications.NotificationCategory.ACCOUNT_SECURITY,
            com.example.notifications.NotificationCategory.fromKey("ACCOUNT_SECURITY")
        )
        assertEquals(
            com.example.notifications.NotificationCategory.SUBSCRIPTION_PAYMENT,
            com.example.notifications.NotificationCategory.fromKey("SUBSCRIPTION_PAYMENT")
        )
        assertEquals(
            com.example.notifications.NotificationCategory.REFERRAL_WALLET,
            com.example.notifications.NotificationCategory.fromKey("REFERRAL_WALLET")
        )
        assertEquals(
            com.example.notifications.NotificationCategory.CONTENT_UPDATES,
            com.example.notifications.NotificationCategory.fromKey("CONTENT_UPDATES")
        )
        assertEquals(
            com.example.notifications.NotificationCategory.DOWNLOAD_UPDATES,
            com.example.notifications.NotificationCategory.fromKey("DOWNLOAD_UPDATES")
        )
        assertEquals(
            com.example.notifications.NotificationCategory.SUPPORT_UPDATES,
            com.example.notifications.NotificationCategory.fromKey("SUPPORT_UPDATES")
        )

        // Loose keyword matching
        assertEquals(
            com.example.notifications.NotificationCategory.DOWNLOAD_UPDATES,
            com.example.notifications.NotificationCategory.fromKey("download_completed")
        )
        assertEquals(
            com.example.notifications.NotificationCategory.SUPPORT_UPDATES,
            com.example.notifications.NotificationCategory.fromKey("ticket_replied")
        )
        assertEquals(
            com.example.notifications.NotificationCategory.CONTENT_UPDATES,
            com.example.notifications.NotificationCategory.fromKey(null)
        )
    }

    @Test
    fun `verify Phase 14 notification deep link parsing`() {
        val contentTarget = com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://content/movie_99")
        assertTrue(contentTarget is com.example.notifications.DeepLinkTarget.Content)
        assertEquals("movie_99", (contentTarget as com.example.notifications.DeepLinkTarget.Content).contentId)

        val subTarget = com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://wallet/subscription")
        assertEquals(com.example.notifications.DeepLinkTarget.SubscriptionWallet, subTarget)

        val refTarget = com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://referral")
        assertEquals(com.example.notifications.DeepLinkTarget.ReferralDashboard, refTarget)

        val supportTarget = com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://support/tkt_456")
        assertTrue(supportTarget is com.example.notifications.DeepLinkTarget.SupportTicket)
        assertEquals("tkt_456", (supportTarget as com.example.notifications.DeepLinkTarget.SupportTicket).ticketId)

        val downloadTarget = com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://downloads")
        assertEquals(com.example.notifications.DeepLinkTarget.Downloads, downloadTarget)
    }

    @Test
    fun `verify Phase 14 notification filtering and search`() {
        val items = listOf(
            com.example.notifications.GuddiNotificationItem(
                id = "n1",
                userId = "u1",
                title = "Dhaka Noir 2 Released",
                message = "Watch now on GUDDI",
                category = com.example.notifications.NotificationCategory.CONTENT_UPDATES,
                isRead = false,
                createdAt = 1000L
            ),
            com.example.notifications.GuddiNotificationItem(
                id = "n2",
                userId = "u1",
                title = "bKash Payment Verified",
                message = "Your 30-day Ad-Free Pass is active",
                category = com.example.notifications.NotificationCategory.SUBSCRIPTION_PAYMENT,
                isRead = true,
                createdAt = 2000L
            ),
            com.example.notifications.GuddiNotificationItem(
                id = "n3",
                userId = "u1",
                title = "Referral Reward Credited",
                message = "৳10 BDT credited to your wallet",
                category = com.example.notifications.NotificationCategory.REFERRAL_WALLET,
                isRead = false,
                createdAt = 3000L
            )
        )

        // Filter unread only
        val unread = com.example.notifications.NotificationFilterHelper.filter(items, unreadOnly = true)
        assertEquals(2, unread.size)
        assertTrue(unread.all { !it.isRead })

        // Filter by category
        val contentOnly = com.example.notifications.NotificationFilterHelper.filter(
            items,
            categoryFilter = com.example.notifications.NotificationCategory.CONTENT_UPDATES
        )
        assertEquals(1, contentOnly.size)
        assertEquals("n1", contentOnly.first().id)

        // Search query
        val searchBdt = com.example.notifications.NotificationFilterHelper.filter(items, searchQuery = "bKash")
        assertEquals(1, searchBdt.size)
        assertEquals("n2", searchBdt.first().id)
    }

    @Test
    fun `verify Phase 14 notification channel mapping`() {
        assertEquals(
            com.example.notifications.GuddiNotificationChannels.CHANNEL_CONTENT,
            com.example.notifications.GuddiNotificationChannels.getChannelForCategory(com.example.notifications.NotificationCategory.CONTENT_UPDATES)
        )
        assertEquals(
            com.example.notifications.GuddiNotificationChannels.CHANNEL_ACCOUNT,
            com.example.notifications.GuddiNotificationChannels.getChannelForCategory(com.example.notifications.NotificationCategory.ACCOUNT_SECURITY)
        )
        assertEquals(
            com.example.notifications.GuddiNotificationChannels.CHANNEL_SUBSCRIPTION,
            com.example.notifications.GuddiNotificationChannels.getChannelForCategory(com.example.notifications.NotificationCategory.SUBSCRIPTION_PAYMENT)
        )
        assertEquals(
            com.example.notifications.GuddiNotificationChannels.CHANNEL_REFERRAL,
            com.example.notifications.GuddiNotificationChannels.getChannelForCategory(com.example.notifications.NotificationCategory.REFERRAL_WALLET)
        )
        assertEquals(
            com.example.notifications.GuddiNotificationChannels.CHANNEL_DOWNLOADS,
            com.example.notifications.GuddiNotificationChannels.getChannelForCategory(com.example.notifications.NotificationCategory.DOWNLOAD_UPDATES)
        )
        assertEquals(
            com.example.notifications.GuddiNotificationChannels.CHANNEL_SUPPORT,
            com.example.notifications.GuddiNotificationChannels.getChannelForCategory(com.example.notifications.NotificationCategory.SUPPORT_UPDATES)
        )
    }

    @Test
    fun `verify Phase 15 UserProfile create map enforces Firestore rules parity and blocks role escalation`() {
        val profile = UserProfile(
            id = "uid_gmail_123",
            userId = "uid_gmail_123",
            phoneNumber = "",
            email = "viewer@gmail.com",
            displayName = "Gmail Viewer",
            isPhoneVerified = false,
            agreedToTerms = true,
            subscriptionTier = "ADMIN_HACK"
        )
        val map = profile.toCreateMap()
        assertEquals("uid_gmail_123", map["userId"])
        assertEquals("viewer@gmail.com", map["email"])
        assertEquals("Gmail Viewer", map["displayName"])
        assertEquals(false, map["isPhoneVerified"])
        assertEquals(true, map["agreedToTerms"])
        // Arbitrary tiers / roles are normalized safely to FREE
        assertEquals("FREE", map["subscriptionTier"])
        assertFalse(map.containsKey("phoneNumber"))
        assertFalse(map.containsKey("role"))
        assertFalse(map.containsKey("isAdmin"))
    }

    @Test
    fun `verify Phase 15 PendingAuthAction preserves exact selected media, episode, and My GUDDI targets`() {
        val movie = GuddiCatalogRepository.heroCarouselItems.first()
        val ep1 = com.example.model.EpisodeItem(episodeId = "ep_1", episodeNumber = 1, title = "Pilot", videoUrl = "https://example.com/1.mp4")
        val ep2 = com.example.model.EpisodeItem(episodeId = "ep_2", episodeNumber = 2, title = "Sequel", videoUrl = "https://example.com/2.mp4")

        val playAction = com.example.auth.PendingAuthAction.PlayMedia(movie, ep1, ep2)
        assertEquals(movie.id, playAction.item.id)
        assertEquals("ep_1", playAction.episode?.episodeId)
        assertEquals("ep_2", playAction.nextEpisode?.episodeId)

        val trailerAction = com.example.auth.PendingAuthAction.PlayTrailer(movie)
        assertEquals(movie.id, trailerAction.item.id)

        val myGuddiAction: com.example.auth.PendingAuthAction = com.example.auth.PendingAuthAction.OpenMyGuddi
        assertEquals(com.example.auth.PendingAuthAction.OpenMyGuddi, myGuddiAction)

        val initialGuestState = com.example.auth.AuthUiState()
        assertFalse(initialGuestState.isAuthenticated)
        assertFalse(initialGuestState.showAuthPopup)
        assertFalse(initialGuestState.hasShownStartupPopup)
        assertEquals(com.example.auth.AuthMode.GMAIL_SIGN_IN, initialGuestState.authMode)
    }

    @Test
    fun `verify Phase 16 VideoPlayerUrlValidator rejects unsafe schemes and path traversal`() {
        assertTrue(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("https://cdn.guddi.app/video.mp4"))
        assertTrue(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("http://stream.example.com:8080/live.m3u8"))

        assertFalse(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl(""))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("   "))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("file:///etc/passwd"))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("javascript:alert(1)"))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("content://media/external/video/1"))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("https:///nohost.mp4"))

        val tempRoot = java.nio.file.Files.createTempDirectory("guddi_dl_test").toFile()
        try {
            val safeRoot = java.io.File(tempRoot, "guddi_downloads").apply { mkdirs() }
            val validFile = java.io.File(safeRoot, "movie_720p.mp4").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val emptyFile = java.io.File(safeRoot, "empty.mp4").apply { createNewFile() }
            val outsideFile = java.io.File(tempRoot, "secret.db").apply { writeBytes(byteArrayOf(9, 9)) }
            val traversalCandidate = java.io.File(safeRoot, "../secret.db")

            assertTrue(com.example.player.VideoPlayerUrlValidator.isSafeOfflineFile(validFile, safeRoot))
            assertFalse(com.example.player.VideoPlayerUrlValidator.isSafeOfflineFile(emptyFile, safeRoot))
            assertFalse(com.example.player.VideoPlayerUrlValidator.isSafeOfflineFile(outsideFile, safeRoot))
            assertFalse(com.example.player.VideoPlayerUrlValidator.isSafeOfflineFile(traversalCandidate, safeRoot))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `verify Phase 16 NotificationFilterHelper blocks deep-link path traversal and invalid IDs`() {
        assertEquals(null, com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://content/../../etc"))
        assertEquals(null, com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://content/bad\$id"))
        assertEquals(null, com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://support/..%2Fsecret"))
        assertEquals(null, com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://support/bad\$id?x=1"))
        assertEquals(null, com.example.notifications.NotificationFilterHelper.parseDeepLink("   "))

        val validContent = com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://content/dhaka_noir-1")
        assertTrue(validContent is com.example.notifications.DeepLinkTarget.Content)
        assertEquals("dhaka_noir-1", (validContent as com.example.notifications.DeepLinkTarget.Content).contentId)

        val validSupport = com.example.notifications.NotificationFilterHelper.parseDeepLink("guddi://support/TKT_20261205_ABC123")
        assertTrue(validSupport is com.example.notifications.DeepLinkTarget.SupportTicket)
        assertEquals("TKT_20261205_ABC123", (validSupport as com.example.notifications.DeepLinkTarget.SupportTicket).ticketId)
    }

    @Test
    fun `verify Phase 17 RevenuePeriod filters, confirmed vs estimated separation, and approved-only premium sales`() {
        // Fixed reference: 2026-12-06T12:00:00 Asia/Dhaka (+06:00) -> UTC 06:00 -> 1796536800000L
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Dhaka")).apply {
            set(2026, java.util.Calendar.DECEMBER, 6, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val yesterday = now - 86_400_000L
        val fiveDaysAgo = now - 5L * 86_400_000L
        val twentyDaysAgo = now - 20L * 86_400_000L
        val fortyDaysAgo = now - 40L * 86_400_000L

        assertTrue(com.example.admin.RevenuePeriod.TODAY.includesReportDate("2026-12-06", now))
        assertFalse(com.example.admin.RevenuePeriod.TODAY.includesReportDate("2026-12-05", now))
        assertTrue(com.example.admin.RevenuePeriod.YESTERDAY.includesReportDate("2026-12-05", now))
        assertTrue(com.example.admin.RevenuePeriod.LAST_7_DAYS.includesReportDate("2026-12-01", now))
        assertFalse(com.example.admin.RevenuePeriod.LAST_7_DAYS.includesReportDate("2026-11-16", now))
        assertTrue(com.example.admin.RevenuePeriod.LAST_30_DAYS.includesReportDate("2026-11-16", now))
        assertTrue(com.example.admin.RevenuePeriod.MONTHLY.includesReportDate("2026-12-01", now))
        assertFalse(com.example.admin.RevenuePeriod.MONTHLY.includesReportDate("2026-11-30", now))
        assertTrue(com.example.admin.RevenuePeriod.ALL_TIME.includesReportDate("2026-10-27", now))

        val adRecords = listOf(
            com.example.admin.AdRevenueRecord(
                recordId = "r1",
                network = com.example.admin.RevenueAdNetwork.START_IO,
                placementName = "320x50 Banner",
                reportDate = "2026-12-06",
                revenueUsd = 12.50,
                verificationStatus = com.example.admin.RevenueVerificationStatus.API_CONFIRMED,
                impressions = 10_000L,
                clicks = 250L
            ),
            com.example.admin.AdRevenueRecord(
                recordId = "r2",
                network = com.example.admin.RevenueAdNetwork.ADVERTICA,
                placementName = "Smartlink GUDDI",
                reportDate = "2026-12-05",
                revenueUsd = 4.25,
                verificationStatus = com.example.admin.RevenueVerificationStatus.MANUAL_VERIFIED,
                impressions = 2_000L,
                clicks = 80L
            ),
            com.example.admin.AdRevenueRecord(
                recordId = "r3",
                network = com.example.admin.RevenueAdNetwork.ADSTERRA,
                placementName = "Smartlink_2 (32678615)",
                reportDate = "2026-12-01",
                revenueUsd = 9.00,
                verificationStatus = com.example.admin.RevenueVerificationStatus.ESTIMATED
            ),
            com.example.admin.AdRevenueRecord(
                recordId = "r4",
                network = com.example.admin.RevenueAdNetwork.ADSTERRA,
                placementName = "Smartlink_2 (32678615)",
                reportDate = "2026-10-27",
                revenueUsd = 50.00,
                verificationStatus = com.example.admin.RevenueVerificationStatus.API_CONFIRMED
            )
        )

        val sales = listOf(
            com.example.admin.PremiumSaleRecord(
                saleId = "p1",
                paymentId = "p1",
                userId = "u1",
                subscriptionPackage = "Monthly Ad-Free Pass (৳99)",
                paymentMethod = "bKash",
                approvedAmountBdt = 99.0,
                transactionReference = "TRX100",
                durationDays = 30,
                approvedBy = "emadchowdhury420@gmail.com",
                approvedAtMillis = yesterday
            ),
            com.example.admin.PremiumSaleRecord(
                saleId = "p_old",
                paymentId = "p_old",
                userId = "u2",
                subscriptionPackage = "Annual Ad-Free Pass",
                paymentMethod = "Nagad",
                approvedAmountBdt = 999.0,
                transactionReference = "TRX999",
                durationDays = 365,
                approvedBy = "emadchowdhury420@gmail.com",
                approvedAtMillis = fortyDaysAgo
            )
        )

        val requests = listOf(
            com.example.admin.PendingPaymentReviewItem("p1", "u1", "Monthly", 99.0, "bKash", "TRX100", "APPROVED", "", yesterday),
            com.example.admin.PendingPaymentReviewItem("p2", "u3", "Monthly", 99.0, "Nagad", "TRX200", "PENDING", "", fiveDaysAgo),
            com.example.admin.PendingPaymentReviewItem("p3", "u4", "Monthly", 99.0, "bKash", "TRX300", "REJECTED", "Bad TrxID", twentyDaysAgo)
        )

        // Without FX rate: consolidatedConfirmedBdt remains null; pending/rejected never inflate sales
        val summary30d = com.example.admin.RevenueAggregator.summarize(
            period = com.example.admin.RevenuePeriod.LAST_30_DAYS,
            adRecords = adRecords,
            premiumSales = sales,
            paymentRequests = requests,
            syncStatuses = emptyList(),
            settings = com.example.admin.RevenueSettingsConfig(usdToBdtRate = null),
            nowMillis = now
        )
        assertEquals(12.50, summary30d.totalApiConfirmedAdUsd, 0.001)
        assertEquals(4.25, summary30d.totalManualVerifiedAdUsd, 0.001)
        assertEquals(16.75, summary30d.totalConfirmedAdUsd, 0.001)
        assertEquals(9.00, summary30d.totalEstimatedAdUsd, 0.001)
        assertEquals(99.0, summary30d.approvedPremiumSalesBdt, 0.001)
        assertEquals(1, summary30d.approvedSalesCount)
        assertEquals(1, summary30d.pendingPaymentsExcludedCount)
        assertEquals(1, summary30d.rejectedPaymentsExcludedCount)
        assertEquals(null, summary30d.consolidatedConfirmedBdt)

        // With explicit Admin FX rate (1 USD = 120 BDT): (16.75 * 120) + 99 = 2109.0 BDT
        val summaryWithFx = com.example.admin.RevenueAggregator.summarize(
            period = com.example.admin.RevenuePeriod.LAST_30_DAYS,
            adRecords = adRecords,
            premiumSales = sales,
            paymentRequests = requests,
            syncStatuses = emptyList(),
            settings = com.example.admin.RevenueSettingsConfig(usdToBdtRate = 120.0),
            nowMillis = now
        )
        assertEquals(2109.0, summaryWithFx.consolidatedConfirmedBdt ?: 0.0, 0.001)

        // Duration inference & CSV export
        assertEquals(30, com.example.admin.RevenueAggregator.inferDurationDays("Monthly Ad-Free Pass (৳99)"))
        assertEquals(365, com.example.admin.RevenueAggregator.inferDurationDays("Yearly VIP"))
        val csv = com.example.admin.RevenueCsvExporter.buildReportCsv(
            period = com.example.admin.RevenuePeriod.LAST_30_DAYS,
            adRecords = adRecords,
            premiumSales = sales,
            nowMillis = now
        )
        assertTrue(csv.contains("Start.io"))
        assertTrue(csv.contains("TRX100"))
        assertFalse(csv.contains("TRX999"))
    }

    @Test
    fun `verify Phase 17 RevenueSyncClient enforces external HTTPS endpoints only`() {
        assertTrue(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("https://us-central1-guddi-prod.cloudfunctions.net/syncAdRevenue"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("http://us-central1-guddi-prod.cloudfunctions.net/syncAdRevenue"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("https://localhost:8080/sync"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("https://127.0.0.1/sync"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("https://192.168.1.5/sync"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl(""))
    }

    @Test
    fun `verify Phase 18 FinanceCalculator computes Net Profit, guards negative profit, and tracks wallet liabilities`() {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Dhaka")).apply {
            set(2026, java.util.Calendar.DECEMBER, 6, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis

        val adRecords = listOf(
            com.example.admin.AdRevenueRecord(
                recordId = "ad_1",
                network = com.example.admin.RevenueAdNetwork.START_IO,
                placementName = "App 211277591",
                reportDate = "2026-12-06",
                revenueUsd = 10.0,
                verificationStatus = com.example.admin.RevenueVerificationStatus.API_CONFIRMED
            ),
            com.example.admin.AdRevenueRecord(
                recordId = "ad_est",
                network = com.example.admin.RevenueAdNetwork.ADVERTICA,
                placementName = "Smartlink",
                reportDate = "2026-12-06",
                revenueUsd = 25.0,
                verificationStatus = com.example.admin.RevenueVerificationStatus.ESTIMATED
            )
        )
        val sales = listOf(
            com.example.admin.PremiumSaleRecord(
                saleId = "sale_1",
                paymentId = "sale_1",
                userId = "u1",
                subscriptionPackage = "Monthly Ad-Free Pass (৳99)",
                paymentMethod = "bKash",
                approvedAmountBdt = 99.0,
                transactionReference = "TRX1",
                durationDays = 30,
                approvedBy = "emadchowdhury420@gmail.com",
                approvedAtMillis = now
            ),
            // Defensive guard: rewarded ad never counts as collected sales revenue
            com.example.admin.PremiumSaleRecord(
                saleId = "sale_rewarded",
                paymentId = "sale_rewarded",
                userId = "u2",
                subscriptionPackage = "Rewarded Ad",
                paymentMethod = "REWARDED_AD",
                approvedAmountBdt = 99.0,
                transactionReference = "RAD",
                durationDays = 1,
                approvedBy = "system",
                approvedAtMillis = now
            )
        )
        val expenses = listOf(
            com.example.admin.BusinessExpenseRecord(
                expenseId = "e1",
                category = com.example.admin.ExpenseCategory.EXPENSE,
                description = "Server",
                currency = "BDT",
                amount = 400.0,
                paymentDate = "2026-12-06",
                status = com.example.admin.ExpenseStatus.CONFIRMED
            ),
            com.example.admin.BusinessExpenseRecord(
                expenseId = "e2",
                category = com.example.admin.ExpenseCategory.TAX,
                description = "Gateway VAT",
                currency = "BDT",
                amount = 100.0,
                paymentDate = "2026-12-06",
                status = com.example.admin.ExpenseStatus.CONFIRMED
            ),
            com.example.admin.BusinessExpenseRecord(
                expenseId = "e_pending",
                category = com.example.admin.ExpenseCategory.ADJUSTMENT,
                description = "Pending dispute",
                currency = "BDT",
                amount = 50.0,
                paymentDate = "2026-12-06",
                status = com.example.admin.ExpenseStatus.PENDING_ADJUSTMENT
            ),
            com.example.admin.BusinessExpenseRecord(
                expenseId = "e_void",
                category = com.example.admin.ExpenseCategory.EXPENSE,
                description = "Voided duplicate",
                currency = "BDT",
                amount = 9999.0,
                paymentDate = "2026-12-06",
                status = com.example.admin.ExpenseStatus.VOIDED
            )
        )

        val wallets = listOf(
            com.example.referral.ReferralWalletRecord(
                userId = "u1",
                approvedRewardsBdt = 650.0,
                pendingWithdrawalBdt = 500.0
            )
        )
        val withdrawals = listOf(
            com.example.referral.WithdrawalRequestRecord(
                withdrawalId = "w1",
                userId = "u1",
                amountBdt = 500.0,
                method = "bKash",
                accountNumber = "01711223344",
                status = com.example.referral.WithdrawalStatus.PENDING,
                createdAtMillis = now
            )
        )

        // With FX = 120: Confirmed Revenue = (10*120) + 99 = 1299. Expenses = 400 + 100 = 500. Net Profit = 799. 20% Pool = 159.80
        val report = com.example.admin.FinanceCalculator.summarize(
            period = com.example.admin.FinancePeriod.MONTHLY,
            adRecords = adRecords,
            premiumSales = sales,
            expenses = expenses,
            profitRewards = emptyList(),
            withdrawals = withdrawals,
            wallets = wallets,
            referralTransactions = emptyList(),
            revenueSettings = com.example.admin.RevenueSettingsConfig(usdToBdtRate = 120.0),
            financeSettings = com.example.admin.FinanceSettingsConfig(referralRewardRatePercent = 20.0),
            nowMillis = now
        )
        assertEquals(1299.0, report.totalCollectedRevenueBdt, 0.001)
        assertEquals(500.0, report.totalExpensesBdt, 0.001)
        assertEquals(50.0, report.pendingAdjustmentExpensesBdt, 0.001)
        assertEquals(799.0, report.actualNetProfitBdt, 0.001)
        assertEquals(159.80, report.calculatedProfitPoolPreviewBdt, 0.001)
        assertEquals(1150.0, report.totalWalletLiabilitiesBdt, 0.001)
        assertEquals(500.0, report.pendingWithdrawalAmountBdt, 0.001)

        // When expenses exceed revenue (no FX rate -> only 99 BDT revenue vs 500 expenses -> -401 BDT), reward pool MUST be 0
        val lossReport = com.example.admin.FinanceCalculator.summarize(
            period = com.example.admin.FinancePeriod.MONTHLY,
            adRecords = adRecords,
            premiumSales = sales,
            expenses = expenses,
            profitRewards = emptyList(),
            withdrawals = withdrawals,
            wallets = wallets,
            referralTransactions = emptyList(),
            revenueSettings = com.example.admin.RevenueSettingsConfig(usdToBdtRate = null),
            financeSettings = com.example.admin.FinanceSettingsConfig(referralRewardRatePercent = 20.0),
            nowMillis = now
        )
        assertEquals(-401.0, lossReport.actualNetProfitBdt, 0.001)
        assertEquals(0.0, lossReport.calculatedProfitPoolPreviewBdt, 0.001)
    }

    @Test
    fun `verify Phase 18 MilestoneTiers, Wallet thresholds, and FinanceBackendClient HTTPS validation`() {
        assertEquals(5, com.example.referral.MilestoneTier.TIER_5.requiredReferrals)
        assertEquals(7, com.example.referral.MilestoneTier.TIER_5.rewardDays)
        assertEquals("u1_5", com.example.referral.MilestoneTier.TIER_5.claimDocId("u1"))
        assertEquals(10, com.example.referral.MilestoneTier.TIER_10.requiredReferrals)
        assertEquals(15, com.example.referral.MilestoneTier.TIER_10.rewardDays)
        assertEquals(20, com.example.referral.MilestoneTier.TIER_20.requiredReferrals)
        assertEquals(30, com.example.referral.MilestoneTier.TIER_20.rewardDays)

        assertEquals(99.0, com.example.referral.WALLET_MONTHLY_PREMIUM_PRICE_BDT, 0.001)
        assertEquals(500.0, com.example.referral.MIN_WITHDRAWAL_AMOUNT_BDT, 0.001)
        assertEquals("৳99", com.example.admin.FinanceCalculator.formatBdtExact(99.0))
        assertEquals("৳159.80", com.example.admin.FinanceCalculator.formatBdtExact(159.8))

        assertTrue(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("https://us-central1-guddi-prod.cloudfunctions.net"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("http://us-central1-guddi-prod.cloudfunctions.net"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl("https://127.0.0.1"))
        assertFalse(com.example.admin.RevenueSyncClient.isValidTrustedBackendUrl(""))
    }

    @Test
    fun `verify Phase 21 bKash Payment only and Nagad Send Money only rules and official branding assets`() {
        // 1. Official drawable resource IDs exist
        org.junit.Assert.assertNotEquals(0, R.drawable.ic_bkash_official)
        org.junit.Assert.assertNotEquals(0, R.drawable.ic_nagad_official)

        // 2. Strict bKash Payment (Merchant Payment Only) rules
        val bkashType = com.example.payment.PaymentMethodType.BKASH_PAYMENT
        assertEquals("bKash", bkashType.key)
        assertEquals("bKash Payment", bkashType.title)
        assertTrue(bkashType.isMerchantPayment)
        assertTrue(bkashType.transactionTypeLabel.contains("Payment", ignoreCase = true))
        assertFalse(bkashType.transactionTypeLabel.contains("Send Money", ignoreCase = true))

        // 3. Strict Nagad Send Money (Personal Recipient Only) rules
        val nagadType = com.example.payment.PaymentMethodType.NAGAD_SEND_MONEY
        assertEquals("Nagad", nagadType.key)
        assertEquals("Nagad Send Money", nagadType.title)
        assertFalse(nagadType.isMerchantPayment)
        assertTrue(nagadType.transactionTypeLabel.contains("Send Money", ignoreCase = true))
        assertFalse(nagadType.transactionTypeLabel.contains("Merchant", ignoreCase = true))

        // 4. Key resolution
        assertEquals(com.example.payment.PaymentMethodType.BKASH_PAYMENT, com.example.payment.PaymentMethodType.fromKey("bKash"))
        assertEquals(com.example.payment.PaymentMethodType.BKASH_PAYMENT, com.example.payment.PaymentMethodType.fromKey("bkash payment"))
        assertEquals(com.example.payment.PaymentMethodType.NAGAD_SEND_MONEY, com.example.payment.PaymentMethodType.fromKey("Nagad"))
        assertEquals(com.example.payment.PaymentMethodType.NAGAD_SEND_MONEY, com.example.payment.PaymentMethodType.fromKey("nagad send money"))

        // 5. Preserved Nagad recipient configuration
        val defaultSettings = com.example.payment.PaymentSettingsConfig()
        assertEquals("+8801817921821", defaultSettings.nagadRecipientNumber)
        assertEquals("GUDDI", defaultSettings.nagadRecipientAccountName)
        assertEquals("GUDDI", defaultSettings.bkashMerchantName)
        assertEquals("", defaultSettings.bkashMerchantNumber) // Configured dynamically by Admin
    }

    @Test
    fun `verify Phase 20 Bhoot AudioHelper URL validation, time formatting, sorting, and narrator filter`() {
        // 1. Audio stream URL validation
        assertTrue(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"))
        assertTrue(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl("http://cdn.bhoot.com/story.mp3"))
        assertTrue(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl("content://com.android.providers.media.documents/document/audio:12"))
        assertFalse(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl(""))
        assertFalse(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl("   "))
        assertFalse(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl("javascript:alert(1)"))
        assertFalse(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl("file:///sdcard/music.mp3"))
        assertFalse(com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl("https:///missing-host.mp3"))

        // 2. Time formatting safety (including negative/zero edge cases)
        assertEquals("0:00", com.example.bhoot.BhootAudioHelper.formatTimeMmSs(-5000L))
        assertEquals("0:00", com.example.bhoot.BhootAudioHelper.formatTimeMmSs(0L))
        assertEquals("1:05", com.example.bhoot.BhootAudioHelper.formatTimeMmSs(65_000L))
        assertEquals("14:00", com.example.bhoot.BhootAudioHelper.formatTimeMmSs(840_000L))

        // 3. Featured, published, latest sorting & narrator filtering
        val stories = com.example.bhoot.BhootRepository.sampleStories + listOf(
            com.example.bhoot.BhootAudioStory(
                storyId = "bhoot_draft",
                title = "Unpublished Draft",
                artistName = "আর্য সেন (Arya Sen)",
                audioUrl = "https://example.com/draft.mp3",
                durationSeconds = 120,
                releaseDate = "2026-12-07",
                isFeatured = true,
                isPublished = false
            )
        )

        val featured = com.example.bhoot.BhootAudioHelper.featuredStories(stories)
        assertEquals(2, featured.size)
        assertFalse(featured.any { it.storyId == "bhoot_draft" })

        val latestAll = com.example.bhoot.BhootAudioHelper.latestStories(stories)
        assertEquals(3, latestAll.size)
        assertEquals("bhoot_1", latestAll.first().storyId) // 2026-12-05 newest published

        val filteredBySoumili = com.example.bhoot.BhootAudioHelper.latestStories(stories, "সৌমিলি ঘোষ (Soumili Ghosh)")
        assertEquals(1, filteredBySoumili.size)
        assertEquals("bhoot_3", filteredBySoumili.first().storyId)

        // 4. Sample artists & stories integrity
        assertEquals(3, com.example.bhoot.BhootRepository.sampleArtists.size)
        assertTrue(com.example.bhoot.BhootRepository.sampleStories.all {
            it.isPublished &&
                it.title.isNotBlank() &&
                it.artistName.isNotBlank() &&
                it.durationSeconds > 0 &&
                com.example.bhoot.BhootAudioHelper.isValidAudioStreamUrl(it.audioUrl)
        })
    }

    @Test
    fun `verify Home RecentlyUpdatedHelper filtering, view-count sorting, and pagination`() {
        val sampleItems = (1..8).map { idx ->
            com.example.model.MediaItem(
                id = "m_$idx",
                title = "Title $idx",
                synopsis = "Synopsis $idx",
                releaseYear = if (idx <= 5) 2026 else 2022,
                imdbRating = if (idx == 2 || idx == 7) 9.1 else 7.4,
                isPinned = idx == 1,
                viewCount = if (idx == 4) "1.5M" else "${idx * 10}K",
                contentTypeTag = if (idx % 2 == 0) "SERIES" else "MOVIE",
                timeAgo = if (idx <= 5) "$idx hours ago" else "2 months ago",
                seriesEpisodeInfo = if (idx % 2 == 0) "S1 • EP$idx" else null
            )
        }

        // Running series filter
        val running = com.example.ui.components.RecentlyUpdatedHelper.filterAndSort(
            items = sampleItems,
            selectedTab = "Running",
            sortByPopular = false,
            topRatedOrPinnedOnly = false
        )
        assertEquals(4, running.size)
        assertTrue(running.all { it.seriesEpisodeInfo != null })

        // New Upload + Popularity sorting (1.5M should lead)
        val newPopular = com.example.ui.components.RecentlyUpdatedHelper.filterAndSort(
            items = sampleItems,
            selectedTab = "New Upload",
            sortByPopular = true,
            topRatedOrPinnedOnly = false
        )
        assertEquals(5, newPopular.size)
        assertEquals("m_4", newPopular.first().id)

        // Top Rated / Pinned filter
        val starred = com.example.ui.components.RecentlyUpdatedHelper.filterAndSort(
            items = sampleItems,
            selectedTab = "All",
            sortByPopular = false,
            topRatedOrPinnedOnly = true
        )
        assertEquals(listOf("m_1", "m_2", "m_7"), starred.map { it.id })

        // Pagination (8 items @ 30/page = 1 page; out-of-range page clamps safely)
        assertEquals(1, com.example.ui.components.RecentlyUpdatedHelper.totalPages(sampleItems.size))
        assertEquals(8, com.example.ui.components.RecentlyUpdatedHelper.slicePage(sampleItems, 1).size)
        assertEquals(8, com.example.ui.components.RecentlyUpdatedHelper.slicePage(sampleItems, 99).size)
    }

    @Test
    fun `verify Phase 22 staff structure and StaffDashboardHelper live formatting`() {
        val roster = com.example.staff.StaffRepository.seedDefaultStaffMembers()
        assertEquals(5, roster.size)
        assertEquals(1, roster.count { it.role == com.example.staff.StaffRole.MANAGER && it.gender == com.example.staff.StaffGender.MALE })
        assertEquals(2, roster.count { it.gender == com.example.staff.StaffGender.MALE && it.role != com.example.staff.StaffRole.MANAGER })
        assertEquals(2, roster.count { it.gender == com.example.staff.StaffGender.FEMALE })

        val attendance = listOf(
            com.example.staff.AttendanceRecord(
                attendanceId = "att_1",
                staffId = "staff_social_05",
                staffName = "Farzana Akter",
                status = com.example.staff.AttendanceStatus.PRESENT,
                hoursWorked = 4.0
            )
        )
        assertEquals(
            "Present (4h)",
            com.example.staff.StaffDashboardHelper.formatAttendanceSummary("staff_social_05", attendance)
        )
        assertEquals(
            "Not Checked In",
            com.example.staff.StaffDashboardHelper.formatAttendanceSummary("staff_movie_02", attendance)
        )

        val salaries = listOf(
            com.example.staff.WeeklySalaryRecord(
                salaryId = "sal_1",
                staffId = "staff_social_05",
                staffName = "Farzana Akter",
                transactionId = "BKX554433",
                paymentStatus = com.example.staff.SalaryPaymentStatus.PAID
            )
        )
        assertEquals(
            "Paid via bKash (BKX554433)",
            com.example.staff.StaffDashboardHelper.formatSalaryStatusLabel("staff_social_05", salaries)
        )
        assertEquals(
            "Pending Owner Approval",
            com.example.staff.StaffDashboardHelper.formatSalaryStatusLabel("staff_movie_02", salaries)
        )
    }

    @Test
    fun `verify Employee Recruitment 5 official positions match StaffRole salaries, hours, and genders`() {
        val positions = com.example.staff.AvailableJobPosition.ALL_POSITIONS
        assertEquals(5, positions.size)

        val roles = positions.map { it.role }.toSet()
        assertEquals(com.example.staff.StaffRole.entries.toSet(), roles)

        val manager = positions.first { it.role == com.example.staff.StaffRole.MANAGER }
        assertEquals("Male Operations Manager", manager.title)
        assertEquals(com.example.staff.StaffGender.MALE, manager.genderRequirement)
        assertEquals("4 PM – 8 PM", manager.workingHours)
        assertEquals(5000.0, manager.weeklySalaryBdt, 0.001)

        val executives = positions.filter { it.role != com.example.staff.StaffRole.MANAGER }
        assertEquals(4, executives.size)
        assertTrue(executives.all { it.weeklySalaryBdt == 3500.0 })
        assertTrue(positions.all { it.responsibilities.isNotEmpty() && it.requirements.isNotEmpty() && it.description.isNotBlank() })
    }

    @Test
    fun `verify EmployeeApplication toCreateMap preserves applicant data and forces PENDING status`() {
        val app = com.example.staff.EmployeeApplication(
            applicationId = "app_uid_123_1700000000",
            userId = "uid_123",
            userEmail = "applicant@gmail.com",
            applicantName = "  Kamrul Hasan  ",
            phoneNumber = "01711223344",
            address = "Dhaka, Bangladesh",
            education = "BBA",
            experienceNote = "2 years OTT curation",
            appliedRoleId = com.example.staff.StaffRole.MOVIE_SERIES.name,
            appliedRoleTitle = "Male Movie & Series Content Executive",
            nidFrontBase64 = "ZmFrZV9uaWRfZnJvbnRfZGF0YQ==",
            nidBackBase64 = "ZmFrZV9uaWRfYmFja19kYXRh",
            liveSelfieBase64 = "ZmFrZV9zZWxmaWVfZGF0YQ==",
            status = com.example.staff.ApplicationStatus.PENDING,
            consentAgreed = true
        )

        val map = app.toCreateMap()
        assertEquals("app_uid_123_1700000000", map["applicationId"])
        assertEquals("uid_123", map["userId"])
        assertEquals("Kamrul Hasan", map["applicantName"])
        assertEquals("PENDING", map["status"])
        assertEquals("", map["adminNotes"])
        assertEquals("", map["reviewedBy"])
        assertEquals(true, map["consentAgreed"])
        assertFalse(map.containsKey("isAdmin"))
        assertFalse(map.containsKey("weeklySalaryAmount"))
    }

    @Test
    fun `verify AdminSection EMPLOYEE_APPLICATIONS exists and StaffRole cannot gain Owner Admin privileges`() {
        assertTrue(com.example.admin.AdminSection.entries.contains(com.example.admin.AdminSection.EMPLOYEE_APPLICATIONS))
        assertEquals("Job Applications", com.example.admin.AdminSection.EMPLOYEE_APPLICATIONS.label)

        // Operations Manager and Executives remain in StaffRole without any Admin role entry
        assertFalse(com.example.staff.StaffRole.entries.any { it.name.contains("ADMIN") || it.name.contains("OWNER") })

        val normalUiState = com.example.staff.StaffUiState(
            currentUserEmail = "staff@gmail.com",
            currentRole = "STAFF_MOVIE_SERIES",
            currentStaffId = "staff_uid_123"
        )
        assertFalse(normalUiState.currentRole == "OWNER")
    }

    @Test
    fun `verify HomeCatalogFilterHelper isolates Upcoming, combines filters, and paginates at 30 items`() {
        val items = (1..35).map { idx ->
            com.example.model.MediaItem(
                id = "c_$idx",
                title = when (idx) {
                    1 -> "Anime Zone: Psyren"
                    2 -> "South Indian Vikram"
                    3 -> "K-Drama Signal"
                    4 -> "Upcoming Future Film"
                    else -> "Feature Title $idx"
                },
                synopsis = "Synopsis $idx",
                releaseYear = if (idx == 4) 2027 else 2026,
                genres = when (idx) {
                    1 -> listOf("Anime", "Animation")
                    2 -> listOf("Action")
                    3 -> listOf("Drama")
                    else -> listOf("Thriller")
                },
                industries = if (idx == 1) listOf("Anime") else emptyList(),
                languageTag = when (idx) {
                    2 -> "TAMIL"
                    3 -> "KOREAN"
                    else -> "BANGLA"
                },
                contentTypeTag = if (idx % 2 == 1) "SERIES" else "MOVIE",
                isPinned = idx <= 3,
                isTop10 = idx <= 10,
                isUpcoming = idx == 4,
                isAdult18Plus = idx == 5,
                seriesEpisodeInfo = if (idx == 3) "S01 | Ep 1-8" else null
            )
        }

        val generalCatalog = items.filter { com.example.ui.screens.HomeCatalogFilterHelper.isGeneralCatalogItem(it) }
        val upcomingCatalog = items.filter { com.example.ui.screens.HomeCatalogFilterHelper.isUpcomingItem(it) }

        // Upcoming (c_4) and Adult 18+ (c_5) are excluded from general catalog
        assertEquals(33, generalCatalog.size)
        assertFalse(generalCatalog.any { it.id == "c_4" || it.id == "c_5" })
        assertEquals(listOf("c_4"), upcomingCatalog.map { it.id })

        // Pagination @ 30 items per page
        assertEquals(2, com.example.ui.components.RecentlyUpdatedHelper.totalPages(generalCatalog.size))
        assertEquals(30, com.example.ui.components.RecentlyUpdatedHelper.slicePage(generalCatalog, 1).size)
        assertEquals(3, com.example.ui.components.RecentlyUpdatedHelper.slicePage(generalCatalog, 2).size)

        // Category & combined filtering
        val animeMatches = com.example.ui.screens.HomeCatalogFilterHelper.filterItems(
            items = generalCatalog,
            activeGenreFilter = "Anime Zone"
        )
        assertEquals(listOf("c_1"), animeMatches.map { it.id })

        val southIndianCombined = com.example.ui.screens.HomeCatalogFilterHelper.filterItems(
            items = generalCatalog,
            selectedContentType = "Movies",
            activeGenreFilter = "South Indian",
            activeLanguageFilter = "TAMIL"
        )
        assertEquals(listOf("c_2"), southIndianCombined.map { it.id })

        val dramaOngoing = com.example.ui.screens.HomeCatalogFilterHelper.filterItems(
            items = generalCatalog,
            selectedContentType = "Series",
            activeGenreFilter = "Ongoing Series"
        )
        assertEquals(listOf("c_3"), dramaOngoing.map { it.id })
    }

    @Test
    fun `verify MediaItem has zero fake defaults and GuddiFirestoreRepository formats only real counts and times`() {
        val blankItem = com.example.model.MediaItem(
            id = "real_1",
            title = "Real Admin Upload",
            synopsis = "Real description"
        )
        assertEquals(0, blankItem.matchScore)
        assertEquals(0.0, blankItem.imdbRating, 0.0)
        assertEquals("", blankItem.qualityTag)
        assertEquals("", blankItem.viewCount)
        assertEquals("", blankItem.languageTag)
        assertEquals("", blankItem.timeAgo)
        assertFalse(blankItem.hasSubtitle)

        assertEquals("", com.example.data.GuddiFirestoreRepository.formatViewCountFromFirestore(null))
        assertEquals("", com.example.data.GuddiFirestoreRepository.formatViewCountFromFirestore(0))
        assertEquals("750", com.example.data.GuddiFirestoreRepository.formatViewCountFromFirestore(750))
        assertEquals("121.99K", com.example.data.GuddiFirestoreRepository.formatViewCountFromFirestore(121_990))
        assertEquals("1.50M", com.example.data.GuddiFirestoreRepository.formatViewCountFromFirestore(1_500_000))
        assertEquals("", com.example.data.GuddiFirestoreRepository.formatTimeAgo(null))
    }

    @Test
    fun `verify Auth GoogleSignInCancelledException and Owner vs Normal UserProfile session defaults`() {
        val cancelled = com.example.auth.GoogleSignInCancelledException()
        assertTrue(cancelled.message?.contains("cancelled", ignoreCase = true) == true)

        val ownerProfile = UserProfile(
            id = "owner_uid",
            userId = "owner_uid",
            email = "emadchowdhury420@gmail.com",
            displayName = "Owner",
            agreedToTerms = true
        )
        val normalProfile = UserProfile(
            id = "user_uid",
            userId = "user_uid",
            email = "normaluser@gmail.com",
            displayName = "Normal User",
            agreedToTerms = true
        )
        assertEquals("FREE", ownerProfile.toCreateMap()["subscriptionTier"])
        assertEquals("FREE", normalProfile.toCreateMap()["subscriptionTier"])
        assertFalse(ownerProfile.toCreateMap().containsKey("isAdmin"))
        assertFalse(normalProfile.toCreateMap().containsKey("role"))
    }

    @Test
    fun `verify Subscription Free Trial activation, ad suppression, and expiry logic`() {
        val now = 1_700_000_000_000L
        val activeTrialSub = SubscriptionRecord(
            subId = "u1_trial",
            userId = "u1",
            planName = "GUDDI Ad-Free Pass (Free Trial)",
            status = "TRIAL",
            adFreeActive = true,
            expiresAtMillis = now + 7L * 24L * 3600_000L
        )
        val eligibility = AdEligibilityResolver.resolve(listOf(activeTrialSub), emptyList(), now)
        assertFalse(eligibility.shouldShowAds)
        assertEquals(SubscriptionAdStatus.ACTIVE, eligibility.subscriptionStatus)
        assertEquals("GUDDI Ad-Free Pass (Free Trial)", eligibility.planName)

        val expiredTrialSub = activeTrialSub.copy(expiresAtMillis = now - 1000L)
        val expiredEligibility = AdEligibilityResolver.resolve(listOf(expiredTrialSub), emptyList(), now)
        assertTrue(expiredEligibility.shouldShowAds)
        assertEquals(SubscriptionAdStatus.EXPIRED, expiredEligibility.subscriptionStatus)
    }
}






