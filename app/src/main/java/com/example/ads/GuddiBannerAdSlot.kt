package com.example.ads

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.Gravity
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
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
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
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.ads.banner.BannerListener
import java.util.Locale

/**
 * GUDDI Phase 10 Multi-Network Ad Placement Slot.
 * - Supports Start.io, Advertica, and Adsterra with format-aware routing per placement.
 * - Reports genuine REQUESTED / LOADED / IMPRESSION / CLICK / REDIRECT / FAILED / FALLBACK traffic events.
 * - Single-step safe fallback on failure or timeout without blocking UI.
 */
@Composable
fun GuddiBannerAdSlot(
    placement: AdPlacement,
    adSettings: AdSettingsConfig,
    eligibility: AdEligibilityState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    if (!eligibility.shouldShowAds || !adSettings.isPlacementEnabled(placement)) {
        return
    }

    val format = adSettings.placementFormat(placement)
    val providerSequence = remember(
        placement.key,
        adSettings.activeProvider,
        adSettings.startIoEnabled,
        adSettings.adverticaEnabled,
        adSettings.adsterraEnabled,
        adSettings.fallbackEnabled,
        adSettings.forceSuppressAllAds,
        adSettings.placementProvider(placement),
        format
    ) {
        AdProviderSelector.resolvePlacementSequence(placement, adSettings, eligibility)
    }

    if (providerSequence.isEmpty()) {
        return
    }

    var attemptIndex by remember(
        placement.key,
        providerSequence,
        adSettings.testModeEnabled,
        adSettings.startIoAppId,
        adSettings.adsterraSmartlinkUrl,
        adSettings.adverticaBannerHtml,
        adSettings.adverticaSmartlinkUrl,
        adSettings.adverticaDirectSmartlinkUrl
    ) {
        mutableIntStateOf(0)
    }

    // If primary and fallback (if any) both failed or are invalid, collapse cleanly without blocking UI
    val currentProvider = providerSequence.getOrNull(attemptIndex) ?: return

    val onProviderFailure: (AdProvider, String) -> Unit = { failedProvider, reason ->
        val hasFallback = attemptIndex + 1 < providerSequence.size
        AdController.trackTrafficEvent(
            context = context,
            provider = failedProvider.name,
            placement = placement.name,
            format = format.name,
            eventType = if (hasFallback) AdTrafficEventType.FALLBACK else AdTrafficEventType.FAILED,
            isTestMode = adSettings.testModeEnabled,
            message = reason
        )
        AdController.recordDiagnostic(
            context = context,
            provider = failedProvider.name,
            placement = "${placement.key}_${format.name.lowercase(Locale.US)}",
            status = if (hasFallback) "FALLBACK" else "FAILED",
            message = reason
        )
        attemptIndex++
    }

    when (format) {
        AdFormat.BANNER_320X50 -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("ad_banner_slot_${placement.key}"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "SPONSORED •",
                        fontFamily = OutfitFontFamily,
                        fontSize = 9.sp,
                        color = GuddiTextMuted
                    )
                    OfficialAdNetworkLogo(
                        provider = currentProvider,
                        width = 48,
                        height = 18
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .width(AdController.BANNER_WIDTH_DP.dp)
                        .height(AdController.BANNER_HEIGHT_DP.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(GuddiSurface)
                        .border(0.5.dp, GuddiBorder, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when (currentProvider) {
                        AdProvider.START_IO -> {
                            StartIoBannerView(
                                placement = placement,
                                testModeEnabled = adSettings.testModeEnabled,
                                appId = adSettings.startIoAppId,
                                onLoaded = {
                                    AdController.recordDiagnostic(
                                        context = context,
                                        provider = "START_IO",
                                        placement = placement.key,
                                        status = "LOADED",
                                        message = "320x50 Start.io banner received",
                                        persistToFirestore = false
                                    )
                                },
                                onFailed = { reason ->
                                    onProviderFailure(AdProvider.START_IO, reason)
                                }
                            )
                        }
                        AdProvider.ADVERTICA -> {
                            AdverticaBannerWebView(
                                placement = placement,
                                bannerHtml = adSettings.adverticaBannerHtml,
                                testModeEnabled = adSettings.testModeEnabled,
                                onLoaded = { msg ->
                                    AdController.recordDiagnostic(
                                        context = context,
                                        provider = "ADVERTICA",
                                        placement = placement.key,
                                        status = "LOADED",
                                        message = msg,
                                        persistToFirestore = false
                                    )
                                },
                                onFailed = { reason ->
                                    onProviderFailure(AdProvider.ADVERTICA, reason)
                                }
                            )
                        }
                        AdProvider.ADSTERRA, AdProvider.NONE -> {
                            LaunchedEffect(placement.key, currentProvider, attemptIndex) {
                                onProviderFailure(
                                    currentProvider,
                                    "Provider ${currentProvider.displayName} does not serve 320x50 banner in ${placement.key}"
                                )
                            }
                        }
                    }
                }
            }
        }

        AdFormat.SMARTLINK,
        AdFormat.DIRECT_SMARTLINK,
        AdFormat.POPUP,
        AdFormat.REDIRECT -> {
            val resolvedUrl = remember(currentProvider, format, adSettings) {
                AdController.resolveSmartlinkUrl(currentProvider, format, adSettings)
            }

            if (resolvedUrl == null) {
                LaunchedEffect(placement.key, currentProvider, format, attemptIndex) {
                    val missingDetail = if (currentProvider == AdProvider.ADSTERRA) {
                        "Adsterra Smartlink_2 (ID: ${adSettings.adsterraSmartlinkId.ifBlank { AdController.ADSTERRA_SMARTLINK_2_ID }}) HTTPS URL not configured"
                    } else {
                        "${currentProvider.displayName} ${format.label} URL unavailable for ${placement.key}"
                    }
                    onProviderFailure(currentProvider, missingDetail)
                }
                return
            }

            LaunchedEffect(placement.key, currentProvider, format, resolvedUrl) {
                AdController.trackTrafficEvent(
                    context = context,
                    provider = currentProvider.name,
                    placement = placement.name,
                    format = format.name,
                    eventType = AdTrafficEventType.IMPRESSION,
                    isTestMode = adSettings.testModeEnabled,
                    message = "${currentProvider.displayName} ${format.label} card displayed",
                    targetUrl = resolvedUrl
                )
                AdController.recordDiagnostic(
                    context = context,
                    provider = currentProvider.name,
                    placement = "${placement.key}_${format.name.lowercase(Locale.US)}",
                    status = "LOADED",
                    message = "${currentProvider.displayName} ${format.label} slot ready",
                    persistToFirestore = false
                )
            }

            SmartlinkInlineAdCard(
                placement = placement,
                provider = currentProvider,
                format = format,
                adSettings = adSettings,
                modifier = modifier,
                onClick = {
                    AdController.openSafeSmartlink(
                        context = context,
                        provider = currentProvider,
                        placement = placement,
                        format = format,
                        config = adSettings
                    ).onFailure { err ->
                        onProviderFailure(currentProvider, err.localizedMessage ?: "Failed opening smartlink")
                    }
                }
            )
        }
    }
}

@Composable
private fun SmartlinkInlineAdCard(
    placement: AdPlacement,
    provider: AdProvider,
    format: AdFormat,
    adSettings: AdSettingsConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeTitle = when (provider) {
        AdProvider.ADVERTICA -> "ADVERTICA • ${format.label.uppercase(Locale.US)}"
        AdProvider.ADSTERRA -> "ADSTERRA • SMARTLINK #${adSettings.adsterraSmartlinkId.ifBlank { AdController.ADSTERRA_SMARTLINK_2_ID }}"
        AdProvider.START_IO -> "START.IO • SPONSORED"
        AdProvider.NONE -> "SPONSORED"
    }
    val headline = when {
        format == AdFormat.DIRECT_SMARTLINK -> "Direct Partner Offer • Tap to Explore"
        provider == AdProvider.ADSTERRA -> "Adsterra Featured Partner • Open Offer"
        else -> "Sponsored Partner Link • Tap to Visit"
    }
    val subtitle = when (placement) {
        AdPlacement.DETAIL_BANNER -> "Supports free streaming on GUDDI • All movies & series unlocked"
        AdPlacement.DOWNLOADS_AUDIO_SLOT -> "Sponsored offer • Offline downloads remain uninterrupted"
        else -> "Verified external HTTPS partner link • Safe browser open"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("ad_smartlink_slot_${placement.key}"),
        color = GuddiSurface,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                OfficialAdNetworkLogo(
                    provider = provider,
                    width = 62,
                    height = 36
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = badgeTitle,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp,
                        color = GuddiRedPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headline,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontFamily = OutfitFontFamily,
                        fontSize = 10.sp,
                        color = GuddiTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = GuddiRedPrimary
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OPEN",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open sponsored link",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StartIoBannerView(
    placement: AdPlacement,
    testModeEnabled: Boolean,
    appId: String,
    onLoaded: () -> Unit,
    onFailed: (String) -> Unit
) {
    val context = LocalContext.current
    val initialized = remember(testModeEnabled, appId) {
        AdController.ensureStartIoInitialized(context, testModeEnabled, appId)
    }

    if (!initialized) {
        LaunchedEffect(placement.key, appId) {
            onFailed("Start.io SDK failed initialization (App ID: ${appId.ifBlank { AdController.START_IO_APP_ID }})")
        }
        return
    }

    var bannerInstance by remember { mutableStateOf<Banner?>(null) }
    var settled by remember(placement.key, testModeEnabled, appId) { mutableStateOf(false) }
    var isDisposed by remember(placement.key, testModeEnabled, appId) { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    DisposableEffect(placement.key, testModeEnabled, appId) {
        val timeoutRunnable = Runnable {
            if (!settled && !isDisposed) {
                settled = true
                AdController.trackTrafficEvent(
                    context = context,
                    provider = AdProvider.START_IO.name,
                    placement = placement.name,
                    format = AdFormat.BANNER_320X50.name,
                    eventType = AdTrafficEventType.FAILED,
                    isTestMode = testModeEnabled,
                    message = "Start.io 320x50 banner timed out after 12s"
                )
                onFailed("Start.io 320x50 banner timed out after 12s (${placement.key})")
            }
        }
        mainHandler.postDelayed(timeoutRunnable, 12_000L)
        onDispose {
            isDisposed = true
            mainHandler.removeCallbacksAndMessages(null)
            runCatching {
                bannerInstance?.let { banner ->
                    banner.hideBanner()
                    (banner.parent as? ViewGroup)?.removeView(banner)
                }
            }
            bannerInstance = null
        }
    }

    AndroidView(
        factory = { ctx ->
            val density = ctx.resources.displayMetrics.density
            val widthPx = (AdController.BANNER_WIDTH_DP * density).toInt().coerceAtLeast(1)
            val heightPx = (AdController.BANNER_HEIGHT_DP * density).toInt().coerceAtLeast(1)

            val container = FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(widthPx, heightPx)
                minimumWidth = widthPx
                minimumHeight = heightPx
            }

            AdController.trackTrafficEvent(
                context = ctx,
                provider = AdProvider.START_IO.name,
                placement = placement.name,
                format = AdFormat.BANNER_320X50.name,
                eventType = AdTrafficEventType.REQUESTED,
                isTestMode = testModeEnabled,
                message = "Requesting Start.io 320x50 banner (${placement.key})"
            )

            lateinit var bannerRef: Banner
            val listener = object : BannerListener {
                override fun onReceiveAd(view: View) {
                    mainHandler.post {
                        if (isDisposed) return@post
                        bannerRef.post {
                            if (!isDisposed && bannerRef.isAttachedToWindow && bannerRef.width > 0 && bannerRef.height > 0) {
                                runCatching { bannerRef.showBanner() }
                            }
                        }
                        if (!settled) {
                            settled = true
                            AdController.trackTrafficEvent(
                                context = ctx,
                                provider = AdProvider.START_IO.name,
                                placement = placement.name,
                                format = AdFormat.BANNER_320X50.name,
                                eventType = AdTrafficEventType.LOADED,
                                isTestMode = testModeEnabled,
                                message = "Start.io 320x50 banner loaded"
                            )
                            onLoaded()
                        }
                    }
                }

                override fun onFailedToReceiveAd(view: View) {
                    mainHandler.post {
                        if (isDisposed) return@post
                        if (!settled) {
                            settled = true
                            val msg = "Start.io onFailedToReceiveAd (${placement.key})"
                            AdController.trackTrafficEvent(
                                context = ctx,
                                provider = AdProvider.START_IO.name,
                                placement = placement.name,
                                format = AdFormat.BANNER_320X50.name,
                                eventType = AdTrafficEventType.FAILED,
                                isTestMode = testModeEnabled,
                                message = msg
                            )
                            onFailed(msg)
                        }
                    }
                }

                override fun onImpression(view: View) {
                    AdController.trackTrafficEvent(
                        context = ctx,
                        provider = AdProvider.START_IO.name,
                        placement = placement.name,
                        format = AdFormat.BANNER_320X50.name,
                        eventType = AdTrafficEventType.IMPRESSION,
                        isTestMode = testModeEnabled,
                        message = "Start.io 320x50 impression recorded"
                    )
                }

                override fun onClick(view: View) {
                    AdController.trackTrafficEvent(
                        context = ctx,
                        provider = AdProvider.START_IO.name,
                        placement = placement.name,
                        format = AdFormat.BANNER_320X50.name,
                        eventType = AdTrafficEventType.CLICK,
                        isTestMode = testModeEnabled,
                        message = "Start.io 320x50 banner clicked"
                    )
                }
            }
            bannerRef = Banner(ctx, listener).apply {
                minimumWidth = widthPx
                minimumHeight = heightPx
            }
            bannerInstance = bannerRef
            container.addView(
                bannerRef,
                FrameLayout.LayoutParams(widthPx, heightPx, Gravity.CENTER)
            )
            // Defer loadAd until the container is attached and laid out with valid 320x50 dimensions
            // so StartAppSDK does not drop impressions with VIEW_INVALID_SIZE.
            container.post {
                if (isDisposed || !container.isAttachedToWindow) return@post
                val measuredW = container.width.takeIf { it > 0 } ?: widthPx
                val measuredH = container.height.takeIf { it > 0 } ?: heightPx
                if (measuredW <= 0 || measuredH <= 0) return@post
                runCatching {
                    bannerRef.loadAd(AdController.BANNER_WIDTH_DP, AdController.BANNER_HEIGHT_DP)
                }.onFailure { e ->
                    if (!settled && !isDisposed) {
                        settled = true
                        onFailed("Start.io loadAd error: ${e.localizedMessage ?: "unknown"}")
                    }
                }
            }
            container
        },
        onRelease = { container ->
            isDisposed = true
            runCatching {
                bannerInstance?.let { banner ->
                    banner.hideBanner()
                    (banner.parent as? ViewGroup)?.removeView(banner)
                }
                container.removeAllViews()
            }
            bannerInstance = null
        },
        modifier = Modifier
            .width(AdController.BANNER_WIDTH_DP.dp)
            .height(AdController.BANNER_HEIGHT_DP.dp)
            .testTag("startio_banner_${placement.key}")
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AdverticaBannerWebView(
    placement: AdPlacement,
    bannerHtml: String,
    testModeEnabled: Boolean,
    onLoaded: (String) -> Unit,
    onFailed: (String) -> Unit
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val popupWebViews = remember { mutableListOf<WebView>() }
    var reportedTerminalState by remember(placement.key, bannerHtml) { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    DisposableEffect(placement.key, bannerHtml) {
        AdController.trackTrafficEvent(
            context = context,
            provider = AdProvider.ADVERTICA.name,
            placement = placement.name,
            format = AdFormat.BANNER_320X50.name,
            eventType = AdTrafficEventType.REQUESTED,
            isTestMode = testModeEnabled,
            message = "Requesting Advertica 320x50 banner (${placement.key})"
        )

        val timeoutRunnable = Runnable {
            if (!reportedTerminalState) {
                reportedTerminalState = true
                AdController.trackTrafficEvent(
                    context = context,
                    provider = AdProvider.ADVERTICA.name,
                    placement = placement.name,
                    format = AdFormat.BANNER_320X50.name,
                    eventType = AdTrafficEventType.FAILED,
                    isTestMode = testModeEnabled,
                    message = "Advertica 320x50 creative did not render within 12s"
                )
                onFailed("Advertica 320x50 banner load timed out (bonepa.com)")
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

    AndroidView(
        factory = { ctx ->
            val density = ctx.resources.displayMetrics.density
            val widthPx = (AdController.BANNER_WIDTH_DP * density).toInt()
            val heightPx = (AdController.BANNER_HEIGHT_DP * density).toInt()

            runCatching {
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(widthPx, heightPx)
                    setBackgroundColor(android.graphics.Color.parseColor("#020203"))
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false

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
                    useWideViewPort = false
                    loadWithOverviewMode = false
                    cacheMode = WebSettings.LOAD_DEFAULT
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
                                        placement = placement.name,
                                        format = AdFormat.BANNER_320X50.name,
                                        eventType = AdTrafficEventType.LOADED,
                                        isTestMode = testModeEnabled,
                                        message = msg
                                    )
                                    AdController.trackTrafficEvent(
                                        context = context,
                                        provider = AdProvider.ADVERTICA.name,
                                        placement = placement.name,
                                        format = AdFormat.BANNER_320X50.name,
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
                                        placement = placement.name,
                                        format = AdFormat.BANNER_320X50.name,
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
                                onFailed("Advertica JS console error: $text")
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
                        if (!isUserGesture) return false
                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                        val tempWebView = runCatching { WebView(ctx) }.getOrNull() ?: return false
                        popupWebViews.add(tempWebView)
                        tempWebView.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                v: WebView?,
                                req: WebResourceRequest?
                            ): Boolean {
                                val target = req?.url?.toString().orEmpty()
                                if (AdController.isSafeHttpsAdUrl(target)) {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                        AdController.trackTrafficEvent(
                                            context = context,
                                            provider = AdProvider.ADVERTICA.name,
                                            placement = placement.name,
                                            format = AdFormat.BANNER_320X50.name,
                                            eventType = AdTrafficEventType.CLICK,
                                            isTestMode = testModeEnabled,
                                            message = "Advertica 320x50 popup window opened",
                                            targetUrl = target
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
                        transport.webView = tempWebView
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
                        if (!request.hasGesture()) {
                            return true
                        }

                        runCatching {
                            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url.toString()))
                            browserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(browserIntent)
                            AdController.trackTrafficEvent(
                                context = context,
                                provider = AdProvider.ADVERTICA.name,
                                placement = placement.name,
                                format = AdFormat.BANNER_320X50.name,
                                eventType = AdTrafficEventType.CLICK,
                                isTestMode = testModeEnabled,
                                message = "Advertica 320x50 banner clicked",
                                targetUrl = url.toString()
                            )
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
                                val reason = "Advertica WebView error (${error?.errorCode}): ${error?.description}"
                                AdController.trackTrafficEvent(
                                    context = context,
                                    provider = AdProvider.ADVERTICA.name,
                                    placement = placement.name,
                                    format = AdFormat.BANNER_320X50.name,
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
                                val reason = "Advertica HTTP ${errorResponse?.statusCode} on $reqUrl"
                                AdController.trackTrafficEvent(
                                    context = context,
                                    provider = AdProvider.ADVERTICA.name,
                                    placement = placement.name,
                                    format = AdFormat.BANNER_320X50.name,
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
                                onFailed("Advertica WebView renderer exited unexpectedly")
                            }
                        }
                        return true
                    }
                }

                loadDataWithBaseURL(
                    AdController.ADVERTICA_BASE_URL,
                    AdController.buildAdverticaBannerHtmlDocument(bannerHtml),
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
                View(ctx).apply { layoutParams = ViewGroup.LayoutParams(widthPx, heightPx) }
            }
        },
        modifier = Modifier
            .width(AdController.BANNER_WIDTH_DP.dp)
            .height(AdController.BANNER_HEIGHT_DP.dp)
            .testTag("advertica_banner_${placement.key}")
    )
}
