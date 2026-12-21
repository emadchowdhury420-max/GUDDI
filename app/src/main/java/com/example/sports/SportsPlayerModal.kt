package com.example.sports

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.player.VideoPlayerActivity
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlack
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

/**
 * Authorized Multi-Server Sports Playback Modal.
 * - Supports priority-ordered multi-server switching (DIRECT Media3 streams & EMBED HTTPS players).
 * - Strictly respects provider embedding restrictions, HTTPS, and SSL errors (never bypasses DRM/geo/auth).
 */
@Composable
fun SportsPlayerModal(
    title: String,
    badgeText: String,
    posterUrl: String,
    contentId: String,
    servers: List<SportsStreamServer>,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current

    val orderedServers = remember(servers) {
        servers.filter { it.isEnabled && SportsHelper.isValidMediaUrl(it.url) }
            .sortedWith(compareBy<SportsStreamServer> { it.priority }.thenBy { it.label.lowercase() })
    }
    var activeServerIndex by remember(orderedServers) { mutableIntStateOf(0) }
    var embedError by remember(activeServerIndex) { mutableStateOf<String?>(null) }

    val activeServer = orderedServers.getOrNull(activeServerIndex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GuddiBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("sports_player_modal")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuddiSurface)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sports_player_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close player", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeServer?.let { "${it.label} • ${it.sourceTypeEnum.label}" } ?: "No active stream server",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(color = GuddiRedPrimary, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = badgeText,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
            }

            // Playback Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (activeServer == null) {
                    SportsPlaybackNoticeCard(
                        title = "No Authorized Stream Available",
                        message = "The Owner has not linked any enabled authorized streaming server for this item yet.",
                        officialUrl = null,
                        onOpenExternal = {}
                    )
                } else if (activeServer.sourceTypeEnum == StreamSourceType.DIRECT) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(56.dp))
                        Text(
                            text = activeServer.label,
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 26.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Authorized direct stream ready for fullscreen GUDDI player playback.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 13.sp,
                            color = GuddiTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                context.startActivity(
                                    VideoPlayerActivity.createIntent(
                                        context = context,
                                        contentId = contentId,
                                        title = title,
                                        videoUrl = activeServer.url,
                                        posterUrl = posterUrl
                                    )
                                )
                            },
                            modifier = Modifier.testTag("sports_launch_direct_player_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Play Fullscreen", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                } else {
                    // Authorized EMBED mode
                    if (!activeServer.embedAllowed) {
                        SportsPlaybackNoticeCard(
                            title = "Embedding Restricted by Provider",
                            message = "This authorized source does not permit in-app embedding. Please switch to another server below or open the official provider page directly.",
                            officialUrl = activeServer.url,
                            onOpenExternal = { openSafeExternalUrl(context, activeServer.url) }
                        )
                    } else if (!SportsHelper.isValidEmbedUrl(activeServer.url)) {
                        SportsPlaybackNoticeCard(
                            title = "HTTPS Required for Embed Playback",
                            message = "For security, authorized embedded players must use HTTPS.",
                            officialUrl = null,
                            onOpenExternal = {}
                        )
                    } else if (embedError != null) {
                        SportsPlaybackNoticeCard(
                            title = "Embedded Player Unavailable",
                            message = embedError ?: "The provider blocked or failed to load the embedded player.",
                            officialUrl = activeServer.url,
                            onOpenExternal = { openSafeExternalUrl(context, activeServer.url) }
                        )
                    } else {
                        key(activeServer.serverId, activeServer.url) {
                            HardenedAuthorizedEmbedWebView(
                                url = activeServer.url,
                                onError = { msg -> embedError = msg },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Multi-Server Switcher Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuddiSurface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Dns, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "SERVERS (${orderedServers.size})",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                    if (activeServer != null && SportsHelper.isValidEmbedUrl(activeServer.url)) {
                        OutlinedButton(
                            onClick = { openSafeExternalUrl(context, activeServer.url) },
                            modifier = Modifier.testTag("sports_open_official_source_btn"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Official Source", fontSize = 11.sp, color = Color.White, fontFamily = OutfitFontFamily)
                        }
                    }
                }

                if (orderedServers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        orderedServers.forEachIndexed { idx, srv ->
                            val selected = idx == activeServerIndex
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        1.dp,
                                        if (selected) GuddiRedPrimary else GuddiBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        activeServerIndex = idx
                                        embedError = null
                                    }
                                    .testTag("sports_server_btn_${idx + 1}"),
                                color = if (selected) GuddiRedPrimary else GuddiSurfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "S${idx + 1}",
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 16.sp,
                                        color = Color.White
                                    )
                                    Column {
                                        Text(
                                            text = srv.label,
                                            fontFamily = OutfitFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (srv.sourceTypeEnum == StreamSourceType.EMBED) {
                                                if (srv.embedAllowed) "Embed • P${srv.priority}" else "External • P${srv.priority}"
                                            } else {
                                                "Direct • P${srv.priority}"
                                            },
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 9.sp,
                                            color = if (selected) Color(0xFFFFE4E6) else GuddiTextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HardenedAuthorizedEmbedWebView(
    url: String,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    javaScriptCanOpenWindowsAutomatically = false
                    setSupportMultipleWindows(false)
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val target = request?.url?.toString().orEmpty()
                        // Strictly block non-HTTPS navigation (e.g., javascript:, file:, intent:)
                        return !target.startsWith("https://", ignoreCase = true)
                    }

                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                        if (request?.isForMainFrame == true) {
                            onError("Could not load the authorized embedded player (${error?.description ?: "network/provider restriction"}). Try another server or open the official source.")
                        }
                    }

                    override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                        if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 200) >= 400) {
                            onError("Provider returned HTTP ${errorResponse?.statusCode}. Embedding may be restricted by the broadcaster.")
                        }
                    }

                    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                        handler?.cancel()
                        onError("SSL certificate error — embedded playback halted for security.")
                    }

                    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                        runCatching {
                            (view?.parent as? ViewGroup)?.removeView(view)
                            view?.destroy()
                        }
                        onError("Embedded player process stopped unexpectedly. Try another server or open the official source.")
                        return true
                    }
                }
                loadUrl(url)
            }
        },
        update = { webView ->
            if (webView.url != url) {
                webView.loadUrl(url)
            }
        },
        onRelease = { webView ->
            runCatching {
                webView.stopLoading()
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.removeAllViews()
                webView.destroy()
            }
        }
    )
}

@Composable
private fun SportsPlaybackNoticeCard(
    title: String,
    message: String,
    officialUrl: String?,
    onOpenExternal: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        color = GuddiSurface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GuddiBorder)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(40.dp))
            Text(title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White, textAlign = TextAlign.Center)
            Text(message, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextSecondary, textAlign = TextAlign.Center)
            if (!officialUrl.isNullOrBlank() && SportsHelper.isValidMediaUrl(officialUrl)) {
                Button(
                    onClick = onOpenExternal,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Open Official Source", color = Color.White, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun openSafeExternalUrl(context: android.content.Context, rawUrl: String) {
    if (!SportsHelper.isValidMediaUrl(rawUrl)) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl.trim()))
        context.startActivity(intent)
    } catch (_: Exception) {
        // No browser installed
    }
}
