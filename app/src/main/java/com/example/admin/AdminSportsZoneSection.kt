package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sports.MatchStatus
import com.example.sports.SportCategory
import com.example.sports.SportsHelper
import com.example.sports.SportsHighlight
import com.example.sports.SportsMatch
import com.example.sports.SportsRepository
import com.example.sports.SportsStreamServer
import com.example.sports.StreamSourceType
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.launch

/**
 * Private Owner Admin Panel CMS for GUDDI Sports Zone.
 * Approved Controls: Match Management, Cricket/Football Management, Match Banner Management,
 * Streaming Source Management, Server Priority Management, Match Status Management,
 * Highlights Management, and Publish/Unpublish (Visibility) Controls.
 */
@Composable
fun AdminSportsZoneSection(repository: SportsRepository) {
    val scope = rememberCoroutineScope()
    val matches by repository.observeAllMatchesForAdmin().collectAsState(initial = emptyList())
    val highlights by repository.observeAllHighlightsForAdmin().collectAsState(initial = emptyList())

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Matches & Fixtures, 1 = Highlights
    var sportFilter by remember { mutableStateOf<SportCategory?>(null) } // null = All
    var editingMatch by remember { mutableStateOf<SportsMatch?>(null) }
    var editingHighlight by remember { mutableStateOf<SportsHighlight?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val filteredMatches = remember(matches, sportFilter) {
        if (sportFilter == null) matches else matches.filter { it.categoryEnum == sportFilter }
    }
    val filteredHighlights = remember(highlights, sportFilter) {
        if (sportFilter == null) highlights else highlights.filter { it.categoryEnum == sportFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_sports_zone_section")
    ) {
        // Sub-tabs + Add Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiSurfaceVariant)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                label = { Text("Matches (${matches.size})", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GuddiRedPrimary,
                    selectedLabelColor = Color.White,
                    labelColor = GuddiTextSecondary
                )
            )
            FilterChip(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                label = { Text("Highlights (${highlights.size})", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GuddiRedPrimary,
                    selectedLabelColor = Color.White,
                    labelColor = GuddiTextSecondary
                )
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    errorMessage = null
                    statusMessage = null
                    if (activeTab == 0) {
                        editingMatch = SportsMatch(
                            sport = (sportFilter ?: SportCategory.FOOTBALL).name,
                            startTimeEpochMs = System.currentTimeMillis() + 3_600_000L
                        )
                    } else {
                        editingHighlight = SportsHighlight(
                            sport = (sportFilter ?: SportCategory.FOOTBALL).name
                        )
                    }
                },
                modifier = Modifier.testTag("admin_sports_add_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(4.dp))
                Text(if (activeTab == 0) "Add Match" else "Add Highlight", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }

        // Cricket / Football Management Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiSurface)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = sportFilter == null,
                onClick = { sportFilter = null },
                label = { Text("All Sports", fontSize = 11.sp, fontFamily = OutfitFontFamily) }
            )
            FilterChip(
                selected = sportFilter == SportCategory.FOOTBALL,
                onClick = { sportFilter = SportCategory.FOOTBALL },
                label = { Text("⚽ Football", fontSize = 11.sp, fontFamily = OutfitFontFamily) }
            )
            FilterChip(
                selected = sportFilter == SportCategory.CRICKET,
                onClick = { sportFilter = SportCategory.CRICKET },
                label = { Text("🏏 Cricket", fontSize = 11.sp, fontFamily = OutfitFontFamily) }
            )
        }

        statusMessage?.let {
            Text(
                text = it,
                color = Color(0xFF4ADE80),
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F2E1E))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
        errorMessage?.let {
            Text(
                text = it,
                color = Color(0xFFFFCDD2),
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF330C10))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeTab == 0) {
                if (filteredMatches.isEmpty()) {
                    item {
                        AdminEmptySportsHint("No matches or fixtures found. Tap 'Add Match' to configure a match banner, multiple streaming servers, priorities, and publish status.")
                    }
                } else {
                    items(filteredMatches, key = { it.matchId }) { match ->
                        val effective = SportsHelper.resolveEffectiveStatus(match)
                        val activeSrvCount = SportsHelper.getOrderedActiveServers(match).size
                        Surface(
                            color = GuddiSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${match.categoryEnum.emoji} ${match.matchTitle}",
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${match.tournamentName} • ${SportsHelper.formatMatchDate(match.startTimeEpochMs)} ${SportsHelper.formatMatchTime(match.startTimeEpochMs)}",
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.sp,
                                            color = GuddiTextSecondary
                                        )
                                        Text(
                                            text = "Status: ${effective.label} • ${if (match.isVisible) "Published" else "Unpublished"} • $activeSrvCount active server(s)${if (match.matchBannerUrl.isNotBlank()) " • Banner set" else ""}",
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.sp,
                                            color = if (effective == MatchStatus.LIVE) GuddiRedPrimary else GuddiTextMuted
                                        )
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            repository.toggleMatchVisibility(match)
                                                .onSuccess { statusMessage = "${if (match.isVisible) "Unpublished" else "Published"} ${match.matchTitle}" }
                                                .onFailure { errorMessage = it.message ?: "Failed to update visibility" }
                                        }
                                    }) {
                                        Icon(
                                            imageVector = if (match.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = "Publish or unpublish match",
                                            tint = if (match.isVisible) Color(0xFF4ADE80) else GuddiTextMuted
                                        )
                                    }
                                    IconButton(onClick = { editingMatch = match }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit match and servers", tint = Color.White)
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            repository.deleteMatch(match.matchId)
                                                .onSuccess { statusMessage = "Deleted ${match.matchTitle}" }
                                                .onFailure { errorMessage = it.message ?: "Delete failed" }
                                        }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete match", tint = GuddiRedPrimary)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MatchStatus.entries.forEach { st ->
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    repository.updateMatchStatus(match, st)
                                                        .onSuccess { statusMessage = "${match.matchTitle} marked ${st.label}" }
                                                        .onFailure { errorMessage = it.message ?: "Status update failed" }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = st.label,
                                                fontFamily = OutfitFontFamily,
                                                fontSize = 10.sp,
                                                color = if (match.storedStatusEnum == st) GuddiRedPrimary else Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredHighlights.isEmpty()) {
                    item {
                        AdminEmptySportsHint("No match highlights yet. Tap 'Add Highlight' to publish authorized direct or embedded football/cricket highlights.")
                    }
                } else {
                    items(filteredHighlights, key = { it.highlightId }) { hl ->
                        Surface(
                            color = GuddiSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${hl.categoryEnum.emoji} ${hl.title}",
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${hl.sourceTypeEnum.label} • ${SportsHelper.formatDurationSeconds(hl.durationSeconds)} • ${if (hl.isVisible) "Published" else "Unpublished"}",
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = GuddiTextSecondary
                                    )
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        repository.toggleHighlightVisibility(hl)
                                            .onSuccess { statusMessage = "${if (hl.isVisible) "Unpublished" else "Published"} highlight" }
                                            .onFailure { errorMessage = it.message ?: "Update failed" }
                                    }
                                }) {
                                    Icon(
                                        imageVector = if (hl.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = "Publish or unpublish highlight",
                                        tint = if (hl.isVisible) Color(0xFF4ADE80) else GuddiTextMuted
                                    )
                                }
                                IconButton(onClick = { editingHighlight = hl }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit highlight", tint = Color.White)
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        repository.deleteHighlight(hl.highlightId)
                                            .onSuccess { statusMessage = "Deleted highlight" }
                                            .onFailure { errorMessage = it.message ?: "Delete failed" }
                                    }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete highlight", tint = GuddiRedPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingMatch?.let { initial ->
        MatchEditorDialog(
            initial = initial,
            onDismiss = { editingMatch = null },
            onSave = { updated ->
                scope.launch {
                    repository.saveMatch(updated)
                        .onSuccess {
                            statusMessage = "Saved ${it.matchTitle} (${it.streamServers.size} server(s) synced)"
                            errorMessage = null
                            editingMatch = null
                        }
                        .onFailure { err ->
                            errorMessage = err.message ?: "Could not save match"
                        }
                }
            }
        )
    }

    editingHighlight?.let { initial ->
        HighlightEditorDialog(
            initial = initial,
            onDismiss = { editingHighlight = null },
            onSave = { updated ->
                scope.launch {
                    repository.saveHighlight(updated)
                        .onSuccess {
                            statusMessage = "Published highlight '${it.title}' (synced)"
                            errorMessage = null
                            editingHighlight = null
                        }
                        .onFailure { err ->
                            errorMessage = err.message ?: "Could not save highlight"
                        }
                }
            }
        )
    }
}

@Composable
private fun AdminEmptySportsHint(message: String) {
    Surface(
        color = GuddiSurface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = GuddiTextSecondary,
            modifier = Modifier.padding(18.dp)
        )
    }
}

@Composable
private fun MatchEditorDialog(
    initial: SportsMatch,
    onDismiss: () -> Unit,
    onSave: (SportsMatch) -> Unit
) {
    var sport by remember { mutableStateOf(initial.categoryEnum) }
    var status by remember { mutableStateOf(initial.storedStatusEnum) }
    var tournament by remember { mutableStateOf(initial.tournamentName) }
    var teamA by remember { mutableStateOf(initial.teamAName) }
    var teamALogo by remember { mutableStateOf(initial.teamALogoUrl) }
    var teamB by remember { mutableStateOf(initial.teamBName) }
    var teamBLogo by remember { mutableStateOf(initial.teamBLogoUrl) }
    var score by remember { mutableStateOf(initial.scoreText) }
    var venue by remember { mutableStateOf(initial.venue) }
    var bannerUrl by remember { mutableStateOf(initial.matchBannerUrl) }
    var startDateTime by remember { mutableStateOf(SportsHelper.formatIsoDateTimeInput(initial.startTimeEpochMs)) }
    var endDateTime by remember { mutableStateOf(initial.endTimeEpochMs?.let { SportsHelper.formatIsoDateTimeInput(it) }.orEmpty()) }
    var isVisible by remember { mutableStateOf(initial.isVisible) }
    var isFeatured by remember { mutableStateOf(initial.isFeatured) }
    var servers by remember {
        mutableStateOf(
            if (initial.streamServers.isNotEmpty()) {
                initial.streamServers.sortedBy { it.priority }
            } else if (initial.liveStreamUrl.isNotBlank()) {
                listOf(
                    SportsStreamServer(
                        serverId = "srv_1",
                        label = initial.streamSourceLabel.ifBlank { "Server 1 — Official Source" },
                        url = initial.liveStreamUrl,
                        sourceType = StreamSourceType.DIRECT.name,
                        priority = 1,
                        isEnabled = true,
                        embedAllowed = true
                    )
                )
            } else {
                emptyList()
            }
        )
    }
    var newSrvLabel by remember { mutableStateOf("") }
    var newSrvUrl by remember { mutableStateOf("") }
    var newSrvType by remember { mutableStateOf(StreamSourceType.DIRECT) }
    var newSrvEmbedAllowed by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = {
            Text(
                if (initial.matchId.isBlank()) "Add Match & Multi-Server Streams" else "Edit Match & Servers",
                color = Color.White,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SportCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = sport == cat,
                            onClick = { sport = cat },
                            label = { Text("${cat.emoji} ${cat.label}", fontSize = 11.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MatchStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label, fontSize = 10.sp) }
                        )
                    }
                }
                OutlinedTextField(value = tournament, onValueChange = { tournament = it }, label = { Text("Tournament Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teamA, onValueChange = { teamA = it }, label = { Text("Team A Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teamALogo, onValueChange = { teamALogo = it }, label = { Text("Team A Logo URL (https://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teamB, onValueChange = { teamB = it }, label = { Text("Team B Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teamBLogo, onValueChange = { teamBLogo = it }, label = { Text("Team B Logo URL (https://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bannerUrl, onValueChange = { bannerUrl = it }, label = { Text("Match Banner URL (https://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = score, onValueChange = { score = it }, label = { Text("Score / Status Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = venue, onValueChange = { venue = it }, label = { Text("Venue") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = startDateTime, onValueChange = { startDateTime = it }, label = { Text("Start (YYYY-MM-DD HH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { startDateTime = SportsHelper.formatIsoDateTimeInput(System.currentTimeMillis()); status = MatchStatus.LIVE }) { Text("Live Now", fontSize = 11.sp) }
                    TextButton(onClick = { startDateTime = SportsHelper.formatIsoDateTimeInput(System.currentTimeMillis() + 3_600_000L); status = MatchStatus.UPCOMING }) { Text("+1h", fontSize = 11.sp) }
                    TextButton(onClick = { startDateTime = SportsHelper.formatIsoDateTimeInput(System.currentTimeMillis() + 86_400_000L); status = MatchStatus.UPCOMING }) { Text("+1d", fontSize = 11.sp) }
                }
                OutlinedTextField(value = endDateTime, onValueChange = { endDateTime = it }, label = { Text("End (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                HorizontalDivider(color = GuddiBorder, modifier = Modifier.padding(vertical = 4.dp))
                Text("STREAMING SERVERS & PRIORITY", color = GuddiRedPrimary, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                servers.forEachIndexed { idx, srv ->
                    Surface(
                        color = GuddiSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "P${idx + 1}: ${srv.label}${if (!srv.isEnabled) " (Disabled)" else ""}",
                                        color = if (srv.isEnabled) Color.White else GuddiTextMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${srv.sourceTypeEnum.label} • ${if (srv.embedAllowed) "Embed OK" else "External only"}",
                                        color = GuddiTextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val copy = servers.toMutableList()
                                            val item = copy.removeAt(idx)
                                            copy.add(idx - 1, item)
                                            servers = copy.mapIndexed { i, s -> s.copy(priority = i + 1) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Increase priority", tint = Color.White)
                                }
                                IconButton(
                                    onClick = {
                                        if (idx < servers.lastIndex) {
                                            val copy = servers.toMutableList()
                                            val item = copy.removeAt(idx)
                                            copy.add(idx + 1, item)
                                            servers = copy.mapIndexed { i, s -> s.copy(priority = i + 1) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Decrease priority", tint = Color.White)
                                }
                                IconButton(
                                    onClick = {
                                        servers = servers.filterIndexed { i, _ -> i != idx }.mapIndexed { i, s -> s.copy(priority = i + 1) }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove server", tint = GuddiRedPrimary)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        servers = servers.mapIndexed { i, s ->
                                            if (i == idx) s.copy(isEnabled = !s.isEnabled) else s
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(if (srv.isEnabled) "Disable" else "Enable", fontSize = 10.sp, color = Color.White)
                                }
                                if (srv.sourceTypeEnum == StreamSourceType.EMBED) {
                                    OutlinedButton(
                                        onClick = {
                                            servers = servers.mapIndexed { i, s ->
                                                if (i == idx) s.copy(embedAllowed = !s.embedAllowed) else s
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(if (srv.embedAllowed) "Embed ON" else "Embed OFF", fontSize = 10.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Add New Server mini-form
                OutlinedTextField(value = newSrvLabel, onValueChange = { newSrvLabel = it }, label = { Text("New Server Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = newSrvUrl, onValueChange = { newSrvUrl = it }, label = { Text("Authorized Stream/Embed URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StreamSourceType.entries.forEach { t ->
                        FilterChip(
                            selected = newSrvType == t,
                            onClick = { newSrvType = t },
                            label = { Text(t.label, fontSize = 10.sp) }
                        )
                    }
                }
                if (newSrvType == StreamSourceType.EMBED) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Provider permits embedding", color = Color.White, fontSize = 11.sp, fontFamily = OutfitFontFamily)
                        Switch(checked = newSrvEmbedAllowed, onCheckedChange = { newSrvEmbedAllowed = it })
                    }
                }
                OutlinedButton(
                    onClick = {
                        val u = newSrvUrl.trim()
                        if (!SportsHelper.isValidMediaUrl(u)) {
                            validationError = "Server URL must start with https:// or http://."
                            return@OutlinedButton
                        }
                        if (newSrvType == StreamSourceType.EMBED && !SportsHelper.isValidEmbedUrl(u)) {
                            validationError = "Authorized embed servers must use https://."
                            return@OutlinedButton
                        }
                        if (servers.size >= 10) {
                            validationError = "Maximum 10 servers per match."
                            return@OutlinedButton
                        }
                        val nextPriority = servers.size + 1
                        servers = servers + SportsStreamServer(
                            serverId = "srv_${System.currentTimeMillis()}_$nextPriority",
                            label = newSrvLabel.trim().ifBlank { "Server $nextPriority" },
                            url = u,
                            sourceType = newSrvType.name,
                            priority = nextPriority,
                            isEnabled = true,
                            embedAllowed = newSrvEmbedAllowed
                        )
                        newSrvLabel = ""
                        newSrvUrl = ""
                        validationError = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Server to List", fontSize = 12.sp)
                }

                HorizontalDivider(color = GuddiBorder, modifier = Modifier.padding(vertical = 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Published (visible to viewers)", color = Color.White, fontFamily = OutfitFontFamily, fontSize = 13.sp)
                    Switch(checked = isVisible, onCheckedChange = { isVisible = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Featured match", color = Color.White, fontFamily = OutfitFontFamily, fontSize = 13.sp)
                    Switch(checked = isFeatured, onCheckedChange = { isFeatured = it })
                }
                validationError?.let {
                    Text(it, color = Color(0xFFFF5252), fontSize = 11.sp, fontFamily = OutfitFontFamily)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startMs = SportsHelper.parseDateTimeInput(startDateTime) ?: System.currentTimeMillis()
                    val endMs = endDateTime.takeIf { it.isNotBlank() }?.let { SportsHelper.parseDateTimeInput(it) }
                    if (tournament.isBlank() || teamA.isBlank() || teamB.isBlank()) {
                        validationError = "Tournament, Team A, and Team B are required."
                        return@Button
                    }
                    if (!SportsHelper.isValidOptionalUrl(teamALogo) || !SportsHelper.isValidOptionalUrl(teamBLogo) || !SportsHelper.isValidOptionalUrl(bannerUrl)) {
                        validationError = "Logo and banner URLs must start with https:// or http://."
                        return@Button
                    }
                    val prioritized = servers.mapIndexed { idx, s -> s.copy(priority = idx + 1) }
                    onSave(
                        initial.copy(
                            sport = sport.name,
                            status = status.name,
                            tournamentName = tournament.trim(),
                            teamAName = teamA.trim(),
                            teamALogoUrl = teamALogo.trim(),
                            teamBName = teamB.trim(),
                            teamBLogoUrl = teamBLogo.trim(),
                            matchBannerUrl = bannerUrl.trim(),
                            scoreText = score.trim(),
                            venue = venue.trim(),
                            startTimeEpochMs = startMs,
                            endTimeEpochMs = endMs,
                            liveStreamUrl = prioritized.firstOrNull { it.isEnabled }?.url.orEmpty(),
                            streamSourceLabel = prioritized.firstOrNull { it.isEnabled }?.label.orEmpty(),
                            streamServers = prioritized,
                            isVisible = isVisible,
                            isFeatured = isFeatured
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("Save Match", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = GuddiTextSecondary) }
        }
    )
}

@Composable
private fun HighlightEditorDialog(
    initial: SportsHighlight,
    onDismiss: () -> Unit,
    onSave: (SportsHighlight) -> Unit
) {
    var sport by remember { mutableStateOf(initial.categoryEnum) }
    var title by remember { mutableStateOf(initial.title) }
    var tournament by remember { mutableStateOf(initial.tournamentName) }
    var thumbnailUrl by remember { mutableStateOf(initial.thumbnailUrl) }
    var videoUrl by remember { mutableStateOf(initial.videoUrl) }
    var sourceType by remember { mutableStateOf(initial.sourceTypeEnum) }
    var embedAllowed by remember { mutableStateOf(initial.embedAllowed) }
    var durationSecondsText by remember { mutableStateOf(if (initial.durationSeconds > 0) initial.durationSeconds.toString() else "") }
    var sourceLabel by remember { mutableStateOf(initial.sourceLabel) }
    var releaseDate by remember { mutableStateOf(initial.releaseDate) }
    var isVisible by remember { mutableStateOf(initial.isVisible) }
    var isFeatured by remember { mutableStateOf(initial.isFeatured) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (initial.highlightId.isBlank()) "Publish Match Highlight" else "Edit Highlight", color = Color.White, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SportCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = sport == cat,
                            onClick = { sport = cat },
                            label = { Text("${cat.emoji} ${cat.label}", fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Highlight Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tournament, onValueChange = { tournament = it }, label = { Text("Tournament Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = thumbnailUrl, onValueChange = { thumbnailUrl = it }, label = { Text("Thumbnail URL (https://)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = videoUrl, onValueChange = { videoUrl = it }, label = { Text("Authorized Video / Embed URL *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StreamSourceType.entries.forEach { t ->
                        FilterChip(
                            selected = sourceType == t,
                            onClick = { sourceType = t },
                            label = { Text(t.label, fontSize = 10.sp) }
                        )
                    }
                }
                if (sourceType == StreamSourceType.EMBED) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Provider permits embedding", color = Color.White, fontSize = 12.sp, fontFamily = OutfitFontFamily)
                        Switch(checked = embedAllowed, onCheckedChange = { embedAllowed = it })
                    }
                }
                OutlinedTextField(value = durationSecondsText, onValueChange = { durationSecondsText = it.filter { ch -> ch.isDigit() } }, label = { Text("Duration in Seconds") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sourceLabel, onValueChange = { sourceLabel = it }, label = { Text("Source / Broadcaster Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = releaseDate, onValueChange = { releaseDate = it }, label = { Text("Release Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Published (visible to viewers)", color = Color.White, fontFamily = OutfitFontFamily, fontSize = 13.sp)
                    Switch(checked = isVisible, onCheckedChange = { isVisible = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Featured highlight", color = Color.White, fontFamily = OutfitFontFamily, fontSize = 13.sp)
                    Switch(checked = isFeatured, onCheckedChange = { isFeatured = it })
                }
                validationError?.let {
                    Text(it, color = Color(0xFFFF5252), fontSize = 11.sp, fontFamily = OutfitFontFamily)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        validationError = "Highlight title is required."
                        return@Button
                    }
                    if (!SportsHelper.isValidMediaUrl(videoUrl)) {
                        validationError = "Authorized video URL must start with https:// or http://."
                        return@Button
                    }
                    if (sourceType == StreamSourceType.EMBED && !SportsHelper.isValidEmbedUrl(videoUrl)) {
                        validationError = "Authorized embedded highlights must use https://."
                        return@Button
                    }
                    if (!SportsHelper.isValidOptionalUrl(thumbnailUrl)) {
                        validationError = "Thumbnail URL must start with https:// or http://."
                        return@Button
                    }
                    onSave(
                        initial.copy(
                            sport = sport.name,
                            title = title.trim(),
                            tournamentName = tournament.trim(),
                            thumbnailUrl = thumbnailUrl.trim(),
                            videoUrl = videoUrl.trim(),
                            sourceType = sourceType.name,
                            embedAllowed = embedAllowed,
                            durationSeconds = durationSecondsText.toIntOrNull()?.coerceIn(0, 86400) ?: 0,
                            sourceLabel = sourceLabel.trim(),
                            releaseDate = releaseDate.trim(),
                            isVisible = isVisible,
                            isFeatured = isFeatured
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("Publish Highlight", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = GuddiTextSecondary) }
        }
    )
}
