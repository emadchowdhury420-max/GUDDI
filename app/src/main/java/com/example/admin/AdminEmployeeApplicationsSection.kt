package com.example.admin

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.staff.ApplicationStatus
import com.example.staff.EmployeeApplication
import com.example.support.SupportImageHelper
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiBorderRed
import com.example.ui.theme.GuddiDivider
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun AdminEmployeeApplicationsSection(
    applications: List<EmployeeApplication>,
    onApprove: (EmployeeApplication) -> Unit,
    onReject: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf<ApplicationStatus?>(null) } // null = ALL
    var rejectingApplicationId by remember { mutableStateOf<String?>(null) }
    var rejectionReasonInput by remember { mutableStateOf("") }
    var viewingImageBitmap by remember { mutableStateOf<Pair<String, Bitmap>?>(null) } // Label to Bitmap

    val filteredList = remember(applications, selectedFilter) {
        if (selectedFilter == null) applications
        else applications.filter { it.status == selectedFilter }
    }

    val pendingCount = applications.count { it.status == ApplicationStatus.PENDING }
    val approvedCount = applications.count { it.status == ApplicationStatus.APPROVED }
    val rejectedCount = applications.count { it.status == ApplicationStatus.REJECTED }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(16.dp)
            .testTag("admin_employee_applications_section")
    ) {
        // Section Title & Counter Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "EMPLOYEE RECRUITMENT APPLICATIONS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 22.sp,
                    letterSpacing = 0.5.sp,
                    color = Color.White
                )
                Text(
                    text = "Review incoming candidate NID, Live Selfie & assign official staff roles",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextMuted
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (pendingCount > 0) GuddiGold.copy(alpha = 0.2f) else GuddiSurface)
                    .border(1.dp, if (pendingCount > 0) GuddiGold else GuddiBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "$pendingCount PENDING REVIEW",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 13.sp,
                    color = if (pendingCount > 0) GuddiGold else GuddiTextMuted
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Status Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("All (${applications.size})", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GuddiRedPrimary,
                    selectedLabelColor = Color.White
                )
            )
            FilterChip(
                selected = selectedFilter == ApplicationStatus.PENDING,
                onClick = { selectedFilter = ApplicationStatus.PENDING },
                label = { Text("Pending ($pendingCount)", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GuddiGold,
                    selectedLabelColor = Color.Black
                )
            )
            FilterChip(
                selected = selectedFilter == ApplicationStatus.APPROVED,
                onClick = { selectedFilter = ApplicationStatus.APPROVED },
                label = { Text("Approved ($approvedCount)", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GuddiGreen,
                    selectedLabelColor = Color.Black
                )
            )
            FilterChip(
                selected = selectedFilter == ApplicationStatus.REJECTED,
                onClick = { selectedFilter = ApplicationStatus.REJECTED },
                label = { Text("Rejected ($rejectedCount)", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GuddiRedDark,
                    selectedLabelColor = Color.White
                )
            )
        }

        Spacer(Modifier.height(14.dp))

        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Work,
                        contentDescription = null,
                        tint = GuddiTextMuted,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "NO CANDIDATE APPLICATIONS FOUND",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = GuddiTextMuted
                    )
                    Text(
                        text = "New applicant submissions from My GUDDI will appear here.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filteredList, key = { it.applicationId }) { app ->
                    AdminApplicationCard(
                        application = app,
                        onViewImage = { label, bmp -> viewingImageBitmap = label to bmp },
                        onApprove = { onApprove(app) },
                        onRejectPrompt = {
                            rejectingApplicationId = app.applicationId
                            rejectionReasonInput = ""
                        }
                    )
                }
            }
        }
    }

    // Rejection Dialog
    if (rejectingApplicationId != null) {
        AlertDialog(
            onDismissRequest = { rejectingApplicationId = null },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "REJECT EMPLOYEE APPLICATION",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = GuddiRedPrimary
                )
            },
            text = {
                Column {
                    Text(
                        text = "Enter optional feedback or rejection reason for the applicant:",
                        fontFamily = OutfitFontFamily,
                        fontSize = 13.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = { rejectionReasonInput = it },
                        placeholder = { Text("e.g. Schedule conflict or qualifications not matching position", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = rejectingApplicationId ?: return@Button
                        onReject(id, rejectionReasonInput)
                        rejectingApplicationId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("CONFIRM REJECTION", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingApplicationId = null }) {
                    Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }

    // Image Zoom Modal
    if (viewingImageBitmap != null) {
        val (label, bmp) = viewingImageBitmap!!
        Dialog(onDismissRequest = { viewingImageBitmap = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GuddiSurface,
                border = BorderStroke(1.dp, GuddiBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        IconButton(onClick = { viewingImageBitmap = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = label,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )

                    Spacer(Modifier.height(14.dp))
                    TextButton(onClick = { viewingImageBitmap = null }) {
                        Text("CLOSE PREVIEW", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiRedPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminApplicationCard(
    application: EmployeeApplication,
    onViewImage: (String, Bitmap) -> Unit,
    onApprove: () -> Unit,
    onRejectPrompt: () -> Unit
) {
    val statusColor = when (application.status) {
        ApplicationStatus.PENDING -> GuddiGold
        ApplicationStatus.APPROVED -> GuddiGreen
        ApplicationStatus.REJECTED -> Color(0xFFFF5252)
    }

    val liveSelfieBmp = remember(application.liveSelfieBase64) {
        SupportImageHelper.decodeBase64ToBitmap(application.liveSelfieBase64)
    }
    val nidFrontBmp = remember(application.nidFrontBase64) {
        SupportImageHelper.decodeBase64ToBitmap(application.nidFrontBase64)
    }
    val nidBackBmp = remember(application.nidBackBase64) {
        SupportImageHelper.decodeBase64ToBitmap(application.nidBackBase64)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GuddiSurface,
        border = BorderStroke(1.dp, if (application.status == ApplicationStatus.PENDING) GuddiGold.copy(alpha = 0.5f) else GuddiBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_application_card_${application.applicationId}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top Row: Applied Position & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = application.appliedRoleTitle,
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        letterSpacing = 0.5.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Submitted: ${application.createdAt?.toDate()?.toString()?.take(16) ?: "Recently"}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusColor.copy(alpha = 0.15f))
                        .border(1.dp, statusColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = application.status.label.uppercase(),
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 12.sp,
                        color = statusColor
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = GuddiDivider)
            Spacer(Modifier.height(10.dp))

            // Candidate Info Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                // Live Selfie Thumbnail
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurfaceVariant)
                        .border(1.dp, if (liveSelfieBmp != null) GuddiRedPrimary else GuddiBorder, RoundedCornerShape(10.dp))
                        .clickable(enabled = liveSelfieBmp != null) {
                            if (liveSelfieBmp != null) onViewImage("Live Camera Selfie - ${application.applicantName}", liveSelfieBmp)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (liveSelfieBmp != null) {
                        Image(
                            bitmap = liveSelfieBmp.asImageBitmap(),
                            contentDescription = "Live Selfie",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.Person, contentDescription = null, tint = GuddiTextMuted)
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = application.applicantName,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Phone/bKash: ${application.phoneNumber}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiGreen
                    )
                    Text(
                        text = "Email: ${application.userEmail.ifBlank { "Not provided" }}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                    Text(
                        text = "UID: ${application.userId}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        color = GuddiTextMuted
                    )
                    Text(
                        text = "Address: ${application.address}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                    Text(
                        text = "Education: ${application.education}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Motivation Note
            if (application.experienceNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = GuddiSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Applicant Experience & Motivation:",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = GuddiGold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = application.experienceNote,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Identity Document Images Preview
            Text(
                text = "IDENTITY VERIFICATION (TAP TO ENLARGE):",
                fontFamily = BebasNeueFontFamily,
                fontSize = 13.sp,
                color = Color.White
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live Selfie Card
                DocThumbnailCard(
                    title = "Live Selfie",
                    bitmap = liveSelfieBmp,
                    onClick = { if (liveSelfieBmp != null) onViewImage("Live Camera Selfie", liveSelfieBmp) },
                    modifier = Modifier.weight(1f)
                )

                // NID Front Card
                DocThumbnailCard(
                    title = "NID Front",
                    bitmap = nidFrontBmp,
                    onClick = { if (nidFrontBmp != null) onViewImage("NID Card Front", nidFrontBmp) },
                    modifier = Modifier.weight(1f)
                )

                // NID Back Card
                DocThumbnailCard(
                    title = "NID Back",
                    bitmap = nidBackBmp,
                    onClick = { if (nidBackBmp != null) onViewImage("NID Card Back", nidBackBmp) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Rejection reason if already rejected
            if (application.status == ApplicationStatus.REJECTED && application.adminNotes.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Rejection Reason: ${application.adminNotes}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = Color(0xFFFFCDD2)
                )
            }

            // Action Buttons for PENDING applications
            if (application.status == ApplicationStatus.PENDING) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = GuddiDivider)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRejectPrompt,
                        border = BorderStroke(1.dp, GuddiBorderRed),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_reject_application_${application.applicationId}")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("REJECT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiRedPrimary)
                    }

                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_approve_application_${application.applicationId}")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("APPROVE & ACTIVATE", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.Black)
                    }
                }
            } else if (application.status == ApplicationStatus.APPROVED) {
                Spacer(Modifier.height(8.dp))
                val safeStaffPrefix = application.userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(12)
                Text(
                    text = "✓ Employee account active with Staff ID: staff_$safeStaffPrefix",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiGreen
                )
            }
        }
    }
}

@Composable
private fun DocThumbnailCard(
    title: String,
    bitmap: Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = GuddiSurfaceVariant,
        border = BorderStroke(1.dp, if (bitmap != null) GuddiBorder else GuddiBorderRed),
        modifier = modifier.height(84.dp)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = title,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text(text = title, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = Color.White)
            } else {
                Icon(Icons.Default.Image, contentDescription = null, tint = GuddiTextMuted, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(4.dp))
                Text(text = "$title (Missing)", fontFamily = OutfitFontFamily, fontSize = 9.sp, color = Color(0xFFFF5252))
            }
        }
    }
}
