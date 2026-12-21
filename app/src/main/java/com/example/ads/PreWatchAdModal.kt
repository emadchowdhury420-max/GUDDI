package com.example.ads

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Placement 5: Pre-Watch Free-User Interstitial / Popup / Redirect Gate.
 * - Enforces AdFrequencyCapManager limits & cooldowns before mounting.
 * - Uses HTTPS validation + Chrome Mobile WebView + multi-window/redirect handling + real traffic telemetry.
 * - Always provides a clear 48dp Continue/Close control so playback is never blocked.
 */
@Composable
fun PreWatchInterstitialAdDialog(
    title: String,
    adSettings: AdSettingsConfig,
    eligibility: AdEligibilityState,
    onContinueToVideo: () -> Unit
) {
    val context = LocalContext.current

    val finishedOrCancelled = remember { AtomicBoolean(false) }
    val startIoCancelToken = remember { AtomicBoolean(false) }
    val continueOnce: () -> Unit = {
        if (finishedOrCancelled.compareAndSet(false, true)) {
            startIoCancelToken.set(true)
            onContinueToVideo()
        }
    }

    if (!eligibility.shouldShowAds || adSettings.forceSuppressAllAds || !adSettings.preWatchInterstitialEnabled) {
        LaunchedEffect(Unit) { continueOnce() }
        return
    }

    val format = adSettings.placementFormat(AdPlacement.PRE_WATCH_INTERSTITIAL)
    val providerSequence = remember(
        adSettings,
        eligibility,
        format
    ) {
        AdProviderSelector.resolvePlacementSequence(
            placement = AdPlacement.PRE_WATCH_INTERSTITIAL,
            config = adSettings,
            eligibility = eligibility
        )
    }

    if (providerSequence.isEmpty()) {
        LaunchedEffect(Unit) { continueOnce() }
        return
    }

    var attemptIndex by remember(providerSequence) { mutableIntStateOf(0) }
    val currentProvider = providerSequence.getOrNull(attemptIndex)

    if (currentProvider == null) {
        LaunchedEffect(attemptIndex) { continueOnce() }
        return
    }

    val handleProviderFailure: (AdProvider, String) -> Unit = { failedProvider, reason ->
        val hasFallback = attemptIndex + 1 < providerSequence.size
        AdController.trackTrafficEvent(
            context = context,
            provider = failedProvider.name,
            placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
            format = format.name,
            eventType = if (hasFallback) AdTrafficEventType.FALLBACK else AdTrafficEventType.FAILED,
            isTestMode = adSettings.testModeEnabled,
            message = reason
        )
        AdController.recordDiagnostic(
            context = context,
            provider = failedProvider.name,
            placement = "${AdPlacement.PRE_WATCH_INTERSTITIAL.key}_${format.name.lowercase(Locale.US)}",
            status = if (hasFallback) "FALLBACK" else "FAILED",
            message = reason
        )
        attemptIndex++
    }

    BackHandler(enabled = true) {
        continueOnce()
    }

    if (currentProvider == AdProvider.START_IO) {
        var loadingStartIo by remember(attemptIndex) { mutableStateOf(true) }
        DisposableEffect(startIoCancelToken) {
            onDispose {
                startIoCancelToken.set(true)
            }
        }
        LaunchedEffect(attemptIndex) {
            AdController.showStartIoInterstitial(
                context = context,
                placement = AdPlacement.PRE_WATCH_INTERSTITIAL,
                testModeEnabled = adSettings.testModeEnabled,
                appId = adSettings.startIoAppId,
                cancelled = startIoCancelToken,
                onComplete = {
                    loadingStartIo = false
                    continueOnce()
                },
                onFailed = { reason ->
                    loadingStartIo = false
                    if (!finishedOrCancelled.get()) {
                        handleProviderFailure(AdProvider.START_IO, reason)
                    }
                }
            )
        }
        if (loadingStartIo) {
            Dialog(
                onDismissRequest = continueOnce,
                properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GuddiSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pre_watch_startio_dialog")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OfficialAdNetworkLogo(provider = AdProvider.START_IO, width = 84, height = 40)
                        Spacer(modifier = Modifier.height(10.dp))
                        CircularProgressIndicator(color = GuddiRedPrimary, modifier = Modifier.size(30.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "PREPARING FREE STREAM...",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Loading Start.io sponsored pre-roll • '$title'",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = continueOnce,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pre_watch_skip_btn")
                        ) {
                            Text("CONTINUE TO VIDEO", fontFamily = BebasNeueFontFamily, color = Color.White)
                        }
                    }
                }
            }
        }
        return
    }

    Dialog(
        onDismissRequest = continueOnce,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = GuddiSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pre_watch_ad_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SPONSORED • ${currentProvider.displayName.uppercase(Locale.US)} ${format.label.uppercase(Locale.US)}",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            color = GuddiRedPrimary
                        )
                        Text(
                            text = title,
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = continueOnce,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pre_watch_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Ad", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when {
                    currentProvider == AdProvider.ADVERTICA && (format == AdFormat.POPUP || format == AdFormat.REDIRECT) -> {
                        val scriptHtml = if (format == AdFormat.REDIRECT) {
                            adSettings.adverticaRedirectScript
                        } else {
                            adSettings.adverticaPopupScript
                        }
                        AdverticaScriptWebView(
                            format = format,
                            scriptHtml = scriptHtml,
                            testModeEnabled = adSettings.testModeEnabled,
                            onLoaded = { msg ->
                                AdController.recordDiagnostic(
                                    context = context,
                                    provider = "ADVERTICA",
                                    placement = "${AdPlacement.PRE_WATCH_INTERSTITIAL.key}_${format.name.lowercase(Locale.US)}",
                                    status = "LOADED",
                                    message = msg,
                                    persistToFirestore = false
                                )
                            },
                            onFailed = { reason ->
                                handleProviderFailure(AdProvider.ADVERTICA, reason)
                            }
                        )
                    }

                    else -> {
                        val smartlinkUrl = remember(currentProvider, format, adSettings) {
                            AdController.resolveSmartlinkUrl(currentProvider, format, adSettings)
                        }
                        if (smartlinkUrl == null) {
                            LaunchedEffect(attemptIndex, currentProvider, format) {
                                val reason = if (currentProvider == AdProvider.ADSTERRA) {
                                    "Adsterra Smartlink_2 (ID: ${adSettings.adsterraSmartlinkId.ifBlank { AdController.ADSTERRA_SMARTLINK_2_ID }}) URL missing"
                                } else {
                                    "${currentProvider.displayName} ${format.label} URL invalid"
                                }
                                handleProviderFailure(currentProvider, reason)
                            }
                        } else {
                            LaunchedEffect(attemptIndex, smartlinkUrl) {
                                AdController.trackTrafficEvent(
                                    context = context,
                                    provider = currentProvider.name,
                                    placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                    format = format.name,
                                    eventType = AdTrafficEventType.IMPRESSION,
                                    isTestMode = adSettings.testModeEnabled,
                                    message = "${currentProvider.displayName} ${format.label} dialog displayed",
                                    targetUrl = smartlinkUrl
                                )
                                AdController.recordDiagnostic(
                                    context = context,
                                    provider = currentProvider.name,
                                    placement = "${AdPlacement.PRE_WATCH_INTERSTITIAL.key}_${format.name.lowercase(Locale.US)}",
                                    status = "LOADED",
                                    message = "${currentProvider.displayName} ${format.label} dialog ready",
                                    persistToFirestore = false
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GuddiSurfaceVariant)
                                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                OfficialAdNetworkLogo(
                                    provider = currentProvider,
                                    width = 92,
                                    height = 44
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (currentProvider == AdProvider.ADSTERRA) {
                                        "Adsterra Partner Offer (Smartlink #${adSettings.adsterraSmartlinkId.ifBlank { AdController.ADSTERRA_SMARTLINK_2_ID }})"
                                    } else {
                                        "${currentProvider.displayName} ${format.label}"
                                    },
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tap Visit Partner to open in your browser or tap Continue to Video immediately.",
                                    fontFamily = OutfitFontFamily,
                                    fontSize = 11.sp,
                                    color = GuddiTextSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        AdController.openSafeSmartlink(
                                            context = context,
                                            provider = currentProvider,
                                            placement = AdPlacement.PRE_WATCH_INTERSTITIAL,
                                            format = format,
                                            config = adSettings
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("pre_watch_visit_partner_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("VISIT PARTNER OFFER", fontFamily = BebasNeueFontFamily, color = Color.White)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = continueOnce,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pre_watch_continue_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CONTINUE TO VIDEO",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        letterSpacing = 1.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AdverticaScriptWebView(
    format: AdFormat,
    scriptHtml: String,
    testModeEnabled: Boolean,
    onLoaded: (String) -> Unit,
    onFailed: (String) -> Unit
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val popupWebViews = remember { mutableListOf<WebView>() }
    var reportedTerminalState by remember(format, scriptHtml) { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val document = remember(format, scriptHtml) {
        if (format == AdFormat.REDIRECT) {
            AdController.buildAdverticaRedirectHtmlDocument(scriptHtml)
        } else {
            AdController.buildAdverticaPopupHtmlDocument(scriptHtml)
        }
    }

    DisposableEffect(format, scriptHtml) {
        AdController.trackTrafficEvent(
            context = context,
            provider = AdProvider.ADVERTICA.name,
            placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
            format = format.name,
            eventType = AdTrafficEventType.REQUESTED,
            isTestMode = testModeEnabled,
            message = "Requesting Advertica ${format.label} script"
        )

        val timeoutRunnable = Runnable {
            if (!reportedTerminalState) {
                reportedTerminalState = true
                AdController.trackTrafficEvent(
                    context = context,
                    provider = AdProvider.ADVERTICA.name,
                    placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                    format = format.name,
                    eventType = AdTrafficEventType.FAILED,
                    isTestMode = testModeEnabled,
                    message = "Advertica ${format.label} script timed out"
                )
                onFailed("Advertica ${format.label} timed out (bonepa.com)")
            }
        }
        mainHandler.postDelayed(timeoutRunnable, 12_000L)

        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            popupWebViews.forEach { child ->
                runCatching {
                    child.stopLoading()
                    (child.parent as? ViewGroup)?.removeView(child)
                    child.removeAllViews()
                    child.destroy()
                }
            }
            popupWebViews.clear()
            runCatching {
                webViewRef?.apply {
                    stopLoading()
                    removeJavascriptInterface("GuddiAdBridge")
                    (parent as? ViewGroup)?.removeView(this)
                    removeAllViews()
                    destroy()
                }
            }
            webViewRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                runCatching {
                    WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#0B0B10"))
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        userAgentString = AdController.CHROME_MOBILE_USER_AGENT
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        setSupportMultipleWindows(true)
                        javaScriptCanOpenWindowsAutomatically = true
                        loadsImagesAutomatically = true
                    }

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onAdRendered(msg: String) {
                                mainHandler.post {
                                    if (!reportedTerminalState) {
                                        reportedTerminalState = true
                                        AdController.trackTrafficEvent(
                                            context = context,
                                            provider = AdProvider.ADVERTICA.name,
                                            placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                            format = format.name,
                                            eventType = AdTrafficEventType.LOADED,
                                            isTestMode = testModeEnabled,
                                            message = msg
                                        )
                                        AdController.trackTrafficEvent(
                                            context = context,
                                            provider = AdProvider.ADVERTICA.name,
                                            placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                            format = format.name,
                                            eventType = AdTrafficEventType.IMPRESSION,
                                            isTestMode = testModeEnabled,
                                            message = msg
                                        )
                                        onLoaded(msg)
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun onAdFailed(reason: String) {
                                mainHandler.post {
                                    if (!reportedTerminalState) {
                                        reportedTerminalState = true
                                        AdController.trackTrafficEvent(
                                            context = context,
                                            provider = AdProvider.ADVERTICA.name,
                                            placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                            format = format.name,
                                            eventType = AdTrafficEventType.FAILED,
                                            isTestMode = testModeEnabled,
                                            message = reason
                                        )
                                        onFailed(reason)
                                    }
                                }
                            }
                        },
                        "GuddiAdBridge"
                    )

                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                val text = consoleMessage.message().orEmpty()
                                if (text.contains("bonepa", ignoreCase = true) && !reportedTerminalState) {
                                    reportedTerminalState = true
                                    onFailed("Advertica ${format.label} console error: $text")
                                }
                            }
                            return super.onConsoleMessage(consoleMessage)
                        }

                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                            val popupWebView = runCatching { WebView(ctx) }.getOrNull() ?: return false
                            popupWebViews.add(popupWebView)
                            popupWebView.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    v: WebView?,
                                    req: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = req?.url?.toString().orEmpty()
                                    if (AdController.isSafeHttpsAdUrl(targetUrl)) {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                            AdController.trackTrafficEvent(
                                                context = context,
                                                provider = AdProvider.ADVERTICA.name,
                                                placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                                format = format.name,
                                                eventType = if (format == AdFormat.REDIRECT) {
                                                    AdTrafficEventType.REDIRECT
                                                } else {
                                                    AdTrafficEventType.CLICK
                                                },
                                                isTestMode = testModeEnabled,
                                                message = "Advertica ${format.label} window opened",
                                                targetUrl = targetUrl
                                            )
                                        }
                                    }
                                    popupWebViews.remove(v)
                                    runCatching {
                                        (v?.parent as? ViewGroup)?.removeView(v)
                                        v?.destroy()
                                    }
                                    return true
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    popupWebViews.remove(view)
                                    runCatching {
                                        (view?.parent as? ViewGroup)?.removeView(view)
                                        view?.destroy()
                                    }
                                    return true
                                }
                            }
                            transport.webView = popupWebView
                            resultMsg.sendToTarget()
                            return true
                        }

                        override fun onCloseWindow(window: WebView?) {
                            if (window != null) {
                                popupWebViews.remove(window)
                                runCatching { window.destroy() }
                            }
                            super.onCloseWindow(window)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url ?: return true
                            val scheme = url.scheme?.lowercase() ?: ""
                            if (scheme != "https") {
                                return true
                            }
                            val targetUrl = url.toString()
                            if (request.hasGesture() || format == AdFormat.REDIRECT) {
                                runCatching {
                                    val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(browserIntent)
                                    AdController.trackTrafficEvent(
                                        context = context,
                                        provider = AdProvider.ADVERTICA.name,
                                        placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                        format = format.name,
                                        eventType = if (format == AdFormat.REDIRECT) {
                                            AdTrafficEventType.REDIRECT
                                        } else {
                                            AdTrafficEventType.CLICK
                                        },
                                        isTestMode = testModeEnabled,
                                        message = "Advertica ${format.label} navigated",
                                        targetUrl = targetUrl
                                    )
                                }
                            }
                            return true
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            val reqUrl = request?.url?.toString() ?: ""
                            if (request?.isForMainFrame == true || reqUrl.contains("bonepa.com")) {
                                if (!reportedTerminalState) {
                                    reportedTerminalState = true
                                    val reason = "Advertica ${format.label} WebView error (${error?.errorCode}): ${error?.description}"
                                    AdController.trackTrafficEvent(
                                        context = context,
                                        provider = AdProvider.ADVERTICA.name,
                                        placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                        format = format.name,
                                        eventType = AdTrafficEventType.FAILED,
                                        isTestMode = testModeEnabled,
                                        message = reason
                                    )
                                    onFailed(reason)
                                }
                            }
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?
                        ) {
                            val reqUrl = request?.url?.toString() ?: ""
                            if (reqUrl.contains("bonepa.com") && (errorResponse?.statusCode ?: 200) >= 400) {
                                if (!reportedTerminalState) {
                                    reportedTerminalState = true
                                    val reason = "Advertica ${format.label} HTTP ${errorResponse?.statusCode}"
                                    AdController.trackTrafficEvent(
                                        context = context,
                                        provider = AdProvider.ADVERTICA.name,
                                        placement = AdPlacement.PRE_WATCH_INTERSTITIAL.name,
                                        format = format.name,
                                        eventType = AdTrafficEventType.FAILED,
                                        isTestMode = testModeEnabled,
                                        message = reason
                                    )
                                    onFailed(reason)
                                }
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            runCatching {
                                (view?.parent as? ViewGroup)?.removeView(view)
                                view?.destroy()
                            }
                            if (view === webViewRef) {
                                webViewRef = null
                            }
                            mainHandler.post {
                                if (!reportedTerminalState) {
                                    reportedTerminalState = true
                                    onFailed("Advertica ${format.label} WebView renderer exited unexpectedly")
                                }
                            }
                            return true
                        }
                    }

                    loadDataWithBaseURL(
                        AdController.ADVERTICA_BASE_URL,
                        document,
                        "text/html",
                        "UTF-8",
                        null
                    )
                    webViewRef = this
                }
                }.getOrElse { err ->
                    mainHandler.post {
                        if (!reportedTerminalState) {
                            reportedTerminalState = true
                            onFailed("WebView unavailable: ${err.localizedMessage ?: "init error"}")
                        }
                    }
                    View(ctx)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .testTag("advertica_prewatch_${format.name.lowercase(Locale.US)}")
        )
    }
}
