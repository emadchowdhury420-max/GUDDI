package com.example.sports

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay

/**
 * Embedded Home Screen entry card for the independent GUDDI Sports Zone.
 * Visually separate from the Audio Section and requires zero login for viewers.
 */
@Composable
fun SportsZoneHomeSection(
    matches: List<SportsMatch>,
    highlights: List<SportsHighlight>,
    onOpenHub: (SportCategory, SportsSubTab) -> Unit,
    onWatchLive: (SportsMatch) -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val liveMatches = remember(matches, nowMs) {
        matches.filter { SportsHelper.resolveEffectiveStatus(it, nowMs) == MatchStatus.LIVE }
            .sortedByDescending { it.isFeatured }
    }
    val upcomingMatches = remember(matches, nowMs) {
        matches.filter { SportsHelper.resolveEffectiveStatus(it, nowMs) == MatchStatus.UPCOMING }
            .sortedBy { if (it.startTimeEpochMs > 0L) it.startTimeEpochMs else Long.MAX_VALUE }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sports_zone_home_section")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "GUDDI SPORTS ZONE",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    letterSpacing = 1.5.sp,
                    color = Color.White
                )
                Text(
                    text = "Football & Cricket • Live, Fixtures & Highlights",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextSecondary
                )
            }
            OutlinedButton(
                onClick = { onOpenHub(SportCategory.FOOTBALL, SportsSubTab.LIVE) },
                modifier = Modifier.testTag("sports_zone_view_all_btn"),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, GuddiRedPrimary)
            ) {
                Text(
                    text = "OPEN ZONE",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Hero Banner Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(176.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                .clickable { onOpenHub(SportCategory.FOOTBALL, SportsSubTab.LIVE) }
                .testTag("sports_zone_hero_banner")
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_sports_zone_banner_1797819499471),
                contentDescription = "GUDDI Sports Zone stadium banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xE6050505),
                                Color(0xB3090909),
                                Color(0x40000000)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (liveMatches.isNotEmpty()) {
                        LivePulseBadge(text = "${liveMatches.size} LIVE NOW")
                    } else {
                        Surface(
                            color = GuddiRedPrimary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiRedPrimary.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "SPORTS ARENA • FREE",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${upcomingMatches.size} Upcoming • ${highlights.size} Highlights",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = "FOOTBALL & CRICKET ARENA",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 26.sp,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Authorized live matches, fixtures & highlights • No login required",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = Color(0xFFE2E8F0)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onOpenHub(SportCategory.FOOTBALL, SportsSubTab.LIVE) },
                        modifier = Modifier.testTag("sports_home_football_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.SportsSoccer, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("Football", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    }
                    OutlinedButton(
                        onClick = { onOpenHub(SportCategory.CRICKET, SportsSubTab.LIVE) },
                        modifier = Modifier.testTag("sports_home_cricket_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.65f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.SportsCricket, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("Cricket", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (liveMatches.isNotEmpty()) {
            Text(
                text = "🔴 LIVE RIGHT NOW",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(liveMatches.take(8), key = { it.matchId }) { match ->
                    SportsMatchCompactCard(
                        match = match,
                        effectiveStatus = MatchStatus.LIVE,
                        nowMs = nowMs,
                        onActionClick = {
                            if (SportsHelper.getOrderedActiveServers(match).isNotEmpty()) {
                                onWatchLive(match)
                            } else {
                                onOpenHub(match.categoryEnum, SportsSubTab.LIVE)
                            }
                        }
                    )
                }
            }
        } else if (upcomingMatches.isNotEmpty()) {
            Text(
                text = "📅 UPCOMING FIXTURES",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = GuddiTextSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(upcomingMatches.take(8), key = { it.matchId }) { match ->
                    SportsMatchCompactCard(
                        match = match,
                        effectiveStatus = MatchStatus.UPCOMING,
                        nowMs = nowMs,
                        onActionClick = { onOpenHub(match.categoryEnum, SportsSubTab.UPCOMING) }
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                color = GuddiSurface,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.Stadium,
                        contentDescription = null,
                        tint = GuddiRedPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No live matches scheduled yet",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Live football & cricket fixtures and authorized streams added by the Owner appear here automatically.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Sports Zone Hub with Football/Cricket categories and Live/Upcoming/Highlights tabs.
 */
@Composable
fun SportsZoneHubModal(
    matches: List<SportsMatch>,
    highlights: List<SportsHighlight>,
    initialSport: SportCategory = SportCategory.FOOTBALL,
    initialSubTab: SportsSubTab = SportsSubTab.LIVE,
    onWatchLive: (SportsMatch) -> Unit,
    onWatchHighlight: (SportsHighlight) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var selectedSport by remember(initialSport) { mutableStateOf(initialSport) }
    var selectedSubTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    var searchQuery by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val liveList = remember(matches, selectedSport, searchQuery, nowMs) {
        SportsHelper.filterMatches(matches, selectedSport, MatchStatus.LIVE, searchQuery, nowMs)
    }
    val upcomingList = remember(matches, selectedSport, searchQuery, nowMs) {
        SportsHelper.filterMatches(matches, selectedSport, MatchStatus.UPCOMING, searchQuery, nowMs)
    }
    val endedList = remember(matches, selectedSport, searchQuery, nowMs) {
        SportsHelper.filterMatches(matches, selectedSport, MatchStatus.ENDED, searchQuery, nowMs)
    }
    val highlightsList = remember(highlights, selectedSport, searchQuery) {
        SportsHelper.filterHighlights(highlights, selectedSport, searchQuery)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("sports_zone_hub_modal")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuddiSurface)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sports_hub_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GUDDI SPORTS ZONE",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 22.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Authorized Live Streams • Fixtures • Highlights",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                }
                LivePulseBadge(text = "${liveList.size} LIVE")
                Spacer(Modifier.width(8.dp))
            }

            // Sport Category Selector (Football / Cricket)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuddiSurfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SportCategory.entries.forEach { sport ->
                    val selected = selectedSport == sport
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = 1.dp,
                                color = if (selected) GuddiRedPrimary else GuddiBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedSport = sport }
                            .testTag("sports_cat_${sport.name.lowercase()}"),
                        color = if (selected) GuddiRedPrimary else GuddiSurface
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (sport == SportCategory.FOOTBALL) Icons.Default.SportsSoccer else Icons.Default.SportsCricket,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${sport.emoji} ${sport.label}",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Sub-tabs: Live Matches / Upcoming Matches / Match Highlights
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SportsSubTab.entries.forEach { tab ->
                    val count = when (tab) {
                        SportsSubTab.LIVE -> liveList.size
                        SportsSubTab.UPCOMING -> upcomingList.size
                        SportsSubTab.HIGHLIGHTS -> highlightsList.size
                    }
                    FilterChip(
                        selected = selectedSubTab == tab,
                        onClick = { selectedSubTab = tab },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sports_tab_${tab.name.lowercase()}"),
                        label = {
                            Text(
                                text = when (tab) {
                                    SportsSubTab.LIVE -> "Live ($count)"
                                    SportsSubTab.UPCOMING -> "Upcoming ($count)"
                                    SportsSubTab.HIGHLIGHTS -> "Highlights ($count)"
                                },
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = when (tab) {
                                    SportsSubTab.LIVE -> Icons.Default.LiveTv
                                    SportsSubTab.UPCOMING -> Icons.Default.CalendarMonth
                                    SportsSubTab.HIGHLIGHTS -> Icons.Default.VideoLibrary
                                },
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White,
                            containerColor = GuddiSurface,
                            labelColor = GuddiTextSecondary,
                            iconColor = GuddiTextSecondary
                        )
                    )
                }
            }

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("sports_search_input"),
                placeholder = {
                    Text(
                        "Search teams, tournaments, highlights...",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        color = GuddiTextMuted
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GuddiTextMuted) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = GuddiTextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GuddiRedPrimary,
                    unfocusedBorderColor = GuddiBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = GuddiSurface,
                    unfocusedContainerColor = GuddiSurface
                )
            )

            Spacer(Modifier.height(10.dp))

            // Tab Content
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedSubTab) {
                    SportsSubTab.LIVE -> {
                        if (liveList.isEmpty()) {
                            item {
                                SportsEmptyStateCard(
                                    title = "No Live ${selectedSport.label} Matches",
                                    message = "When the Owner publishes an active live ${selectedSport.label.lowercase()} match or an upcoming fixture reaches kick-off time, it will appear here automatically."
                                )
                            }
                        } else {
                            items(liveList, key = { it.matchId }) { match ->
                                SportsMatchDetailCard(
                                    match = match,
                                    effectiveStatus = MatchStatus.LIVE,
                                    nowMs = nowMs,
                                    onWatchLive = onWatchLive
                                )
                            }
                        }
                        if (endedList.isNotEmpty()) {
                            item {
                                Text(
                                    text = "RECENTLY ENDED",
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = GuddiTextMuted,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            items(endedList.take(5), key = { "ended_${it.matchId}" }) { match ->
                                SportsMatchDetailCard(
                                    match = match,
                                    effectiveStatus = MatchStatus.ENDED,
                                    nowMs = nowMs,
                                    onWatchLive = onWatchLive
                                )
                            }
                        }
                    }

                    SportsSubTab.UPCOMING -> {
                        if (upcomingList.isEmpty()) {
                            item {
                                SportsEmptyStateCard(
                                    title = "No Upcoming ${selectedSport.label} Fixtures",
                                    message = "Upcoming ${selectedSport.label.lowercase()} schedules added from the Owner Admin Panel will sync here in real time."
                                )
                            }
                        } else {
                            items(upcomingList, key = { it.matchId }) { match ->
                                SportsMatchDetailCard(
                                    match = match,
                                    effectiveStatus = MatchStatus.UPCOMING,
                                    nowMs = nowMs,
                                    onWatchLive = onWatchLive
                                )
                            }
                        }
                    }

                    SportsSubTab.HIGHLIGHTS -> {
                        if (highlightsList.isEmpty()) {
                            item {
                                SportsEmptyStateCard(
                                    title = "No ${selectedSport.label} Highlights Yet",
                                    message = "Authorized ${selectedSport.label.lowercase()} match highlights published by the Owner will appear here with video duration and thumbnails."
                                )
                            }
                        } else {
                            items(highlightsList, key = { it.highlightId }) { hl ->
                                SportsHighlightCard(
                                    highlight = hl,
                                    onPlay = { onWatchHighlight(hl) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePulseBadge(text: String) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(animation = tween(750), repeatMode = RepeatMode.Reverse),
        label = "live_dot_alpha"
    )
    Surface(
        color = GuddiRedPrimary,
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            Text(
                text = text,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun TeamLogoBadge(name: String, logoUrl: String, sizeDp: Int = 44) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(GuddiSurfaceVariant)
            .border(1.dp, GuddiBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (SportsHelper.isValidMediaUrl(logoUrl)) {
            AsyncImage(
                model = logoUrl,
                contentDescription = "$name logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = SportsHelper.teamMonogram(name),
                fontFamily = BebasNeueFontFamily,
                fontSize = (sizeDp * 0.4f).sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun SportsMatchCompactCard(
    match: SportsMatch,
    effectiveStatus: MatchStatus,
    nowMs: Long,
    onActionClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(250.dp)
            .clickable(onClick = onActionClick),
        color = GuddiSurface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (effectiveStatus == MatchStatus.LIVE) GuddiRedPrimary.copy(alpha = 0.7f) else GuddiBorder
        )
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${match.categoryEnum.emoji} ${match.tournamentName}",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = GuddiTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                if (effectiveStatus == MatchStatus.LIVE) {
                    LivePulseBadge(text = "LIVE")
                } else {
                    Text(
                        text = SportsHelper.formatMatchTime(match.startTimeEpochMs),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.White
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    TeamLogoBadge(match.teamAName, match.teamALogoUrl, 38)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = match.teamAName,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
                    Text(
                        text = match.scoreText.ifBlank { "VS" },
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = if (effectiveStatus == MatchStatus.LIVE) GuddiRedPrimary else Color.White
                    )
                    if (effectiveStatus == MatchStatus.UPCOMING) {
                        Text(
                            text = SportsHelper.formatCountdown(match.startTimeEpochMs, nowMs),
                            fontFamily = OutfitFontFamily,
                            fontSize = 9.sp,
                            color = GuddiTextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    TeamLogoBadge(match.teamBName, match.teamBLogoUrl, 38)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = match.teamBName,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SportsMatchDetailCard(
    match: SportsMatch,
    effectiveStatus: MatchStatus,
    nowMs: Long,
    onWatchLive: (SportsMatch) -> Unit
) {
    val activeServers = remember(match) { SportsHelper.getOrderedActiveServers(match) }
    val hasAuthorizedStream = activeServers.isNotEmpty()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sports_match_card_${match.matchId}"),
        color = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (effectiveStatus == MatchStatus.LIVE) GuddiRedPrimary.copy(alpha = 0.75f) else GuddiBorder
        )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            if (SportsHelper.isValidMediaUrl(match.matchBannerUrl)) {
                AsyncImage(
                    model = match.matchBannerUrl,
                    contentDescription = "${match.matchTitle} banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                )
            }
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${match.categoryEnum.emoji} ${match.tournamentName}",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (match.venue.isNotBlank()) {
                        Text(
                            text = match.venue,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                when (effectiveStatus) {
                    MatchStatus.LIVE -> LivePulseBadge(text = "LIVE")
                    MatchStatus.UPCOMING -> Surface(
                        color = Color(0xFF1F2937),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "UPCOMING",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    MatchStatus.ENDED -> Surface(
                        color = Color(0xFF262626),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "ENDED",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = GuddiTextMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    TeamLogoBadge(match.teamAName, match.teamALogoUrl, 52)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = match.teamAName,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text(
                        text = match.scoreText.ifBlank { "VS" },
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 24.sp,
                        color = if (effectiveStatus == MatchStatus.LIVE) GuddiRedPrimary else Color.White
                    )
                    Text(
                        text = SportsHelper.formatMatchDate(match.startTimeEpochMs),
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                    Text(
                        text = SportsHelper.formatMatchTime(match.startTimeEpochMs),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    if (effectiveStatus == MatchStatus.UPCOMING) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = SportsHelper.formatCountdown(match.startTimeEpochMs, nowMs),
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiRedPrimary
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    TeamLogoBadge(match.teamBName, match.teamBLogoUrl, 52)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = match.teamBName,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (effectiveStatus == MatchStatus.LIVE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            activeServers.size > 1 -> "${activeServers.size} Servers • ${activeServers.first().label}"
                            activeServers.size == 1 -> activeServers.first().label
                            else -> "No authorized live source linked yet"
                        },
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { onWatchLive(match) },
                        enabled = hasAuthorizedStream,
                        modifier = Modifier.testTag("sports_watch_live_btn_${match.matchId}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuddiRedPrimary,
                            disabledContainerColor = GuddiSurfaceVariant
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (hasAuthorizedStream) "Watch Live" else "Stream Pending",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SportsHighlightCard(
    highlight: SportsHighlight,
    onPlay: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("sports_highlight_card_${highlight.highlightId}"),
        color = GuddiSurface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .background(GuddiSurfaceVariant)
            ) {
                if (SportsHelper.isValidMediaUrl(highlight.thumbnailUrl)) {
                    AsyncImage(
                        model = highlight.thumbnailUrl,
                        contentDescription = highlight.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_sports_zone_banner_1797819499471),
                        contentDescription = highlight.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC000000))
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(GuddiRedPrimary.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Play highlight",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    color = Color.Black.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = SportsHelper.formatDurationSeconds(highlight.durationSeconds),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = highlight.title,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${highlight.categoryEnum.emoji} ${highlight.tournamentName.ifBlank { highlight.categoryEnum.label }}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (highlight.sourceLabel.isNotBlank()) {
                        Text(
                            text = highlight.sourceLabel,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiRedPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SportsEmptyStateCard(title: String, message: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        color = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Stadium,
                contentDescription = null,
                tint = GuddiRedPrimary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = GuddiTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
