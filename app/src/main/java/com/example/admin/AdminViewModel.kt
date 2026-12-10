package com.example.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ads.AdDiagnosticEntry
import com.example.ads.AdSettingsConfig
import com.example.referral.ReferralRecord
import com.example.referral.ReferralSettingsConfig
import com.example.referral.ReferralTransactionRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminSection(val label: String) {
    DASHBOARD("Dashboard"),
    CONTENT("Content"),
    SERIES("Episodes"),
    TAXONOMIES("Categories"),
    BANNERS("Banners"),
    ADS("Ad Manager"),
    REVENUE("Ad Revenue"),
    FINANCE("Finance & Profit"),
    REFERRALS("Referrals"),
    SUPPORT("Support"),
    NOTIFICATIONS("Notifications"),
    USERS("Users & Logs"),
    TELEGRAM("Telegram"),
    STAFF_MANAGEMENT("Staff & Salary"),
    EMPLOYEE_APPLICATIONS("Job Applications")
}

data class AdminUiState(
    val isAdminAuthorized: Boolean = false,
    val isCheckingAuth: Boolean = true,
    val activeSection: AdminSection = AdminSection.DASHBOARD,
    val employeeApplications: List<com.example.staff.EmployeeApplication> = emptyList(),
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
    val profitRewards: List<ReferralProfitRewardRecord> = emptyList(),
    val withdrawalRequests: List<com.example.referral.WithdrawalRequestRecord> = emptyList(),
    val allWallets: List<com.example.referral.ReferralWalletRecord> = emptyList(),
    val referrals: List<ReferralRecord> = emptyList(),
    val referralSettings: ReferralSettingsConfig = ReferralSettingsConfig(),
    val referralTransactions: List<ReferralTransactionRecord> = emptyList(),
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
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AdminViewModel(private val repository: AdminRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    init {
        checkAdminSession()
    }

    fun checkAdminSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingAuth = true, errorMessage = null) }
            val isAuthorized = repository.verifyAdminAccess()
            _uiState.update {
                it.copy(
                    isAdminAuthorized = isAuthorized,
                    isCheckingAuth = false
                )
            }
            if (isAuthorized) {
                loadDashboardData()
            }
        }
    }

    fun selectSection(section: AdminSection) {
        _uiState.update { it.copy(activeSection = section, errorMessage = null, successMessage = null) }
        when (section) {
            AdminSection.DASHBOARD, AdminSection.CONTENT -> loadContent()
            AdminSection.SERIES -> loadSeriesAndEpisodes()
            AdminSection.TAXONOMIES -> loadTaxonomy(_uiState.value.activeTaxonomyCollection)
            AdminSection.BANNERS -> loadBanners()
            AdminSection.ADS -> loadAdSettingsAndDiagnostics()
            AdminSection.REVENUE -> loadRevenueDashboardData()
            AdminSection.FINANCE -> loadFinanceDashboardData()
            AdminSection.REFERRALS -> loadReferralsAndRewards()
            AdminSection.SUPPORT -> loadSupportManagement()
            AdminSection.NOTIFICATIONS -> loadNotificationsData()
            AdminSection.USERS -> loadUsersAndLogs()
            AdminSection.TELEGRAM -> loadTelegramDashboardData()
            AdminSection.STAFF_MANAGEMENT -> Unit
            AdminSection.EMPLOYEE_APPLICATIONS -> loadEmployeeApplications()
        }
    }

    fun loadDashboardData() {
        viewModelScope.launch {
            repository.observeEmployeeApplications().collect { apps ->
                _uiState.update { it.copy(employeeApplications = apps) }
            }
        }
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
            val referrals = repository.getAllReferrals()
            val referralSettings = repository.getReferralSettings()
            val referralTransactions = repository.getAllReferralTransactions()
            val businessExpenses = repository.getBusinessExpenses()
            val financeSettings = repository.getFinanceSettings()
            val profitRewards = repository.getReferralProfitRewards()
            val withdrawalRequests = repository.getAllWithdrawalsAdmin()
            val allWallets = repository.getAllWalletsAdmin()
            val supportTickets = repository.getAllSupportTickets()
            val adminSupportNotifications = repository.getAdminSupportNotifications()
            val telegramSettings = repository.getTelegramSettings()
            val telegramAnalytics = repository.getTelegramAnalytics()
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
                    profitRewards = profitRewards,
                    withdrawalRequests = withdrawalRequests,
                    allWallets = allWallets,
                    referrals = referrals,
                    referralSettings = referralSettings,
                    referralTransactions = referralTransactions,
                    supportTickets = supportTickets,
                    adminSupportNotifications = adminSupportNotifications,
                    telegramSettings = telegramSettings,
                    telegramAnalytics = telegramAnalytics,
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

    // --- Referral & Reward Management (Phase 11) ---

    fun loadReferralsAndRewards() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val referrals = repository.getAllReferrals()
            val settings = repository.getReferralSettings()
            val transactions = repository.getAllReferralTransactions()
            _uiState.update {
                it.copy(
                    referrals = referrals,
                    referralSettings = settings,
                    referralTransactions = transactions,
                    isLoading = false
                )
            }
        }
    }

    fun approveReferralReward(referral: ReferralRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.approveReferralReward(referral, _uiState.value.referralSettings)
                .onSuccess {
                    val referrals = repository.getAllReferrals()
                    val transactions = repository.getAllReferralTransactions()
                    val logs = repository.getAuditLogs()
                    _uiState.update {
                        it.copy(
                            referrals = referrals,
                            referralTransactions = transactions,
                            auditLogs = logs,
                            isLoading = false,
                            successMessage = "Approved ৳10 BDT reward for ${referral.referredDisplayName.ifBlank { referral.referredUserId }}."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Cannot approve referral reward."
                        )
                    }
                }
        }
    }

    fun rejectReferral(referral: ReferralRecord, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.rejectReferral(referral, reason)
                .onSuccess {
                    val referrals = repository.getAllReferrals()
                    val logs = repository.getAuditLogs()
                    _uiState.update {
                        it.copy(
                            referrals = referrals,
                            auditLogs = logs,
                            isLoading = false,
                            successMessage = "Marked referral (${referral.referralCode}) as Rejected."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Failed to reject referral."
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

    // --- Finance, Expenses, Profit-Share Rewards & Withdrawals ---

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
            val profitRewards = repository.getReferralProfitRewards()
            val withdrawals = repository.getAllWithdrawalsAdmin()
            val wallets = repository.getAllWalletsAdmin()
            val txns = repository.getAllReferralTransactions()
            val logs = repository.getAuditLogs()
            _uiState.update {
                it.copy(
                    adRevenueRecords = adRevenue,
                    revenueSettings = revSettings,
                    businessExpenses = expenses,
                    financeSettings = finSettings,
                    profitRewards = profitRewards,
                    withdrawalRequests = withdrawals,
                    allWallets = wallets,
                    referralTransactions = txns,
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
                            successMessage = "Saved profit-share rate (${settings.referralRewardRatePercent}%) & finance settings."
                        )
                    }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to save finance settings.") }
                }
        }
    }

    fun triggerServerProfitRewardCalculation(period: FinancePeriod) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.triggerServerProfitRewardCalculation(period)
                .onSuccess { outcome ->
                    _uiState.update {
                        it.copy(
                            successMessage = "Server computed ${outcome.periodKey}: Net Profit ${FinanceCalculator.formatBdtExact(outcome.actualNetProfitBdt)}, Pool ${FinanceCalculator.formatBdtExact(outcome.totalPoolBdt)} (${outcome.stagedCount} pending rewards staged)."
                        )
                    }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Profit-share calculation unavailable."
                        )
                    }
                }
        }
    }

    fun approveProfitReward(reward: ReferralProfitRewardRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.approveProfitReward(reward)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            successMessage = "Approved & credited ${FinanceCalculator.formatBdtExact(reward.calculatedRewardBdt)} to ${reward.referrerUserId}."
                        )
                    }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to approve profit reward.") }
                }
        }
    }

    fun rejectProfitReward(reward: ReferralProfitRewardRecord, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.rejectProfitReward(reward, reason)
                .onSuccess {
                    _uiState.update { it.copy(successMessage = "Rejected profit reward ${reward.rewardCalcId}.") }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to reject profit reward.") }
                }
        }
    }

    fun approveWithdrawalRequest(req: com.example.referral.WithdrawalRequestRecord, payoutReference: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.approveWithdrawalRequest(req, payoutReference)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            successMessage = "Marked ${req.method} payout (${FinanceCalculator.formatBdtExact(req.amountBdt)}) as PAID."
                        )
                    }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to approve withdrawal.") }
                }
        }
    }

    fun rejectWithdrawalRequest(req: com.example.referral.WithdrawalRequestRecord, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.rejectWithdrawalRequest(req, reason)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            successMessage = "Rejected withdrawal & refunded ${FinanceCalculator.formatBdtExact(req.amountBdt)} back to wallet."
                        )
                    }
                    loadFinanceDashboardData()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to reject withdrawal.") }
                }
        }
    }

    fun loadEmployeeApplications() {
        viewModelScope.launch {
            repository.observeEmployeeApplications().collect { apps ->
                _uiState.update { it.copy(employeeApplications = apps) }
            }
        }
    }

    fun approveEmployeeApplication(app: com.example.staff.EmployeeApplication) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.approveEmployeeApplication(app)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Application for ${app.applicantName} APPROVED! Staff account activated."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Failed to approve employee application."
                        )
                    }
                }
        }
    }

    fun rejectEmployeeApplication(applicationId: String, notes: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.rejectEmployeeApplication(applicationId, notes)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            successMessage = "Employee application REJECTED."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Failed to reject employee application."
                        )
                    }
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
}
