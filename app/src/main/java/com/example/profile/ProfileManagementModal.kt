package com.example.profile

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.UserProfile
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBackground
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GuddiAvatarView(
    avatarUrl: String,
    size: Dp = 64.dp,
    borderColor: Color = GuddiRedPrimary
) {
    val curated = CURATED_AVATAR_OPTIONS.firstOrNull { it.key == avatarUrl }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(GuddiBlack)
            .border(2.dp, curated?.accentColor ?: borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            avatarUrl.startsWith("file://") || avatarUrl.startsWith("http://") || avatarUrl.startsWith("https://") -> {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = "Profile Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            curated != null && curated.key != "avatar:guddi_logo" -> {
                Text(
                    text = curated.emoji,
                    fontSize = (size.value * 0.44f).sp
                )
            }
            else -> {
                Image(
                    painter = painterResource(id = R.drawable.guddi_logo_mark),
                    contentDescription = "GUDDI Profile Avatar",
                    modifier = Modifier.size(size * 0.68f)
                )
            }
        }
    }
}

private fun copyUriToLocalAvatarFile(context: Context, userId: String, uri: Uri): String? {
    return runCatching {
        val safeUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "user" }.take(64)
        val dir = File(context.filesDir, "avatars").apply { mkdirs() }
        val target = File(dir, "avatar_${safeUser}_${System.currentTimeMillis()}.jpg")
        val maxAvatarBytes = 5L * 1024L * 1024L
        var copiedBytes = 0L

        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    copiedBytes += read
                    if (copiedBytes > maxAvatarBytes) {
                        error("Selected avatar exceeds 5 MB limit.")
                    }
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        } ?: return null

        if (target.exists() && target.length() > 0L) {
            dir.listFiles()?.filter { it.name.startsWith("avatar_${safeUser}_") && it.name != target.name }
                ?.forEach { it.delete() }
            "file://${target.absolutePath}"
        } else {
            target.delete()
            null
        }
    }.getOrNull()
}

@Composable
fun ProfileManagementModal(
    userId: String,
    userProfile: UserProfile?,
    userPreferences: UserProfilePreferences,
    deletionRequest: AccountDeletionRequestRecord?,
    onSaveProfile: (displayName: String, avatarUrl: String, bio: String) -> Unit,
    onSubmitDeletionRequest: (reason: String) -> Unit,
    onCancelDeletionRequest: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current

    var displayName by remember(userProfile?.displayName) {
        mutableStateOf(userProfile?.displayName?.ifBlank { "GUDDI Streamer" } ?: "GUDDI Streamer")
    }
    var bio by remember(userPreferences.bio) {
        mutableStateOf(userPreferences.bio)
    }
    var selectedAvatar by remember(userPreferences.avatarUrl) {
        mutableStateOf(userPreferences.avatarUrl.ifBlank { "avatar:guddi_logo" })
    }
    var localError by remember { mutableStateOf<String?>(null) }
    var showDeletionDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = copyUriToLocalAvatarFile(context, userId, uri)
            if (savedPath != null) {
                selectedAvatar = savedPath
            } else {
                localError = "Unable to read the selected photo. Please try another image."
            }
        }
    }

    val createdDateLabel = remember(userProfile?.createdAt) {
        val date = userProfile?.createdAt?.toDate()
        if (date != null) {
            SimpleDateFormat("MMM dd, yyyy", Locale.US).format(date)
        } else {
            "Active GUDDI Account"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBackground)
            .statusBarsPadding()
            .testTag("profile_management_modal")
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuddiBlack)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("profile_modal_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PROFILE MANAGEMENT",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 24.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
                Text(
                    text = "Manage identity, avatar & verified account details",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Avatar Picker Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GuddiAvatarView(avatarUrl = selectedAvatar, size = 84.dp)

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = displayName.ifBlank { "GUDDI Streamer" },
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Member since $createdDateLabel",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GuddiRedPrimary),
                        modifier = Modifier.testTag("pick_avatar_photo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Pick Photo",
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CHOOSE PHOTO FROM GALLERY",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "OR PICK A CURATED GUDDI AVATAR",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CURATED_AVATAR_OPTIONS.forEach { option ->
                            val isSelected = selectedAvatar == option.key
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) option.accentColor.copy(alpha = 0.2f) else GuddiSurfaceVariant)
                                    .border(
                                        1.dp,
                                        if (isSelected) option.accentColor else GuddiBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedAvatar = option.key }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(text = option.emoji, fontSize = 22.sp)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = option.label,
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 10.sp,
                                    color = if (isSelected) Color.White else GuddiTextMuted
                                )
                            }
                        }
                    }
                }
            }

            // Editable Name & Bio
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "EDITABLE PROFILE DETAILS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 17.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            if (it.length <= 100) {
                                displayName = it
                                localError = null
                            }
                        },
                        label = { Text("Display Name", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = GuddiRedPrimary,
                            unfocusedLabelColor = GuddiTextMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_display_name_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 240) bio = it },
                        label = { Text("Bio / Favorite Genre Note (Optional)", fontFamily = OutfitFontFamily) },
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = GuddiRedPrimary,
                            unfocusedLabelColor = GuddiTextMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input")
                    )

                    if (!localError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = localError!!,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiRedPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            val cleanName = displayName.trim()
                            if (cleanName.isEmpty()) {
                                localError = "Display name cannot be blank."
                            } else {
                                onSaveProfile(cleanName, selectedAvatar, bio.trim())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_profile_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Save Profile",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SAVE PROFILE CHANGES",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 16.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            // Protected Authentication Credentials
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = GuddiGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VERIFIED AUTHENTICATION IDENTITY",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 17.sp,
                            letterSpacing = 0.8.sp,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ProtectedIdentityRow(
                        icon = Icons.Default.Email,
                        label = "Registered Email",
                        value = userProfile?.email?.takeIf { it.isNotBlank() } ?: "Not linked (Phone OTP Account)",
                        badge = if (!userProfile?.email.isNullOrBlank()) "PROTECTED" else null
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ProtectedIdentityRow(
                        icon = Icons.Default.Phone,
                        label = "Verified Mobile Number",
                        value = userProfile?.phoneNumber?.takeIf { it.isNotBlank() } ?: "Not linked (Google Account)",
                        badge = if (userProfile?.isPhoneVerified == true && !userProfile.phoneNumber.isNullOrBlank()) "VERIFIED" else null
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Security Rule: Verified email and mobile identifiers are protected by Firestore rules and can only change via Firebase Authentication verification.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = GuddiTextMuted
                    )
                }
            }

            // Account Deletion Request Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuddiRedDark.copy(alpha = 0.25f))
                        .border(1.dp, GuddiRedPrimary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = null,
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ACCOUNT DELETION REQUEST",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (deletionRequest != null && deletionRequest.status == "PENDING") {
                        val submittedDate = if (deletionRequest.createdAtMillis > 0L) {
                            SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(deletionRequest.createdAtMillis))
                        } else {
                            "Recently"
                        }
                        Text(
                            text = "Status: PENDING ADMIN REVIEW (Submitted $submittedDate). You may cancel this request before it is processed.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiGold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onCancelDeletionRequest,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiGold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cancel_deletion_request_btn")
                        ) {
                            Text(
                                text = "CANCEL DELETION REQUEST",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 14.sp,
                                color = GuddiGold
                            )
                        }
                    } else {
                        Text(
                            text = "Submit an official Account Deletion Request to permanently erase your GUDDI cloud profile and personal history after verification.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = GuddiTextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showDeletionDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiRedPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_account_deletion_btn")
                        ) {
                            Text(
                                text = "REQUEST ACCOUNT DELETION",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 14.sp,
                                color = GuddiRedPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeletionDialog) {
        var confirmInput by remember { mutableStateOf("") }
        var reasonInput by remember { mutableStateOf("") }
        val isTypedDelete = confirmInput.trim().equals("DELETE", ignoreCase = false)

        AlertDialog(
            onDismissRequest = { showDeletionDialog = false },
            containerColor = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "CONFIRM ACCOUNT DELETION REQUEST",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 20.sp,
                    color = Color.White
                )
            },
            text = {
                Column {
                    Text(
                        text = "This records a formal deletion request for your GUDDI account. Type DELETE below to confirm.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { confirmInput = it },
                        label = { Text("Type DELETE", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { if (it.length <= 300) reasonInput = it },
                        label = { Text("Reason (Optional)", fontFamily = OutfitFontFamily) },
                        maxLines = 2,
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
                        showDeletionDialog = false
                        onSubmitDeletionRequest(reasonInput.trim().ifBlank { "User requested account deletion" })
                    },
                    enabled = isTypedDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("SUBMIT REQUEST", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletionDialog = false }) {
                    Text("CANCEL", fontFamily = OutfitFontFamily, color = GuddiTextMuted)
                }
            }
        )
    }
}

@Composable
private fun ProtectedIdentityRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    badge: String?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = GuddiRedPrimary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
            Text(text = value, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.White)
        }
        if (badge != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(GuddiGreen.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(11.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(text = badge, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = GuddiGreen)
            }
        }
    }
}
