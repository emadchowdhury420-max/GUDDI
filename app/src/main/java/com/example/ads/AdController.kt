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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object AdController {

    private const val TAG = "GuddiAdController"

    const val START_IO_APP_ID = "211277591"
    const val ADSTERRA_SMARTLINK_2_ID = "32678615"
    const val BANNER_WIDTH_DP = 320
    const val BANNER_HEIGHT_DP = 50
    const val ADVERTICA_BASE_URL = "https://bonepa.com/"
    const val TRACK_AD_TRAFFIC_ENDPOINT_URL =
        "https://asia-southeast1-ai-studio-android-guddi-0bdd6c31-2e55-4606-a3ed-6d083b49b403.cloudfunctions.net/trackAdTrafficEvent"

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

    const val CHROME_MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    private val startIoInitialized = AtomicBoolean(false)
    private val lastDiagnosticSent = ConcurrentHashMap<String, Long>()
    private val diagScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionId: String = "sess_" + UUID.randomUUID().toString().replace("-", "").take(16)

    private val telemetryClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val _recentDiagnostics = MutableStateFlow<List<AdDiagnosticEntry>>(emptyList())
    val recentDiagnostics: StateFlow<List<AdDiagnosticEntry>> = _recentDiagnostics.asStateFlow()

    private val _recentTrafficEvents = MutableStateFlow<List<AdTrafficEventRecord>>(emptyList())
    val recentTrafficEvents: StateFlow<List<AdTrafficEventRecord>> = _recentTrafficEvents.asStateFlow()

    private val _networkTrafficStats = MutableStateFlow(AdTrafficSummaryCalculator.summarize(emptyList()))
    val networkTrafficStats: StateFlow<Map<AdProvider, AdNetworkTrafficStats>> = _networkTrafficStats.asStateFlow()

    val isStartIoSdkInitialized: Boolean
        get() = startIoInitialized.get()

    /**
     * Initializes Start.io SDK with consent & test-mode configured BEFORE initParams().init()
     * so the very first ad request carries proper GDPR/consent and test-mode flags.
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
                StartAppSDK.setTestAdsEnabled(testModeEnabled)
                StartAppSDK.setUserConsent(
                    appContext,
                    "pas",
                    System.currentTimeMillis(),
                    personalizedAdsAllowed
                )
                StartAppSDK.initParams(appContext, resolvedAppId)
                    .setReturnAdsEnabled(false)
                    .setCallback {
                        Log.i(TAG, "Start.io SDK initialized (App ID: $resolvedAppId, testMode=$testModeEnabled)")
                        recordDiagnostic(
                            context = appContext,
                            provider = "START_IO",
                            placement = "sdk_init",
                            status = "LOADED",
                            message = "Start.io SDK ready (App ID: $resolvedAppId, testAds=$testModeEnabled)",
                            persistToFirestore = false
                        )
                    }
                    .init()
                StartAppAd.disableSplash()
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
            trackTrafficEvent(
                context = context,
                provider = provider.name,
                placement = placement.name,
                format = format.name,
                eventType = AdTrafficEventType.CLICK,
                isTestMode = config.testModeEnabled,
                message = "Opened ${provider.displayName} ${format.label}",
                targetUrl = url
            )
            if (format == AdFormat.DIRECT_SMARTLINK || format == AdFormat.REDIRECT) {
                trackTrafficEvent(
                    context = context,
                    provider = provider.name,
                    placement = placement.name,
                    format = format.name,
                    eventType = AdTrafficEventType.REDIRECT,
                    isTestMode = config.testModeEnabled,
                    message = "Redirected to ${provider.displayName} partner offer",
                    targetUrl = url
                )
            }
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
            val msg = "Failed to open ${provider.displayName} ${format.label}: ${err.localizedMessage ?: "No browser"}"
            trackTrafficEvent(
                context = context,
                provider = provider.name,
                placement = placement.name,
                format = format.name,
                eventType = AdTrafficEventType.FAILED,
                isTestMode = config.testModeEnabled,
                message = msg,
                targetUrl = url
            )
            recordDiagnostic(
                context = context,
                provider = provider.name,
                placement = "${placement.key}_${format.name.lowercase(Locale.US)}",
                status = "FAILED",
                message = msg
            )
        }
    }

    fun showStartIoInterstitial(
        context: Context,
        placement: AdPlacement,
        testModeEnabled: Boolean,
        appId: String = START_IO_APP_ID,
        cancelled: AtomicBoolean = AtomicBoolean(false),
        onComplete: () -> Unit,
        onFailed: (String) -> Unit
    ) {
        if (cancelled.get()) return
        if (!ensureStartIoInitialized(context, testModeEnabled, appId)) {
            trackTrafficEvent(
                context = context,
                provider = AdProvider.START_IO.name,
                placement = placement.name,
                format = AdFormat.POPUP.name,
                eventType = AdTrafficEventType.FAILED,
                isTestMode = testModeEnabled,
                message = "Start.io SDK failed initialization"
            )
            onFailed("Start.io SDK failed initialization")
            return
        }
        trackTrafficEvent(
            context = context,
            provider = AdProvider.START_IO.name,
            placement = placement.name,
            format = AdFormat.POPUP.name,
            eventType = AdTrafficEventType.REQUESTED,
            isTestMode = testModeEnabled,
            message = "Requesting Start.io interstitial (${placement.key})"
        )
        try {
            val startAppAd = StartAppAd(context)
            startAppAd.loadAd(
                StartAppAd.AdMode.AUTOMATIC,
                object : AdEventListener {
                    override fun onReceiveAd(ad: Ad) {
                        if (cancelled.get()) return
                        trackTrafficEvent(
                            context = context,
                            provider = AdProvider.START_IO.name,
                            placement = placement.name,
                            format = AdFormat.POPUP.name,
                            eventType = AdTrafficEventType.LOADED,
                            isTestMode = testModeEnabled,
                            message = "Start.io interstitial ad received"
                        )
                        val shown = runCatching {
                            startAppAd.showAd(object : AdDisplayListener {
                                override fun adHidden(ad: Ad) {
                                    if (!cancelled.get()) onComplete()
                                }
                                override fun adDisplayed(ad: Ad) {
                                    trackTrafficEvent(
                                        context = context,
                                        provider = AdProvider.START_IO.name,
                                        placement = placement.name,
                                        format = AdFormat.POPUP.name,
                                        eventType = AdTrafficEventType.IMPRESSION,
                                        isTestMode = testModeEnabled,
                                        message = "Start.io interstitial displayed"
                                    )
                                    recordDiagnostic(
                                        context = context,
                                        provider = "START_IO",
                                        placement = placement.key,
                                        status = "LOADED",
                                        message = "Start.io interstitial displayed",
                                        persistToFirestore = false
                                    )
                                }
                                override fun adClicked(ad: Ad) {
                                    trackTrafficEvent(
                                        context = context,
                                        provider = AdProvider.START_IO.name,
                                        placement = placement.name,
                                        format = AdFormat.POPUP.name,
                                        eventType = AdTrafficEventType.CLICK,
                                        isTestMode = testModeEnabled,
                                        message = "Start.io interstitial clicked"
                                    )
                                }
                                override fun adNotDisplayed(ad: Ad) {
                                    if (cancelled.get()) return
                                    val reason = "Start.io interstitial not displayed: ${ad.errorMessage ?: "unknown"}"
                                    trackTrafficEvent(
                                        context = context,
                                        provider = AdProvider.START_IO.name,
                                        placement = placement.name,
                                        format = AdFormat.POPUP.name,
                                        eventType = AdTrafficEventType.FAILED,
                                        isTestMode = testModeEnabled,
                                        message = reason
                                    )
                                    onFailed(reason)
                                }
                            })
                        }.getOrDefault(false)
                        if (!shown && !cancelled.get()) {
                            val reason = "Start.io interstitial showAd returned false"
                            trackTrafficEvent(
                                context = context,
                                provider = AdProvider.START_IO.name,
                                placement = placement.name,
                                format = AdFormat.POPUP.name,
                                eventType = AdTrafficEventType.FAILED,
                                isTestMode = testModeEnabled,
                                message = reason
                            )
                            onFailed(reason)
                        }
                    }

                    override fun onFailedToReceiveAd(ad: Ad?) {
                        if (cancelled.get()) return
                        val reason = "Start.io interstitial no-fill: ${ad?.errorMessage ?: "unknown"}"
                        trackTrafficEvent(
                            context = context,
                            provider = AdProvider.START_IO.name,
                            placement = placement.name,
                            format = AdFormat.POPUP.name,
                            eventType = AdTrafficEventType.FAILED,
                            isTestMode = testModeEnabled,
                            message = reason
                        )
                        onFailed(reason)
                    }
                }
            )
        } catch (e: Throwable) {
            if (cancelled.get()) return
            val reason = "Start.io interstitial error: ${e.localizedMessage ?: "unknown"}"
            trackTrafficEvent(
                context = context,
                provider = AdProvider.START_IO.name,
                placement = placement.name,
                format = AdFormat.POPUP.name,
                eventType = AdTrafficEventType.FAILED,
                isTestMode = testModeEnabled,
                message = reason
            )
            onFailed(reason)
        }
    }

    /**
     * Wraps the exact unmodified Advertica 320x50 <ins>/<script> tag in an obsidian viewport
     * with real DOM/script observation reporting back to GuddiAdBridge.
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
              <script>
                (function() {
                  var reported = false;
                  function safeBridgeRender(msg) {
                    if (reported) return;
                    reported = true;
                    try {
                      if (window.GuddiAdBridge && window.GuddiAdBridge.onAdRendered) {
                        window.GuddiAdBridge.onAdRendered(msg || 'dom_ready');
                      }
                    } catch (e) {}
                  }
                  function safeBridgeFail(msg) {
                    if (reported) return;
                    reported = true;
                    try {
                      if (window.GuddiAdBridge && window.GuddiAdBridge.onAdFailed) {
                        window.GuddiAdBridge.onAdFailed(msg || 'script_error');
                      }
                    } catch (e) {}
                  }
                  function hasVisibleCreative() {
                    var ins = document.querySelector('ins');
                    if (!ins) return false;
                    var iframe = ins.querySelector('iframe, img, a, div');
                    if (iframe && (iframe.offsetHeight >= 20 || iframe.offsetWidth >= 100 || ins.children.length > 1)) {
                      return true;
                    }
                    return false;
                  }
                  var scripts = document.getElementsByTagName('script');
                  for (var i = 0; i < scripts.length; i++) {
                    if ((scripts[i].src || '').indexOf('bonepa') !== -1) {
                      scripts[i].addEventListener('error', function() {
                        safeBridgeFail('Failed loading Advertica script');
                      });
                    }
                  }
                  window.addEventListener('error', function(evt) {
                    if (evt && evt.filename && evt.filename.indexOf('bonepa') !== -1) {
                      safeBridgeFail('Advertica runtime JS error: ' + (evt.message || 'unknown'));
                    }
                  });
                  try {
                    var observer = new MutationObserver(function() {
                      if (hasVisibleCreative()) {
                        safeBridgeRender('Advertica 320x50 DOM creative rendered');
                        observer.disconnect();
                      }
                    });
                    observer.observe(document.body, { childList: true, subtree: true, attributes: true });
                  } catch (e) {}
                  setTimeout(function() {
                    if (!reported && hasVisibleCreative()) {
                      safeBridgeRender('Advertica 320x50 creative verified');
                    }
                  }, 1800);
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Wraps the exact unmodified Advertica Popup script inside an explicitly labeled container
     * with real script execution/DOM observation telemetry.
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
              <script>
                (function() {
                  var reported = false;
                  function reportOk(msg) {
                    if (reported) return;
                    reported = true;
                    try { window.GuddiAdBridge && window.GuddiAdBridge.onAdRendered(msg); } catch (e) {}
                  }
                  function reportErr(msg) {
                    if (reported) return;
                    reported = true;
                    try { window.GuddiAdBridge && window.GuddiAdBridge.onAdFailed(msg); } catch (e) {}
                  }
                  var scripts = document.getElementsByTagName('script');
                  for (var i = 0; i < scripts.length; i++) {
                    if ((scripts[i].src || '').indexOf('bonepa') !== -1) {
                      scripts[i].addEventListener('load', function() { reportOk('Advertica Popup script executed'); });
                      scripts[i].addEventListener('error', function() { reportErr('Advertica Popup script load failed'); });
                    }
                  }
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Wraps the exact unmodified Advertica Redirect script inside an explicitly controlled container
     * with real script execution/DOM observation telemetry.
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
              <script>
                (function() {
                  var reported = false;
                  function reportOk(msg) {
                    if (reported) return;
                    reported = true;
                    try { window.GuddiAdBridge && window.GuddiAdBridge.onAdRendered(msg); } catch (e) {}
                  }
                  function reportErr(msg) {
                    if (reported) return;
                    reported = true;
                    try { window.GuddiAdBridge && window.GuddiAdBridge.onAdFailed(msg); } catch (e) {}
                  }
                  var scripts = document.getElementsByTagName('script');
                  for (var i = 0; i < scripts.length; i++) {
                    if ((scripts[i].src || '').indexOf('bonepa') !== -1) {
                      scripts[i].addEventListener('load', function() { reportOk('Advertica Redirect script executed'); });
                      scripts[i].addEventListener('error', function() { reportErr('Advertica Redirect script load failed'); });
                    }
                  }
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    fun trackTrafficEvent(
        context: Context,
        provider: String,
        placement: String,
        format: String,
        eventType: AdTrafficEventType,
        isTestMode: Boolean,
        message: String = "",
        targetUrl: String = ""
    ) {
        val nowMs = System.currentTimeMillis()
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        val record = AdTrafficEventRecord(
            eventId = "evt_${nowMs}_${UUID.randomUUID().toString().take(6)}",
            userId = "guest_viewer",
            sessionId = sessionId,
            provider = provider.uppercase(Locale.US),
            placement = placement.uppercase(Locale.US),
            format = format.uppercase(Locale.US),
            eventType = eventType,
            isTestMode = isTestMode,
            message = message.take(500),
            targetUrl = targetUrl.take(500),
            timestampLabel = timeFmt.format(Date(nowMs)),
            createdAtMillis = nowMs
        )

        _recentTrafficEvents.update { current ->
            val updated = (listOf(record) + current).take(150)
            _networkTrafficStats.value = AdTrafficSummaryCalculator.summarize(updated)
            updated
        }

        val appCtx = context.applicationContext
        diagScope.launch {
            runCatching {
                GuddiFirestoreRepository(appCtx).logAdTrafficEvent(
                    sessionId = record.sessionId,
                    provider = record.provider,
                    placement = record.placement,
                    format = record.format,
                    eventType = record.eventType.name,
                    isTestMode = record.isTestMode,
                    message = record.message,
                    targetUrl = record.targetUrl
                )
            }
            runCatching {
                val payload = JSONObject()
                    .put("sessionId", record.sessionId)
                    .put("provider", record.provider)
                    .put("placement", record.placement)
                    .put("format", record.format)
                    .put("eventType", record.eventType.name)
                    .put("isTestMode", record.isTestMode)
                    .put("message", record.message)
                    .put("targetUrl", record.targetUrl)
                    .toString()
                val req = Request.Builder()
                    .url(TRACK_AD_TRAFFIC_ENDPOINT_URL)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Accept", "application/json")
                    .build()
                telemetryClient.newCall(req).execute().use { /* closed cleanly */ }
            }
        }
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
