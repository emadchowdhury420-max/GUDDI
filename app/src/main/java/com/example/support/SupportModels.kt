package com.example.support

import androidx.compose.ui.graphics.Color
import com.example.profile.GuddiCompanyInfo
import com.example.profile.SupportCategory
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class SupportTicketStatus(
    val label: String,
    val badgeColor: Color,
    val allowsUserFollowUp: Boolean
) {
    OPEN("Open", Color(0xFF29B6F6), true),
    PENDING("Pending", Color(0xFFFFB300), true),
    IN_PROGRESS("In Progress", Color(0xFFAB47BC), true),
    RESOLVED("Resolved", Color(0xFF00E676), true),
    CLOSED("Closed", Color(0xFF78909C), false),
    REJECTED("Rejected", Color(0xFFFF5252), false);

    companion object {
        fun fromRaw(raw: String?): SupportTicketStatus {
            val clean = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.name == clean } ?: OPEN
        }
    }
}

enum class SupportDateWindow(val label: String) {
    ALL("All Dates"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days")
}

data class SupportTicketRecord(
    val ticketId: String = "",
    val userId: String = "",
    val userDisplayName: String = "",
    val userContact: String = "",
    val category: String = SupportCategory.GENERAL_INQUIRIES.title,
    val subject: String = "",
    val description: String = "",
    val status: SupportTicketStatus = SupportTicketStatus.OPEN,
    val hasAttachment: Boolean = false,
    val attachmentCount: Int = 0,
    val assignedStaffEmail: String = "",
    val assignedStaffName: String = "",
    val lastMessagePreview: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class SupportMessageRecord(
    val messageId: String = "",
    val ticketId: String = "",
    val ticketOwnerId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "USER",
    val body: String = "",
    val createdAtMillis: Long = 0L
) {
    val isFromStaff: Boolean
        get() = senderRole.equals("ADMIN", ignoreCase = true) ||
            senderRole.equals("STAFF", ignoreCase = true)
}

data class SupportAttachmentRecord(
    val attachmentId: String = "",
    val ticketId: String = "",
    val userId: String = "",
    val fileName: String = "",
    val mimeType: String = "image/jpeg",
    val byteSize: Int = 0,
    val imageDataBase64: String = "",
    val storagePath: String = "",
    val createdAtMillis: Long = 0L
)

data class SupportInternalNoteRecord(
    val noteId: String = "",
    val ticketId: String = "",
    val adminId: String = "",
    val adminEmail: String = "",
    val noteText: String = "",
    val createdAtMillis: Long = 0L
)

data class SupportFaqRecord(
    val faqId: String = "",
    val category: String = SupportCategory.GENERAL_INQUIRIES.title,
    val question: String = "",
    val answer: String = "",
    val displayOrder: Int = 0,
    val isPublished: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class SupportNotificationRecord(
    val notificationId: String = "",
    val userId: String = "",
    val ticketId: String = "",
    val audience: String = "USER",
    val type: String = "TICKET_SUBMITTED",
    val title: String = "",
    val message: String = "",
    val ticketStatus: String = "",
    val isRead: Boolean = false,
    val createdAtMillis: Long = 0L
)

data class EncodedSupportAttachment(
    val fileName: String,
    val mimeType: String,
    val byteSize: Int,
    val base64Data: String
)

object TicketIdGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    fun generateSecureTicketId(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val datePart = fmt.format(Date(nowMillis))
        val suffix = buildString(6) {
            repeat(6) {
                append(ALPHABET[secureRandom.nextInt(ALPHABET.length)])
            }
        }
        return "TKT_${datePart}_$suffix"
    }

    fun isValidTicketIdFormat(id: String): Boolean {
        return id.matches(Regex("^TKT_\\d{8}_[A-Z0-9]{6}$"))
    }
}

object SupportTicketFilterHelper {
    fun filterTickets(
        tickets: List<SupportTicketRecord>,
        query: String,
        statusFilter: SupportTicketStatus?,
        categoryFilter: String?,
        dateWindow: SupportDateWindow,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SupportTicketRecord> {
        val cleanQuery = query.trim()
        val cutoffMillis: Long? = when (dateWindow) {
            SupportDateWindow.ALL -> null
            SupportDateWindow.TODAY -> nowMillis - 24L * 3600_000L
            SupportDateWindow.LAST_7_DAYS -> nowMillis - 7L * 24L * 3600_000L
            SupportDateWindow.LAST_30_DAYS -> nowMillis - 30L * 24L * 3600_000L
        }

        return tickets.filter { ticket ->
            val matchesQuery = cleanQuery.isBlank() ||
                ticket.ticketId.contains(cleanQuery, ignoreCase = true) ||
                ticket.userDisplayName.contains(cleanQuery, ignoreCase = true) ||
                ticket.userContact.contains(cleanQuery, ignoreCase = true) ||
                ticket.userId.contains(cleanQuery, ignoreCase = true) ||
                ticket.subject.contains(cleanQuery, ignoreCase = true)

            val matchesStatus = statusFilter == null || ticket.status == statusFilter
            val matchesCategory = categoryFilter.isNullOrBlank() ||
                ticket.category.equals(categoryFilter, ignoreCase = true)
            val ticketTime = if (ticket.updatedAtMillis > 0L) ticket.updatedAtMillis else ticket.createdAtMillis
            val matchesDate = cutoffMillis == null || ticketTime == 0L || ticketTime >= cutoffMillis

            matchesQuery && matchesStatus && matchesCategory && matchesDate
        }
    }
}

object SupportDefaultFaqs {
    val INITIAL_FAQS: List<SupportFaqRecord> = listOf(
        SupportFaqRecord(
            faqId = "faq_01_instant_access",
            category = SupportCategory.APP_ACCESS.title,
            question = "Do I need an account or password to watch on GUDDI?",
            answer = "No. Open the GUDDI app and start watching directly on the Home screen. No Gmail Sign-In, phone OTP, registration, or password is required for normal viewers.",
            displayOrder = 1,
            isPublished = true
        ),
        SupportFaqRecord(
            faqId = "faq_02_free_streaming",
            category = SupportCategory.APP_ACCESS.title,
            question = "Are all movies and series free?",
            answer = "Yes. Every movie, drama, and web series on GUDDI is open to everyone without paywalls or subscription packages. Free access is supported by advertisements.",
            displayOrder = 2,
            isPublished = true
        ),
        SupportFaqRecord(
            faqId = "faq_03_video_playback",
            category = SupportCategory.VIDEO_PLAYBACK.title,
            question = "How do I change streaming quality or audio/subtitles?",
            answer = "Start playing any title and tap the player controls to switch video quality or subtitle preferences. You can also set your default quality under My GUDDI -> Notifications & Preferences.",
            displayOrder = 3,
            isPublished = true
        ),
        SupportFaqRecord(
            faqId = "faq_04_download_content",
            category = SupportCategory.DOWNLOAD_PROBLEMS.title,
            question = "How to download content",
            answer = "Open any Movie, Drama, or Web Series details page and tap the Download icon (or individual episode download icon). Choose your preferred quality (e.g., 480p, 720p, or 1080p) and track live progress, pause, resume, or retry under the Downloads tab.",
            displayOrder = 4,
            isPublished = true
        ),
        SupportFaqRecord(
            faqId = "faq_05_watch_offline",
            category = SupportCategory.DOWNLOAD_PROBLEMS.title,
            question = "How to watch downloaded content offline",
            answer = "Open the Downloads tab from the bottom navigation bar and tap Completed. Select any finished download to play it directly inside GUDDI's built-in offline video player without requiring an active internet connection.",
            displayOrder = 5,
            isPublished = true
        ),
        SupportFaqRecord(
            faqId = "faq_06_referral_rewards",
            category = SupportCategory.REFERRAL_REWARDS.title,
            question = "How referral rewards work",
            answer = "Share your unique referral code or link from My Referrals. When an invited friend meets eligibility rules and passes Admin review, ৳10 BDT is credited to your Referral Wallet.",
            displayOrder = 6,
            isPublished = true
        ),
        SupportFaqRecord(
            faqId = "faq_07_referral_withdrawal",
            category = SupportCategory.WITHDRAWAL_PAYOUT.title,
            question = "How to withdraw Referral Wallet earnings via bKash or Nagad",
            answer = "Once your available Referral Wallet balance reaches at least ৳500 BDT, open My Referral Wallet, choose bKash or Nagad, enter your 11-digit personal wallet number, and submit a withdrawal request for Admin payout.",
            displayOrder = 7,
            isPublished = true
        ),
        SupportFaqRecord(
            faqId = "faq_08_report_tech",
            category = SupportCategory.TECHNICAL_SUPPORT.title,
            question = "How to report technical problems",
            answer = "Tap Submit New Ticket under Help & Support, select Technical Support or Report a Problem, describe your device/issue, and attach a screenshot using the photo picker. You can also email ${GuddiCompanyInfo.SUPPORT_EMAIL} for urgent technical assistance.",
            displayOrder = 8,
            isPublished = true
        )
    )
}
