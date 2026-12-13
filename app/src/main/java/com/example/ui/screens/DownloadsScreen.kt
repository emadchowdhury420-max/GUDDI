package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ads.AdEligibilityState
import com.example.ads.AdPlacement
import com.example.ads.AdSettingsConfig
import com.example.ads.GuddiBannerAdSlot
import com.example.downloads.DownloadEntity
import com.example.downloads.DownloadStatus
import com.example.downloads.GuddiDownloadManager
import com.example.downloads.MultiPartProgressSnapshot
import com.example.downloads.StorageSummary
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DownloadsScreen(
    userId: String,
    downloads: List<DownloadEntity>,
    onPlayOffline: (DownloadEntity) -> Unit,
    adSettings: AdSettingsConfig = AdSettingsConfig(),
    adEligibility: AdEligibilityState = AdEligibilityState(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val downloadManager = remember { GuddiDownloadManager.getInstance(context) }
    val multiPartSnapshots by downloadManager.multiPartProgressFlow.collectAsState()

    var smartDownloadsEnabled by remember { mutableStateOf(downloadManager.isSmartDownloadsWifiOnly()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var confirmClearAll by remember { mutableStateOf(false) }

    val storageSummary by produceState(
        initialValue = StorageSummary(totalDeviceBytes = 0L, availableBytes = 0L, guddiDownloadsBytes = 0L),
        key1 = downloads,
        key2 = userId
    ) {
        value = withContext(Dispatchers.IO) {
            downloadManager.getStorageSummary(userId)
        }
    }

    val downloadingList = remember(downloads) {
        downloads.filter {
            it.downloadStatus == DownloadStatus.DOWNLOADING || it.downloadStatus == DownloadStatus.PAUSED
        }
    }
    val completedList = remember(downloads) {
        downloads.filter { it.downloadStatus == DownloadStatus.COMPLETED }
    }
    val failedList = remember(downloads) {
        downloads.filter { it.downloadStatus == DownloadStatus.FAILED }
    }

    val activeList = when (selectedTab) {
        0 -> downloadingList
        1 -> completedList
        else -> failedList
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .statusBarsPadding()
            .testTag("downloads_screen_container"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    ) {
        // 1. Header + Clear All
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DOWNLOADS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 30.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Phone Storage (Downloads/GUDDI) • Watch anytime offline",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiRedPrimary
                    )
                }

                if (downloads.isNotEmpty()) {
                    IconButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear All Downloads",
                            tint = GuddiTextSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 2. Real Device Storage Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Phone Free: ${GuddiDownloadManager.formatBytes(storageSummary.availableBytes)} • GUDDI: ${GuddiDownloadManager.formatBytes(storageSummary.guddiDownloadsBytes)}",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                        Icon(
                            imageVector = Icons.Default.DownloadDone,
                            contentDescription = "Storage",
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF2B2B38))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(storageSummary.usedRatio.coerceIn(0.03f, 1f))
                                .height(5.dp)
                                .background(GuddiRedGradient)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Download Over Wi-Fi Recommended",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Checks active network before starting offline downloads",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                color = GuddiTextMuted
                            )
                        }

                        Switch(
                            checked = smartDownloadsEnabled,
                            onCheckedChange = { enabled ->
                                smartDownloadsEnabled = enabled
                                downloadManager.setSmartDownloadsWifiOnly(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = GuddiRedPrimary,
                                uncheckedTrackColor = Color(0xFF2C2C3A)
                            )
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 2b. Phase 10 Placement 4: Downloads Slot (suppressed for subscribers)
        item {
            GuddiBannerAdSlot(
                placement = AdPlacement.DOWNLOADS_AUDIO_SLOT,
                adSettings = adSettings,
                eligibility = adEligibility
            )
        }

        // 3. Tabs: Downloading / Completed / Failed
        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = GuddiSurface,
                contentColor = Color.White,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = GuddiRedPrimary
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "ACTIVE (${downloadingList.size})",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "COMPLETED (${completedList.size})",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            text = "FAILED (${failedList.size})",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp
                        )
                    }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 4. Tab Content
        if (activeList.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = when (selectedTab) {
                            0 -> Icons.Default.Downloading
                            1 -> Icons.Default.DownloadDone
                            else -> Icons.Default.ErrorOutline
                        },
                        contentDescription = null,
                        tint = GuddiTextMuted,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = when (selectedTab) {
                            0 -> "No Active Downloads"
                            1 -> "No Completed Offline Titles"
                            else -> "No Failed Downloads"
                        },
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Open any movie or episode and tap Download to save it for offline viewing.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                }
            }
        } else {
            items(activeList, key = { it.downloadId }) { entity ->
                DownloadItemCard(
                    entity = entity,
                    multiPartSnapshot = multiPartSnapshots[entity.downloadId],
                    onPlayOffline = { onPlayOffline(entity) },
                    onPause = { scope.launch { downloadManager.pauseDownload(entity.downloadId) } },
                    onResume = { scope.launch { downloadManager.resumeDownload(entity.downloadId) } },
                    onRetry = { scope.launch { downloadManager.retryDownload(entity.downloadId) } },
                    onDelete = { scope.launch { downloadManager.cancelAndDelete(entity.downloadId) } }
                )
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text("Clear All Downloads?", fontFamily = BebasNeueFontFamily, fontSize = 20.sp, color = Color.White)
            },
            text = {
                Text(
                    "All offline videos and partial downloads stored on this device will be removed.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearAll = false
                        scope.launch { downloadManager.clearAllForUser(userId) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("CLEAR ALL", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    entity: DownloadEntity,
    multiPartSnapshot: MultiPartProgressSnapshot?,
    onPlayOffline: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val status = entity.downloadStatus
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurfaceVariant)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = status == DownloadStatus.COMPLETED) { onPlayOffline() }
            .padding(10.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = entity.posterUrl,
                    contentDescription = entity.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 64.dp, height = 88.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(GuddiSurface)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entity.title,
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 17.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entity.subtitle.isNotBlank()) {
                        Text(
                            text = entity.subtitle,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildString {
                            append(entity.quality)
                            append(" • ")
                            append(
                                if (entity.totalBytes > 0L) {
                                    "${GuddiDownloadManager.formatBytes(entity.downloadedBytes)} / ${GuddiDownloadManager.formatBytes(entity.totalBytes)}"
                                } else {
                                    GuddiDownloadManager.formatBytes(entity.downloadedBytes)
                                }
                            )
                        },
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = if (status == DownloadStatus.COMPLETED) GuddiGreen else GuddiRedPrimary
                    )

                    if (status == DownloadStatus.DOWNLOADING) {
                        val speedStr = if (entity.speedBytesPerSec > 0L) "${GuddiDownloadManager.formatBytes(entity.speedBytesPerSec)}/s" else "Connecting..."
                        val etaStr = GuddiDownloadManager.formatEta(entity.etaSeconds)
                        val modeLabel = if (multiPartSnapshot?.isMultiPart == true) {
                            "${multiPartSnapshot.partCount}-Part Turbo"
                        } else {
                            "Streaming"
                        }
                        Text(
                            text = "${entity.progressPercent}% • $modeLabel • $speedStr • $etaStr",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = if (multiPartSnapshot?.isMultiPart == true) Color(0xFF38BDF8) else GuddiTextMuted
                        )
                    } else if (status == DownloadStatus.PAUSED) {
                        Text(
                            text = "Paused at ${entity.progressPercent}%",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiTextMuted
                        )
                    } else if (status == DownloadStatus.FAILED) {
                        Text(
                            text = entity.errorMessage ?: "Download failed",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiRedPrimary,
                            maxLines = 2
                        )
                    } else {
                        Text(
                            text = "Saved in Phone Storage (Downloads/GUDDI)",
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiGreen
                        )
                    }
                }

                // Controls
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (status) {
                        DownloadStatus.COMPLETED -> {
                            IconButton(onClick = onPlayOffline, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play Offline",
                                    tint = Color.White
                                )
                            }
                        }
                        DownloadStatus.DOWNLOADING -> {
                            IconButton(onClick = onPause, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Pause,
                                    contentDescription = "Pause Download",
                                    tint = Color.White
                                )
                            }
                        }
                        DownloadStatus.PAUSED -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Resume Download",
                                    tint = GuddiGreen
                                )
                            }
                        }
                        DownloadStatus.FAILED -> {
                            IconButton(onClick = onRetry, modifier = Modifier.size(48.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Retry Download",
                                    tint = GuddiRedPrimary
                                )
                            }
                        }
                    }

                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED) {
                                Icons.Default.Close
                            } else {
                                Icons.Default.Delete
                            },
                            contentDescription = "Remove Download",
                            tint = GuddiTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED) {
                Spacer(modifier = Modifier.height(8.dp))
                val fractions = multiPartSnapshot?.partFractions
                if (multiPartSnapshot?.isMultiPart == true && !fractions.isNullOrEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (fractions.size > 4) 3.dp else 4.dp)
                    ) {
                        fractions.forEach { partFraction ->
                            LinearProgressIndicator(
                                progress = { partFraction },
                                color = if (status == DownloadStatus.PAUSED) GuddiTextMuted else Color(0xFF38BDF8),
                                trackColor = GuddiSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }
                    }
                } else {
                    LinearProgressIndicator(
                        progress = { entity.progressFraction },
                        color = if (status == DownloadStatus.PAUSED) GuddiTextMuted else GuddiRedPrimary,
                        trackColor = GuddiSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}
