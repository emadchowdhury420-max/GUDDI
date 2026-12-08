package com.example.ads

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.data.GuddiFirestoreRepository
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

object AdController {

    private const val TAG = "GuddiAdController"

    const val START_IO_APP_ID = "211277591"
    const val ADSTERRA_SMARTLINK_2_ID = "32678615"
    const val BANNER_WIDTH_DP = 320
    const val BANNER_HEIGHT_DP = 50
    const val ADVERTICA_BASE_URL = "https://bonepa.com/"

    /**
     * Exact unmodified Advertica advertising codes provided for GUDDI Phase 10.
     * No URL, ID, Class, Attribute, or Script may be altered.
     */
    const val ADVERTICA_HTML_TAG =
        """<ins style="width: 320px;height:50px" data-width="320" data-height="50" class="x0b3477aa85" data-domain="//bonepa.com" data-affquery="/ee91fb03aabeeec6fa59/0b3477aa85/?placementName=default"><script src="//bonepa.com/js/responsive.js" async></script></ins>"""

    const val ADVERTICA_SMARTLINK_URL =
        "https://bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI"

    const val ADVERTICA_DIRECT_SMARTLINK_URL =
        "https://bonepa.com/026057eb111e9503375e/6a3c32485a/?placementName=GUDDI"

    const val ADVERTICA_POPUP_SCRIPT =
        """<script type="text/javascript" src="//bonepa.com/642c0c8c884a0bbe76b7/ae95108adc/?placementName=GUDDI"></script>"""

    const val ADVERTICA_REDIRECT_SCRIPT =
        """<script type="text/javascript" src="//bonepa.com/6a471a6a39d591aaa067/ab16e2b40f/?placementName=GUDDI"></script>"""

    private val startIoInitialized = AtomicBoolean(false)
    private val lastDiagnosticSent = ConcurrentHashMap<String, Long>()
    private val diagScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _recentDiagnostics = MutableStateFlow<List<AdDiagnosticEntry>>(emptyList())
    val recentDiagnostics: StateFlow<List<AdDiagnosticEntry>> = _recentDiagnostics.asStateFlow()

    val isStartIoSdkInitialized: Boolean
        get() = startIoInitialized.get()

    /**
     * Lazily initializes Start.io SDK only when an eligible free user needs a Start.io ad.
     * Return ads and splash ads remain disabled so navigation is never hijacked.
     */
    fun ensureStartIoInitialized(
        context: Context,
        testModeEnabled: Boolean,
        appId: String = START_IO_APP_ID
    ): Boolean {
        val appContext = context.applicationContext
        val resolvedAppId = appId.trim().ifBlank { START_IO_APP_ID }
        val personalizedAdsAllowed = appContext
            .getSharedPreferences("guddi_user_prefs", Context.MODE_PRIVATE)
            .getBoolean("pref_personalized_ads", true)

        if (startIoInitialized.compareAndSet(false, true)) {
            return try {
                StartAppSDK.initParams(appContext, resolvedAppId)
                    .setReturnAdsEnabled(false)
                    .setCallback {
                        Log.i(TAG, "Start.io SDK initialized (App ID: $resolvedAppId)")
                    }
                    .init()
                StartAppAd.disableSplash()
                StartAppSDK.setTestAdsEnabled(testModeEnabled)
                StartAppSDK.setUserConsent(
                    appContext,
                    "pas",
                    System.currentTimeMillis(),
                    personalizedAdsAllowed
                )
                true
            } catch (e: Throwable) {
                startIoInitialized.set(false)
                Log.e(TAG, "Failed to initialize Start.io SDK", e)
                false
            }
        } else {
            runCatching {
                StartAppSDK.setTestAdsEnabled(testModeEnabled)
            }
            return true
        }
    }

    /**
     * Updates user personalized ads consent flag for Start.io privacy compliance.
     */
    fun updateStartIoPrivacyConsent(context: Context, personalizedAdsAllowed: Boolean) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences("guddi_user_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("pref_personalized_ads", personalizedAdsAllowed)
            .apply()
        if (!startIoInitialized.get()) {
            return
        }
        runCatching {
            StartAppSDK.setUserConsent(
                appContext,
                "pas",
                System.currentTimeMillis(),
                personalizedAdsAllowed
            )
        }.onFailure { e ->
            Log.w(TAG, "Unable to set Start.io user consent", e)
        }
    }

    /**
     * Validates external HTTPS ad URLs before launching browser intents or WebViews.
     */
    fun isSafeHttpsAdUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val afterScheme = trimmed.substring(8)
        val host = afterScheme.substringBefore('/').substringBefore('?').substringBefore(':')
        return host.contains('.') && host.length >= 4 && !host.contains(' ')
    }

    fun resolveSmartlinkUrl(
        provider: AdProvider,
        format: AdFormat,
        config: AdSettingsConfig
    ): String? {
        return when (provider) {
            AdProvider.ADVERTICA -> {
                val url = when (format) {
                    AdFormat.DIRECT_SMARTLINK -> config.adverticaDirectSmartlinkUrl.ifBlank { ADVERTICA_DIRECT_SMARTLINK_URL }
                    else -> config.adverticaSmartlinkUrl.ifBlank { ADVERTICA_SMARTLINK_URL }
                }
                url.takeIf { isSafeHttpsAdUrl(it) }
            }
            AdProvider.ADSTERRA -> {
                config.adsterraSmartlinkUrl.takeIf { isSafeHttpsAdUrl(it) }
            }
            AdProvider.START_IO, AdProvider.NONE -> null
        }
    }

    fun openSafeSmartlink(
        context: Context,
        provider: AdProvider,
        placement: AdPlacement,
        format: AdFormat,
        config: AdSettingsConfig
    ): Result<String> {
        val url = resolveSmartlinkUrl(provider, format, config)
            ?: return Result.failure(
                IllegalStateException(
                    if (provider == AdProvider.ADSTERRA) {
                        "Adsterra Smartlink_2 (ID: ${config.adsterraSmartlinkId.ifBlank { ADSTERRA_SMARTLINK_2_ID }}) HTTPS URL is not configured or invalid."
                    } else {
                        "${provider.displayName} ${format.label} URL is invalid."
                    }
                )
            )
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            recordDiagnostic(
                context = context,
                provider = provider.name,
                placement = "${placement.key}_${format.name.lowercase(Locale.US)}",
                status = "LOADED",
                message = "Opened ${provider.displayName} ${format.label}",
                persistToFirestore = false
            )
            url
        }.onFailure { err ->
            recordDiagnostic(
                context = context,
                provider = provider.name,
                placement = "${placement.key}_${format.name.lowercase(Locale.US)}",
                status = "FAILED",
                message = "Failed to open ${provider.displayName} ${format.label}: ${err.localizedMessage ?: "No browser"}"
            )
        }
    }

    fun showStartIoInterstitial(
        context: Context,
        placement: AdPlacement,
        testModeEnabled: Boolean,
        appId: String = START_IO_APP_ID,
        onComplete: () -> Unit,
        onFailed: (String) -> Unit
    ) {
        if (!ensureStartIoInitialized(context, testModeEnabled, appId)) {
            onFailed("Start.io SDK failed initialization")
            return
        }
        try {
            val startAppAd = StartAppAd(context)
            startAppAd.loadAd(
                StartAppAd.AdMode.AUTOMATIC,
                object : AdEventListener {
                    override fun onReceiveAd(ad: Ad) {
                        val shown = startAppAd.showAd(object : AdDisplayListener {
                            override fun adHidden(ad: Ad) = onComplete()
                            override fun adDisplayed(ad: Ad) {
                                recordDiagnostic(
                                    context = context,
                                    provider = "START_IO",
                                    placement = placement.key,
                                    status = "LOADED",
                                    message = "Start.io interstitial displayed",
                                    persistToFirestore = false
                                )
                            }
                            override fun adClicked(ad: Ad) = Unit
                            override fun adNotDisplayed(ad: Ad) {
                                onFailed("Start.io interstitial not displayed: ${ad.errorMessage ?: "unknown"}")
                            }
                        })
                        if (!shown) {
                            onFailed("Start.io interstitial showAd returned false")
                        }
                    }

                    override fun onFailedToReceiveAd(ad: Ad?) {
                        onFailed("Start.io interstitial no-fill: ${ad?.errorMessage ?: "unknown"}")
                    }
                }
            )
        } catch (e: Throwable) {
            onFailed("Start.io interstitial error: ${e.localizedMessage ?: "unknown"}")
        }
    }

    /**
     * Wraps the exact unmodified Advertica 320x50 <ins>/<script> tag in an obsidian viewport.
     */
    fun buildAdverticaBannerHtmlDocument(customTagHtml: String = ADVERTICA_HTML_TAG): String {
        val tag = customTagHtml.ifBlank { ADVERTICA_HTML_TAG }
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 320px;
                  height: 50px;
                  overflow: hidden;
                  background-color: #020203;
                }
              </style>
            </head>
            <body>
              $tag
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Wraps the exact unmodified Advertica Popup script inside an explicitly labeled sandboxed container.
     */
    fun buildAdverticaPopupHtmlDocument(customScriptHtml: String = ADVERTICA_POPUP_SCRIPT): String {
        val scriptTag = customScriptHtml.ifBlank { ADVERTICA_POPUP_SCRIPT }
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                html, body {
                  margin: 0;
                  padding: 12px;
                  background-color: #0B0B10;
                  color: #FFFFFF;
                  font-family: sans-serif;
                  text-align: center;
                }
              </style>
            </head>
            <body>
              $scriptTag
              <p style="font-size:12px;color:#A0A3B1;margin-top:8px;">Advertica Sponsored Placement</p>
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Wraps the exact unmodified Advertica Redirect script inside an explicitly controlled preview container.
     */
    fun buildAdverticaRedirectHtmlDocument(customScriptHtml: String = ADVERTICA_REDIRECT_SCRIPT): String {
        val scriptTag = customScriptHtml.ifBlank { ADVERTICA_REDIRECT_SCRIPT }
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                html, body {
                  margin: 0;
                  padding: 12px;
                  background-color: #0B0B10;
                  color: #FFFFFF;
                  font-family: sans-serif;
                  text-align: center;
                }
              </style>
            </head>
            <body>
              $scriptTag
              <p style="font-size:12px;color:#A0A3B1;margin-top:8px;">Advertica Partner Offer</p>
            </body>
            </html>
        """.trimIndent()
    }

    fun recordDiagnostic(
        context: Context,
        provider: String,
        placement: String,
        status: String,
        message: String,
        persistToFirestore: Boolean = true
    ) {
        val nowMs = System.currentTimeMillis()
        val dedupeKey = "$provider|$placement|$status"
        val prev = lastDiagnosticSent[dedupeKey] ?: 0L
        if (nowMs - prev < 15_000L && status == "LOADED") {
            return
        }
        lastDiagnosticSent[dedupeKey] = nowMs

        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        val entry = AdDiagnosticEntry(
            diagId = "diag_${nowMs}_${provider.lowercase(Locale.US)}",
            provider = provider,
            placement = placement,
            status = status,
            message = message.take(500),
            timestampLabel = timeFmt.format(Date(nowMs))
        )

        _recentDiagnostics.update { current ->
            (listOf(entry) + current).take(50)
        }

        if (persistToFirestore && (status == "FAILED" || status == "FALLBACK")) {
            val appCtx = context.applicationContext
            diagScope.launch {
                runCatching {
                    GuddiFirestoreRepository(appCtx).logAdDiagnostic(
                        provider = provider,
                        placement = placement,
                        status = status,
                        message = message
                    )
                }
            }
        }
    }
}
