package com.example.admin

import android.app.Application
import androidx.activity.compose.BackHandler
import com.example.staff.OwnerStaffAdminSection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Movie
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
                AdminViewModel(
                    repository = AdminRepository(FirestoreProvider.getDatabase(app)),
                    isPreviewMode = isReadOnlyPreview
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val staffViewModel: com.example.staff.StaffViewModel = viewModel()
    val staffState by staffViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isAdminAuthorized, state.isReadOnlyPreview, state.activeSection) {
        if (state.isAdminAuthorized && !state.isReadOnlyPreview && state.activeSection == AdminSection.STAFF_MANAGEMENT) {
            staffViewModel.ensureLoaded(currentUserId, includeAdminAuditLogs = true)
        }
    }

    var editingContent by remember { mutableStateOf<AdminContentModel?>(null) }
    var confirmDeleteContent by remember { mutableStateOf<AdminContentModel?>(null) }
    var editingSeason by remember { mutableStateOf<AdminSeasonModel?>(null) }
    var showNewSeason by remember { mutableStateOf(false) }
    var editingEpisode by remember { mutableStateOf<AdminEpisodeModel?>(null) }
    var showNewEpisode by remember { mutableStateOf(false) }
    var editingTaxonomy by remember { mutableStateOf<AdminTaxonomyModel?>(null) }
    var showNewTaxonomy by remember { mutableStateOf(false) }
    var editingBanner by remember { mutableStateOf<AdminBannerModel?>(null) }
    var showNewBanner by remember { mutableStateOf(false) }

    BackHandler(enabled = confirmDeleteContent != null) {
        confirmDeleteContent = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("admin_panel_screen")
    ) {
        if (state.isCheckingAuth) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = GuddiRedPrimary)
            }
        } else if (!state.isAdminAuthorized) {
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
                Text(
                    text = "ADMIN ACCESS RESTRICTED",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "This private panel requires an active administrator password session.",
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
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GuddiSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GuddiRedPrimary)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "GUDDI CMS & ADMIN PANEL",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            color = Color.White
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onExitAdmin,
                            modifier = Modifier.testTag("admin_exit_session_btn")
                        ) {
                            Text(
                                text = if (state.isReadOnlyPreview) "EXIT PREVIEW" else "EXIT ADMIN",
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
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "READ-ONLY PREVIEW — Viewing Admin UI only. Uploads, edits, and deletes are disabled.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFEF3C7)
                        )
                    }
                }

                // Section Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GuddiSurfaceVariant)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminSection.values().forEach { section ->
                        val selected = state.activeSection == section
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectSection(section) },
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
                                labelColor = GuddiTextSecondary
                            )
                        )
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
                    when (state.activeSection) {
                        AdminSection.DASHBOARD -> DashboardSection(state, onNavigate = viewModel::selectSection)
                        AdminSection.CONTENT -> ContentSection(
                            items = state.contentList,
                            onEdit = { editingContent = it },
                            onTogglePublish = { viewModel.togglePublish(it) },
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
                        AdminSection.BHOOT_AUDIO -> {
                            val appContext = androidx.compose.ui.platform.LocalContext.current
                            val bhootRepo = remember { com.example.audio.BhootAudioRepository(appContext) }
                            AdminBhootAudioSection(repository = bhootRepo)
                        }
                        AdminSection.SPORTS_ZONE -> {
                            val appContext = androidx.compose.ui.platform.LocalContext.current
                            val sportsRepo = remember { com.example.sports.SportsRepository(appContext) }
                            AdminSportsZoneSection(repository = sportsRepo)
                        }
                        AdminSection.TAXONOMIES -> TaxonomiesSection(
                            activeCollection = state.activeTaxonomyCollection,
                            items = state.taxonomies,
                            onSelectCollection = viewModel::selectTaxonomyCollection,
                            onEdit = { editingTaxonomy = it },
                            onDelete = { viewModel.deleteTaxonomy(state.activeTaxonomyCollection, it.id) }
                        )
                        AdminSection.BANNERS -> BannersSection(
                            banners = state.banners,
                            onEdit = { editingBanner = it },
                            onDelete = { viewModel.deleteBanner(it.bannerId) }
                        )
                        AdminSection.ADS -> AdManagementSection(
                            savedConfig = state.adSettings,
                            persistedDiagnostics = state.adDiagnostics,
                            revenueRecords = state.adRevenueRecords,
                            onOpenRevenueSection = { viewModel.selectSection(AdminSection.REVENUE) },
                            onSaveConfig = viewModel::saveAdSettings,
                            onRefreshDiagnostics = viewModel::loadAdSettingsAndDiagnostics
                        )
                        AdminSection.REVENUE -> AdminRevenueSection(
                            state = state,
                            onSelectPeriod = viewModel::selectRevenuePeriod,
                            onSyncNow = viewModel::syncAdRevenueFromBackend,
                            onRefresh = viewModel::loadRevenueDashboardData,
                            onSaveSettings = viewModel::saveRevenueSettings,
                            onSaveManualRecord = viewModel::saveManualRevenueRecord,
                            onCorrectManualRecord = viewModel::correctManualRevenueRecord
                        )
                        AdminSection.FINANCE -> AdminFinanceSection(
                            state = state,
                            onSelectPeriod = viewModel::selectFinancePeriod,
                            onRefresh = viewModel::loadFinanceDashboardData,
                            onSaveExpense = viewModel::saveBusinessExpense,
                            onSaveFinanceSettings = viewModel::saveFinanceSettings
                        )
                        AdminSection.SUPPORT -> AdminSupportSection(
                            state = state,
                            onRefresh = viewModel::loadSupportManagement,
                            onSelectTicket = viewModel::selectSupportTicket,
                            onUpdateTicketStatus = viewModel::updateTicketStatus,
                            onAssignStaff = viewModel::assignTicketStaff,
                            onSendReply = viewModel::sendAdminSupportReply,
                            onAddInternalNote = viewModel::addSupportInternalNote,
                            onMarkNotificationRead = viewModel::markAdminSupportNotificationRead,
                            onSaveFaq = viewModel::saveSupportFaq,
                            onDeleteFaq = viewModel::deleteSupportFaq,
                            onSeedOfficialFaqs = viewModel::seedOfficialSupportFaqs,
                            onSaveSupportSettings = viewModel::saveSupportSettings
                        )
                        AdminSection.NOTIFICATIONS -> AdminNotificationSection(
                            uiState = state,
                            onRefresh = viewModel::loadNotificationsData,
                            onSaveAnnouncement = viewModel::saveAnnouncement,
                            onDeleteAnnouncement = viewModel::deleteAnnouncement,
                            onPublishAnnouncement = viewModel::publishAnnouncement
                        )
                        AdminSection.USERS -> UsersAndLogsSection(users = state.users, logs = state.auditLogs)
                        AdminSection.TELEGRAM -> AdminTelegramSection(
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
                        AdminSection.STAFF_MANAGEMENT -> OwnerStaffAdminSection(
                            state = staffState,
                            onPaySalary = staffViewModel::paySalary,
                            onUpdateSubmission = staffViewModel::updateSubmission,
                            onUpdateTicketStatus = staffViewModel::updateTicketStatus,
                            onSeedStaffRoster = staffViewModel::seedOfficialStaffRoster
                        )
                        AdminSection.EMPLOYEE_APPLICATIONS -> AdminEmployeeApplicationsSection(
                            applications = state.employeeApplications,
                            onApprove = viewModel::approveEmployeeApplication,
                            onReject = viewModel::rejectEmployeeApplication
                        )
                        AdminSection.SECURITY -> AdminChangePasswordSection(
                            onPasswordChanged = onPasswordChanged,
                            isReadOnlyPreview = state.isReadOnlyPreview
                        )
                    }

                    // Contextual Add FAB (hidden in Read-Only Preview Mode)
                    if (!state.isReadOnlyPreview && state.activeSection in listOf(AdminSection.CONTENT, AdminSection.TAXONOMIES, AdminSection.BANNERS)) {
                        FloatingActionButton(
                            onClick = {
                                when (state.activeSection) {
                                    AdminSection.CONTENT -> editingContent = AdminContentModel()
                                    AdminSection.TAXONOMIES -> showNewTaxonomy = true
                                    AdminSection.BANNERS -> showNewBanner = true
                                    else -> Unit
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
                ) {
                    Text("DELETE", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteContent = null }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }

    if (showNewSeason || editingSeason != null) {
        val seriesId = state.selectedSeriesId ?: ""
        if (seriesId.isNotBlank()) {
            SeasonEditorDialog(
                contentId = seriesId,
                existing = editingSeason,
                onDismiss = {
                    showNewSeason = false
                    editingSeason = null
                },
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
                onDismiss = {
                    showNewEpisode = false
                    editingEpisode = null
                },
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
            onDismiss = {
                showNewTaxonomy = false
                editingTaxonomy = null
            },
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
            onDismiss = {
                showNewBanner = false
                editingBanner = null
            },
            onSave = { banner ->
                showNewBanner = false
                editingBanner = null
                viewModel.saveBanner(banner)
            }
        )
    }
}

@Composable
private fun DashboardSection(state: AdminUiState, onNavigate: (AdminSection) -> Unit) {
    val publishedCount = state.contentList.count { it.isPublished }
    val draftCount = state.contentList.size - publishedCount

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("OVERVIEW METRICS", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Published", "$publishedCount", Modifier.weight(1f)) { onNavigate(AdminSection.CONTENT) }
                StatCard("Drafts", "$draftCount", Modifier.weight(1f)) { onNavigate(AdminSection.CONTENT) }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Users", "${state.users.size}", Modifier.weight(1f)) { onNavigate(AdminSection.USERS) }
                StatCard("Banners", "${state.banners.size}", Modifier.weight(1f)) { onNavigate(AdminSection.BANNERS) }
            }
            Spacer(Modifier.height(10.dp))
            val confirmedAdUsd = state.adRevenueRecords
                .filter { it.verificationStatus != RevenueVerificationStatus.ESTIMATED }
                .sumOf { it.revenueUsd }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(
                    "Ad Revenue (USD)",
                    RevenueAggregator.formatUsd(confirmedAdUsd),
                    Modifier.weight(1f)
                ) { onNavigate(AdminSection.REVENUE) }
                StatCard(
                    "Expenses",
                    "${state.businessExpenses.size}",
                    Modifier.weight(1f)
                ) { onNavigate(AdminSection.FINANCE) }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text("RECENT AUDIT LOGS", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
        }

        if (state.auditLogs.isEmpty()) {
            item {
                Text("No admin actions recorded yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
            }
        } else {
            items(state.auditLogs.take(10), key = { it.logId }) { log ->
                AuditLogRow(log)
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Text(value, fontFamily = BebasNeueFontFamily, fontSize = 28.sp, color = GuddiRedPrimary)
        Text(label, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)
    }
}

@Composable
private fun ContentSection(
    items: List<AdminContentModel>,
    onEdit: (AdminContentModel) -> Unit,
    onTogglePublish: (AdminContentModel) -> Unit,
    onDeleteRequest: (AdminContentModel) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "CATALOG TITLES (${items.size})",
                fontFamily = BebasNeueFontFamily,
                fontSize = 16.sp,
                color = GuddiTextMuted
            )
        }
        items(items, key = { it.contentId }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(GuddiSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = GuddiRedPrimary)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                    Text(
                        "${item.contentType} • ${if (item.isPublished) "PUBLISHED" else "DRAFT"} • ${item.genres.joinToString(", ")}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = if (item.isPublished) GuddiTextMuted else Color(0xFFFFB300)
                    )
                }
                IconButton(onClick = { onTogglePublish(item) }) {
                    Icon(
                        imageVector = if (item.isPublished) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = "Toggle Publish",
                        tint = if (item.isPublished) Color(0xFF00E676) else Color(0xFFFFB300)
                    )
                }
                IconButton(onClick = { onEdit(item) }) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White)
                }
                IconButton(onClick = { onDeleteRequest(item) }) {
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
            Text("SELECT TITLE", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = GuddiTextMuted)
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
                Button(onClick = onAddSeason, enabled = !state.selectedSeriesId.isNullOrBlank(), colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)) {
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
                IconButton(onClick = { onEditSeason(season) }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White) }
                IconButton(onClick = { onDeleteSeason(season.seasonId) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252)) }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("EPISODES (${state.episodes.size})", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
                Button(onClick = onAddEpisode, enabled = !state.selectedSeriesId.isNullOrBlank(), colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)) {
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
                    Text("${ep.durationMinutes}m • ${ep.releaseDate}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                }
                IconButton(onClick = { onEditEpisode(ep) }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.White) }
                IconButton(onClick = { onDeleteEpisode(ep.episodeId) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252)) }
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
        "genres" to "Genres",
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

@Composable
private fun UsersAndLogsSection(users: List<AdminUserOverview>, logs: List<AuditLogEntry>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("USERS (${users.size})", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
        }
        items(users, key = { it.userId }) { user ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuddiSurface)
                    .padding(12.dp)
            ) {
                Text(user.displayName, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    listOf(user.email, user.phoneNumber, user.subscriptionTier).filter { it.isNotBlank() }.joinToString(" • "),
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        }
        item {
            Spacer(Modifier.height(10.dp))
            Text("AUDIT TRAIL (${logs.size})", fontFamily = BebasNeueFontFamily, fontSize = 18.sp, color = Color.White)
        }
        items(logs, key = { it.logId }) { log ->
            AuditLogRow(log)
        }
    }
}

@Composable
private fun AuditLogRow(log: AuditLogEntry) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .padding(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(log.action, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GuddiRedPrimary)
            Text(log.timestampLabel, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
        }
        Text(log.details, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
        Text("By ${log.adminEmail}", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
    }
}
