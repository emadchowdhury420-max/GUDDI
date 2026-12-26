package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun AdminAdHubSection(
    platformSettings: PlatformSettingsConfig,
    adNetworks: List<AdNetworkConfig>,
    adPlacements: List<AdPlacementConfig>,
    isReadOnlyPreview: Boolean,
    onSaveGlobalRules: (downloadAdCount: Int) -> Unit,
    onSaveNetwork: (AdNetworkConfig) -> Unit,
    onDeleteNetwork: (String) -> Unit,
    onSavePlacement: (AdPlacementConfig) -> Unit,
    onOpenLegacySdkAds: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Global, 1=Networks, 2=22 Placements
    var editingNetwork by remember { mutableStateOf<AdNetworkConfig?>(null) }
    var showNewNetwork by remember { mutableStateOf(false) }
    var editingPlacement by remember { mutableStateOf<AdPlacementConfig?>(null) }
    var previewCode by remember { mutableStateOf<Pair<String, String>?>(null) }
    var downloadAdCount by remember(platformSettings.downloadAdCount) {
        mutableIntStateOf(platformSettings.downloadAdCount.coerceIn(0, 5))
    }

    LaunchedEffect(platformSettings.downloadAdCount) {
        downloadAdCount = platformSettings.downloadAdCount.coerceIn(0, 5)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_ad_hub_section")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiSurfaceVariant)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Global Rules", "Ad Networks (${adNetworks.size})", "22 Placements", "Legacy SDK Config").forEachIndexed { idx, label ->
                if (idx < 3) {
                    FilterChip(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            labelColor = GuddiTextSecondary
                        )
                    )
                } else {
                    FilterChip(
                        selected = false,
                        onClick = onOpenLegacySdkAds,
                        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(labelColor = GuddiTextSecondary)
                    )
                }
            }
        }

        when (activeTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text("GLOBAL AD PLAYBACK & DOWNLOAD RULES", fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Mandatory Video Playback Ad Count: 2 Ads", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GuddiRedPrimary)
                            Text(
                                "Every Movie and Web Series Episode playback request runs through a mandatory 2-ad sequence (Ad 1 -> Ad 2 -> Playback) independently per request. There is no daily unlock pass.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = GuddiTextSecondary
                            )
                        }
                    }

                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Download Ad Count (Independent: 0 to 5)", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                            Text(
                                "Controls how many ads play before a viewer starts a download. Does not affect the mandatory 2-ad video playback rule.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = GuddiTextSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (0..5).forEach { count ->
                                    FilterChip(
                                        selected = downloadAdCount == count,
                                        onClick = { if (!isReadOnlyPreview) downloadAdCount = count },
                                        label = { Text("$count", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = GuddiRedPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                            Button(
                                onClick = { onSaveGlobalRules(downloadAdCount) },
                                enabled = !isReadOnlyPreview,
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("save_global_ad_rules_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("SAVE GLOBAL AD RULES", fontFamily = BebasNeueFontFamily)
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurfaceVariant)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.padding(top = 2.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Important: No ad network codes or smartlinks are hardcoded. All active scripts/URLs must be entered by Owner/Admin. Completion verification relies solely on provider-supported callbacks/signals or user confirmation where an ad provider does not offer a completion API.",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextSecondary
                            )
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("AD NETWORKS", fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = Color.White)
                            Button(
                                onClick = { showNewNetwork = true },
                                enabled = !isReadOnlyPreview,
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("add_ad_network_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("ADD NETWORK", fontFamily = BebasNeueFontFamily)
                            }
                        }
                    }
                    if (adNetworks.isEmpty()) {
                        item {
                            EmptyHintCard("No ad networks configured yet. Tap ADD NETWORK to enter your own provider ad code or smartlink URL.")
                        }
                    } else {
                        items(adNetworks, key = { it.networkId }) { net ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GuddiSurface)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(net.name, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                                        Text(
                                            "${net.format} • ${net.platform} • Placement: ${net.placementKey} • P${net.priority} / W${net.rotationWeight}",
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 11.sp,
                                            color = GuddiTextMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Switch(
                                        checked = net.enabled,
                                        onCheckedChange = { if (!isReadOnlyPreview) onSaveNetwork(net.copy(enabled = it)) },
                                        enabled = !isReadOnlyPreview,
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { previewCode = net.name to (net.adCode.ifBlank { net.smartlinkUrl.ifBlank { "(Empty — no code or URL saved)" } }) }) {
                                        Text("PREVIEW", fontFamily = BebasNeueFontFamily, fontSize = 12.sp, color = Color.White)
                                    }
                                    IconButton(onClick = { editingNetwork = net }, enabled = !isReadOnlyPreview) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Network", tint = Color.White)
                                    }
                                    IconButton(onClick = { onDeleteNetwork(net.networkId) }, enabled = !isReadOnlyPreview) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Network", tint = Color(0xFFFF5252))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text("22 PREDEFINED AD PLACEMENTS", fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = Color.White)
                        Text(
                            "Enable individual slots, assign ad code/URL, target platform, priority, frequency, and responsive layout.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                    }
                    items(adPlacements, key = { it.placementId }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                                .clickable(enabled = !isReadOnlyPreview) { editingPlacement = p }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.label, fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                                Text(
                                    "${p.placementId} • ${p.format} • ${p.platform} • ${if (p.codeOrUrl.isBlank()) "No code" else "Configured"}",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = if (p.enabled) Color(0xFF00E676) else GuddiTextMuted
                                )
                            }
                            IconButton(onClick = { editingPlacement = p }, enabled = !isReadOnlyPreview) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Placement", tint = Color.White)
                            }
                            Switch(
                                checked = p.enabled,
                                onCheckedChange = { if (!isReadOnlyPreview) onSavePlacement(p.copy(enabled = it)) },
                                enabled = !isReadOnlyPreview,
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewNetwork || editingNetwork != null) {
        AdNetworkEditorDialog(
            existing = editingNetwork,
            onDismiss = {
                showNewNetwork = false
                editingNetwork = null
            },
            onSave = {
                showNewNetwork = false
                editingNetwork = null
                onSaveNetwork(it)
            }
        )
    }

    editingPlacement?.let { p ->
        AdPlacementEditorDialog(
            placement = p,
            onDismiss = { editingPlacement = null },
            onSave = {
                editingPlacement = null
                onSavePlacement(it)
            }
        )
    }

    previewCode?.let { (title, snippet) ->
        AlertDialog(
            onDismissRequest = { previewCode = null },
            containerColor = GuddiSurface,
            title = { Text("PREVIEW: $title", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = {
                Text(
                    text = snippet,
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextSecondary,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { previewCode = null }) {
                    Text("CLOSE", color = GuddiRedPrimary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdNetworkEditorDialog(
    existing: AdNetworkConfig?,
    onDismiss: () -> Unit,
    onSave: (AdNetworkConfig) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var enabled by remember { mutableStateOf(existing?.enabled ?: false) }
    var adCode by remember { mutableStateOf(existing?.adCode ?: "") }
    var smartlinkUrl by remember { mutableStateOf(existing?.smartlinkUrl ?: "") }
    var format by remember { mutableStateOf(existing?.format ?: ManagedAdFormat.BANNER.name) }
    var placementKey by remember { mutableStateOf(existing?.placementKey ?: "homepage_banner_ad") }
    var platform by remember { mutableStateOf(existing?.platform ?: AdminPlatformTarget.ALL.name) }
    var priority by remember { mutableStateOf((existing?.priority ?: 1).toString()) }
    var weight by remember { mutableStateOf((existing?.rotationWeight ?: 1).toString()) }
    var frequency by remember { mutableStateOf((existing?.frequencyPerSession ?: 0).toString()) }
    var scheduleStart by remember { mutableStateOf(existing?.scheduleStart ?: "") }
    var scheduleEnd by remember { mutableStateOf(existing?.scheduleEnd ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (existing == null) "ADD AD NETWORK" else "EDIT AD NETWORK", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdField("Network Name *", name) { name = it }
                AdField("Ad Script / Code (Optional)", adCode, singleLine = false) { adCode = it }
                AdField("Smartlink / Direct URL (Optional)", smartlinkUrl) { smartlinkUrl = it }
                Text("Ad Format", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ManagedAdFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f.name,
                            onClick = { format = f.name },
                            label = { Text(f.label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                Text("Platform Target", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminPlatformTarget.entries.forEach { t ->
                        FilterChip(
                            selected = platform == t.name,
                            onClick = { platform = t.name },
                            label = { Text(t.label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                AdField("Placement Key", placementKey) { placementKey = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdField("Priority", priority, Modifier.weight(1f)) { priority = it }
                    AdField("Weight", weight, Modifier.weight(1f)) { weight = it }
                    AdField("Freq/Sess", frequency, Modifier.weight(1f)) { frequency = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdField("Start (YYYY-MM-DD)", scheduleStart, Modifier.weight(1f)) { scheduleStart = it }
                    AdField("End (YYYY-MM-DD)", scheduleEnd, Modifier.weight(1f)) { scheduleEnd = it }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enabled", fontFamily = OutfitFontFamily, color = Color.White)
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        AdNetworkConfig(
                            networkId = existing?.networkId ?: "",
                            name = name.trim().ifBlank { "Unnamed Network" },
                            enabled = enabled,
                            adCode = adCode.trim(),
                            smartlinkUrl = smartlinkUrl.trim(),
                            format = format,
                            placementKey = placementKey.trim().ifBlank { "homepage_banner_ad" },
                            platform = platform,
                            priority = (priority.toIntOrNull() ?: 1).coerceIn(1, 100),
                            rotationWeight = (weight.toIntOrNull() ?: 1).coerceIn(1, 100),
                            frequencyPerSession = (frequency.toIntOrNull() ?: 0).coerceIn(0, 100),
                            scheduleStart = scheduleStart.trim(),
                            scheduleEnd = scheduleEnd.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE NETWORK", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdPlacementEditorDialog(
    placement: AdPlacementConfig,
    onDismiss: () -> Unit,
    onSave: (AdPlacementConfig) -> Unit
) {
    var enabled by remember { mutableStateOf(placement.enabled) }
    var codeOrUrl by remember { mutableStateOf(placement.codeOrUrl) }
    var format by remember { mutableStateOf(placement.format) }
    var platform by remember { mutableStateOf(placement.platform) }
    var priority by remember { mutableStateOf(placement.priority.toString()) }
    var frequency by remember { mutableStateOf(placement.frequency.toString()) }
    var responsive by remember { mutableStateOf(placement.responsive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(placement.label.uppercase(), fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdField("Ad Code or Smartlink URL", codeOrUrl, singleLine = false) { codeOrUrl = it }
                Text("Format", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ManagedAdFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f.name,
                            onClick = { format = f.name },
                            label = { Text(f.label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                Text("Platform Target", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminPlatformTarget.entries.forEach { t ->
                        FilterChip(
                            selected = platform == t.name,
                            onClick = { platform = t.name },
                            label = { Text(t.label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdField("Priority", priority, Modifier.weight(1f)) { priority = it }
                    AdField("Frequency", frequency, Modifier.weight(1f)) { frequency = it }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Responsive Sizing", fontFamily = OutfitFontFamily, color = Color.White)
                    Switch(checked = responsive, onCheckedChange = { responsive = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable Placement", fontFamily = OutfitFontFamily, color = Color.White)
                    Switch(checked = enabled, onCheckedChange = { enabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        placement.copy(
                            enabled = enabled,
                            codeOrUrl = codeOrUrl.trim(),
                            format = format,
                            platform = platform,
                            priority = (priority.toIntOrNull() ?: 1).coerceIn(1, 100),
                            frequency = (frequency.toIntOrNull() ?: 0).coerceIn(0, 100),
                            responsive = responsive
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE PLACEMENT", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) }
        }
    )
}

@Composable
private fun AdField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp) },
        singleLine = singleLine,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GuddiRedPrimary,
            unfocusedBorderColor = GuddiBorder,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}
