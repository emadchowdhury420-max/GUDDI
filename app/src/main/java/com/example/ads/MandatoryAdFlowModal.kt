package com.example.ads

import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.admin.AdNetworkConfig
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay

enum class MandatoryAdFlowPurpose(val title: String, val actionVerb: String) {
    VIDEO_PLAYBACK("PRE-PLAYBACK SPONSOR", "Play Video"),
    DOWNLOAD("DOWNLOAD SPONSOR", "Start Download")
}

/**
 * Enforces:
 * - Mandatory 2 ads before every Movie/Episode playback request (no daily unlock)
 * - Configurable 0..5 ads before downloads (independent of video playback)
 * Zero hardcoded ad codes or smartlinks; renders only Owner-configured entries.
 * Never marks unconfigured or failed ads as completed.
 */
@Composable
fun MandatoryAdFlowModal(
    purpose: MandatoryAdFlowPurpose,
    requiredAdCount: Int,
    contentTitle: String,
    activeNetworks: List<AdNetworkConfig>,
    onAdImpression: (networkName: String) -> Unit,
    onAdClick: (networkName: String) -> Unit,
    onAdCompleted: (step: Int, networkName: String) -> Unit,
    onAllAdsCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val totalAds = if (purpose == MandatoryAdFlowPurpose.VIDEO_PLAYBACK) 2 else requiredAdCount.coerceIn(0, 5)

    // If download ad count is 0, unlock immediately without modal flicker.
    LaunchedEffect(totalAds, purpose) {
        if (totalAds <= 0) {
            onAllAdsCompleted()
        }
    }
    if (totalAds <= 0) return

    var currentStep by remember { mutableIntStateOf(1) }
    var candidateOffset by remember { mutableIntStateOf(0) }
    var retryTick by remember { mutableIntStateOf(0) }
    var waitSecondsLeft by remember { mutableIntStateOf(3) }
    var smartlinkOpenedForStep by remember { mutableStateOf(false) }
    var adLoadedForStep by remember { mutableStateOf(false) }
    var adLoadFailedForStep by remember { mutableStateOf(false) }
    var adErrorText by remember { mutableStateOf("") }
    var impressionLoggedForKey by remember { mutableStateOf("") }

    val activeCandidate: AdNetworkConfig? = remember(activeNetworks, currentStep, candidateOffset) {
        if (activeNetworks.isEmpty()) null
        else activeNetworks[(currentStep - 1 + candidateOffset) % activeNetworks.size]
    }
    val hasAdCode = activeCandidate != null && activeCandidate.adCode.isNotBlank()
    val hasValidSmartlink = remember(activeCandidate?.smartlinkUrl) {
        val raw = activeCandidate?.smartlinkUrl?.trim().orEmpty()
        raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true)
    }
    val isUnconfigured = activeCandidate == null || (!hasAdCode && !hasValidSmartlink)
    val stepKey = "${currentStep}_${candidateOffset}_${retryTick}_${activeCandidate?.networkId.orEmpty()}"

    LaunchedEffect(stepKey) {
        smartlinkOpenedForStep = false
        adLoadedForStep = false
        adLoadFailedForStep = false
        adErrorText = ""
        waitSecondsLeft = 3

        if (hasValidSmartlink && !hasAdCode && activeCandidate != null) {
            // Smartlink card rendered immediately; log impression once per step view
            if (impressionLoggedForKey != stepKey) {
                impressionLoggedForKey = stepKey
                onAdImpression(activeCandidate.name)
            }
        }
    }

    // Start countdown only after a real ad payload loaded (WebView finished or Smartlink opened)
    LaunchedEffect(stepKey, adLoadedForStep, smartlinkOpenedForStep, adLoadFailedForStep) {
        if (isUnconfigured || adLoadFailedForStep) return@LaunchedEffect
        val readyToCount = (hasAdCode && adLoadedForStep) || (!hasAdCode && hasValidSmartlink && smartlinkOpenedForStep)
        if (!readyToCount) return@LaunchedEffect
        waitSecondsLeft = 3
        while (waitSecondsLeft > 0) {
            delay(1000L)
            waitSecondsLeft--
        }
    }

    val canContinue = !isUnconfigured &&
        !adLoadFailedForStep &&
        waitSecondsLeft == 0 &&
        ((hasAdCode && adLoadedForStep) || (!hasAdCode && hasValidSmartlink && smartlinkOpenedForStep))

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false, usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = GuddiSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .border(1.dp, GuddiBorder, RoundedCornerShape(16.dp))
                .testTag("mandatory_ad_flow_modal")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = GuddiRedPrimary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${purpose.title} • AD $currentStep OF $totalAds",
                                fontFamily = BebasNeueFontFamily,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = contentTitle,
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = GuddiTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color.White)
                    }
                }

                LinearProgressIndicator(
                    progress = { (currentStep - 1 + (if (canContinue) 1f else 0.25f)) / totalAds.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = GuddiRedPrimary,
                    trackColor = GuddiSurfaceVariant
                )

                // Ad Display Area (strictly Owner-configured code or valid http(s) smartlink only)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0A0A))
                        .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isUnconfigured -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(Icons.Default.Block, contentDescription = null, tint = GuddiRedPrimary)
                                Text(
                                    text = "BLOCKED — NO ACTIVE AD NETWORK",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 18.sp,
                                    color = GuddiRedPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "No enabled Android ad code or valid https:// smartlink is configured in Admin > Advertisement Management. Unconfigured slots cannot be marked as completed.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        adLoadFailedForStep -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(Icons.Default.Block, contentDescription = null, tint = GuddiRedPrimary)
                                Text(
                                    text = "AD FAILED TO LOAD",
                                    fontFamily = BebasNeueFontFamily,
                                    fontSize = 18.sp,
                                    color = GuddiRedPrimary
                                )
                                Text(
                                    text = adErrorText.ifBlank { "Network or provider error while loading ad slot." },
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(onClick = { retryTick++ }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                                    Spacer(Modifier.width(6.dp))
                                    Text("RETRY AD", fontFamily = BebasNeueFontFamily, color = Color.White)
                                }
                            }
                        }

                        hasAdCode && activeCandidate != null -> {
                            key(stepKey) {
                                Box(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                                    AndroidView(
                                        factory = { ctx ->
                                            WebView(ctx).apply {
                                                settings.javaScriptEnabled = true
                                                settings.domStorageEnabled = true
                                                settings.allowFileAccess = false
                                                settings.allowContentAccess = false
                                                webViewClient = object : WebViewClient() {
                                                    override fun onPageFinished(view: WebView?, url: String?) {
                                                        if (!adLoadFailedForStep) {
                                                            adLoadedForStep = true
                                                            if (impressionLoggedForKey != stepKey) {
                                                                impressionLoggedForKey = stepKey
                                                                onAdImpression(activeCandidate.name)
                                                            }
                                                        }
                                                    }

                                                    override fun onReceivedError(
                                                        view: WebView?,
                                                        request: WebResourceRequest?,
                                                        error: WebResourceError?
                                                    ) {
                                                        if (request?.isForMainFrame == true) {
                                                            adLoadFailedForStep = true
                                                            adLoadedForStep = false
                                                            adErrorText = error?.description?.toString().orEmpty()
                                                        }
                                                    }

                                                    override fun onReceivedHttpError(
                                                        view: WebView?,
                                                        request: WebResourceRequest?,
                                                        errorResponse: WebResourceResponse?
                                                    ) {
                                                        if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 200) >= 400) {
                                                            adLoadFailedForStep = true
                                                            adLoadedForStep = false
                                                            adErrorText = "HTTP ${errorResponse?.statusCode}"
                                                        }
                                                    }
                                                }
                                                loadDataWithBaseURL(
                                                    "https://guddi.local/",
                                                    "<html><body style='margin:0;padding:8px;background:#0A0A0A;color:#fff;display:flex;align-items:center;justify-content:center;'>${activeCandidate.adCode}</body></html>",
                                                    "text/html",
                                                    "UTF-8",
                                                    null
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(220.dp)
                                    )
                                    if (!adLoadedForStep && !adLoadFailedForStep) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(220.dp)
                                                .background(Color(0xAA0A0A0A)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = GuddiRedPrimary)
                                        }
                                    }
                                }
                            }
                        }

                        hasValidSmartlink && activeCandidate != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = activeCandidate.name,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "Open the Owner-configured sponsor ad to proceed. Note: Provider callback API is required for cryptographic completion verification.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = {
                                        runCatching {
                                            val uri = Uri.parse(activeCandidate.smartlinkUrl.trim())
                                            if (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                                onAdClick(activeCandidate.name)
                                                smartlinkOpenedForStep = true
                                            } else {
                                                adLoadFailedForStep = true
                                                adErrorText = "Invalid smartlink URL scheme."
                                            }
                                        }.onFailure {
                                            adLoadFailedForStep = true
                                            adErrorText = it.localizedMessage ?: "Unable to open sponsor link."
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("mandatory_ad_open_sponsor_btn")
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (smartlinkOpenedForStep) "SPONSOR OPENED" else "OPEN SPONSOR AD", fontFamily = BebasNeueFontFamily)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeNetworks.size > 1) {
                        OutlinedButton(
                            onClick = { candidateOffset++ },
                            modifier = Modifier.weight(0.45f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("FALLBACK", fontFamily = BebasNeueFontFamily, color = Color.White)
                        }
                    }
                    Button(
                        onClick = {
                            if (canContinue && activeCandidate != null) {
                                onAdCompleted(currentStep, activeCandidate.name)
                                if (currentStep < totalAds) {
                                    currentStep++
                                    candidateOffset = 0
                                    retryTick = 0
                                } else {
                                    onAllAdsCompleted()
                                }
                            }
                        },
                        enabled = canContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mandatory_ad_continue_btn")
                    ) {
                        val label = when {
                            isUnconfigured -> "AD NOT CONFIGURED"
                            adLoadFailedForStep -> "AD FAILED — RETRY"
                            hasAdCode && !adLoadedForStep -> "LOADING AD..."
                            !hasAdCode && hasValidSmartlink && !smartlinkOpenedForStep -> "OPEN AD FIRST"
                            waitSecondsLeft > 0 -> "PLEASE WAIT (${waitSecondsLeft}s)"
                            currentStep < totalAds -> "NEXT AD (${currentStep + 1}/$totalAds)"
                            else -> "CONTINUE TO ${purpose.actionVerb.uppercase()}"
                        }
                        Text(label, fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
