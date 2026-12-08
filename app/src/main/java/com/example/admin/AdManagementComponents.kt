package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.AdFormat
import com.example.ads.AdPlacement
import com.example.ads.AdProvider
import com.example.ads.AdProviderSelector
import com.example.ads.AdSettingsConfig
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
internal fun StatusBadgeRow(label: String, value: String, healthy: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (healthy) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (healthy) GuddiGreen else Color(0xFFFFB300),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White
            )
            Text(
                text = value,
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
        }
    }
}

@Composable
internal fun AdToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color.White
            )
            Text(
                text = subtitle,
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = GuddiRedPrimary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
internal fun PlacementConfigCard(
    placement: AdPlacement,
    draft: AdSettingsConfig,
    onUpdate: (AdSettingsConfig) -> Unit
) {
    val enabled = when (placement) {
        AdPlacement.HOME_BANNER -> draft.homeBannerEnabled
        AdPlacement.BROWSE_BANNER -> draft.browseBannerEnabled
        AdPlacement.DETAIL_BANNER -> draft.detailBannerEnabled
        AdPlacement.DOWNLOADS_AUDIO_SLOT -> draft.downloadsAudioSlotEnabled
        AdPlacement.PRE_WATCH_INTERSTITIAL -> draft.preWatchInterstitialEnabled
    }
    val selectedProvider = draft.placementProvider(placement)
    val selectedFormat = draft.placementFormat(placement)
    val formatCompatible = selectedProvider == AdProvider.NONE ||
        AdProviderSelector.supportsFormat(selectedProvider, selectedFormat)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AdToggleRow(
            title = placement.label,
            subtitle = placement.locationDescription,
            checked = enabled,
            testTag = "toggle_placement_${placement.key}",
            onCheckedChange = { newEnabled ->
                onUpdate(draft.withPlacementConfig(placement, enabled = newEnabled))
            }
        )

        Text(
            text = "Network",
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = GuddiTextSecondary
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AdProvider.entries.forEach { provider ->
                FilterChip(
                    selected = selectedProvider == provider,
                    onClick = { onUpdate(draft.withPlacementConfig(placement, provider = provider)) },
                    label = {
                        Text(
                            text = provider.displayName,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GuddiRedPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = Color(0xFF1A1A24),
                        labelColor = GuddiTextSecondary
                    ),
                    modifier = Modifier.testTag("placement_${placement.key}_provider_${provider.name.lowercase()}")
                )
            }
        }

        Text(
            text = "Format",
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = GuddiTextSecondary
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AdFormat.entries.forEach { format ->
                FilterChip(
                    selected = selectedFormat == format,
                    onClick = { onUpdate(draft.withPlacementConfig(placement, format = format)) },
                    label = {
                        Text(
                            text = format.label,
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF2E5C9A),
                        selectedLabelColor = Color.White,
                        containerColor = Color(0xFF1A1A24),
                        labelColor = GuddiTextSecondary
                    ),
                    modifier = Modifier.testTag("placement_${placement.key}_format_${format.name.lowercase()}")
                )
            }
        }

        if (!formatCompatible) {
            Text(
                text = "Note: ${selectedProvider.displayName} does not natively serve ${selectedFormat.label}; fallback network will handle if enabled.",
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                color = Color(0xFFFFB300)
            )
        }
    }
}

@Composable
internal fun StepperControlRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = OutfitFontFamily,
            fontSize = 12.sp,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_dec")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label", tint = Color.White)
            }
            Text(
                text = valueText,
                fontFamily = BebasNeueFontFamily,
                fontSize = 16.sp,
                color = GuddiRedPrimary
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("${testTagPrefix}_inc")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label", tint = Color.White)
            }
        }
    }
}

@Composable
internal fun AdCodeTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
        },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = GuddiRedPrimary,
            unfocusedBorderColor = GuddiBorder,
            focusedContainerColor = GuddiSurfaceVariant,
            unfocusedContainerColor = GuddiSurfaceVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}
