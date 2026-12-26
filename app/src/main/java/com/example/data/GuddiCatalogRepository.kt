package com.example.data

import com.example.R
import com.example.model.FaqItem
import com.example.model.GenreItem
import com.example.model.LanguageItem
import com.example.model.MediaItem
import com.example.model.OttPlatform
import com.example.model.ShortcutTile

object GuddiCatalogRepository {

    // Featured Hero Carousel Items (Screenshot 6 visual guide)
    val heroCarouselItems: List<MediaItem> = listOf(
        MediaItem(
            id = "hero-1",
            title = "PALESTINE",
            originalTitle = "ফিলিস্তিন (2026)",
            tagline = "A gripping saga of resilience, sacrifice, and survival across generations.",
            synopsis = "Amidst the turbulent historical conflicts, a family clings to hope and heritage while navigating survival in an occupied homeland.",
            posterUrl = "https://images.unsplash.com/photo-1518709268805-4e9042af9f23?w=800&auto=format&fit=crop&q=80",
            backdropUrl = "https://images.unsplash.com/photo-1478760329108-5c3ed9d495a0?w=1200&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 145,
            maturityRating = "16+",
            qualityBadges = listOf("4K WEB-DL", "HDR10+", "DOLBY ATMOS"),
            genres = listOf("Historical", "Drama", "War"),
            matchScore = 99,
            imdbRating = 9.2,
            isGuddiOriginal = true,
            isPinned = true,
            qualityTag = "4K WEB-DL",
            hasSubtitle = true,
            viewCount = "194.2K",
            languageTag = "BANGLA",
            contentTypeTag = "SERIES",
            timeAgo = "4 hours ago",
            seriesEpisodeInfo = "S01 | Ep 1-4 Added"
        ),
        MediaItem(
            id = "hero-2",
            title = "SCENE",
            originalTitle = "Scene (2026)",
            tagline = "Every cut reveals a darker conspiracy.",
            synopsis = "A crime scene photographer accidentally captures evidence of a high-profile assassination, setting off a relentless citywide manhunt.",
            posterUrl = "https://images.unsplash.com/photo-1536440136628-849c177e76a1?w=800&auto=format&fit=crop&q=80",
            backdropUrl = "https://images.unsplash.com/photo-1578632767115-351597cf2477?w=1200&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 138,
            maturityRating = "18+",
            qualityBadges = listOf("4K WEB-DL", "HDR10", "DOLBY VISION"),
            genres = listOf("Action", "Crime", "Thriller"),
            matchScore = 98,
            imdbRating = 8.9,
            isGuddiOriginal = true,
            isPinned = true,
            qualityTag = "4K WEB-DL",
            hasSubtitle = true,
            viewCount = "121.99K",
            languageTag = "DUAL [HINDI-TAMIL]",
            contentTypeTag = "MOVIE",
            timeAgo = "21 hours ago"
        ),
        MediaItem(
            id = "hero-3",
            title = "PANCHAYAT S05",
            originalTitle = "Panchayat (2026)",
            tagline = "New challenges, village politics, and heartfelt moments in Phulera.",
            synopsis = "Abhishek Tripathi navigates the quirky complexities of rural governance while preparing for exams amidst heated village council elections.",
            posterUrl = "https://images.unsplash.com/photo-1509198397868-475647b2a1e5?w=800&auto=format&fit=crop&q=80",
            backdropUrl = "https://images.unsplash.com/photo-1511447333015-45b65e60f6d5?w=1200&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 48,
            seasonsCount = 5,
            episodesCount = 8,
            maturityRating = "U/A",
            qualityBadges = listOf("4K WEB-DL", "DOLBY 5.1"),
            genres = listOf("Comedy", "Drama"),
            matchScore = 97,
            imdbRating = 9.0,
            isPinned = true,
            qualityTag = "4K WEB-DL",
            hasSubtitle = true,
            viewCount = "192.86K",
            languageTag = "HINDI",
            contentTypeTag = "SERIES",
            timeAgo = "1 day ago",
            seriesEpisodeInfo = "S05 | Ep 1-8 Completed"
        ),
        MediaItem(
            id = "hero-4",
            title = "DESU 7",
            originalTitle = "DeSu7 (2026)",
            tagline = "The reckoning comes with an unstoppable vengeance.",
            synopsis = "A rogue operative dismantles a syndicate piece by piece to protect an innocent witness targeted by corrupt warlords.",
            posterUrl = "https://images.unsplash.com/photo-1509281373149-e957c6296406?w=800&auto=format&fit=crop&q=80",
            backdropUrl = "https://images.unsplash.com/photo-1508739773434-c26b3d09e071?w=1200&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 132,
            maturityRating = "18+",
            qualityBadges = listOf("WEB-DL", "FULL HD"),
            genres = listOf("Action", "Thriller"),
            matchScore = 95,
            imdbRating = 8.6,
            isPinned = true,
            qualityTag = "WEB-DL",
            hasSubtitle = true,
            viewCount = "35.7K",
            languageTag = "BANGLA",
            contentTypeTag = "MOVIE",
            timeAgo = "8 hours ago"
        )
    )

    // Category Shortcuts (Screenshot 3 visual guide)
    val shortcutTiles: List<ShortcutTile> = listOf(
        ShortcutTile("sc-live", "LIVENOW", "🔴"),
        ShortcutTile("sc-bangla", "BANGLA", "🇧🇩"),
        ShortcutTile("sc-bangla-dub", "BANGLA DUB", "🎙️"),
        ShortcutTile("sc-bollywood", "BOLLYWOOD", "🎬"),
        ShortcutTile("sc-hindi", "HINDI", "🇮🇳"),
        ShortcutTile("sc-hindi-dub", "HINDI DUB", "🎤"),
        ShortcutTile("sc-dual", "DUAL AUDIO", "🎧"),
        ShortcutTile("sc-indonesian", "INDONESIAN", "🇮🇩"),
        ShortcutTile("sc-english", "ENGLISH", "🇺🇸"),
        ShortcutTile("sc-action", "ACTION", "⚔️"),
        ShortcutTile("sc-thriller", "THRILLER", "🧩"),
        ShortcutTile("sc-horror", "HORROR", "👻"),
        ShortcutTile("sc-romance", "ROMANCE", "💕"),
        ShortcutTile("sc-movies", "MOVIES", "🎬"),
        ShortcutTile("sc-webseries", "WEB SERIES", "📺"),
        ShortcutTile("sc-wwe", "WWE", "🤼"),
        ShortcutTile("sc-mcu", "MCU", "🛡️"),
        ShortcutTile("sc-dc", "DC", "🦇")
    )

    // OTT Platforms with authentic official original logos (Phase 19)
    val ottPlatforms: List<OttPlatform> = listOf(
        OttPlatform("ott-netflix", "Netflix", 25, "NETFLIX", R.drawable.ic_ott_netflix, 0xFFFFFFFF, 0xFFE50914),
        OttPlatform("ott-prime", "Prime", 12, "PRIME", R.drawable.ic_ott_prime, 0xFFFFFFFF, 0xFF00A8E1),
        OttPlatform("ott-chorki", "Chorki", 22, "CHORKI", R.drawable.ic_ott_chorki, 0xFFFFFFFF, 0xFFF05138),
        OttPlatform("ott-hoichoi", "Hoichoi", 19, "HOICHOI", R.drawable.ic_ott_hoichoi, 0xFFFFFFFF, 0xFFD8232A),
        OttPlatform("ott-hotstar", "JioHotstar", 18, "HOTSTAR", R.drawable.ic_ott_hotstar, 0xFF141A3A, 0xFF7928CA),
        OttPlatform("ott-sonyliv", "SonyLiv", 16, "SONYLIV", R.drawable.ic_ott_sonyliv, 0xFFFFFFFF, 0xFFFF9900),
        OttPlatform("ott-zee5", "Zee5", 1, "ZEE5", R.drawable.ic_ott_zee5, 0xFFFFFFFF, 0xFF8230DF),
        OttPlatform("ott-bongo", "Bongo", 15, "BONGO", R.drawable.ic_ott_bongo, 0xFFFFFFFF, 0xFFE50914)
    )

    // Quick Section Tiles (Screenshot 3 visual guide)
    val specialZones: List<ShortcutTile> = listOf(
        ShortcutTile("zone-anime", "ANIME ZONE", "🍥", badge = "FRESH"),
        ShortcutTile("zone-ongoing", "ONGOING SERIES", "⏳", badge = "NEW"),
        ShortcutTile("zone-kdrama", "K/J/C-DRAMA", "🇰🇷", badge = "ALL DRAMA"),
        ShortcutTile("zone-south", "SOUTH INDIAN", "🔥", badge = "BEST"),
        ShortcutTile("zone-animation", "ANIMATION", "🎨", badge = "CARTOONS")
    )

    // Recently Updated Content List (Screenshot 2 visual guide)
    val recentlyUpdatedItems: List<MediaItem> = listOf(
        MediaItem(
            id = "ru-1",
            title = "Scene (2026) [Full HD Hindi ORG]",
            synopsis = "A crime scene photographer accidentally captures evidence of an assassination.",
            posterUrl = "https://images.unsplash.com/photo-1536440136628-849c177e76a1?w=600&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 138,
            maturityRating = "18+",
            qualityBadges = listOf("4K WEB-DL", "FULL HD"),
            genres = listOf("Action", "Crime"),
            industries = listOf("Bollywood", "Netflix"),
            matchScore = 98,
            isGuddiOriginal = true,
            isPinned = true,
            qualityTag = "4K WEB-DL",
            hasSubtitle = true,
            viewCount = "121.99K",
            languageTag = "DUAL [HINDI-TAMIL]",
            contentTypeTag = "MOVIE",
            timeAgo = "21 hours ago"
        ),
        MediaItem(
            id = "ru-2",
            title = "Panchayat (2026) S05 [Ep 01-08 Completed]",
            synopsis = "Abhishek Tripathi navigates quirky village politics in Phulera.",
            posterUrl = "https://images.unsplash.com/photo-1509198397868-475647b2a1e5?w=600&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 48,
            seasonsCount = 5,
            episodesCount = 8,
            maturityRating = "U/A",
            qualityBadges = listOf("4K WEB-DL"),
            genres = listOf("Comedy", "Drama"),
            industries = listOf("Bollywood", "Prime"),
            matchScore = 97,
            isPinned = true,
            qualityTag = "4K WEB-DL",
            hasSubtitle = false,
            viewCount = "192.86K",
            languageTag = "HINDI",
            contentTypeTag = "SERIES",
            timeAgo = "1 day ago",
            seriesEpisodeInfo = "S05 | Ep 1-8 Completed"
        ),
        MediaItem(
            id = "ru-3",
            title = "DeSu7 (2026) Full HD",
            synopsis = "A rogue operative dismantles a syndicate to protect an innocent witness.",
            posterUrl = "https://images.unsplash.com/photo-1509281373149-e957c6296406?w=600&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 132,
            maturityRating = "18+",
            qualityBadges = listOf("WEB-DL"),
            genres = listOf("Action", "Thriller"),
            industries = listOf("Dhallywood", "Chorki"),
            matchScore = 95,
            isPinned = true,
            qualityTag = "WEB-DL",
            hasSubtitle = true,
            viewCount = "35.7K",
            languageTag = "BANGLA",
            contentTypeTag = "MOVIE",
            timeAgo = "8 hours ago"
        ),
        MediaItem(
            id = "ru-4",
            title = "Palestine (2026) S01 [Ep 01-04 Added]",
            synopsis = "A historical chronicle of survival, land, and family dignity.",
            posterUrl = "https://images.unsplash.com/photo-1518709268805-4e9042af9f23?w=600&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 52,
            seasonsCount = 1,
            episodesCount = 4,
            maturityRating = "16+",
            qualityBadges = listOf("WEB-DL"),
            genres = listOf("Historical", "Drama"),
            industries = listOf("Dhallywood", "Bongo"),
            matchScore = 96,
            isPinned = true,
            qualityTag = "WEB-DL",
            hasSubtitle = false,
            viewCount = "3.7K",
            languageTag = "BANGLA",
            contentTypeTag = "SERIES",
            timeAgo = "4 hours ago",
            seriesEpisodeInfo = "S01 | Ep 1-4 Added"
        ),
        MediaItem(
            id = "ru-5",
            title = "Shadow Protocol (2026) 4K Ultra",
            synopsis = "Cyber-espionage agents fight an autonomous black-budget satellite network.",
            posterUrl = "https://images.unsplash.com/photo-1518770660439-4636190af475?w=600&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 142,
            maturityRating = "18+",
            qualityBadges = listOf("4K UHD"),
            genres = listOf("Action", "Sci-Fi"),
            industries = listOf("Hollywood", "Hotstar", "JioHotstar"),
            matchScore = 99,
            qualityTag = "4K UHD",
            hasSubtitle = true,
            viewCount = "88.4K",
            languageTag = "ENGLISH",
            contentTypeTag = "MOVIE",
            timeAgo = "12 hours ago"
        ),
        MediaItem(
            id = "ru-6",
            title = "Midnight Mumbai (2026) S02",
            synopsis = "Undercover detectives navigate crime families under torrential monsoon rains.",
            posterUrl = "https://images.unsplash.com/photo-1570168007204-dfb528c6958f?w=600&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 50,
            seasonsCount = 2,
            episodesCount = 10,
            maturityRating = "18+",
            qualityBadges = listOf("4K WEB-DL"),
            genres = listOf("Crime", "Thriller", "Suspense", "Mystery"),
            industries = listOf("Bollywood", "SonyLiv", "Zee5"),
            matchScore = 94,
            qualityTag = "4K WEB-DL",
            hasSubtitle = true,
            viewCount = "64.1K",
            languageTag = "HINDI",
            contentTypeTag = "SERIES",
            timeAgo = "1 day ago",
            seriesEpisodeInfo = "S02 | Ep 1-10 Completed"
        ),
        MediaItem(
            id = "ru-7",
            title = "Feluda: Secret of Kailash (2026)",
            synopsis = "Pradosh C. Mitter investigates a stolen antiquities network across Kolkata.",
            posterUrl = "https://images.unsplash.com/photo-1579783902614-a3fb3927b675?w=600&auto=format&fit=crop&q=80",
            releaseYear = 2026,
            durationMinutes = 115,
            maturityRating = "U/A",
            qualityBadges = listOf("FULL HD"),
            genres = listOf("Mystery", "Adventure"),
            industries = listOf("Tollywood", "Hoichoi"),
            matchScore = 96,
            qualityTag = "FULL HD",
            hasSubtitle = true,
            viewCount = "45.2K",
            languageTag = "BANGLA",
            contentTypeTag = "MOVIE",
            timeAgo = "6 hours ago"
        )
    )

    // Complete 24 Genres Grid (Screenshot 1 visual guide)
    val genresList: List<GenreItem> = listOf(
        GenreItem("g-action", "ACTION", "⚔️", 184),
        GenreItem("g-adventure", "ADVENTURE", "🧭", 112),
        GenreItem("g-animation", "ANIMATION", "🎨", 96),
        GenreItem("g-biographical", "BIOGRAPHICAL", "📖", 45),
        GenreItem("g-comedy", "COMEDY", "😂", 210),
        GenreItem("g-crime", "CRIME", "🔪", 134),
        GenreItem("g-documentary", "DOCUMENTARY", "🎥", 78),
        GenreItem("g-drama", "DRAMA", "🎭", 320),
        GenreItem("g-family", "FAMILY", "👨‍👩‍👧‍👦", 88),
        GenreItem("g-fantasy", "FANTASY", "🧙", 92),
        GenreItem("g-historical", "HISTORICAL", "🏛️", 64),
        GenreItem("g-horror", "HORROR", "👻", 140),
        GenreItem("g-music", "MUSIC", "🎵", 52),
        GenreItem("g-musical", "MUSICAL", "🎶", 40),
        GenreItem("g-mystery", "MYSTERY", "🕵️", 118),
        GenreItem("g-romance", "ROMANCE", "💕", 165),
        GenreItem("g-scifi", "SCI-FI", "🚀", 130),
        GenreItem("g-sports", "SPORTS", "🏆", 55),
        GenreItem("g-fifa", "FIFA", "⚽", 32),
        GenreItem("g-superhero", "SUPERHERO", "🦸", 85),
        GenreItem("g-survival", "SURVIVAL", "🏝️", 48),
        GenreItem("g-suspense", "SUSPENSE", "😨", 142),
        GenreItem("g-thriller", "THRILLER", "🧩", 225),
        GenreItem("g-war", "WAR", "⚔️", 68)
    )

    // Complete 26 Languages Grid (Screenshot 5 visual guide)
    val languagesList: List<LanguageItem> = listOf(
        LanguageItem("l-bangla", "BANGLA", "🇧🇩", 420),
        LanguageItem("l-bangla-dub", "BANGLA DUBBED", "🎙️", 180),
        LanguageItem("l-chinese", "CHINESE", "🇨🇳", 95),
        LanguageItem("l-dual", "DUAL AUDIO", "🎧", 310),
        LanguageItem("l-english", "ENGLISH", "🇺🇸", 540),
        LanguageItem("l-french", "FRENCH", "🇫🇷", 62),
        LanguageItem("l-german", "GERMAN", "🇩🇪", 48),
        LanguageItem("l-gujrati", "GUJRATI", "🌸", 35),
        LanguageItem("l-hindi", "HINDI", "🇮🇳", 620),
        LanguageItem("l-hindi-dub", "HINDI DUBBED", "🎤", 280),
        LanguageItem("l-indonesian", "INDONESIAN", "🇮🇩", 55),
        LanguageItem("l-italian", "ITALIAN", "🎬", 42),
        LanguageItem("l-japanese", "JAPANESE", "🇯🇵", 125),
        LanguageItem("l-kannada", "KANNADA", "🌴", 75),
        LanguageItem("l-korean", "KOREAN", "🇰🇷", 195),
        LanguageItem("l-malayalam", "MALAYALAM", "🥥", 110),
        LanguageItem("l-malaysian", "MALAYSIAN", "🇲🇾", 28),
        LanguageItem("l-marathi", "MARATHI", "🌶️", 65),
        LanguageItem("l-others", "OTHERS", "🌐", 150),
        LanguageItem("l-portuguese", "PORTUGUESE", "🇵🇹", 38),
        LanguageItem("l-punjabi", "PUNJABI", "🥁", 90),
        LanguageItem("l-spanish", "SPANISH", "🇪🇸", 140),
        LanguageItem("l-tamil", "TAMIL", "🎷", 230),
        LanguageItem("l-telugu", "TELUGU", "⭐", 245),
        LanguageItem("l-turkish", "TURKISH", "🇹🇷", 105),
        LanguageItem("l-vietnamese", "VIETNAMESE", "🇻🇳", 32)
    )

    // FAQs (Screenshot 4 visual guide)
    val faqList: List<FaqItem> = listOf(
        FaqItem(
            question = "How do I download movies from GUDDI?",
            answer = "Open any title, choose your preferred quality (480p, 720p, 1080p Full HD, or 4K HEVC), then tap the Download button. The media will be encrypted and saved locally in your Downloads tab for high-speed offline viewing."
        ),
        FaqItem(
            question = "What video qualities are available on GUDDI?",
            answer = "GUDDI offers adaptive 480p, 720p, 1080p, plus HEVC and up to native 4K Ultra HD on select blockbusters. HEVC maintains pristine cinema clarity with minimal data consumption."
        ),
        FaqItem(
            question = "Does GUDDI have Bangla, Hindi and dual-audio content?",
            answer = "Yes — GUDDI features an expansive library of Bangla, Hindi, Dual Audio, and English, along with South Indian (Hindi-dubbed), K-Drama, anime, and worldwide cinema categorized by language and genre."
        ),
        FaqItem(
            question = "Is GUDDI free to use?",
            answer = "Yes — all movies, dramas, and web series on GUDDI are completely free to stream and download without any subscription required, supported by advertisements."
        ),
        FaqItem(
            question = "How often is new content added to GUDDI?",
            answer = "New movies, trending web series, and exclusive GUDDI Originals are updated daily. Check the 'Recently Updated' section on the Home Dashboard for fresh releases as soon as they publish."
        ),
        FaqItem(
            question = "Are Bangladeshi movies uploaded on GUDDI while running in theaters?",
            answer = "No. GUDDI strictly respects filmmakers and copyright laws. While any Bangladeshi movie is running in cinema halls, it is never pirated or uploaded on the GUDDI platform.\n\nনা, হলে চলাকালীন অবস্থায় কোনো বাংলাদেশী মুভি GUDDI প্ল্যাটফর্মে পাইরেসি করা হয় না বা আপলোড করা হয় না।"
        )
    )

    // Age-gated 18+ sample content (strictly isolated from general home display)
    val adultItems: List<MediaItem> = listOf(
        MediaItem(
            id = "adult-1",
            title = "Midnight Sins (18+)",
            synopsis = "A mature noir psychological thriller intended for adults only.",
            posterUrl = "https://images.unsplash.com/photo-1509281373149-e957c6296406?w=600&auto=format&fit=crop&q=80",
            maturityRating = "18+",
            qualityTag = "4K WEB-DL",
            languageTag = "ENGLISH",
            contentTypeTag = "MOVIE",
            isAdult18Plus = true
        ),
        MediaItem(
            id = "adult-2",
            title = "Erotic Echoes (18+)",
            synopsis = "A provocative drama exploring secret double lives.",
            posterUrl = "https://images.unsplash.com/photo-1518770660439-4636190af475?w=600&auto=format&fit=crop&q=80",
            maturityRating = "18+",
            qualityTag = "FULL HD",
            languageTag = "DUAL AUDIO",
            contentTypeTag = "MOVIE",
            isAdult18Plus = true
        )
    )

    val guddiOriginals: List<MediaItem> get() = heroCarouselItems.filter { it.isGuddiOriginal }

    fun getAllMediaItems(): List<MediaItem> {
        val set = mutableSetOf<String>()
        val result = mutableListOf<MediaItem>()
        val all = heroCarouselItems + recentlyUpdatedItems
        for (item in all) {
            if (set.add(item.id)) {
                result.add(item)
            }
        }
        return result
    }
}
