package com.example.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardStep02Section(
    state: AdminUiState,
    onSelectDateRange: (Step02DateRange) -> Unit,
    onNavigate: (AdminSection) -> Unit,
    onQuickAddContent: () -> Unit,
    onRefresh: () -> Unit
) {
    val analytics = remember(state.analyticsEvents, state.step02DateRange) {
        Step02AdminRepository.computeAnalyticsSummary(state.analyticsEvents, state.step02DateRange)
    }
    val income = remember(state.incomeRecords, state.incomePayments, state.step02DateRange) {
        Step02AdminRepository.computeIncomeSummary(state.incomeRecords, state.incomePayments, state.step02DateRange)
    }

    val totalMovies = state.contentList.count { it.contentType.equals("MOVIE", true) }
    val totalSeries = state.contentList.count {
        it.contentType.equals("SERIES", true) || it.contentType.equals("DRAMA", true)
    }
    val totalSeasons = state.allSeasonsCount.coerceAtLeast(state.seasons.size)
    val totalEpisodes = state.allEpisodesCount.coerceAtLeast(state.episodes.size)
    val totalAudio = state.bhootAudioCount
    val totalCategories = state.categoriesCount
    val totalVideoViews = analytics.movieViews + analytics.seriesViews + analytics.episodeViews
    val recentlyPublished = state.contentList.filter { it.isPublished }.take(6)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_step02_dashboard"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header & Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COMMAND DASHBOARD",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 22.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Real Firestore metrics • Zero dummy data • Visitors marked as estimated tokens",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("admin_dashboard_refresh_btn")) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Dashboard", tint = Color.White)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onQuickAddContent,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_quick_add_content_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("QUICK ADD CONTENT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
                OutlinedButton(
                    onClick = { onNavigate(AdminSection.ADS) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_quick_ad_settings_btn")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = GuddiRedPrimary, modifier = Modifier.padding(end = 4.dp))
                    Text("AD SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                }
            }
        }

        // Date Range Filter
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Step02DateRange.entries.forEach { range ->
                    FilterChip(
                        selected = state.step02DateRange == range,
                        onClick = { onSelectDateRange(range) },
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

        // Audience & Visitors
        item {
            SectionLabel("AUDIENCE & VISITORS (ESTIMATED BY ANONYMOUS TOKENS)")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3
            ) {
                MetricTile("Total Visitors", "${analytics.totalVisitorsEstimated}", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
                MetricTile("Active Now", "${analytics.activeVisitorsNowEstimated}", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
                MetricTile("Today", "${analytics.todayVisitorsEstimated}", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
                MetricTile("Yesterday", "${analytics.yesterdayVisitorsEstimated}", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
                MetricTile("Weekly", "${analytics.weeklyVisitorsEstimated}", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
                MetricTile("Monthly", "${analytics.monthlyVisitorsEstimated}", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
            }
        }

        // Catalog Counts
        item {
            SectionLabel("PLATFORM CATALOG")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3
            ) {
                MetricTile("Movies", "$totalMovies", Modifier.weight(1f)) { onNavigate(AdminSection.MOVIES) }
                MetricTile("Web Series", "$totalSeries", Modifier.weight(1f)) { onNavigate(AdminSection.SERIES) }
                MetricTile("Seasons", "$totalSeasons", Modifier.weight(1f)) { onNavigate(AdminSection.SERIES) }
                MetricTile("Episodes", "$totalEpisodes", Modifier.weight(1f)) { onNavigate(AdminSection.SERIES) }
                MetricTile("Audio Stories", "$totalAudio", Modifier.weight(1f)) { onNavigate(AdminSection.AUDIO) }
                MetricTile("Categories", "$totalCategories", Modifier.weight(1f)) { onNavigate(AdminSection.CATEGORIES) }
            }
        }

        // Engagement & Ads
        item {
            SectionLabel("ENGAGEMENT & ADS (${state.step02DateRange.label.uppercase(Locale.US)})")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                MetricTile("Video Views", "$totalVideoViews", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
                MetricTile("Downloads", "${analytics.downloadClicks}", Modifier.weight(1f)) { onNavigate(AdminSection.ANALYTICS) }
                MetricTile("Ad Impressions", "${analytics.adImpressions}", Modifier.weight(1f)) { onNavigate(AdminSection.ADS) }
                MetricTile("Ad Clicks", "${analytics.adClicks}", Modifier.weight(1f)) { onNavigate(AdminSection.ADS) }
            }
        }

        // Income Overview (Owner Only)
        item {
            SectionLabel("INCOME & PAYMENTS (CONFIRMED / RECORDED ONLY)")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3
            ) {
                MetricTile("Today", formatMoney(income.todayIncome), Modifier.weight(1f), Color(0xFF00E676)) { onNavigate(AdminSection.INCOME) }
                MetricTile("Monthly", formatMoney(income.monthlyIncome), Modifier.weight(1f), Color(0xFF00E676)) { onNavigate(AdminSection.INCOME) }
                MetricTile("Total Income", formatMoney(income.totalConfirmedIncome), Modifier.weight(1f), Color(0xFF00E676)) { onNavigate(AdminSection.INCOME) }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("Pending Payments", formatMoney(income.pendingPayments), Modifier.weight(1f), Color(0xFFFFB300)) { onNavigate(AdminSection.INCOME) }
                MetricTile("Received Payments", formatMoney(income.receivedPayments), Modifier.weight(1f), Color(0xFF00E676)) { onNavigate(AdminSection.INCOME) }
            }
        }

        // Activity & Income Graphs
        item {
            AdminChartCard(
                title = "ACTIVITY EVENTS GRAPH",
                subtitle = "Verified anonymous events recorded in Firestore",
                emptyText = "No analytics events recorded for this period yet.",
                hasData = analytics.dailySeries.isNotEmpty()
            ) {
                Step02BarChart(
                    points = analytics.dailySeries.map { it.first to it.second.toDouble() },
                    barColor = GuddiRedPrimary
                )
            }
        }

        item {
            AdminChartCard(
                title = "INCOME TREND GRAPH",
                subtitle = "Recorded confirmed income per day",
                emptyText = "No confirmed income records logged for this period yet.",
                hasData = income.dailyTrend.isNotEmpty()
            ) {
                Step02LineChart(
                    points = income.dailyTrend,
                    lineColor = Color(0xFF00E676)
                )
            }
        }

        // Recently Published Content
        item {
            SectionLabel("RECENTLY PUBLISHED CONTENT")
        }
        if (recentlyPublished.isEmpty()) {
            item {
                EmptyHintCard("No published titles yet. Use Quick Add Content to publish.")
            }
        } else {
            items(recentlyPublished, key = { "pub_${it.contentId}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            if (item.contentType.equals("SERIES", true) || item.contentType.equals("DRAMA", true)) {
                                onNavigate(AdminSection.SERIES)
                            } else {
                                onNavigate(AdminSection.MOVIES)
                            }
                        }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${item.contentType} • ${item.releaseYear} • ${item.quality}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
                    }
                    Text(
                        if (item.isFeatured) "FEATURED" else "LIVE",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (item.isFeatured) Color(0xFFFFB300) else Color(0xFF00E676)
                    )
                }
            }
        }

        // Recent Activity / Audit Logs
        item {
            Spacer(Modifier.height(4.dp))
            SectionLabel("RECENT ADMIN ACTIVITY")
        }
        if (state.auditLogs.isEmpty()) {
            item { EmptyHintCard("No admin activity logged yet.") }
        } else {
            items(state.auditLogs.take(8), key = { "dash_log_${it.logId}" }) { log ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurfaceVariant)
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = GuddiRedPrimary)
                        Text(log.timestampLabel, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                    }
                    Text(log.details, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        fontFamily = BebasNeueFontFamily,
        fontSize = 16.sp,
        letterSpacing = 0.8.sp,
        color = Color.White
    )
}

@Composable
internal fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = GuddiRedPrimary,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp)
    ) {
        Text(value, fontFamily = BebasNeueFontFamily, fontSize = 24.sp, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun EmptyHintCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurfaceVariant)
            .padding(14.dp)
    ) {
        Text(text, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
    }
}

@Composable
internal fun AdminChartCard(
    title: String,
    subtitle: String,
    emptyText: String,
    hasData: Boolean = false,
    chart: @Composable () -> Unit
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
        Text(subtitle, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextMuted)
        Box(modifier = Modifier.fillMaxWidth()) {
            chart()
        }
        if (!hasData) {
            Text(
                text = emptyText,
                fontFamily = OutfitFontFamily,
                fontSize = 10.sp,
                color = GuddiTextMuted.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
internal fun Step02BarChart(
    points: List<Pair<String, Double>>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(GuddiSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text("No data points recorded", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
        }
        return
    }
    val maxVal = (points.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(top = 6.dp)
        ) {
            val count = points.size
            val slotW = size.width / count.toFloat()
            val barW = (slotW * 0.62f).coerceAtLeast(6f)
            points.forEachIndexed { idx, (_, value) ->
                val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                val barH = (size.height * ratio).coerceAtLeast(4f)
                val left = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, size.height - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().first, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
            if (points.size > 2) {
                Text(points[points.size / 2].first, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
            }
            Text(points.last().first, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
        }
    }
}

@Composable
internal fun Step02LineChart(
    points: List<Pair<String, Double>>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(GuddiSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text("No income trend data recorded", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
        }
        return
    }
    val maxVal = (points.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            val stepX = if (points.size <= 1) 0f else size.width / (points.size - 1).toFloat()
            val path = Path()
            points.forEachIndexed { idx, (_, value) ->
                val x = if (points.size <= 1) size.width / 2f else idx * stepX
                val y = size.height - ((value / maxVal).toFloat().coerceIn(0f, 1f) * size.height)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                drawCircle(color = lineColor, radius = 6f, center = Offset(x, y))
            }
            if (points.size > 1) {
                drawPath(path = path, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().first, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
            Text(points.last().first, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
        }
    }
}

internal fun formatMoney(value: Double, currency: String = "USD"): String {
    val sym = if (currency.equals("BDT", true)) "৳" else "$"
    return String.format(Locale.US, "%s%.2f", sym, value)
}
