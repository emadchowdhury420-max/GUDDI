package com.example.admin

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirestoreProvider
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun AdminPanelScreen(
    currentUserId: String,
    onClose: () -> Unit,
    onExitAdmin: () -> Unit = onClose,
    onPasswordChanged: (String) -> Unit = { onExitAdmin() },
    isReadOnlyPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    val viewModel: AdminViewModel = viewModel(
        key = if (isReadOnlyPreview) "admin_preview_$currentUserId" else "admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val db = FirestoreProvider.getDatabase(app)
                AdminViewModel(
                    repository = AdminRepository(db),
                    isPreviewMode = isReadOnlyPreview,
                    step02Repository = Step02AdminRepository(db)
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var editingContent by remember { mutableStateOf<AdminContentModel?>(null) }
    var confirmDeleteContent by remember { mutableStateOf<AdminContentModel?>(null) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var editingSeason by remember { mutableStateOf<AdminSeasonModel?>(null) }
    var showNewSeason by remember { mutableStateOf(false) }
    var editingEpisode by remember { mutableStateOf<AdminEpisodeModel?>(null) }
    var showNewEpisode by remember { mutableStateOf(false) }
    var editingTaxonomy by remember { mutableStateOf<AdminTaxonomyModel?>(null) }
    var showNewTaxonomy by remember { mutableStateOf(false) }
    var editingBanner by remember { mutableStateOf<AdminBannerModel?>(null) }
    var showNewBanner by remember { mutableStateOf(false) }

    BackHandler(enabled = state.activeSubView != null || confirmDeleteContent != null || showLogoutDialog) {
        when {
            confirmDeleteContent != null -> confirmDeleteContent = null
            showLogoutDialog -> showLogoutDialog = false
            state.activeSubView != null -> viewModel.openSubView(null)
        }
    }

    val handleSelectSection: (AdminSection) -> Unit = { section ->
        if (section == AdminSection.LOGOUT) {
            showLogoutDialog = true
        } else {
            viewModel.selectSection(section)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("admin_panel_screen")
    ) {
        when {
            state.isCheckingAuth -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GuddiRedPrimary)
                }
            }

            !state.isAdminAuthorized -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = "Admin Restricted",
                        tint = GuddiRedPrimary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("ADMIN ACCESS RESTRICTED", fontFamily = BebasNeueFontFamily, fontSize = 24.sp, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "This private panel requires an active administrator password session.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        color = GuddiTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("RETURN TO GUDDI", fontFamily = BebasNeueFontFamily, fontSize = 16.sp)
                    }
                }
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWide = maxWidth >= 840.dp

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top Header Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GuddiSurface)
                                .border(0.5.dp, GuddiBorder)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                if (state.activeSubView != null) {
                                    IconButton(onClick = { viewModel.openSubView(null) }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                                    }
                                } else {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GuddiRedPrimary)
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(
                                    text = when (state.activeSubView) {
                                        "banners" -> "HERO BANNERS"
                                        "legacy_ads" -> "LEGACY AD SDK CONFIG"
                                        "telegram" -> "TELEGRAM AUTO-POST"
                                        "sports" -> "SPORTS ZONE CMS"
                                        else -> "GUDDI ADMIN PANEL"
                                    },
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 20.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { showLogoutDialog = true },
                                    modifier = Modifier.testTag("admin_exit_session_btn")
                                ) {
                                    Text(
                                        text = if (state.isReadOnlyPreview) "EXIT PREVIEW" else "LOGOUT",
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = GuddiRedPrimary
                                    )
                                }
                                IconButton(onClick = onClose) {
                                    Icon(Icons.Default.Close, contentDescription = "Close Admin", tint = Color.White)
                                }
                            }
                        }

                        if (state.isReadOnlyPreview) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF332200))
                                    .border(0.5.dp, Color(0xFFF59E0B).copy(alpha = 0.5f))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("admin_readonly_preview_banner"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "READ-ONLY PREVIEW — Viewing Admin UI only. Edits and deletes are disabled.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFEF3C7)
                                )
                            }
                        }

                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            // Wide-screen 13-item left sidebar
                            if (isWide) {
                                Column(
                                    modifier = Modifier
                                        .width(236.dp)
                                        .fillMaxHeight()
                                        .background(GuddiSurface)
                                        .border(0.5.dp, GuddiBorder)
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AdminSection.entries.forEach { section ->
                                        val selected = state.activeSection == section && state.activeSubView == null
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) GuddiRedPrimary else Color.Transparent)
                                                .clickable { handleSelectSection(section) }
                                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                                .testTag("sidebar_${section.name.lowercase()}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = sectionIcon(section),
                                                contentDescription = section.label,
                                                tint = when {
                                                    section == AdminSection.LOGOUT -> Color(0xFFFF8A80)
                                                    selected -> Color.White
                                                    else -> GuddiTextSecondary
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = section.label,
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.sp,
                                                color = when {
                                                    section == AdminSection.LOGOUT -> Color(0xFFFF8A80)
                                                    selected -> Color.White
                                                    else -> GuddiTextSecondary
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                // Compact phone 13-item horizontal menu
                                if (!isWide) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(GuddiSurfaceVariant)
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AdminSection.entries.forEach { section ->
                                            val selected = state.activeSection == section && state.activeSubView == null
                                            FilterChip(
                                                selected = selected,
                                                onClick = { handleSelectSection(section) },
                                                label = {
                                                    Text(
                                                        text = section.label,
                                                        fontFamily = OutfitFontFamily,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 12.sp
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = GuddiRedPrimary,
                                                    selectedLabelColor = Color.White,
                                                    labelColor = if (section == AdminSection.LOGOUT) Color(0xFFFF8A80) else GuddiTextSecondary
                                                )
                                            )
                                        }
                                    }
                                }

                                if (state.isLoading) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = GuddiRedPrimary,
                                        trackColor = GuddiSurface
                                    )
                                }

                                if (state.errorMessage != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF330C10))
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFFF5252))
                                        Spacer(Modifier.width(8.dp))
                                        Text(state.errorMessage ?: "", color = Color(0xFFFFCDD2), fontFamily = OutfitFontFamily, fontSize = 12.sp)
                                    }
                                }

                                if (state.successMessage != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF0F2E1E))
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF00E676))
                                        Spacer(Modifier.width(8.dp))
                                        Text(state.successMessage ?: "", color = Color(0xFFC8E6C9), fontFamily = OutfitFontFamily, fontSize = 12.sp)
                                    }
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    when (state.activeSubView) {
                                        "banners" -> BannersSection(
                                            banners = state.banners,
                                            onEdit = { editingBanner = it },
                                            onDelete = { viewModel.deleteBanner(it.bannerId) }
                                        )
                                        "legacy_ads" -> AdManagementSection(
                                            savedConfig = state.adSettings,
                                            persistedDiagnostics = state.adDiagnostics,
                                            revenueRecords = state.adRevenueRecords,
                                            onOpenRevenueSection = { viewModel.selectSection(AdminSection.INCOME) },
                                            onSaveConfig = viewModel::saveAdSettings,
                                            onRefreshDiagnostics = viewModel::loadAdSettingsAndDiagnostics
                                        )
                                        "telegram" -> AdminTelegramSection(
                                            state = state,
                                            onRefresh = viewModel::loadTelegramDashboardData,
                                            onLoadSeasonsAndEpisodes = viewModel::loadSeasonsAndEpisodesForPreview,
                                            onSaveSettings = viewModel::saveTelegramSettings,
                                            onTestConnection = viewModel::testTelegramBotConnection,
                                            onProcessQueueNow = viewModel::processTelegramQueueNow,
                                            onPublishNow = viewModel::publishToTelegramNow,
                                            onSchedulePublish = viewModel::scheduleTelegramPublish,
                                            onSyncUpdate = viewModel::syncTelegramPostUpdate,
                                            onRetryQueueItem = viewModel::retryTelegramQueueItem,
                                            onCancelQueueItem = viewModel::cancelTelegramQueueItem,
                                            onRescheduleQueueItem = viewModel::rescheduleTelegramQueueItem,
                                            onManualDeletePost = viewModel::manualDeleteTelegramPost
                                        )
                                        "sports" -> {
                                            val appContext = LocalContext.current
                                            val sportsRepo = remember { com.example.sports.SportsRepository(appContext) }
                                            AdminSportsZoneSection(repository = sportsRepo)
                                        }
                                        else -> when (state.activeSection) {
                                            AdminSection.DASHBOARD -> AdminDashboardStep02Section(
                                                state = state,
                                                onSelectDateRange = viewModel::selectStep02DateRange,
                                                onNavigate = handleSelectSection,
                                                onQuickAddContent = { if (!state.isReadOnlyPreview) editingContent = AdminContentModel() },
                                                onRefresh = viewModel::loadDashboardData
                                            )
                                            AdminSection.MOVIES -> MovieManagementSection(
                                                items = state.contentList,
                                                isReadOnlyPreview = state.isReadOnlyPreview,
                                                onEdit = { editingContent = it },
                                                onTogglePublish = { viewModel.togglePublish(it) },
                                                onToggleFeatured = { viewModel.toggleFeatured(it) },
                                                onDeleteRequest = { confirmDeleteContent = it }
                                            )
                                            AdminSection.SERIES -> SeriesEpisodesSection(
                                                state = state,
                                                onSelectSeries = viewModel::selectSeriesForEpisodes,
                                                onAddSeason = { showNewSeason = true },
                                                onEditSeason = { editingSeason = it },
                                                onDeleteSeason = viewModel::deleteSeason,
                                                onAddEpisode = { showNewEpisode = true },
                                                onEditEpisode = { editingEpisode = it },
                                                onDeleteEpisode = viewModel::deleteEpisode
                                            )
                                            AdminSection.AUDIO -> {
                                                val appContext = LocalContext.current
                                                val bhootRepo = remember { com.example.audio.BhootAudioRepository(appContext) }
                                                AdminBhootAudioSection(repository = bhootRepo)
                                            }
                                            AdminSection.CATEGORIES -> TaxonomiesSection(
                                                activeCollection = state.activeTaxonomyCollection,
                                                items = state.taxonomies,
                                                onSelectCollection = viewModel::selectTaxonomyCollection,
                                                onEdit = { editingTaxonomy = it },
                                                onDelete = { viewModel.deleteTaxonomy(state.activeTaxonomyCollection, it.id) }
                                            )
                                            AdminSection.HOMEPAGE -> AdminHomepageSection(
                                                platformSettings = state.platformSettings,
                                                isReadOnlyPreview = state.isReadOnlyPreview,
                                                bannersCount = state.banners.size,
                                                onSaveSections = viewModel::saveHomepageSections,
                                                onOpenBanners = { viewModel.openSubView("banners") }
                                            )
                                            AdminSection.ADS -> AdminAdHubSection(
                                                platformSettings = state.platformSettings,
                                                adNetworks = state.adNetworks,
                                                adPlacements = state.adPlacements,
                                                isReadOnlyPreview = state.isReadOnlyPreview,
                                                onSaveGlobalRules = viewModel::saveGlobalDownloadAdCount,
                                                onSaveNetwork = viewModel::saveAdNetwork,
                                                onDeleteNetwork = viewModel::deleteAdNetwork,
                                                onSavePlacement = viewModel::saveAdPlacement,
                                                onOpenLegacySdkAds = { viewModel.openSubView("legacy_ads") }
                                            )
                                            AdminSection.ANALYTICS -> AdminAnalyticsSection(
                                                events = state.analyticsEvents,
                                                selectedRange = state.step02DateRange,
                                                onSelectRange = viewModel::selectStep02DateRange,
                                                onRefresh = viewModel::loadStep02Analytics
                                            )
                                            AdminSection.INCOME -> AdminIncomeSection(
                                                records = state.incomeRecords,
                                                payments = state.incomePayments,
                                                selectedRange = state.step02DateRange,
                                                isReadOnlyPreview = state.isReadOnlyPreview,
                                                onSelectRange = viewModel::selectStep02DateRange,
                                                onSaveRecord = viewModel::saveIncomeRecord,
                                                onDeleteRecord = viewModel::deleteIncomeRecord,
                                                onSavePayment = viewModel::saveIncomePayment,
                                                onDeletePayment = viewModel::deleteIncomePayment,
                                                onExportStatus = viewModel::showInfoMessage
                                            )
                                            AdminSection.COMMUNITY -> AdminCommunitySection(
                                                community = state.platformSettings.community,
                                                isReadOnlyPreview = state.isReadOnlyPreview,
                                                onSaveCommunity = viewModel::saveCommunitySettings
                                            )
                                            AdminSection.SETTINGS -> AdminPlatformSettingsSection(
                                                settings = state.platformSettings,
                                                isReadOnlyPreview = state.isReadOnlyPreview,
                                                onSaveSettings = viewModel::savePlatformSettings,
                                                onOpenTelegramTools = { viewModel.openSubView("telegram") },
                                                onOpenSportsTools = { viewModel.openSubView("sports") }
                                            )
                                            AdminSection.SECURITY -> AdminChangePasswordSection(
                                                onPasswordChanged = onPasswordChanged,
                                                isReadOnlyPreview = state.isReadOnlyPreview
                                            )
                                            AdminSection.LOGOUT -> Unit
                                        }
                                    }

                                    // Contextual Add FAB
                                    val showFab = !state.isReadOnlyPreview && (
                                        state.activeSubView == "banners" ||
                                            (state.activeSubView == null && state.activeSection in listOf(AdminSection.MOVIES, AdminSection.CATEGORIES))
                                        )
                                    if (showFab) {
                                        FloatingActionButton(
                                            onClick = {
                                                when {
                                                    state.activeSubView == "banners" -> showNewBanner = true
                                                    state.activeSection == AdminSection.MOVIES -> editingContent = AdminContentModel()
                                                    state.activeSection == AdminSection.CATEGORIES -> showNewTaxonomy = true
                                                }
                                            },
                                            containerColor = GuddiRedPrimary,
                                            contentColor = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(20.dp)
                                                .testTag("admin_add_fab")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Add Item")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    editingContent?.let { item ->
        ContentEditorDialog(
            item = item,
            onDismiss = { editingContent = null },
            onSave = { updated ->
                editingContent = null
                viewModel.saveContent(updated)
            }
        )
    }

    confirmDeleteContent?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteContent = null },
            containerColor = GuddiSurface,
            title = { Text("Delete Content?", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = { Text("Permanently remove '${target.title}' from Firestore catalog?", fontFamily = OutfitFontFamily, color = GuddiTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteContent = null
                        viewModel.deleteContent(target.contentId, target.title)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) { Text("DELETE", fontFamily = BebasNeueFontFamily) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteContent = null }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = GuddiSurface,
            title = { Text(if (state.isReadOnlyPreview) "Exit Preview?" else "Logout Admin Session?", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = { Text("Close the private Owner Admin Panel and return to GUDDI viewer mode.", fontFamily = OutfitFontFamily, color = GuddiTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onExitAdmin()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) { Text("LOGOUT", fontFamily = BebasNeueFontFamily) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }

    if (showNewSeason || editingSeason != null) {
        val seriesId = state.selectedSeriesId ?: ""
        if (seriesId.isNotBlank()) {
            SeasonEditorDialog(
                contentId = seriesId,
                existing = editingSeason,
                onDismiss = { showNewSeason = false; editingSeason = null },
                onSave = { season ->
                    showNewSeason = false
                    editingSeason = null
                    viewModel.saveSeason(season)
                }
            )
        }
    }

    if (showNewEpisode || editingEpisode != null) {
        val seriesId = state.selectedSeriesId ?: ""
        if (seriesId.isNotBlank()) {
            EpisodeEditorDialog(
                contentId = seriesId,
                seasons = state.seasons,
                existing = editingEpisode,
                onDismiss = { showNewEpisode = false; editingEpisode = null },
                onSave = { ep ->
                    showNewEpisode = false
                    editingEpisode = null
                    viewModel.saveEpisode(ep)
                }
            )
        }
    }

    if (showNewTaxonomy || editingTaxonomy != null) {
        TaxonomyEditorDialog(
            collection = state.activeTaxonomyCollection,
            existing = editingTaxonomy,
            onDismiss = { showNewTaxonomy = false; editingTaxonomy = null },
            onSave = { item ->
                showNewTaxonomy = false
                editingTaxonomy = null
                viewModel.saveTaxonomy(state.activeTaxonomyCollection, item)
            }
        )
    }

    if (showNewBanner || editingBanner != null) {
        BannerEditorDialog(
            existing = editingBanner,
            onDismiss = { showNewBanner = false; editingBanner = null },
            onSave = { banner ->
                showNewBanner = false
                editingBanner = null
                viewModel.saveBanner(banner)
            }
        )
    }
}

private fun sectionIcon(section: AdminSection): ImageVector = when (section) {
    AdminSection.DASHBOARD -> Icons.Default.Dashboard
    AdminSection.MOVIES -> Icons.Default.Movie
    AdminSection.SERIES -> Icons.Default.Tv
    AdminSection.AUDIO -> Icons.Default.Headphones
    AdminSection.CATEGORIES -> Icons.Default.Category
    AdminSection.HOMEPAGE -> Icons.Default.Home
    AdminSection.ADS -> Icons.Default.Campaign
    AdminSection.ANALYTICS -> Icons.Default.Analytics
    AdminSection.INCOME -> Icons.Default.AttachMoney
    AdminSection.COMMUNITY -> Icons.Default.Groups
    AdminSection.SETTINGS -> Icons.Default.Settings
    AdminSection.SECURITY -> Icons.Default.Security
    AdminSection.LOGOUT -> Icons.AutoMirrored.Filled.Logout
}

@Composable
private fun MovieManagementSection(
    items: List<AdminContentModel>,
    isReadOnlyPreview: Boolean,
    onEdit: (AdminContentModel) -> Unit,
    onTogglePublish: (AdminContentModel) -> Unit,
    onToggleFeatured: (AdminContentModel) -> Unit,
    onDeleteRequest: (AdminContentModel) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, MOVIE, PUBLISHED, DRAFT, FEATURED

    val filtered = remember(items, searchQuery, filterMode) {
        items.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.category.contains(searchQuery, ignoreCase = true) ||
                item.genres.any { it.contains(searchQuery, ignoreCase = true) }
            val matchesFilter = when (filterMode) {
                "MOVIE" -> item.contentType.equals("MOVIE", true)
                "PUBLISHED" -> item.isPublished
                "DRAFT" -> !item.isPublished
                "FEATURED" -> item.isFeatured
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GuddiTextMuted) },
                placeholder = { Text("Search movies, genres, categories...", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GuddiRedPrimary,
                    unfocusedBorderColor = GuddiBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("movie_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All", "MOVIE" to "Movies", "PUBLISHED" to "Published", "DRAFT" to "Drafts", "FEATURED" to "Featured").forEach { (key, label) ->
                    FilterChip(
                        selected = filterMode == key,
                        onClick = { filterMode = key },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("CATALOG TITLES (${filtered.size} / ${items.size})", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = GuddiTextMuted)
        }
        items(filtered, key = { it.contentId }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(GuddiSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = GuddiRedPrimary)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${item.contentType} • ${if (item.isPublished) "PUBLISHED" else "DRAFT"} • ${item.releaseYear}${if (item.downloadUrl.isNotBlank()) " • DL" else ""}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        color = if (item.isPublished) GuddiTextMuted else Color(0xFFFFB300)
                    )
                }
                IconButton(onClick = { onToggleFeatured(item) }, enabled = !isReadOnlyPreview) {
                    Icon(
                        imageVector = if (item.isFeatured) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Feature Movie",
                        tint = if (item.isFeatured) Color(0xFFFFB300) else GuddiTextMuted
                    )
                }
                IconButton(onClick = { onTogglePublish(item) }, enabled = !isReadOnlyPreview) {
                    Icon(
                        imageVector = if (item.isPublished) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Toggle Publish",
                        tint = if (item.isPublished) Color(0xFF00E676) else Color(0xFFFFB300)
                    )
                }
                IconButton(onClick = { onEdit(item) }, enabled = !isReadOnlyPreview) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White)
                }
                IconButton(onClick = { onDeleteRequest(item) }, enabled = !isReadOnlyPreview) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252))
                }
            }
        }
    }
}

@Composable
private fun SeriesEpisodesSection(
    state: AdminUiState,
    onSelectSeries: (String) -> Unit,
    onAddSeason: () -> Unit,
    onEditSeason: (AdminSeasonModel) -> Unit,
    onDeleteSeason: (String) -> Unit,
    onAddEpisode: () -> Unit,
    onEditEpisode: (AdminEpisodeModel) -> Unit,
    onDeleteEpisode: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("SELECT SERIES / TITLE", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = GuddiTextMuted)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.contentList.forEach { content ->
                    FilterChip(
                        selected = state.selectedSeriesId == content.contentId,
                        onClick = { onSelectSeries(content.contentId) },
                        label = { Text(content.title, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SEASONS (${state.seasons.size})", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
                Button(onClick = onAddSeason, enabled = !state.selectedSeriesId.isNullOrBlank() && !state.isReadOnlyPreview, colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)) {
                    Text("+ SEASON", fontFamily = BebasNeueFontFamily)
                }
            }
        }

        items(state.seasons, key = { it.seasonId }) { season ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuddiSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("S${season.seasonNumber} • ${season.title}", fontFamily = OutfitFontFamily, color = Color.White, modifier = Modifier.weight(1f))
                IconButton(onClick = { onEditSeason(season) }, enabled = !state.isReadOnlyPreview) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White) }
                IconButton(onClick = { onDeleteSeason(season.seasonId) }, enabled = !state.isReadOnlyPreview) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252)) }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("EPISODES (${state.episodes.size})", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
                Button(onClick = onAddEpisode, enabled = !state.selectedSeriesId.isNullOrBlank() && !state.isReadOnlyPreview, colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)) {
                    Text("+ EPISODE", fontFamily = BebasNeueFontFamily)
                }
            }
        }

        items(state.episodes, key = { it.episodeId }) { ep ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuddiSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ep ${ep.episodeNumber}: ${ep.title}", fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text("${ep.durationMinutes}m • ${ep.releaseDate}${if (ep.downloadUrl.isNotBlank()) " • DL Ready" else ""}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                }
                IconButton(onClick = { onEditEpisode(ep) }, enabled = !state.isReadOnlyPreview) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White) }
                IconButton(onClick = { onDeleteEpisode(ep.episodeId) }, enabled = !state.isReadOnlyPreview) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252)) }
            }
        }
    }
}

@Composable
private fun TaxonomiesSection(
    activeCollection: String,
    items: List<AdminTaxonomyModel>,
    onSelectCollection: (String) -> Unit,
    onEdit: (AdminTaxonomyModel) -> Unit,
    onDelete: (AdminTaxonomyModel) -> Unit
) {
    val collections = listOf(
        "genres" to "Categories / Genres",
        "languages" to "Languages",
        "countries" to "Countries",
        "industries" to "Industries",
        "content_types" to "Content Types"
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                collections.forEach { (key, label) ->
                    FilterChip(
                        selected = activeCollection == key,
                        onClick = { onSelectCollection(key) },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                    )
                }
            }
        }
        items(items, key = { it.id }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuddiSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${item.secondaryValue} ${item.name}".trim(), fontFamily = OutfitFontFamily, color = Color.White, modifier = Modifier.weight(1f))
                IconButton(onClick = { onEdit(item) }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White) }
                IconButton(onClick = { onDelete(item) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252)) }
            }
        }
    }
}

@Composable
private fun BannersSection(
    banners: List<AdminBannerModel>,
    onEdit: (AdminBannerModel) -> Unit,
    onDelete: (AdminBannerModel) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("HERO BANNERS (${banners.size})", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = GuddiTextMuted)
        }
        items(banners, key = { it.bannerId }) { banner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuddiSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(banner.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Priority ${banner.priority} • ${if (banner.isActive) "Active" else "Hidden"}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                }
                IconButton(onClick = { onEdit(banner) }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White) }
                IconButton(onClick = { onDelete(banner) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252)) }
            }
        }
    }
}
