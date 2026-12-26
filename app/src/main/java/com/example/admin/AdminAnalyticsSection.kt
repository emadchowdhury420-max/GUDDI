package com.example.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAnalyticsSection(
    events: List<AnalyticsEventRecord>,
    selectedRange: Step02DateRange,
    onSelectRange: (Step02DateRange) -> Unit,
    onRefresh: () -> Unit
) {
    val report = remember(events, selectedRange) {
        Step02AdminRepository.computeAnalyticsSummary(events, selectedRange)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_analytics_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("USER ACTIVITY & ANALYTICS", fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = Color.White)
                    Text("Real privacy-conscious anonymous events • No login required for viewers", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Analytics", tint = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Step02DateRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { onSelectRange(range) },
                        label = { Text(range.label, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuddiRedPrimary,
                            selectedLabelColor = Color.White,
                            labelColor = GuddiTextSecondary
                        )
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuddiSurfaceVariant)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFFFB300))
                Text(
                    text = "  Visitor counts are estimated from random local anonymous tokens (no PII, no cookies/login). Content, download, search, and ad counters are verified Firestore event records.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextSecondary
                )
            }
        }

        item {
            SectionLabel("VISITORS (ESTIMATED)")
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3
            ) {
                MetricTile("Total", "${report.totalVisitorsEstimated}", Modifier.weight(1f))
                MetricTile("Active Now", "${report.activeVisitorsNowEstimated}", Modifier.weight(1f), Color(0xFF00E676))
                MetricTile("Today", "${report.todayVisitorsEstimated}", Modifier.weight(1f))
                MetricTile("Yesterday", "${report.yesterdayVisitorsEstimated}", Modifier.weight(1f))
                MetricTile("Weekly", "${report.weeklyVisitorsEstimated}", Modifier.weight(1f))
                MetricTile("Monthly", "${report.monthlyVisitorsEstimated}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 2
            ) {
                MetricTile("Website Visitors", "${report.webVisitorsEstimated}", Modifier.weight(1f))
                MetricTile("Android Visitors", "${report.androidVisitorsEstimated}", Modifier.weight(1f))
                MetricTile("New Visitors", "${report.newVisitorsEstimated}", Modifier.weight(1f))
                MetricTile("Returning Visitors", "${report.returningVisitorsEstimated}", Modifier.weight(1f))
            }
        }

        item {
            SectionLabel("VERIFIED CONTENT & ENGAGEMENT EVENTS")
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3
            ) {
                MetricTile("Movie Views", "${report.movieViews}", Modifier.weight(1f))
                MetricTile("Series Views", "${report.seriesViews}", Modifier.weight(1f))
                MetricTile("Episode Views", "${report.episodeViews}", Modifier.weight(1f))
                MetricTile("Audio Plays", "${report.audioPlays}", Modifier.weight(1f))
                MetricTile("Category Clicks", "${report.categoryClicks}", Modifier.weight(1f))
                MetricTile("Searches", "${report.searchEvents}", Modifier.weight(1f))
                MetricTile("Download Clicks", "${report.downloadClicks}", Modifier.weight(1f))
                MetricTile("DL Completed", "${report.downloadsCompleted}", Modifier.weight(1f), Color(0xFF00E676))
                MetricTile("Ad Impressions", "${report.adImpressions}", Modifier.weight(1f))
                MetricTile("Ad Clicks", "${report.adClicks}", Modifier.weight(1f))
                MetricTile("Ad Completions", "${report.adCompletions}", Modifier.weight(1f), Color(0xFF00E676))
            }
        }

        item {
            AdminChartCard(
                title = "DAILY EVENT ACTIVITY",
                subtitle = "Last 14 active dates in selected range (${events.size} loaded events)",
                emptyText = "Events populate automatically as viewers browse Web and Android.",
                hasData = report.dailySeries.isNotEmpty()
            ) {
                Step02BarChart(
                    points = report.dailySeries.map { it.first to it.second.toDouble() },
                    barColor = GuddiRedPrimary
                )
            }
        }

        item { RankedListCard("TOP CONTENT", report.topContent, "No content views recorded yet.") }
        item { RankedListCard("TOP DOWNLOADS", report.topDownloads, "No download clicks recorded yet.") }
        item { RankedListCard("TOP CATEGORIES", report.topCategories, "No category clicks recorded yet.") }
    }
}

@Composable
private fun RankedListCard(
    title: String,
    items: List<Pair<String, Int>>,
    emptyMessage: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
        if (items.isEmpty()) {
            Text(emptyMessage, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
        } else {
            items.forEachIndexed { idx, (label, count) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${idx + 1}. $label",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "$count",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = GuddiRedPrimary
                    )
                }
            }
        }
    }
}
