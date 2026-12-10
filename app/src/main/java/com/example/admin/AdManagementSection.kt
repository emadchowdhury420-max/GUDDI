package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdController
import com.example.ads.AdDiagnosticEntry
import com.example.ads.AdFrequencyCapManager
import com.example.ads.AdPlacement
import com.example.ads.AdProvider
import com.example.ads.AdSettingsConfig
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.util.Locale

@Composable
fun AdManagementSection(
    savedConfig: AdSettingsConfig,
    persistedDiagnostics: List<AdDiagnosticEntry>,
    revenueRecords: List<AdRevenueRecord> = emptyList(),
    onOpenRevenueSection: () -> Unit = {},
    onSaveConfig: (AdSettingsConfig) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember(savedConfig) { mutableStateOf(savedConfig) }
    var showCodeEditor by remember { mutableStateOf(false) }
    var capResetTick by remember { mutableStateOf(0) }
    val runtimeDiagnostics by AdController.recentDiagnostics.collectAsStateWithLifecycle()
    val networkTrafficStats by AdController.networkTrafficStats.collectAsStateWithLifecycle()

    val mergedDiagnostics = remember(runtimeDiagnostics, persistedDiagnostics) {
        (runtimeDiagnostics + persistedDiagnostics)
            .distinctBy { "${it.provider}_${it.placement}_${it.status}_${it.message}" }
            .take(25)
    }

    val networkRevenueTotals = remember(revenueRecords) {
        RevenueAdNetwork.entries.associateWith { network ->
            revenueRecords.filter { it.network == network }.sumOf { it.revenueUsd }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_ad_management_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. 3-Network Status Overview
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AdsClick,
                        contentDescription = "Advertising Status",
                        tint = GuddiRedPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "PHASE 10 ADVERTISING CONTROL (3 NETWORKS • 5 SLOTS)",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.ads.OfficialAdNetworkLogo(provider = AdProvider.ADVERTICA, width = 76, height = 34)
                    com.example.ads.OfficialAdNetworkLogo(provider = AdProvider.ADSTERRA, width = 76, height = 34)
                    com.example.ads.OfficialAdNetworkLogo(provider = AdProvider.START_IO, width = 76, height = 34)
                }
                Spacer(Modifier.height(8.dp))
                StatusBadgeRow(
                    label = "1. Advertica (Banner 320×50, Smartlink, Direct Smartlink, Popup, Redirect)",
                    value = "Exact bonepa.com codes active • All 5 formats supported",
                    healthy = draft.adverticaEnabled
                )
                StatusBadgeRow(
                    label = "2. Adsterra (Smartlink_2 ID: ${draft.adsterraSmartlinkId})",
                    value = if (AdController.isSafeHttpsAdUrl(draft.adsterraSmartlinkUrl)) {
                        "HTTPS Smartlink_2 configured & validated"
                    } else {
                        "Smartlink_2 ID ${draft.adsterraSmartlinkId} ready • Set HTTPS URL below to activate"
                    },
                    healthy = draft.adsterraEnabled && AdController.isSafeHttpsAdUrl(draft.adsterraSmartlinkUrl)
                )
                StatusBadgeRow(
                    label = "3. Start.io SDK (App ID: ${draft.startIoAppId})",
                    value = if (AdController.isStartIoSdkInitialized) "Initialized (App Startup)" else "Standby",
                    healthy = draft.startIoEnabled
                )
                StatusBadgeRow(
                    label = "Ad-Supported Access Mode",
                    value = if (draft.forceSuppressAllAds) {
                        "GLOBAL OVERRIDE: All ads suppressed"
                    } else {
                        "Login-Free All-Access • Ads Active across all 5 placements"
                    },
                    healthy = !draft.forceSuppressAllAds
                )
            }
        }

        // 1b. Live Ad Traffic Telemetry (Genuine Counts Only — Zero Fabricated Metrics)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "LIVE AD TRAFFIC TELEMETRY (THIS SESSION)",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 16.sp,
                    color = Color.White
                )
                listOf(AdProvider.START_IO, AdProvider.ADVERTICA, AdProvider.ADSTERRA).forEach { provider ->
                    val stats = networkTrafficStats[provider]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(GuddiSurfaceVariant)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = provider.displayName,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Req: ${stats?.requests ?: 0} • Load: ${stats?.loads ?: 0} • Imp: ${stats?.impressions ?: 0} • Click: ${stats?.clicks ?: 0} • Redir: ${stats?.redirects ?: 0} • Fail: ${stats?.failures ?: 0}",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }
            }
        }

        // 2. Network Toggles & Global Policy
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "NETWORK & SAFETY CONTROLS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 16.sp,
                    color = Color.White
                )
                Text(
                    text = "Primary Default Network",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdProvider.entries.forEach { provider ->
                        FilterChip(
                            selected = draft.activeProvider == provider,
                            onClick = { draft = draft.copy(activeProvider = provider) },
                            label = {
                                Text(
                                    text = provider.displayName,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = GuddiSurfaceVariant,
                                labelColor = GuddiTextSecondary
                            ),
                            modifier = Modifier.testTag("ad_provider_chip_${provider.name.lowercase()}")
                        )
                    }
                }
                AdToggleRow(
                    title = "Enable Advertica",
                    subtitle = "320×50 Banner, Smartlink, Direct Smartlink, Popup & Redirect",
                    checked = draft.adverticaEnabled,
                    testTag = "toggle_advertica_enabled",
                    onCheckedChange = { draft = draft.copy(adverticaEnabled = it) }
                )
                AdToggleRow(
                    title = "Enable Adsterra",
                    subtitle = "Smartlink_2 Placement ID: ${draft.adsterraSmartlinkId}",
                    checked = draft.adsterraEnabled,
                    testTag = "toggle_adsterra_enabled",
                    onCheckedChange = { draft = draft.copy(adsterraEnabled = it) }
                )
                AdToggleRow(
                    title = "Enable Start.io SDK",
                    subtitle = "App ID ${draft.startIoAppId} (320×50 Banner & Pre-Watch Interstitial)",
                    checked = draft.startIoEnabled,
                    testTag = "toggle_startio_enabled",
                    onCheckedChange = { draft = draft.copy(startIoEnabled = it) }
                )
                AdToggleRow(
                    title = "Safe Single-Step Fallback",
                    subtitle = "Switch once to compatible enabled network on load error",
                    checked = draft.fallbackEnabled,
                    testTag = "toggle_fallback_enabled",
                    onCheckedChange = { draft = draft.copy(fallbackEnabled = it) }
                )
                AdToggleRow(
                    title = "Start.io Test Ads Mode",
                    subtitle = "Recommended ON during development verification builds",
                    checked = draft.testModeEnabled,
                    testTag = "toggle_test_mode",
                    onCheckedChange = { draft = draft.copy(testModeEnabled = it) }
                )
                AdToggleRow(
                    title = "Emergency Suppress All Ads",
                    subtitle = "Immediately hide all 5 ad slots across the entire app",
                    checked = draft.forceSuppressAllAds,
                    testTag = "toggle_force_suppress_ads",
                    onCheckedChange = { draft = draft.copy(forceSuppressAllAds = it) }
                )
            }
        }

        // 3. All 5 Placements Matrix
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "5 AD PLACEMENTS (NETWORK & FORMAT ROUTING)",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 16.sp,
                    color = Color.White
                )
                AdPlacement.entries.forEach { placement ->
                    PlacementConfigCard(
                        placement = placement,
                        draft = draft,
                        onUpdate = { draft = it }
                    )
                }
            }
        }

        // 4. Popup & Redirect Frequency Caps
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "POPUP & REDIRECT SAFETY FREQUENCY CAPS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 16.sp,
                    color = Color.White
                )
                Text(
                    text = "Session counters (tick $capResetTick): Popup=${AdFrequencyCapManager.currentPopupCount()}, Redirect=${AdFrequencyCapManager.currentRedirectCount()}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
                StepperControlRow(
                    label = "Popup Max / Session",
                    valueText = "${draft.popupMaxPerSession}",
                    onDecrement = { draft = draft.copy(popupMaxPerSession = (draft.popupMaxPerSession - 1).coerceAtLeast(0)) },
                    onIncrement = { draft = draft.copy(popupMaxPerSession = (draft.popupMaxPerSession + 1).coerceAtMost(10)) },
                    testTagPrefix = "popup_max"
                )
                StepperControlRow(
                    label = "Popup Cooldown",
                    valueText = "${draft.popupCooldownSeconds}s",
                    onDecrement = { draft = draft.copy(popupCooldownSeconds = (draft.popupCooldownSeconds - 30).coerceAtLeast(15)) },
                    onIncrement = { draft = draft.copy(popupCooldownSeconds = (draft.popupCooldownSeconds + 30).coerceAtMost(3600)) },
                    testTagPrefix = "popup_cooldown"
                )
                StepperControlRow(
                    label = "Redirect Max / Session",
                    valueText = "${draft.redirectMaxPerSession}",
                    onDecrement = { draft = draft.copy(redirectMaxPerSession = (draft.redirectMaxPerSession - 1).coerceAtLeast(0)) },
                    onIncrement = { draft = draft.copy(redirectMaxPerSession = (draft.redirectMaxPerSession + 1).coerceAtMost(5)) },
                    testTagPrefix = "redirect_max"
                )
                StepperControlRow(
                    label = "Redirect Cooldown",
                    valueText = "${draft.redirectCooldownSeconds}s",
                    onDecrement = { draft = draft.copy(redirectCooldownSeconds = (draft.redirectCooldownSeconds - 30).coerceAtLeast(30)) },
                    onIncrement = { draft = draft.copy(redirectCooldownSeconds = (draft.redirectCooldownSeconds + 30).coerceAtMost(3600)) },
                    testTagPrefix = "redirect_cooldown"
                )
                OutlinedButton(
                    onClick = {
                        AdFrequencyCapManager.resetSession()
                        capResetTick++
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("RESET SESSION CAP COUNTERS", fontFamily = BebasNeueFontFamily, color = Color.White)
                }
            }
        }

        // 5. Ad Network IDs, URLs & Exact Codes Editor
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "NETWORK IDS, SMARTLINKS & EXACT SCRIPTS",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = { showCodeEditor = !showCodeEditor },
                        modifier = Modifier.size(48.dp).testTag("toggle_ad_code_editor_btn")
                    ) {
                        Icon(
                            imageVector = if (showCodeEditor) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle Code Editor",
                            tint = Color.White
                        )
                    }
                }

                AdCodeTextField(
                    label = "Adsterra Smartlink_2 HTTPS URL (ID: ${draft.adsterraSmartlinkId})",
                    value = draft.adsterraSmartlinkUrl,
                    onValueChange = { draft = draft.copy(adsterraSmartlinkUrl = it) },
                    testTag = "input_adsterra_smartlink_url"
                )

                if (showCodeEditor) {
                    AdCodeTextField(
                        label = "Start.io App ID",
                        value = draft.startIoAppId,
                        onValueChange = { draft = draft.copy(startIoAppId = it) },
                        testTag = "input_startio_app_id"
                    )
                    AdCodeTextField(
                        label = "Adsterra Smartlink_2 Placement ID",
                        value = draft.adsterraSmartlinkId,
                        onValueChange = { draft = draft.copy(adsterraSmartlinkId = it) },
                        testTag = "input_adsterra_smartlink_id"
                    )
                    AdCodeTextField(
                        label = "Advertica 320×50 Banner HTML",
                        value = draft.adverticaBannerHtml,
                        onValueChange = { draft = draft.copy(adverticaBannerHtml = it) },
                        singleLine = false,
                        testTag = "input_advertica_banner_html"
                    )
                    AdCodeTextField(
                        label = "Advertica Smartlink URL (Separate Placement)",
                        value = draft.adverticaSmartlinkUrl,
                        onValueChange = { draft = draft.copy(adverticaSmartlinkUrl = it) },
                        testTag = "input_advertica_smartlink_url"
                    )
                    AdCodeTextField(
                        label = "Advertica Direct Smartlink URL (Separate Placement)",
                        value = draft.adverticaDirectSmartlinkUrl,
                        onValueChange = { draft = draft.copy(adverticaDirectSmartlinkUrl = it) },
                        testTag = "input_advertica_direct_smartlink_url"
                    )
                    AdCodeTextField(
                        label = "Advertica Popup Script Tag",
                        value = draft.adverticaPopupScript,
                        onValueChange = { draft = draft.copy(adverticaPopupScript = it) },
                        singleLine = false,
                        testTag = "input_advertica_popup_script"
                    )
                    AdCodeTextField(
                        label = "Advertica Redirect Script Tag",
                        value = draft.adverticaRedirectScript,
                        onValueChange = { draft = draft.copy(adverticaRedirectScript = it) },
                        singleLine = false,
                        testTag = "input_advertica_redirect_script"
                    )
                    TextButton(
                        onClick = {
                            draft = draft.copy(
                                startIoAppId = AdSettingsConfig.DEFAULT_START_IO_APP_ID,
                                adsterraSmartlinkId = AdSettingsConfig.DEFAULT_ADSTERRA_SMARTLINK_2_ID,
                                adverticaBannerHtml = AdSettingsConfig.DEFAULT_ADVERTICA_BANNER_HTML,
                                adverticaSmartlinkUrl = AdSettingsConfig.DEFAULT_ADVERTICA_SMARTLINK_URL,
                                adverticaDirectSmartlinkUrl = AdSettingsConfig.DEFAULT_ADVERTICA_DIRECT_SMARTLINK_URL,
                                adverticaPopupScript = AdSettingsConfig.DEFAULT_ADVERTICA_POPUP_SCRIPT,
                                adverticaRedirectScript = AdSettingsConfig.DEFAULT_ADVERTICA_REDIRECT_SCRIPT
                            )
                        }
                    ) {
                        Text("RESTORE EXACT VERBATIM DEFAULTS", fontFamily = OutfitFontFamily, color = GuddiRedPrimary)
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { onSaveConfig(draft) },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_ad_config_btn")
                ) {
                    Text(
                        text = "SAVE AD CONFIGURATION",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        // 6. Phase 17 Real Revenue Link (No Fabricated Stats)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AttachMoney, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "NETWORK-WISE VERIFIED REVENUE (PHASE 17 SYNC)",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                }
                RevenueAdNetwork.entries.forEach { net ->
                    val usd = networkRevenueTotals[net] ?: 0.0
                    val count = revenueRecords.count { it.network == net }
                    val provider = when (net) {
                        RevenueAdNetwork.START_IO -> AdProvider.START_IO
                        RevenueAdNetwork.ADVERTICA -> AdProvider.ADVERTICA
                        RevenueAdNetwork.ADSTERRA -> AdProvider.ADSTERRA
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.example.ads.OfficialAdNetworkLogo(provider = provider, width = 50, height = 24)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${net.displayName} ($count entries)",
                                fontFamily = OutfitFontFamily,
                                fontSize = 12.sp,
                                color = GuddiTextSecondary
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "$%.2f USD", usd),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (usd > 0.0) GuddiGreen else GuddiTextMuted
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenRevenueSection,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_revenue_from_ads_btn")
                ) {
                    Text("OPEN REVENUE & NETWORK ANALYTICS", fontFamily = BebasNeueFontFamily, color = Color.White)
                }
            }
        }

        // 7. Recent Diagnostics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RECENT AD DIAGNOSTICS (${mergedDiagnostics.size})",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 16.sp,
                    color = Color.White
                )
                IconButton(
                    onClick = onRefreshDiagnostics,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_ad_diagnostics_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Ad Diagnostics",
                        tint = Color.White
                    )
                }
            }
        }

        if (mergedDiagnostics.isEmpty()) {
            item {
                Text(
                    text = "No ad loading events recorded in this session yet.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextMuted
                )
            }
        } else {
            items(mergedDiagnostics) { diag ->
                val isHealthy = diag.status == "LOADED"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurfaceVariant)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${diag.provider} • ${diag.status} (${diag.placement})",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (isHealthy) GuddiGreen else Color(0xFFFFB300)
                        )
                        Text(
                            text = diag.timestampLabel,
                            fontFamily = OutfitFontFamily,
                            fontSize = 10.sp,
                            color = GuddiTextMuted
                        )
                    }
                    if (diag.message.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = diag.message,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }
            }
        }
    }
}
