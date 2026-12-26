package com.example.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ads.AdDiagnosticEntry
import com.example.ads.AdSettingsConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminSection(val label: String) {
    DASHBOARD("Dashboard"),
    MOVIES("Movie Management"),
    SERIES("Web Series Management"),
    AUDIO("Audio Management"),
    CATEGORIES("Category Management"),
    HOMEPAGE("Homepage Management"),
    ADS("Advertisement Management"),
    ANALYTICS("User Activity & Analytics"),
    INCOME("Income Tracking"),
    COMMUNITY("Community Management"),
    SETTINGS("Website & App Settings"),
    SECURITY("Security Settings"),
    LOGOUT("Logout")
}

data class AdminUiState(
    val isAdminAuthorized: Boolean = false,
    val isReadOnlyPreview: Boolean = false,
    val isCheckingAuth: Boolean = true,
    val activeSection: AdminSection = AdminSection.DASHBOARD,
    val contentList: List<AdminContentModel> = emptyList(),
    val selectedSeriesId: String? = null,
    val seasons: List<AdminSeasonModel> = emptyList(),
    val episodes: List<AdminEpisodeModel> = emptyList(),
    val activeTaxonomyCollection: String = "genres",
    val taxonomies: List<AdminTaxonomyModel> = emptyList(),
    val banners: List<AdminBannerModel> = emptyList(),
    val adSettings: AdSettingsConfig = AdSettingsConfig(),
    val adDiagnostics: List<AdDiagnosticEntry> = emptyList(),
    val revenuePeriod: RevenuePeriod = RevenuePeriod.LAST_30_DAYS,
    val adRevenueRecords: List<AdRevenueRecord> = emptyList(),
    val networkSyncStatuses: List<AdNetworkSyncStatus> = emptyList(),
    val revenueSettings: RevenueSettingsConfig = RevenueSettingsConfig(),
    val financePeriod: FinancePeriod = FinancePeriod.MONTHLY,
    val businessExpenses: List<BusinessExpenseRecord> = emptyList(),
    val financeSettings: FinanceSettingsConfig = FinanceSettingsConfig(),
    val supportTickets: List<com.example.support.SupportTicketRecord> = emptyList(),
    val selectedSupportTicketId: String? = null,
    val selectedTicketMessages: List<com.example.support.SupportMessageRecord> = emptyList(),
    val selectedTicketAttachments: List<com.example.support.SupportAttachmentRecord> = emptyList(),
    val selectedTicketInternalNotes: List<com.example.support.SupportInternalNoteRecord> = emptyList(),
    val supportFaqs: List<com.example.support.SupportFaqRecord> = emptyList(),
    val supportSettings: com.example.profile.SupportSettingsConfig = com.example.profile.SupportSettingsConfig(),
    val adminSupportNotifications: List<com.example.support.SupportNotificationRecord> = emptyList(),
    val authorizedSupportStaff: List<Pair<String, String>> = emptyList(),
    val announcements: List<com.example.notifications.AnnouncementRecord> = emptyList(),
    val notificationDeliveryLogs: List<com.example.notifications.NotificationDeliveryLogRecord> = emptyList(),
    val registeredTokensCount: Int = 0,
    val telegramSettings: TelegramSettingsConfig = TelegramSettingsConfig(),
    val telegramPosts: List<TelegramPostRecord> = emptyList(),
    val telegramQueue: List<TelegramQueueItem> = emptyList(),
    val telegramLogs: List<TelegramPublishLogRecord> = emptyList(),
    val telegramAnalytics: TelegramAnalyticsSummary = TelegramAnalyticsSummary(),
    val telegramPreviewSeasons: List<AdminSeasonModel> = emptyList(),
    val telegramPreviewEpisodes: List<AdminEpisodeModel> = emptyList(),
    val telegramConnectionMessage: String? = null,
    val users: List<AdminUserOverview> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    // Step 02 state
    val step02DateRange: Step02DateRange = Step02DateRange.LAST_30_DAYS,
    val platformSettings: PlatformSettingsConfig = PlatformSettingsConfig(),
    val adNetworks: List<AdNetworkConfig> = emptyList(),
    val adPlacements: List<AdPlacementConfig> = AdPlacementConfig.PREDEFINED.map { (id, label) -> AdPlacementConfig(placementId = id, label = label) },
    val analyticsEvents: List<AnalyticsEventRecord> = emptyList(),
    val incomeRecords: List<IncomeRecord> = emptyList(),
    val incomePayments: List<IncomePaymentRecord> = emptyList(),
    val allSeasonsCount: Int = 0,
    val allEpisodesCount: Int = 0,
    val bhootAudioCount: Int = 0,
    val categoriesCount: Int = 0,
    val activeSubView: String? = null, // null | "banners" | "legacy_ads" | "telegram" | "sports"
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AdminViewModel(
    private val repository: AdminRepository,
    private val isPreviewMode: Boolean = false,
    private val step02Repository: Step02AdminRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    init {
        checkAdminSession()
    }

    fun checkAdminSession() {
        viewModelScope.launch {
            if (isPreviewMode) {
                _uiState.update {
                    it.copy(
                        isAdminAuthorized = true,
                        isReadOnlyPreview = true,
                        isCheckingAuth = false,
                        isLoading = true,
                        errorMessage = null
                    )
                }
                val publicContent = repository.getPublicContentForPreview()
                _uiState.update {
                    it.copy(
                        contentList = publicContent,
                        isLoading = false
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isCheckingAuth = true, errorMessage = null) }
            val isAuthorized = repository.verifyAdminAccess()
            _uiState.update {
                it.copy(
                    isAdminAuthorized = isAuthorized,
                    isReadOnlyPreview = false,
                    isCheckingAuth = false
                )
            }
            if (isAuthorized) {
                loadDashboardData()
            }
        }
    }

    fun selectSection(section: AdminSection) {
        _uiState.update { it.copy(activeSection = section, activeSubView = null, errorMessage = null, successMessage = null) }
        if (isPreviewMode) {
            return
        }
        when (section) {
            AdminSection.DASHBOARD -> loadDashboardData()
            AdminSection.MOVIES -> loadContent()
            AdminSection.SERIES -> loadSeriesAndEpisodes()
            AdminSection.AUDIO -> Unit
            AdminSection.CATEGORIES -> loadTaxonomy(_uiState.value.activeTaxonomyCollection)
            AdminSection.HOMEPAGE -> {
                loadBanners()
                loadStep02SettingsAndAds()
            }
            AdminSection.ADS -> {
                loadAdSettingsAndDiagnostics()
                loadStep02SettingsAndAds()
            }
            AdminSection.ANALYTICS -> loadStep02Analytics()
            AdminSection.INCOME -> loadStep02Income()
            AdminSection.COMMUNITY, AdminSection.SETTINGS -> loadStep02SettingsAndAds()
            AdminSection.SECURITY, AdminSection.LOGOUT -> Unit
        }
    }

    fun openSubView(subView: String?) {
        _uiState.update { it.copy(activeSubView = subView, errorMessage = null, successMessage = null) }
        if (isPreviewMode) return
        when (subView) {
            "banners" -> loadBanners()
            "legacy_ads" -> loadAdSettingsAndDiagnostics()
            "telegram" -> loadTelegramDashboardData()
        }
    }

    fun loadDashboardData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val content = repository.getAllContent()
            val users = repository.getUsersOverview()
            val banners = repository.getBanners()
            val logs = repository.getAuditLogs()
            val adSettings = repository.getAdSettings()
            val adDiagnostics = repository.getAdDiagnostics()
            val adRevenue = repository.getAdRevenueRecords()
            val syncStatuses = repository.getNetworkSyncStatuses()
            val revenueSettings = repository.getRevenueSettings()
            val businessExpenses = repository.getBusinessExpenses()
            val financeSettings = repository.getFinanceSettings()
            val supportTickets = repository.getAllSupportTickets()
            val adminSupportNotifications = repository.getAdminSupportNotifications()
            val telegramSettings = repository.getTelegramSettings()
            val telegramAnalytics = repository.getTelegramAnalytics()

            val s02 = step02Repository
            val pSettings = s02?.getPlatformSettings() ?: _uiState.value.platformSettings
            val networks = s02?.getAdNetworks() ?: _uiState.value.adNetworks
            val placements = s02?.getAdPlacements() ?: _uiState.value.adPlacements
            val events = s02?.getAnalyticsEvents(1000) ?: _uiState.value.analyticsEvents
            val incomeRecs = s02?.getIncomeRecords() ?: _uiState.value.incomeRecords
            val incomePays = s02?.getIncomePayments() ?: _uiState.value.incomePayments
            val counts = s02?.getCatalogCounts() ?: Step02AdminRepository.CatalogCounts()

            _uiState.update {
                it.copy(
                    contentList = content,
                    users = users,
                    banners = banners,
                    auditLogs = logs,
                    adSettings = adSettings,
                    adDiagnostics = adDiagnostics,
                    adRevenueRecords = adRevenue,
                    networkSyncStatuses = syncStatuses,
                    revenueSettings = revenueSettings,
                    businessExpenses = businessExpenses,
                    financeSettings = financeSettings,
                    supportTickets = supportTickets,
                    adminSupportNotifications = adminSupportNotifications,
                    telegramSettings = telegramSettings,
                    telegramAnalytics = telegramAnalytics,
                    platformSettings = pSettings,
                    adNetworks = networks,
                    adPlacements = placements,
                    analyticsEvents = events,
                    incomeRecords = incomeRecs,
                    incomePayments = incomePays,
                    allSeasonsCount = counts.seasonsCount,
                    allEpisodesCount = counts.episodesCount,
                    bhootAudioCount = counts.audioCount,
                    categoriesCount = counts.categoriesCount,
                    isLoading = false
                )
            }
        }
    }

    fun loadContent() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val list = repository.getAllContent()
            _uiState.update { it.copy(contentList = list, isLoading = false) }
        }
    }

    fun saveContent(item: AdminContentModel) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.saveContent(item)
            result.onSuccess {
                _uiState.update { it.copy(successMessage = "Saved '${item.title}' to Firestore!") }
                loadContent()
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save content.") }
            }
        }
    }

    fun togglePublish(item: AdminContentModel) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.setPublishStatus(item, !item.isPublished)
            result.onSuccess {
                _uiState.update {
                    it.copy(successMessage = if (!item.isPublished) "Published '${item.title}'" else "Moved '${item.title}' to Draft")
                }
                loadContent()
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to update publish status.") }
            }
        }
    }

    fun deleteContent(contentId: String, title: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.deleteContent(contentId, title)
            result.onSuccess {
                _uiState.update { it.copy(successMessage = "Deleted '$title'") }
                loadContent()
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to delete content.") }
            }
        }
    }

    // --- Seasons & Episodes ---

    fun selectSeriesForEpisodes(contentId: String) {
        _uiState.update { it.copy(selectedSeriesId = contentId) }
        loadSeriesAndEpisodes()
    }

    fun loadSeriesAndEpisodes() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val allContent = repository.getAllContent()
            val seriesCandidates = allContent.filter { it.contentType == "SERIES" || it.contentType == "DRAMA" }
            val selectedId = _uiState.value.selectedSeriesId
                ?.takeIf { id -> allContent.any { it.contentId == id } }
                ?: seriesCandidates.firstOrNull()?.contentId
                ?: allContent.firstOrNull()?.contentId

            val seasons = if (selectedId != null) repository.getSeasons(selectedId) else emptyList()
            val episodes = if (selectedId != null) repository.getEpisodes(selectedId) else emptyList()

            _uiState.update {
                it.copy(
                    contentList = allContent,
                    selectedSeriesId = selectedId,
                    seasons = seasons,
                    episodes = episodes,
                    isLoading = false
                )
            }
        }
    }

    fun saveSeason(season: AdminSeasonModel) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.saveSeason(season).onSuccess {
                _uiState.update { it.copy(successMessage = "Season saved!") }
                loadSeriesAndEpisodes()
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save season.") }
            }
        }
    }

    fun deleteSeason(seasonId: String) {
        viewModelScope.launch {
            repository.deleteSeason(seasonId).onSuccess {
                _uiState.update { it.copy(successMessage = "Season deleted.") }
                loadSeriesAndEpisodes()
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to delete season.") }
            }
        }
    }

    fun saveEpisode(episode: AdminEpisodeModel) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.saveEpisode(episode).onSuccess {
                _uiState.update { it.copy(successMessage = "Episode saved!") }
                loadSeriesAndEpisodes()
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save episode.") }
            }
        }
    }

    fun deleteEpisode(episodeId: String) {
        viewModelScope.launch {
            repository.deleteEpisode(episodeId).onSuccess {
                _uiState.update { it.copy(successMessage = "Episode deleted.") }
                loadSeriesAndEpisodes()
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to delete episode.") }
            }
        }
    }

    // --- Taxonomies ---

    fun selectTaxonomyCollection(collection: String) {
        _uiState.update { it.copy(activeTaxonomyCollection = collection) }
        loadTaxonomy(collection)
    }

    fun loadTaxonomy(collection: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val list = repository.getTaxonomy(collection)
            _uiState.update { it.copy(taxonomies = list, isLoading = false) }
        }
    }

    fun saveTaxonomy(collection: String, item: AdminTaxonomyModel) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.saveTaxonomy(collection, item).onSuccess {
                _uiState.update { it.copy(successMessage = "Saved '${item.name}' in $collection!") }
                loadTaxonomy(collection)
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save item.") }
            }
        }
    }

    fun deleteTaxonomy(collection: String, id: String) {
        viewModelScope.launch {
            repository.deleteTaxonomy(collection, id).onSuccess {
                _uiState.update { it.copy(successMessage = "Removed item.") }
                loadTaxonomy(collection)
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to delete item.") }
            }
        }
    }

    // --- Banners ---

    fun loadBanners() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val banners = repository.getBanners()
            _uiState.update { it.copy(banners = banners, isLoading = false) }
        }
    }

    fun saveBanner(banner: AdminBannerModel) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.saveBanner(banner).onSuccess {
                _uiState.update { it.copy(successMessage = "Banner saved!") }
                loadBanners()
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save banner.") }
            }
        }
    }

    fun deleteBanner(bannerId: String) {
        viewModelScope.launch {
            repository.deleteBanner(bannerId).onSuccess {
                _uiState.update { it.copy(successMessage = "Banner removed.") }
                loadBanners()
            }.onFailure { e ->
                _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to delete banner.") }
            }
        }
    }

    // --- Advertisement Manager ---

    fun loadAdSettingsAndDiagnostics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val settings = repository.getAdSettings()
            val diagnostics = repository.getAdDiagnostics()
            _uiState.update {
                it.copy(
                    adSettings = settings,
                    adDiagnostics = diagnostics,
                    isLoading = false
                )
            }
        }
    }

    fun saveAdSettings(config: AdSettingsConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveAdSettings(config).onSuccess {
                val logs = repository.getAuditLogs()
                _uiState.update {
                    it.copy(
                        adSettings = config,
                        auditLogs = logs,
                        isLoading = false,
                        successMessage = "Saved Advertisement configuration (${config.activeProvider.displayName}, 320x50 Banner-Only)."
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Failed to save ad settings."
                    )
                }
            }
        }
    }

    // --- Help & Support Management (Phase 13) ---

    fun loadSupportManagement() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val tickets = repository.getAllSupportTickets()
            val faqs = repository.getAllFaqsAdmin()
            val settings = repository.getSupportSettingsAdmin()
            val notifications = repository.getAdminSupportNotifications()
            val staff = repository.getAuthorizedSupportStaff()
            _uiState.update {
                it.copy(
                    supportTickets = tickets,
                    supportFaqs = faqs,
                    supportSettings = settings,
                    adminSupportNotifications = notifications,
                    authorizedSupportStaff = staff,
                    isLoading = false
                )
            }
            _uiState.value.selectedSupportTicketId?.let { id ->
                refreshSelectedSupportTicket(id)
            }
        }
    }

    fun selectSupportTicket(ticket: com.example.support.SupportTicketRecord?) {
        _uiState.update { it.copy(selectedSupportTicketId = ticket?.ticketId) }
        if (ticket != null) {
            refreshSelectedSupportTicket(ticket.ticketId)
        } else {
            _uiState.update {
                it.copy(
                    selectedTicketMessages = emptyList(),
                    selectedTicketAttachments = emptyList(),
                    selectedTicketInternalNotes = emptyList()
                )
            }
        }
    }

    private fun refreshSelectedSupportTicket(ticketId: String) {
        viewModelScope.launch {
            val (msgs, atts, notes) = repository.getTicketConversationBundle(ticketId)
            _uiState.update {
                it.copy(
                    selectedTicketMessages = msgs,
                    selectedTicketAttachments = atts,
                    selectedTicketInternalNotes = notes
                )
            }
        }
    }

    fun updateTicketStatus(
        ticket: com.example.support.SupportTicketRecord,
        newStatus: com.example.support.SupportTicketStatus
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.updateSupportTicketStatus(ticket, newStatus)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Ticket ${ticket.ticketId} marked as ${newStatus.label}.") }
                    loadSupportManagement()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to update status.") }
                }
        }
    }

    fun assignTicketStaff(
        ticket: com.example.support.SupportTicketRecord,
        staffEmail: String,
        staffName: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.assignSupportTicketStaff(ticket, staffEmail, staffName)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Assigned ${ticket.ticketId} to $staffEmail.") }
                    loadSupportManagement()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to assign staff.") }
                }
        }
    }

    fun sendAdminSupportReply(
        ticket: com.example.support.SupportTicketRecord,
        body: String,
        nextStatus: com.example.support.SupportTicketStatus?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.sendAdminTicketReply(ticket, body, nextStatus)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Reply sent to ${ticket.userDisplayName}.") }
                    loadSupportManagement()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to send reply.") }
                }
        }
    }

    fun addSupportInternalNote(ticketId: String, noteText: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.addSupportInternalNote(ticketId, noteText)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Private internal note added.") }
                    loadSupportManagement()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to add note.") }
                }
        }
    }

    fun saveSupportFaq(faq: com.example.support.SupportFaqRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveFaq(faq)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "FAQ saved!") }
                    loadSupportManagement()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save FAQ.") }
                }
        }
    }

    fun deleteSupportFaq(faqId: String) {
        viewModelScope.launch {
            repository.deleteFaq(faqId)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "FAQ removed.") }
                    loadSupportManagement()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to delete FAQ.") }
                }
        }
    }

    fun seedOfficialSupportFaqs() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.seedOfficialFaqs()
                .onSuccess { added ->
                    _uiState.update { it.copy(successMessage = "Seeded $added official GUDDI FAQs.") }
                    loadSupportManagement()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to seed FAQs.") }
                }
        }
    }

    fun saveSupportSettings(config: com.example.profile.SupportSettingsConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveSupportSettings(config)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            supportSettings = config,
                            isLoading = false,
                            successMessage = "Support channels & availability updated!"
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save support settings.") }
                }
        }
    }

    fun markAdminSupportNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markSupportNotificationRead(notificationId)
            val updated = repository.getAdminSupportNotifications()
            _uiState.update { it.copy(adminSupportNotifications = updated) }
        }
    }

    // --- Users & Audit Logs ---

    fun loadUsersAndLogs() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val users = repository.getUsersOverview()
            val logs = repository.getAuditLogs()
            _uiState.update { it.copy(users = users, auditLogs = logs, isLoading = false) }
        }
    }

    // --- Notifications & Announcements ---

    fun loadNotificationsData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val announcements = repository.getAllAnnouncements()
            val deliveryLogs = repository.getNotificationDeliveryLogs()
            val tokenCount = repository.getRegisteredTokensCount()
            _uiState.update {
                it.copy(
                    announcements = announcements,
                    notificationDeliveryLogs = deliveryLogs,
                    registeredTokensCount = tokenCount,
                    isLoading = false
                )
            }
        }
    }

    fun saveAnnouncement(announcement: com.example.notifications.AnnouncementRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveAnnouncement(announcement)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, successMessage = "Announcement saved successfully!") }
                    loadNotificationsData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save announcement") }
                }
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.deleteAnnouncement(announcementId)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, successMessage = "Announcement deleted.") }
                    loadNotificationsData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to delete announcement") }
                }
        }
    }

    fun publishAnnouncement(announcementId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.publishAnnouncement(announcementId)
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, successMessage = "Announcement published & dispatched!") }
                    loadNotificationsData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to publish announcement") }
                }
        }
    }

    // --- Phase 17: Ad Revenue Tracking ---

    fun selectRevenuePeriod(period: RevenuePeriod) {
        _uiState.update { it.copy(revenuePeriod = period) }
    }

    fun loadRevenueDashboardData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val adRevenue = repository.getAdRevenueRecords()
            val syncStatuses = repository.getNetworkSyncStatuses()
            val settings = repository.getRevenueSettings()
            val logs = repository.getAuditLogs()
            _uiState.update {
                it.copy(
                    adRevenueRecords = adRevenue,
                    networkSyncStatuses = syncStatuses,
                    revenueSettings = settings,
                    auditLogs = logs,
                    isLoading = false
                )
            }
        }
    }

    fun syncAdRevenueFromBackend() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.syncSupportedAdNetworks()
                .onSuccess { msg ->
                    val adRevenue = repository.getAdRevenueRecords()
                    val syncStatuses = repository.getNetworkSyncStatuses()
                    val logs = repository.getAuditLogs()
                    _uiState.update {
                        it.copy(
                            adRevenueRecords = adRevenue,
                            networkSyncStatuses = syncStatuses,
                            auditLogs = logs,
                            isLoading = false,
                            successMessage = msg
                        )
                    }
                }
                .onFailure { e ->
                    val syncStatuses = repository.getNetworkSyncStatuses()
                    val logs = repository.getAuditLogs()
                    _uiState.update {
                        it.copy(
                            networkSyncStatuses = syncStatuses,
                            auditLogs = logs,
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Revenue sync unavailable."
                        )
                    }
                }
        }
    }

    fun saveRevenueSettings(settings: RevenueSettingsConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveRevenueSettings(settings)
                .onSuccess {
                    val logs = repository.getAuditLogs()
                    _uiState.update {
                        it.copy(
                            revenueSettings = settings,
                            auditLogs = logs,
                            isLoading = false,
                            successMessage = "Saved Revenue Sync & FX settings."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save revenue settings.")
                    }
                }
        }
    }

    fun saveManualRevenueRecord(record: AdRevenueRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveManualRevenueRecord(record)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Recorded ${record.verificationStatus.label} entry for ${record.network.displayName}.") }
                    loadRevenueDashboardData()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save manual record.")
                    }
                }
        }
    }

    fun correctManualRevenueRecord(
        existingRecord: AdRevenueRecord,
        updatedRecord: AdRevenueRecord,
        correctionReason: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.updateManualRevenueRecord(existingRecord, updatedRecord, correctionReason)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Manual revenue record corrected and logged in audit trail.") }
                    loadRevenueDashboardData()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to correct record.")
                    }
                }
        }
    }

    // --- Finance & Expenses ---

    fun selectFinancePeriod(period: FinancePeriod) {
        _uiState.update { it.copy(financePeriod = period) }
    }

    fun loadFinanceDashboardData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val adRevenue = repository.getAdRevenueRecords()
            val revSettings = repository.getRevenueSettings()
            val expenses = repository.getBusinessExpenses()
            val finSettings = repository.getFinanceSettings()
            val logs = repository.getAuditLogs()
            _uiState.update {
                it.copy(
                    adRevenueRecords = adRevenue,
                    revenueSettings = revSettings,
                    businessExpenses = expenses,
                    financeSettings = finSettings,
                    auditLogs = logs,
                    isLoading = false
                )
            }
        }
    }

    fun saveBusinessExpense(expense: BusinessExpenseRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveBusinessExpense(expense)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Saved ${expense.category.label} entry.") }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save expense.") }
                }
        }
    }

    fun saveFinanceSettings(settings: FinanceSettingsConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveFinanceSettings(settings)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            financeSettings = settings,
                            isLoading = false,
                            successMessage = "Saved finance settings."
                        )
                    }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save finance settings.") }
                }
        }
    }

    // --- Telegram Automation & Official Channel Dashboard ---

    fun loadTelegramDashboardData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val content = if (_uiState.value.contentList.isEmpty()) repository.getAllContent() else _uiState.value.contentList
            val settings = repository.getTelegramSettings()
            val posts = repository.getTelegramPosts()
            val queue = repository.getTelegramQueue()
            val logs = repository.getTelegramPublishLogs()
            val analytics = repository.getTelegramAnalytics()
            val firstContentId = content.firstOrNull()?.contentId
            val previewSeasons = if (firstContentId != null) repository.getSeasons(firstContentId) else emptyList()
            val previewEpisodes = if (firstContentId != null) repository.getEpisodes(firstContentId) else emptyList()
            _uiState.update {
                it.copy(
                    contentList = content,
                    telegramSettings = settings,
                    telegramPosts = posts,
                    telegramQueue = queue,
                    telegramLogs = logs,
                    telegramAnalytics = analytics,
                    telegramPreviewSeasons = previewSeasons,
                    telegramPreviewEpisodes = previewEpisodes,
                    isLoading = false
                )
            }
        }
    }

    fun loadSeasonsAndEpisodesForPreview(contentId: String) {
        if (contentId.isBlank()) {
            _uiState.update { it.copy(telegramPreviewSeasons = emptyList(), telegramPreviewEpisodes = emptyList()) }
            return
        }
        viewModelScope.launch {
            val seasons = repository.getSeasons(contentId)
            val episodes = repository.getEpisodes(contentId)
            _uiState.update {
                it.copy(
                    telegramPreviewSeasons = seasons,
                    telegramPreviewEpisodes = episodes
                )
            }
        }
    }

    fun saveTelegramSettings(config: TelegramSettingsConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.saveTelegramSettings(config)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            telegramSettings = config,
                            isLoading = false,
                            successMessage = "Saved Telegram Channel & Automation Settings."
                        )
                    }
                    loadTelegramDashboardData()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Failed to save Telegram settings."
                        )
                    }
                }
        }
    }

    fun testTelegramBotConnection(endpointOverride: String? = null) {
        val endpoint = endpointOverride?.trim()?.ifBlank { null }
            ?: _uiState.value.telegramSettings.backendEndpointUrl
                .ifBlank { TelegramConstants.DEFAULT_BACKEND_ENDPOINT }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    successMessage = null,
                    telegramConnectionMessage = "Checking Telegram Bot API via backend..."
                )
            }
            repository.testTelegramConnection(endpoint)
                .onSuccess { msg ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            telegramConnectionMessage = msg,
                            successMessage = msg
                        )
                    }
                    loadTelegramDashboardData()
                }
                .onFailure { e ->
                    val err = e.localizedMessage ?: "Bot connection test failed."
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            telegramConnectionMessage = err,
                            errorMessage = err
                        )
                    }
                }
        }
    }

    fun publishToTelegramNow(
        entityType: TelegramEntityType,
        content: AdminContentModel,
        season: AdminSeasonModel? = null,
        episode: AdminEpisodeModel? = null
    ) {
        val title = resolveTelegramEntityTitle(entityType, content, season, episode)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.enqueueOrTriggerTelegramPublish(
                entityType = entityType,
                contentId = content.contentId,
                seasonId = season?.seasonId.orEmpty(),
                episodeId = episode?.episodeId.orEmpty(),
                title = title,
                actionType = "MANUAL_PUBLISH",
                scheduledAtMs = null
            ).onSuccess { msg ->
                _uiState.update { it.copy(successMessage = msg) }
                loadTelegramDashboardData()
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to publish to Telegram.")
                }
            }
        }
    }

    fun scheduleTelegramPublish(
        entityType: TelegramEntityType,
        content: AdminContentModel,
        season: AdminSeasonModel? = null,
        episode: AdminEpisodeModel? = null,
        dateIsoBst: String,
        time24Bst: String
    ) {
        val scheduledMs = TelegramBstTimeHelper.parseBstDateTime(dateIsoBst, time24Bst)
        if (scheduledMs == null) {
            _uiState.update { it.copy(errorMessage = "Invalid BST date/time. Use YYYY-MM-DD and HH:mm (24h).") }
            return
        }
        if (scheduledMs <= System.currentTimeMillis() + 30_000L) {
            _uiState.update { it.copy(errorMessage = "Scheduled BST time must be in the future.") }
            return
        }
        val title = resolveTelegramEntityTitle(entityType, content, season, episode)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.enqueueOrTriggerTelegramPublish(
                entityType = entityType,
                contentId = content.contentId,
                seasonId = season?.seasonId.orEmpty(),
                episodeId = episode?.episodeId.orEmpty(),
                title = title,
                actionType = "SCHEDULED_PUBLISH",
                scheduledAtMs = scheduledMs
            ).onSuccess { msg ->
                _uiState.update { it.copy(successMessage = msg) }
                loadTelegramDashboardData()
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to schedule Telegram post.")
                }
            }
        }
    }

    fun syncTelegramPostUpdate(
        entityType: TelegramEntityType,
        content: AdminContentModel,
        season: AdminSeasonModel? = null,
        episode: AdminEpisodeModel? = null
    ) {
        val title = resolveTelegramEntityTitle(entityType, content, season, episode)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.enqueueOrTriggerTelegramPublish(
                entityType = entityType,
                contentId = content.contentId,
                seasonId = season?.seasonId.orEmpty(),
                episodeId = episode?.episodeId.orEmpty(),
                title = title,
                actionType = "SYNC_UPDATE",
                scheduledAtMs = null
            ).onSuccess { msg ->
                _uiState.update { it.copy(successMessage = msg) }
                loadTelegramDashboardData()
            }.onFailure { e ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to sync Telegram update.")
                }
            }
        }
    }

    fun retryTelegramQueueItem(eventId: String) {
        val endpoint = _uiState.value.telegramSettings.backendEndpointUrl.ifBlank { TelegramConstants.DEFAULT_BACKEND_ENDPOINT }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.retryTelegramEventFirestore(eventId, endpoint)
                .onSuccess { msg ->
                    _uiState.update { it.copy(successMessage = msg) }
                    loadTelegramDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Retry failed.") }
                }
        }
    }

    fun cancelTelegramQueueItem(eventId: String) {
        val endpoint = _uiState.value.telegramSettings.backendEndpointUrl.ifBlank { TelegramConstants.DEFAULT_BACKEND_ENDPOINT }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.cancelTelegramScheduleFirestore(eventId, endpoint)
                .onSuccess { msg ->
                    _uiState.update { it.copy(successMessage = msg) }
                    loadTelegramDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Cancel failed.") }
                }
        }
    }

    fun rescheduleTelegramQueueItem(eventId: String, dateIsoBst: String, time24Bst: String) {
        val scheduledMs = TelegramBstTimeHelper.parseBstDateTime(dateIsoBst, time24Bst)
        if (scheduledMs == null || scheduledMs <= System.currentTimeMillis() + 30_000L) {
            _uiState.update { it.copy(errorMessage = "Provide a valid future BST date (YYYY-MM-DD) & time (HH:mm).") }
            return
        }
        val endpoint = _uiState.value.telegramSettings.backendEndpointUrl.ifBlank { TelegramConstants.DEFAULT_BACKEND_ENDPOINT }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.rescheduleTelegramEventFirestore(eventId, scheduledMs, endpoint)
                .onSuccess { msg ->
                    _uiState.update { it.copy(successMessage = msg) }
                    loadTelegramDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Reschedule failed.") }
                }
        }
    }

    fun manualDeleteTelegramPost(post: TelegramPostRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.enqueueOrTriggerTelegramPublish(
                entityType = post.entityType,
                contentId = post.contentId,
                seasonId = post.seasonId,
                episodeId = post.episodeId,
                title = post.title,
                actionType = "MANUAL_DELETE",
                scheduledAtMs = null
            ).onSuccess { msg ->
                _uiState.update { it.copy(successMessage = msg) }
                loadTelegramDashboardData()
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to remove Telegram post.") }
            }
        }
    }

    fun processTelegramQueueNow() {
        val endpoint = _uiState.value.telegramSettings.backendEndpointUrl.ifBlank { TelegramConstants.DEFAULT_BACKEND_ENDPOINT }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.triggerTelegramBackendAction("PROCESS_QUEUE", endpoint)
                .onSuccess { msg ->
                    _uiState.update { it.copy(successMessage = msg) }
                    loadTelegramDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Queue processing failed.") }
                }
        }
    }

    private fun resolveTelegramEntityTitle(
        entityType: TelegramEntityType,
        content: AdminContentModel,
        season: AdminSeasonModel?,
        episode: AdminEpisodeModel?
    ): String {
        return when (entityType) {
            TelegramEntityType.SEASON -> listOf(
                content.title.trim(),
                season?.title?.trim().orEmpty().ifBlank { season?.let { "Season ${it.seasonNumber}" }.orEmpty() }
            ).filter { it.isNotBlank() }.joinToString(" — ")
            TelegramEntityType.EPISODE -> listOf(
                content.title.trim(),
                episode?.let { "Ep ${it.episodeNumber}: ${it.title}".trim() }.orEmpty()
            ).filter { it.isNotBlank() }.joinToString(" • ")
            else -> content.title.trim().ifBlank { content.contentId }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun showInfoMessage(message: String) {
        _uiState.update { it.copy(successMessage = message, errorMessage = null) }
    }

    fun toggleFeatured(item: AdminContentModel) {
        saveContent(item.copy(isFeatured = !item.isFeatured))
    }

    // --- Step 02 Admin Actions ---

    fun selectStep02DateRange(range: Step02DateRange) {
        _uiState.update { it.copy(step02DateRange = range) }
    }

    fun loadStep02SettingsAndAds() {
        val s02 = step02Repository ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val pSettings = s02.getPlatformSettings()
            val networks = s02.getAdNetworks()
            val placements = s02.getAdPlacements()
            _uiState.update {
                it.copy(
                    platformSettings = pSettings,
                    adNetworks = networks,
                    adPlacements = placements,
                    isLoading = false
                )
            }
        }
    }

    fun loadStep02Analytics() {
        val s02 = step02Repository ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val events = s02.getAnalyticsEvents(1000)
            _uiState.update { it.copy(analyticsEvents = events, isLoading = false) }
        }
    }

    fun loadStep02Income() {
        val s02 = step02Repository ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val recs = s02.getIncomeRecords()
            val pays = s02.getIncomePayments()
            _uiState.update { it.copy(incomeRecords = recs, incomePayments = pays, isLoading = false) }
        }
    }

    fun savePlatformSettings(config: PlatformSettingsConfig, successLabel: String = "Platform settings saved and synced!") {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            s02.savePlatformSettings(config)
                .onSuccess {
                    _uiState.update { it.copy(platformSettings = config, isLoading = false, successMessage = successLabel) }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save settings.") }
                }
        }
    }

    fun saveHomepageSections(sections: List<HomepageSectionConfig>) {
        savePlatformSettings(
            _uiState.value.platformSettings.copy(homepageSections = sections),
            successLabel = "Homepage layout saved!"
        )
    }

    fun saveCommunitySettings(community: CommunitySettingsConfig) {
        savePlatformSettings(
            _uiState.value.platformSettings.copy(community = community),
            successLabel = "Community links saved!"
        )
    }

    fun saveGlobalDownloadAdCount(count: Int) {
        savePlatformSettings(
            _uiState.value.platformSettings.copy(videoPlaybackAdCount = 2, downloadAdCount = count.coerceIn(0, 5)),
            successLabel = "Global Ad Rules saved (Playback: 2 mandatory, Download: ${count.coerceIn(0, 5)})."
        )
    }

    fun saveAdNetwork(network: AdNetworkConfig) {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            s02.saveAdNetwork(network)
                .onSuccess {
                    val refreshed = s02.getAdNetworks()
                    _uiState.update { it.copy(adNetworks = refreshed, isLoading = false, successMessage = "Saved ad network '${network.name}'.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save ad network.") }
                }
        }
    }

    fun deleteAdNetwork(networkId: String) {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            s02.deleteAdNetwork(networkId)
                .onSuccess {
                    val refreshed = s02.getAdNetworks()
                    _uiState.update { it.copy(adNetworks = refreshed, isLoading = false, successMessage = "Deleted ad network.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to delete ad network.") }
                }
        }
    }

    fun saveAdPlacement(placement: AdPlacementConfig) {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            s02.saveAdPlacement(placement)
                .onSuccess {
                    val refreshed = s02.getAdPlacements()
                    _uiState.update { it.copy(adPlacements = refreshed, isLoading = false, successMessage = "Updated '${placement.label}'.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save placement.") }
                }
        }
    }

    fun saveIncomeRecord(record: IncomeRecord) {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            s02.saveIncomeRecord(record)
                .onSuccess {
                    val refreshed = s02.getIncomeRecords()
                    _uiState.update { it.copy(incomeRecords = refreshed, isLoading = false, successMessage = "Saved income record for ${record.networkName}.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save income record.") }
                }
        }
    }

    fun deleteIncomeRecord(recordId: String) {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            s02.deleteIncomeRecord(recordId)
                .onSuccess {
                    val refreshed = s02.getIncomeRecords()
                    _uiState.update { it.copy(incomeRecords = refreshed, successMessage = "Deleted income record.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to delete income record.") }
                }
        }
    }

    fun saveIncomePayment(payment: IncomePaymentRecord) {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            s02.saveIncomePayment(payment)
                .onSuccess {
                    val refreshed = s02.getIncomePayments()
                    _uiState.update { it.copy(incomePayments = refreshed, isLoading = false, successMessage = "Saved payment (${payment.status}).") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save payment.") }
                }
        }
    }

    fun deleteIncomePayment(paymentId: String) {
        val s02 = step02Repository ?: return
        if (isPreviewMode) return
        viewModelScope.launch {
            s02.deleteIncomePayment(paymentId)
                .onSuccess {
                    val refreshed = s02.getIncomePayments()
                    _uiState.update { it.copy(incomePayments = refreshed, successMessage = "Deleted payment record.") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to delete payment record.") }
                }
        }
    }
}
