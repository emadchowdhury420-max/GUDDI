package com.example.support

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily

@Composable
fun FaqCenterSection(
    faqs: List<SupportFaqRecord>,
    onOpenNewTicket: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var expandedFaqId by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(faqs) {
        faqs.map { it.category }.distinct()
    }

    val filteredFaqs = remember(faqs, searchQuery, selectedCategory) {
        val clean = searchQuery.trim()
        faqs.filter { faq ->
            val matchesCat = selectedCategory == null || faq.category.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = clean.isBlank() ||
                faq.question.contains(clean, ignoreCase = true) ||
                faq.answer.contains(clean, ignoreCase = true) ||
                faq.category.contains(clean, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("faq_center_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search FAQs", tint = GuddiTextMuted)
                },
                placeholder = { Text("Search FAQs (e.g., Streaming, Quality, Offline, Playback)", fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                singleLine = true,
                colors = supportFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("faq_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${faqs.size})", fontFamily = OutfitFontFamily, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GuddiRedPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = GuddiSurfaceVariant,
                        labelColor = GuddiTextSecondary
                    )
                )
                availableCategories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat, fontFamily = OutfitFontFamily, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = GuddiSurfaceVariant,
                            labelColor = GuddiTextSecondary
                        )
                    )
                }
            }
        }

        if (filteredFaqs.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No matching FAQ articles found.", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Try another keyword or submit a direct ticket to GUDDI Support.", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                }
            }
        } else {
            items(filteredFaqs, key = { it.faqId }) { faq ->
                val isExpanded = expandedFaqId == faq.faqId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(14.dp))
                        .clickable { expandedFaqId = if (isExpanded) null else faq.faqId }
                        .padding(14.dp)
                        .testTag("faq_item_${faq.faqId}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.HelpOutline, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(faq.category.uppercase(), fontFamily = OutfitFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = GuddiRedPrimary)
                                Text(faq.question, fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                            }
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expand FAQ",
                            tint = GuddiTextMuted
                        )
                    }
                    if (isExpanded) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = faq.answer,
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onOpenNewTicket,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("faq_submit_ticket_cta")
            ) {
                Text("STILL NEED HELP? OPEN A SUPPORT TICKET", fontFamily = BebasNeueFontFamily, fontSize = 15.sp)
            }
        }
    }
}
