package com.example.staff

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserProfile
import com.example.support.SupportImageHelper
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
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
import kotlinx.coroutines.launch

@Composable
fun EmployeeApplicationScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    existingApplication: EmployeeApplication?,
    onSubmitApplication: suspend (EmployeeApplication) -> Result<String>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(enabled = true) {
        onClose()
    }

    var selectedPositionIndex by remember { mutableStateOf(1) } // default: Movie & Series Content Executive
    val availablePositions = AvailableJobPosition.ALL_POSITIONS
    val selectedPosition = availablePositions[selectedPositionIndex.coerceIn(0, availablePositions.lastIndex)]

    var fullName by remember { mutableStateOf(userProfile?.displayName?.takeIf { it.isNotBlank() } ?: "") }
    var phoneNumber by remember { mutableStateOf(userProfile?.phoneNumber?.takeIf { it.isNotBlank() } ?: "") }
    var userEmail by remember { mutableStateOf(userProfile?.email?.takeIf { it.isNotBlank() } ?: "") }
    var address by remember { mutableStateOf("") }
    var education by remember { mutableStateOf("") }
    var experienceNote by remember { mutableStateOf("") }

    // Photos
    var liveSelfieBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var liveSelfieBase64 by remember { mutableStateOf("") }
    var nidFrontBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var nidFrontBase64 by remember { mutableStateOf("") }
    var nidBackBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var nidBackBase64 by remember { mutableStateOf("") }

    var consentAgreed by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showSuccessDialog by remember { mutableStateOf(false) }

    // Pre-populate if existing application was loaded
    LaunchedEffect(existingApplication) {
        if (existingApplication != null) {
            val idx = availablePositions.indexOfFirst { it.role.name == existingApplication.appliedRoleId }
            if (idx >= 0) selectedPositionIndex = idx
            if (fullName.isBlank()) fullName = existingApplication.applicantName
            if (phoneNumber.isBlank()) phoneNumber = existingApplication.phoneNumber
            if (address.isBlank()) address = existingApplication.address
            if (education.isBlank()) education = existingApplication.education
            if (experienceNote.isBlank()) experienceNote = existingApplication.experienceNote
            if (liveSelfieBase64.isBlank() && existingApplication.liveSelfieBase64.isNotBlank()) {
                liveSelfieBase64 = existingApplication.liveSelfieBase64
                liveSelfieBitmap = SupportImageHelper.decodeBase64ToBitmap(existingApplication.liveSelfieBase64)
            }
            if (nidFrontBase64.isBlank() && existingApplication.nidFrontBase64.isNotBlank()) {
                nidFrontBase64 = existingApplication.nidFrontBase64
                nidFrontBitmap = SupportImageHelper.decodeBase64ToBitmap(existingApplication.nidFrontBase64)
            }
            if (nidBackBase64.isBlank() && existingApplication.nidBackBase64.isNotBlank()) {
                nidBackBase64 = existingApplication.nidBackBase64
                nidBackBitmap = SupportImageHelper.decodeBase64ToBitmap(existingApplication.nidBackBase64)
            }
        }
    }

    // Camera launcher for Live Selfie
    val liveSelfieLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            liveSelfieBitmap = bitmap
            liveSelfieBase64 = SupportImageHelper.encodeBitmapToBase64(bitmap)
            errorMessage = null
        }
    }

    // Photo picker for NID Front
    val nidFrontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encodedResult = SupportImageHelper.encodeScreenshotUri(context, uri)
                if (encodedResult.isSuccess) {
                    val encoded = encodedResult.getOrThrow()
                    nidFrontBase64 = encoded.base64Data
                    nidFrontBitmap = SupportImageHelper.decodeBase64ToBitmap(encoded.base64Data)
                    errorMessage = null
                } else {
                    errorMessage = "Failed to process NID Front photo: ${encodedResult.exceptionOrNull()?.message}"
                }
            }
        }
    }

    // Camera launcher for NID Front
    val nidFrontCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            nidFrontBitmap = bitmap
            nidFrontBase64 = SupportImageHelper.encodeBitmapToBase64(bitmap)
            errorMessage = null
        }
    }

    // Photo picker for NID Back
    val nidBackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encodedResult = SupportImageHelper.encodeScreenshotUri(context, uri)
                if (encodedResult.isSuccess) {
                    val encoded = encodedResult.getOrThrow()
                    nidBackBase64 = encoded.base64Data
                    nidBackBitmap = SupportImageHelper.decodeBase64ToBitmap(encoded.base64Data)
                    errorMessage = null
                } else {
                    errorMessage = "Failed to process NID Back photo: ${encodedResult.exceptionOrNull()?.message}"
                }
            }
        }
    }

    // Camera launcher for NID Back
    val nidBackCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            nidBackBitmap = bitmap
            nidBackBase64 = SupportImageHelper.encodeBitmapToBase64(bitmap)
            errorMessage = null
        }
    }

    var pendingCameraTarget by remember { mutableStateOf<String?>(null) }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val target = pendingCameraTarget
        pendingCameraTarget = null
        if (isGranted) {
            when (target) {
                "SELFIE" -> liveSelfieLauncher.launch(null)
                "NID_FRONT" -> nidFrontCameraLauncher.launch(null)
                "NID_BACK" -> nidBackCameraLauncher.launch(null)
            }
        } else {
            errorMessage = "Camera permission is required to capture your Live Selfie or NID photos directly. Please grant Camera permission in Android Settings or use Photo Picker for NID."
        }
    }

    fun launchCameraWithPermission(target: String) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            when (target) {
                "SELFIE" -> liveSelfieLauncher.launch(null)
                "NID_FRONT" -> nidFrontCameraLauncher.launch(null)
                "NID_BACK" -> nidBackCameraLauncher.launch(null)
            }
        } else {
            pendingCameraTarget = target
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val canSubmitNewOrReapply = existingApplication == null ||
        existingApplication.status == ApplicationStatus.REJECTED

    val isFormValid = fullName.isNotBlank() &&
        phoneNumber.isNotBlank() &&
        address.isNotBlank() &&
        education.isNotBlank() &&
        experienceNote.isNotBlank() &&
        liveSelfieBase64.isNotBlank() &&
        nidFrontBase64.isNotBlank() &&
        nidBackBase64.isNotBlank() &&
        consentAgreed

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("employee_application_screen")
    ) {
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
                    Icon(
                        imageVector = Icons.Default.Work,
                        contentDescription = null,
                        tint = GuddiRedPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "BECOME A GUDDI EMPLOYEE",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            letterSpacing = 0.5.sp,
                            color = Color.White
                        )
                        Text(
                            text = "ChowdhuryShaheb Technologies • Staff Recruitment",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiRedPrimary
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }

                // 1. Existing Application Status Banner (if exists)
                if (existingApplication != null) {
                    item {
                        val (bannerBg, borderCol, icon, title, desc) = when (existingApplication.status) {
                            ApplicationStatus.PENDING -> Tuple5(
                                GuddiGold.copy(alpha = 0.15f),
                                GuddiGold,
                                Icons.Default.HourglassTop,
                                "APPLICATION STATUS: UNDER ADMIN REVIEW",
                                "Your application for '${existingApplication.appliedRoleTitle}' submitted on ${existingApplication.createdAt?.toDate()?.toString()?.take(16) ?: "recently"} is under active review by the Owner/Admin. You will be notified once reviewed."
                            )
                            ApplicationStatus.APPROVED -> Tuple5(
                                GuddiGreen.copy(alpha = 0.15f),
                                GuddiGreen,
                                Icons.Default.CheckCircle,
                                "APPLICATION STATUS: APPROVED",
                                "Congratulations! Your appointment as '${existingApplication.appliedRoleTitle}' has been approved by the Owner. Your staff privileges are activated."
                            )
                            ApplicationStatus.REJECTED -> Tuple5(
                                GuddiRedDark.copy(alpha = 0.35f),
                                GuddiBorderRed,
                                Icons.Default.Error,
                                "APPLICATION STATUS: NOT APPROVED",
                                "Your previous application was not selected. Notes from Owner: ${existingApplication.adminNotes.ifBlank { "Positions filled or credentials did not meet criteria." }}. You may update your information and re-apply."
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bannerBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("application_status_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(icon, contentDescription = null, tint = borderCol, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(text = title, fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = borderCol)
                                    Spacer(Modifier.height(4.dp))
                                    Text(text = desc, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }

                // 2. Job Positions Section
                item {
                    Text(
                        text = "1. AVAILABLE GUDDI JOB POSITIONS (CHOOSE ONE)",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Select one position matching your skills, schedule, and gender requirement.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        availablePositions.forEachIndexed { index, pos ->
                            val isSelected = selectedPositionIndex == index
                            Surface(
                                onClick = { selectedPositionIndex = index },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) GuddiRedPrimary.copy(alpha = 0.12f) else GuddiSurface,
                                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) GuddiRedPrimary else GuddiBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("job_position_card_$index")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isSelected) GuddiRedPrimary else GuddiSurfaceVariant)
                                                    .border(1.dp, if (isSelected) GuddiRedPrimary else GuddiBorder, RoundedCornerShape(10.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = pos.title,
                                                    fontFamily = OutfitFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = if (isSelected) Color.White else GuddiTextSecondary
                                                )
                                                Text(
                                                    text = "${pos.department} • Shift: ${pos.workingHours}",
                                                    fontFamily = OutfitFontFamily,
                                                    fontSize = 11.sp,
                                                    color = GuddiTextMuted
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(GuddiGreen.copy(alpha = 0.15f))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "৳${pos.weeklySalaryBdt.toInt()} BDT/Wk",
                                                fontFamily = BebasNeueFontFamily,
                                                fontSize = 13.sp,
                                                color = GuddiGreen
                                            )
                                        }
                                    }

                                    if (isSelected) {
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider(color = GuddiDivider)
                                        Spacer(Modifier.height(8.dp))
                                        Text(text = pos.description, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary)
                                        Spacer(Modifier.height(6.dp))
                                        Text(text = "Key Responsibilities:", fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = Color.White)
                                        pos.responsibilities.forEach { resp ->
                                            Text(text = "• $resp", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(text = "Eligibility Requirements:", fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = Color.White)
                                        pos.requirements.forEach { req ->
                                            Text(text = "• $req", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Applicant Personal Information Form
                item {
                    Text(
                        text = "2. APPLICANT INFORMATION",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Spacer(Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GuddiSurface)
                            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name (as in NID)", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_applicant_name")
                        )

                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Phone / WhatsApp (bKash payout recipient)", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_applicant_phone")
                        )

                        OutlinedTextField(
                            value = userEmail,
                            onValueChange = { userEmail = it },
                            label = { Text("Email Address", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_applicant_email")
                        )

                        // GUDDI UID (Account Verification)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(GuddiSurfaceVariant)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = null, tint = GuddiGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(text = "GUDDI Streamer Account UID:", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                                Text(text = currentUserId, fontFamily = OutfitFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Present Address & District", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_applicant_address")
                        )

                        OutlinedTextField(
                            value = education,
                            onValueChange = { education = it },
                            label = { Text("Highest Education (e.g. HSC / BBA / CSE / Masters)", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_applicant_education")
                        )

                        OutlinedTextField(
                            value = experienceNote,
                            onValueChange = { experienceNote = it },
                            label = { Text("Relevant Experience & Why you want to join GUDDI", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                            minLines = 3,
                            maxLines = 5,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuddiRedPrimary,
                                unfocusedBorderColor = GuddiBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_applicant_experience")
                        )
                    }
                }

                // 4. Mandatory Identity Verification (NID & Live Selfie)
                item {
                    Text(
                        text = "3. IDENTITY VERIFICATION & LIVE SELFIE",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Text(
                        text = "NID documents and Live Selfie are strictly private, encrypted, and only visible to the Owner/Admin.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiGold
                    )
                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // A. Live Selfie (Camera)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GuddiSurface,
                            border = BorderStroke(1.dp, if (liveSelfieBase64.isNotBlank()) GuddiGreen else GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(text = "Live Selfie Capture (Mandatory)", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                            Text(text = "Use device camera directly for identity check", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                        }
                                    }
                                    if (liveSelfieBase64.isNotBlank()) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Captured", tint = GuddiGreen, modifier = Modifier.size(20.dp))
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                val currentSelfieBitmap = liveSelfieBitmap
                                if (currentSelfieBitmap != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Image(
                                            bitmap = currentSelfieBitmap.asImageBitmap(),
                                            contentDescription = "Live Selfie Preview",
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, GuddiGreen, RoundedCornerShape(8.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(text = "Selfie captured successfully", fontFamily = OutfitFontFamily, color = GuddiGreen, fontSize = 12.sp)
                                            TextButton(onClick = { launchCameraWithPermission("SELFIE") }) {
                                                Text("Retake Camera Selfie", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiRedPrimary)
                                            }
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { launchCameraWithPermission("SELFIE") },
                                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("btn_capture_selfie")
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("OPEN CAMERA & TAKE LIVE SELFIE", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                                    }
                                }
                            }
                        }

                        // B. NID Front Side
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GuddiSurface,
                            border = BorderStroke(1.dp, if (nidFrontBase64.isNotBlank()) GuddiGreen else GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Badge, contentDescription = null, tint = GuddiGold, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(text = "NID Card - Front Side", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                            Text(text = "Clear, legible photo of front face with photo & ID number", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                        }
                                    }
                                    if (nidFrontBase64.isNotBlank()) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Captured", tint = GuddiGreen, modifier = Modifier.size(20.dp))
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                val currentFrontBitmap = nidFrontBitmap
                                if (currentFrontBitmap != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Image(
                                            bitmap = currentFrontBitmap.asImageBitmap(),
                                            contentDescription = "NID Front Preview",
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, GuddiGreen, RoundedCornerShape(8.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(text = "NID Front attached", fontFamily = OutfitFontFamily, color = GuddiGreen, fontSize = 12.sp)
                                            Row {
                                                TextButton(onClick = { launchCameraWithPermission("NID_FRONT") }) {
                                                    Text("Camera", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiRedPrimary)
                                                }
                                                TextButton(onClick = {
                                                    nidFrontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                }) {
                                                    Text("Gallery", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { launchCameraWithPermission("NID_FRONT") },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("btn_nid_front_camera"),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, GuddiBorder)
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("CAMERA", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.White)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                nidFrontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("btn_nid_front_gallery"),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, GuddiBorder)
                                        ) {
                                            Icon(Icons.Default.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("PHOTO PICKER", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }

                        // C. NID Back Side
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = GuddiSurface,
                            border = BorderStroke(1.dp, if (nidBackBase64.isNotBlank()) GuddiGreen else GuddiBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Badge, contentDescription = null, tint = GuddiGold, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(text = "NID Card - Back Side", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                            Text(text = "Clear photo of reverse side with address & barcode", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                        }
                                    }
                                    if (nidBackBase64.isNotBlank()) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Captured", tint = GuddiGreen, modifier = Modifier.size(20.dp))
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                val currentBackBitmap = nidBackBitmap
                                if (currentBackBitmap != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Image(
                                            bitmap = currentBackBitmap.asImageBitmap(),
                                            contentDescription = "NID Back Preview",
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, GuddiGreen, RoundedCornerShape(8.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(text = "NID Back attached", fontFamily = OutfitFontFamily, color = GuddiGreen, fontSize = 12.sp)
                                            Row {
                                                TextButton(onClick = { launchCameraWithPermission("NID_BACK") }) {
                                                    Text("Camera", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiRedPrimary)
                                                }
                                                TextButton(onClick = {
                                                    nidBackPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                }) {
                                                    Text("Gallery", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { launchCameraWithPermission("NID_BACK") },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("btn_nid_back_camera"),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, GuddiBorder)
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("CAMERA", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.White)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                nidBackPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("btn_nid_back_gallery"),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, GuddiBorder)
                                        ) {
                                            Icon(Icons.Default.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("PHOTO PICKER", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Privacy & Data Retention Notice + Consent Checkbox
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GuddiSurfaceVariant,
                        border = BorderStroke(1.dp, GuddiBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_retention_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = GuddiGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "PRIVACY & DATA RETENTION NOTICE",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 13.sp,
                                    color = GuddiGold
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Your NID images and Live Selfie are stored privately under strict access control and are readable only by you and verified GUDDI Owner/Admin reviewers. Documents are never exposed to normal users, staff members, or public URLs, and are retained solely for recruitment screening and active employment compliance.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = GuddiTextSecondary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(GuddiSurface)
                            .clickable { consentAgreed = !consentAgreed }
                            .padding(10.dp)
                            .testTag("checkbox_applicant_consent"),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = consentAgreed,
                            onCheckedChange = { consentAgreed = it },
                            colors = CheckboxDefaults.colors(checkedColor = GuddiRedPrimary)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "I hereby declare that all personal information and identity documents provided are genuine and belong to me. I authorize ChowdhuryShaheb Technologies / GUDDI to manually review my credentials for recruitment. I acknowledge that employee onboarding requires Owner/Admin approval.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }

                if (errorMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF3B1015),
                            border = BorderStroke(1.dp, GuddiBorderRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = errorMessage ?: "",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 12.sp,
                                    color = Color(0xFFFFCDD2)
                                )
                            }
                        }
                    }
                }

                // 6. Submit Button
                item {
                    Button(
                        onClick = {
                            if (!canSubmitNewOrReapply) {
                                errorMessage = "Your current application is already ${existingApplication?.status?.label}."
                                return@Button
                            }
                            if (!isFormValid) {
                                errorMessage = "Please complete all fields, capture Live Selfie, and attach NID Front & Back."
                                return@Button
                            }
                            isSubmitting = true
                            errorMessage = null
                            scope.launch {
                                val application = EmployeeApplication(
                                    applicationId = existingApplication?.applicationId ?: "",
                                    userId = currentUserId,
                                    userEmail = userEmail,
                                    applicantName = fullName,
                                    phoneNumber = phoneNumber,
                                    address = address,
                                    education = education,
                                    experienceNote = experienceNote,
                                    appliedRoleId = selectedPosition.role.name,
                                    appliedRoleTitle = selectedPosition.title,
                                    nidFrontBase64 = nidFrontBase64,
                                    nidBackBase64 = nidBackBase64,
                                    liveSelfieBase64 = liveSelfieBase64,
                                    status = ApplicationStatus.PENDING,
                                    consentAgreed = true
                                )
                                val res = onSubmitApplication(application)
                                isSubmitting = false
                                if (res.isSuccess) {
                                    showSuccessDialog = true
                                } else {
                                    errorMessage = "Submission error: ${res.exceptionOrNull()?.message}"
                                }
                            }
                        },
                        enabled = isFormValid && !isSubmitting && canSubmitNewOrReapply,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuddiRedPrimary,
                            disabledContainerColor = GuddiSurfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("submit_employee_application_btn")
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("SUBMITTING APPLICATION...", fontFamily = BebasNeueFontFamily, fontSize = 16.sp)
                        } else {
                            val label = when (existingApplication?.status) {
                                ApplicationStatus.PENDING -> "APPLICATION UNDER ADMIN REVIEW"
                                ApplicationStatus.APPROVED -> "APPLICATION APPROVED • ACTIVE STAFF"
                                ApplicationStatus.REJECTED -> "RE-SUBMIT EMPLOYEE APPLICATION"
                                null -> "SUBMIT EMPLOYEE APPLICATION"
                            }
                            Text(label, fontFamily = BebasNeueFontFamily, fontSize = 16.sp, letterSpacing = 0.8.sp)
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showSuccessDialog) {
        AlertDialog(
            onDismissRequest = {
                showSuccessDialog = false
                onClose()
            },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "APPLICATION SUBMITTED",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                }
            },
            text = {
                Text(
                    text = "Your application for '${selectedPosition.title}' has been securely transmitted to the GUDDI Admin Panel. The Owner/Admin will review your identity credentials and qualifications. You can track your status anytime in My GUDDI.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = GuddiTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSuccessDialog = false
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("DONE", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            }
        )
    }
}

private data class Tuple5<A, B, C, D, E>(
    val a: A,
    val b: B,
    val c: C,
    val d: D,
    val e: E
)
