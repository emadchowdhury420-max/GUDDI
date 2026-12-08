package com.example.payment

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedDark
import com.example.ui.theme.GuddiRedGradient
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextPrimary
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun OfficialBkashLogo(
    modifier: Modifier = Modifier,
    width: Int = 64,
    height: Int = 40
) {
    Box(
        modifier = modifier
            .size(width = width.dp, height = height.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_bkash_official),
            contentDescription = "Official bKash Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
        )
    }
}

@Composable
fun OfficialNagadLogo(
    modifier: Modifier = Modifier,
    width: Int = 64,
    height: Int = 40
) {
    Box(
        modifier = modifier
            .size(width = width.dp, height = height.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_nagad_official),
            contentDescription = "Official Nagad Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
        )
    }
}

@Composable
fun PaymentMethodCard(
    method: PaymentMethodType,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected) GuddiRedPrimary else GuddiBorder
    val bgColor = if (isSelected) GuddiRedDark.copy(alpha = 0.35f) else GuddiSurface

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_method_${method.key.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (method == PaymentMethodType.BKASH_PAYMENT) {
                OfficialBkashLogo(width = 68, height = 44)
            } else {
                OfficialNagadLogo(width = 68, height = 44)
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = method.title,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (method.isMerchantPayment) GuddiRedPrimary.copy(alpha = 0.2f) else GuddiGold.copy(alpha = 0.2f))
                            .border(0.5.dp, if (method.isMerchantPayment) GuddiRedPrimary else GuddiGold, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (method.isMerchantPayment) "PAYMENT ONLY" else "SEND MONEY ONLY",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (method.isMerchantPayment) GuddiRedPrimary else GuddiGold
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (method.isMerchantPayment) {
                        "Official Merchant Payment • Never Send Money"
                    } else {
                        "Nagad Send Money • Never Merchant Payment"
                    },
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun PaymentInstructionSection(
    method: PaymentMethodType,
    settings: PaymentSettingsConfig,
    amountBdt: Double
) {
    val context = LocalContext.current
    val isBkash = method == PaymentMethodType.BKASH_PAYMENT
    val targetNumber = if (isBkash) {
        settings.bkashMerchantNumber.ifBlank { "01XXXXXXXXX" }
    } else {
        settings.nagadRecipientNumber.ifBlank { "+8801817921821" }
    }
    val targetName = if (isBkash) settings.bkashMerchantName else settings.nagadRecipientAccountName

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurfaceVariant)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        // Warning Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (isBkash) GuddiRedPrimary.copy(alpha = 0.15f) else GuddiGold.copy(alpha = 0.15f))
                .border(1.dp, if (isBkash) GuddiRedPrimary.copy(alpha = 0.5f) else GuddiGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = if (isBkash) GuddiRedPrimary else GuddiGold,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isBkash) {
                    "STRICT RULE: Pay using bKash PAYMENT (Merchant) only. Never use Send Money."
                } else {
                    "STRICT RULE: Pay using Nagad SEND MONEY only. Never use Merchant Payment."
                },
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = if (isBkash) Color(0xFFFF8A80) else GuddiGold
            )
        }

        Spacer(Modifier.height(12.dp))

        // Target Account Display Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBkash) "bKash Merchant Number (Payment):" else "Nagad Recipient Number (Send Money):",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
                Text(
                    text = targetNumber,
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 22.sp,
                    letterSpacing = 1.sp,
                    color = if (isBkash) GuddiRedPrimary else GuddiGold
                )
                Text(
                    text = "Account Name: $targetName",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextSecondary
                )
            }

            IconButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Payment Number", targetNumber))
                    Toast.makeText(context, "$targetNumber copied to clipboard", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(GuddiSurface)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy number",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Step-by-Step Instructions
        Text(
            text = "STEP-BY-STEP PAYMENT INSTRUCTIONS:",
            fontFamily = BebasNeueFontFamily,
            fontSize = 14.sp,
            color = Color.White
        )
        Spacer(Modifier.height(6.dp))

        val steps = if (isBkash) {
            listOf(
                "1. Open bKash App or dial *247# on your mobile.",
                "2. Select PAYMENT (Do NOT choose Send Money).",
                "3. Enter Merchant Number: $targetNumber",
                "4. Enter Amount: ৳${amountBdt.toInt()} BDT",
                "5. Enter Reference: GUDDI",
                "6. Enter your bKash PIN to confirm payment.",
                "7. Copy the TrxID and take a screenshot of confirmation."
            )
        } else {
            listOf(
                "1. Open Nagad App or dial *167# on your mobile.",
                "2. Select SEND MONEY (Do NOT choose Merchant Payment).",
                "3. Enter Recipient Number: $targetNumber (Account: $targetName)",
                "4. Enter Amount: ৳${amountBdt.toInt()} BDT",
                "5. Enter Reference: GUDDI",
                "6. Enter your Nagad PIN to confirm.",
                "7. Copy the TrxID and take a screenshot of confirmation."
            )
        }

        steps.forEach { step ->
            Text(
                text = step,
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = GuddiTextSecondary,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
fun PaymentSubmissionForm(
    selectedMethod: PaymentMethodType,
    amountBdt: Double,
    planName: String,
    onSubmit: (planName: String, amountBdt: Double, method: String, trxId: String, screenshotUrl: String) -> Unit
) {
    val context = LocalContext.current
    var trxId by remember { mutableStateOf("") }
    var screenshotUri by remember { mutableStateOf<Uri?>(null) }
    var screenshotPathOrTag by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            screenshotUri = uri
            screenshotPathOrTag = uri.toString()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "SUBMIT PAYMENT DETAILS FOR VERIFICATION",
            fontFamily = BebasNeueFontFamily,
            fontSize = 16.sp,
            color = Color.White
        )
        Spacer(Modifier.height(8.dp))

        // Transaction ID Input
        OutlinedTextField(
            value = trxId,
            onValueChange = { input ->
                if (input.length <= 64) {
                    trxId = input.trim().uppercase()
                }
            },
            label = {
                Text(
                    text = "Enter ${selectedMethod.key} Transaction ID (TrxID)",
                    fontFamily = OutfitFontFamily
                )
            },
            placeholder = {
                Text(
                    text = if (selectedMethod == PaymentMethodType.BKASH_PAYMENT) "e.g. 9G74X2KL1P" else "e.g. 71A8B2C3D4",
                    fontFamily = OutfitFontFamily,
                    color = GuddiTextMuted
                )
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GuddiRedPrimary,
                unfocusedBorderColor = GuddiBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bkash_trx_input")
        )

        Spacer(Modifier.height(10.dp))

        // Payment Screenshot Uploader (Required per Phase 21)
        Text(
            text = "PAYMENT CONFIRMATION SCREENSHOT (REQUIRED):",
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = GuddiTextSecondary
        )
        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(GuddiSurface)
                .border(1.dp, if (screenshotUri != null || screenshotPathOrTag.isNotBlank()) GuddiGreen else GuddiBorder, RoundedCornerShape(10.dp))
                .clickable {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (screenshotUri != null) {
                AsyncImage(
                    model = screenshotUri,
                    contentDescription = "Selected screenshot preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Upload screenshot",
                        tint = GuddiTextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (screenshotUri != null || screenshotPathOrTag.isNotBlank()) {
                        "Screenshot Attached Successfully"
                    } else {
                        "Attach Payment Confirmation Screenshot"
                    },
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = if (screenshotUri != null || screenshotPathOrTag.isNotBlank()) GuddiGreen else Color.White
                )
                Text(
                    text = if (screenshotUri != null || screenshotPathOrTag.isNotBlank()) {
                        "Tap to change receipt image"
                    } else {
                        "Select receipt image from photo picker"
                    },
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }

            if (screenshotUri != null || screenshotPathOrTag.isNotBlank()) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Screenshot ready",
                    tint = GuddiGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Quick fallback helper button if photo picker is skipped on emulator
        if (screenshotUri == null && screenshotPathOrTag.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "Or attach test receipt proof",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiGold,
                    modifier = Modifier
                        .clickable {
                            screenshotPathOrTag = "receipt_verified_${System.currentTimeMillis()}"
                        }
                        .padding(4.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Security / Admin Verification Notice
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = GuddiTextMuted,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Manual Admin Review Required • Premium activates only after approval.",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
        }

        val hasValidTrx = trxId.length >= 4
        val hasScreenshot = screenshotUri != null || screenshotPathOrTag.isNotBlank()
        val canSubmit = hasValidTrx && hasScreenshot

        Button(
            onClick = {
                val finalScreenshot = screenshotPathOrTag.ifBlank { "receipt_${System.currentTimeMillis()}" }
                onSubmit(
                    planName,
                    amountBdt,
                    selectedMethod.title,
                    trxId,
                    finalScreenshot
                )
            },
            enabled = canSubmit,
            colors = ButtonDefaults.buttonColors(
                containerColor = GuddiRedPrimary,
                disabledContainerColor = GuddiSurfaceVariant
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("submit_bkash_payment_btn")
        ) {
            Text(
                text = "SUBMIT ${selectedMethod.title.uppercase()} REQUEST",
                fontFamily = BebasNeueFontFamily,
                fontSize = 16.sp,
                color = if (canSubmit) Color.White else GuddiTextMuted
            )
        }
    }
}

@Composable
fun FullPaymentSectionContent(
    isAdFree: Boolean,
    paymentSettings: PaymentSettingsConfig,
    onDismiss: () -> Unit,
    onSubscribeConfirmed: () -> Unit,
    onSubmitManualPayment: (planName: String, amountBdt: Double, method: String, transactionId: String, screenshotUrl: String) -> Unit
) {
    var showPaymentForm by remember { mutableStateOf(false) }
    var selectedMethod by remember { mutableStateOf(PaymentMethodType.BKASH_PAYMENT) }
    val selectedPlan = "Monthly Ad-Free Pass (৳99)" to 99.0
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "GUDDI AD-FREE PASS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 26.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
                Text(
                    text = "All movies & series are free to watch • Pass removes ads only",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiRedPrimary
                )
            }

            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = GuddiTextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val perks = listOf(
            "Zero pre-roll or mid-stream advertisements",
            "Every movie, drama, and web series unlocked for all users",
            "Full 4K UHD streaming & offline downloads included",
            "Instant ad removal once verified"
        )

        perks.forEach { perk ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Included",
                    tint = GuddiRedPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = perk,
                    fontFamily = OutfitFontFamily,
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (showPaymentForm) {
            Text(
                text = "SELECT PAYMENT METHOD",
                fontFamily = BebasNeueFontFamily,
                fontSize = 16.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))

            // bKash Payment (Merchant) Card
            PaymentMethodCard(
                method = PaymentMethodType.BKASH_PAYMENT,
                isSelected = selectedMethod == PaymentMethodType.BKASH_PAYMENT,
                onSelect = { selectedMethod = PaymentMethodType.BKASH_PAYMENT }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Nagad Send Money Card
            PaymentMethodCard(
                method = PaymentMethodType.NAGAD_SEND_MONEY,
                isSelected = selectedMethod == PaymentMethodType.NAGAD_SEND_MONEY,
                onSelect = { selectedMethod = PaymentMethodType.NAGAD_SEND_MONEY }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Display Dedicated Instructions (Never interchange instructions)
            PaymentInstructionSection(
                method = selectedMethod,
                settings = paymentSettings,
                amountBdt = selectedPlan.second
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Transaction ID and Screenshot Form
            PaymentSubmissionForm(
                selectedMethod = selectedMethod,
                amountBdt = selectedPlan.second,
                planName = selectedPlan.first,
                onSubmit = onSubmitManualPayment
            )
        } else {
            Button(
                onClick = if (isAdFree) onDismiss else onSubscribeConfirmed,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(GuddiRedGradient)
                    .testTag("confirm_subscribe_btn")
            ) {
                Text(
                    text = if (isAdFree) "AD-FREE PASS ALREADY ACTIVE" else "ACTIVATE AD-FREE TRIAL",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 17.sp,
                    letterSpacing = 1.sp,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = { showPaymentForm = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GuddiRedPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_bkash_payment_form_btn")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OfficialBkashLogo(width = 38, height = 24)
                    Spacer(Modifier.width(6.dp))
                    OfficialNagadLogo(width = 38, height = 24)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "PAY WITH BKASH / NAGAD FOR PASS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}
