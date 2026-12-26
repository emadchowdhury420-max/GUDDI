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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun AdminHomepageSection(
    platformSettings: PlatformSettingsConfig,
    isReadOnlyPreview: Boolean,
    bannersCount: Int,
    onSaveSections: (List<HomepageSectionConfig>) -> Unit,
    onOpenBanners: () -> Unit
) {
    var sections by remember(platformSettings.homepageSections) {
        mutableStateOf(
            platformSettings.homepageSections
                .sortedBy { it.order }
                .ifEmpty { HomepageSectionConfig.DEFAULTS }
        )
    }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(platformSettings.homepageSections) {
        if (platformSettings.homepageSections.isNotEmpty()) {
            sections = platformSettings.homepageSections.sortedBy { it.order }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_homepage_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("HOMEPAGE MANAGEMENT", fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = Color.White)
            Text(
                "Control visibility, titles, and display order of homepage sections synced across Website and Android.",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = GuddiTextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onOpenBanners,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ViewCarousel, contentDescription = null, tint = GuddiRedPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("HERO BANNERS ($bannersCount)", fontFamily = BebasNeueFontFamily, color = Color.White)
                }
                Button(
                    onClick = { onSaveSections(sections.mapIndexed { i, s -> s.copy(order = i + 1) }) },
                    enabled = !isReadOnlyPreview,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_homepage_sections_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("SAVE LAYOUT", fontFamily = BebasNeueFontFamily)
                }
            }
        }

        itemsIndexed(sections, key = { _, s -> s.key }) { idx, sec ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "#${idx + 1}  ${sec.title}",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (sec.enabled) Color.White else GuddiTextMuted
                    )
                    Text(
                        "Key: ${sec.key} • ${if (sec.enabled) "Visible" else "Hidden"}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
                IconButton(
                    onClick = {
                        if (idx > 0) {
                            val copy = sections.toMutableList()
                            val temp = copy[idx - 1]
                            copy[idx - 1] = copy[idx]
                            copy[idx] = temp
                            sections = copy
                        }
                    },
                    enabled = idx > 0 && !isReadOnlyPreview
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = if (idx > 0) Color.White else GuddiTextMuted)
                }
                IconButton(
                    onClick = {
                        if (idx < sections.lastIndex) {
                            val copy = sections.toMutableList()
                            val temp = copy[idx + 1]
                            copy[idx + 1] = copy[idx]
                            copy[idx] = temp
                            sections = copy
                        }
                    },
                    enabled = idx < sections.lastIndex && !isReadOnlyPreview
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = if (idx < sections.lastIndex) Color.White else GuddiTextMuted)
                }
                IconButton(
                    onClick = { editingIndex = idx },
                    enabled = !isReadOnlyPreview
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Section Title", tint = Color.White)
                }
                Switch(
                    checked = sec.enabled,
                    onCheckedChange = { checked ->
                        if (!isReadOnlyPreview) {
                            sections = sections.mapIndexed { i, item ->
                                if (i == idx) item.copy(enabled = checked) else item
                            }
                        }
                    },
                    enabled = !isReadOnlyPreview,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                )
            }
        }
    }

    editingIndex?.let { idx ->
        val target = sections.getOrNull(idx)
        if (target != null) {
            var titleDraft by remember(target.key) { mutableStateOf(target.title) }
            AlertDialog(
                onDismissRequest = { editingIndex = null },
                containerColor = GuddiSurface,
                title = { Text("EDIT SECTION TITLE", fontFamily = BebasNeueFontFamily, color = Color.White) },
                text = {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Section Heading", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GuddiRedPrimary,
                            unfocusedBorderColor = GuddiBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            sections = sections.mapIndexed { i, item ->
                                if (i == idx) item.copy(title = titleDraft.trim().ifBlank { item.title }) else item
                            }
                            editingIndex = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                    ) {
                        Text("APPLY", fontFamily = BebasNeueFontFamily)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingIndex = null }) {
                        Text("CANCEL", color = GuddiTextMuted)
                    }
                }
            )
        }
    }
}
