package com.example.staff

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ApplicationStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

data class AvailableJobPosition(
    val role: StaffRole,
    val title: String,
    val department: String,
    val genderRequirement: StaffGender,
    val workingHours: String,
    val weeklySalaryBdt: Double,
    val responsibilities: List<String>,
    val requirements: List<String>,
    val description: String
) {
    companion object {
        val ALL_POSITIONS: List<AvailableJobPosition> = listOf(
            AvailableJobPosition(
                role = StaffRole.MANAGER,
                title = "Male Operations Manager",
                department = "Operations & Supervision",
                genderRequirement = StaffGender.MALE,
                workingHours = "4 PM – 8 PM",
                weeklySalaryBdt = 5000.0,
                description = "Lead daily streaming operations, coordinate content workflows, evaluate staff tasks, and prepare weekly reports for the Owner.",
                responsibilities = listOf(
                    "Supervise daily OTT operations & active shift attendance",
                    "Assign and track content research and curation tasks",
                    "Perform initial review on Movies, Series & Audio submissions",
                    "Compile weekly payroll recommendations for Owner approval",
                    "Escalate complex support tickets & technical issues"
                ),
                requirements = listOf(
                    "Gender: Male (as per shift coordination requirements)",
                    "Minimum Bachelor's degree or equivalent experience",
                    "Demonstrated leadership or operational management skills",
                    "Strong written & spoken communication in Bengali and English",
                    "Reliable high-speed broadband and laptop/desktop setup"
                )
            ),
            AvailableJobPosition(
                role = StaffRole.MOVIE_SERIES,
                title = "Male Movie & Series Content Executive",
                department = "Content Research & Curation",
                genderRequirement = StaffGender.MALE,
                workingHours = "2 PM – 6 PM",
                weeklySalaryBdt = 3500.0,
                description = "Curate and verify movie & series catalog metadata, posters, cast details, synopsis, and high-definition video sources.",
                responsibilities = listOf(
                    "Research and verify new and classic Bangla & international movies",
                    "Format release dates, cast info, runtime, and genre tags",
                    "Ensure poster and thumbnail visual compliance with GUDDI specs",
                    "Submit verified entries for Manager and Owner screening"
                ),
                requirements = listOf(
                    "Gender: Male (as per shift schedule)",
                    "HSC / Diploma or higher educational qualification",
                    "Passionate movie enthusiast with deep OTT catalog knowledge",
                    "Attention to spelling, metadata precision, and catalog formatting",
                    "Basic image handling and spreadsheet/web skills"
                )
            ),
            AvailableJobPosition(
                role = StaffRole.DRAMA_AUDIO,
                title = "Male Drama & Horror Audio Executive",
                department = "Drama & Bhoot.com Audio",
                genderRequirement = StaffGender.MALE,
                workingHours = "4 PM – 8 PM",
                weeklySalaryBdt = 3500.0,
                description = "Manage Bengali dramas and curate spooky, original Bengali horror audio stories for the Bhoot.com audio section.",
                responsibilities = listOf(
                    "Curate, organize, and upload Bengali episodic Natok/Drama",
                    "Manage Bhoot.com Audio platform stories and voice artist credits",
                    "Coordinate horror story audio chapters, tags, and runtimes",
                    "Monitor user listener feedback and audio streaming stability"
                ),
                requirements = listOf(
                    "Gender: Male (as per shift schedule)",
                    "HSC or Bachelor's student/graduate",
                    "Enthusiastic listener of audio dramas, podcasts, and horror stories",
                    "Organized file handling and audio metadata curation skills",
                    "Commitment to punctuality and shift guidelines"
                )
            ),
            AvailableJobPosition(
                role = StaffRole.CUSTOMER_SUPPORT,
                title = "Female Customer Support Executive",
                department = "User Support & Tickets",
                genderRequirement = StaffGender.FEMALE,
                workingHours = "5 PM – 9 PM",
                weeklySalaryBdt = 3500.0,
                description = "Assist GUDDI streamers with authentication, downloads, payment issues, and ticket inquiries with empathy and speed.",
                responsibilities = listOf(
                    "Monitor GUDDI customer support ticket center in real time",
                    "Assist users with login, password resets, and VIP ad-free pass inquiries",
                    "Guide streamers on download storage management and video playback",
                    "Escalate severe billing or payment anomalies to Manager/Admin"
                ),
                requirements = listOf(
                    "Gender: Female (as per designated team position)",
                    "HSC or Bachelor's degree in any discipline",
                    "Polite, empathetic, and professional communication skills",
                    "Fast Bengali and English typing ability",
                    "Patient problem-solver with customer-first mindset"
                )
            ),
            AvailableJobPosition(
                role = StaffRole.SOCIAL_MEDIA,
                title = "Female Social Media & User Acquisition Executive",
                department = "Social Media & Growth",
                genderRequirement = StaffGender.FEMALE,
                workingHours = "6 PM – 10 PM",
                weeklySalaryBdt = 3500.0,
                description = "Drive organic user growth, viral reels/promotions across Facebook, Telegram, WhatsApp, and TikTok for GUDDI OTT releases.",
                responsibilities = listOf(
                    "Create engaging social posts for new movies, dramas, and Bhoot stories",
                    "Engage with online community groups and Telegram channels",
                    "Promote the GUDDI ৳10 Referral program and viral campaigns",
                    "Submit daily shift acquisition counts and engagement reports"
                ),
                requirements = listOf(
                    "Gender: Female (as per designated team position)",
                    "HSC or university student/graduate",
                    "Active social media user with good understanding of viral OTT trends",
                    "Creative copywriting and eye-catching promotional caption skills",
                    "Basic graphic/reel editing skills is an added advantage"
                )
            )
        )
    }
}

@Keep
@IgnoreExtraProperties
data class EmployeeApplication(
    @DocumentId val applicationId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val applicantName: String = "",
    val phoneNumber: String = "",
    val address: String = "",
    val education: String = "",
    val experienceNote: String = "",
    val appliedRoleId: String = StaffRole.MOVIE_SERIES.name,
    val appliedRoleTitle: String = "Male Movie & Series Content Executive",
    val nidFrontBase64: String = "",
    val nidBackBase64: String = "",
    val liveSelfieBase64: String = "",
    val status: ApplicationStatus = ApplicationStatus.PENDING,
    val adminNotes: String = "",
    val reviewedBy: String = "",
    val consentAgreed: Boolean = true,
    @ServerTimestamp val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "applicationId" to applicationId,
            "userId" to userId,
            "userEmail" to userEmail,
            "applicantName" to applicantName.trim().take(120),
            "phoneNumber" to phoneNumber.trim().take(32),
            "address" to address.trim().take(250),
            "education" to education.trim().take(120),
            "experienceNote" to experienceNote.trim().take(2000),
            "appliedRoleId" to appliedRoleId,
            "appliedRoleTitle" to appliedRoleTitle.take(120),
            "nidFrontBase64" to nidFrontBase64,
            "nidBackBase64" to nidBackBase64,
            "liveSelfieBase64" to liveSelfieBase64,
            "status" to status.name,
            "adminNotes" to adminNotes.take(500),
            "reviewedBy" to reviewedBy.take(160),
            "consentAgreed" to consentAgreed,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return map
    }

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): EmployeeApplication? {
            if (!doc.exists()) return null
            val statusStr = doc.getString("status") ?: ApplicationStatus.PENDING.name
            val parsedStatus = runCatching { ApplicationStatus.valueOf(statusStr) }
                .getOrDefault(ApplicationStatus.PENDING)

            return EmployeeApplication(
                applicationId = doc.getString("applicationId") ?: doc.id,
                userId = doc.getString("userId") ?: "",
                userEmail = doc.getString("userEmail") ?: "",
                applicantName = doc.getString("applicantName") ?: "",
                phoneNumber = doc.getString("phoneNumber") ?: "",
                address = doc.getString("address") ?: "",
                education = doc.getString("education") ?: "",
                experienceNote = doc.getString("experienceNote") ?: "",
                appliedRoleId = doc.getString("appliedRoleId") ?: StaffRole.MOVIE_SERIES.name,
                appliedRoleTitle = doc.getString("appliedRoleTitle") ?: "Male Movie & Series Content Executive",
                nidFrontBase64 = doc.getString("nidFrontBase64") ?: "",
                nidBackBase64 = doc.getString("nidBackBase64") ?: "",
                liveSelfieBase64 = doc.getString("liveSelfieBase64") ?: "",
                status = parsedStatus,
                adminNotes = doc.getString("adminNotes") ?: "",
                reviewedBy = doc.getString("reviewedBy") ?: "",
                consentAgreed = doc.getBoolean("consentAgreed") ?: true,
                reviewedAt = doc.get("reviewedAt") as? Timestamp,
                createdAt = doc.get("createdAt") as? Timestamp,
                updatedAt = doc.get("updatedAt") as? Timestamp
            )
        }
    }
}
