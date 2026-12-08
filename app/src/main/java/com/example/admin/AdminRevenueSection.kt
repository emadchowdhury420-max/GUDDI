package com.example.admin

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBlue
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextPrimary
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminRevenueSection(
    state: AdminUiState,
    onSelectPeriod: (RevenuePeriod) -> Unit,
    onSyncNow: () -> Unit,
    onRefresh: () -> Unit,
    onSaveSettings: (RevenueSettingsConfig) -> Unit,
    onSaveManualRecord: (AdRevenueRecord) -> Unit,
    onCorrectManualRecord: (AdRevenueRecord, AdRevenueRecord, String) -> Unit,
    onApprovePayment: (PendingPaymentReviewItem) -> Unit,
    onRejectPayment: (PendingPaymentReviewItem, String) -> Unit,
    onUpdatePaymentSettings: (bkashNumber: String, bkashName: String, nagadNumber: String, nagadName: String) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val report = remember(
        state.revenuePeriod,
        state.adRevenueRecords,
        state.premiumSales,
        state.paymentRequests,
        state.networkSyncStatuses,
        state.revenueSettings
    ) {
        RevenueAggregator.summarize(
            period = state.revenuePeriod,
            adRecords = state.adRevenueRecords,
            premiumSales = state.premiumSales,
            paymentRequests = state.paymentRequests,
            syncStatuses = state.networkSyncStatuses,
            settings = state.revenueSettings
        )
    }

    val filteredAdRecords = remember(state.revenuePeriod, state.adRevenueRecords) {
        state.adRevenueRecords.filter { state.revenuePeriod.includesReportDate(it.reportDate) }
    }
    val filteredSales = remember(state.revenuePeriod, state.premiumSales) {
        state.premiumSales.filter { state.revenuePeriod.includesTimestamp(it.approvedAtMillis) }
    }
    val pendingPayments = remember(state.paymentRequests) {
        state.paymentRequests.filter { it.status.equals("PENDING", ignoreCase = true) }
    }

    var showManualDialog by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<AdRevenueRecord?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showPaymentSettingsDialog by remember { mutableStateOf(false) }
    var rejectingPayment by remember { mutableStateOf<PendingPaymentReviewItem?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_revenue_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Period Filter Bar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = "Revenue Tracking",
                            tint = GuddiRedPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "REVENUE & PREMIUM SALES",
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            color = GuddiTextPrimary
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("revenue_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh revenue data",
                            tint = GuddiTextPrimary
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RevenuePeriod.entries.forEach { period ->
                        FilterChip(
                            selected = state.revenuePeriod == period,
                            onClick = { onSelectPeriod(period) },
                            label = {
                                Text(
                                    text = period.label,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = GuddiTextPrimary,
                                labelColor = GuddiTextSecondary
                            ),
                            modifier = Modifier.testTag("revenue_period_${period.name.lowercase(Locale.US)}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSyncNow,
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("revenue_sync_now_btn")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SYNC APIS", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = { showManualDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("revenue_add_manual_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = GuddiTextPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("MANUAL ENTRY", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiTextPrimary)
                    }
                    OutlinedButton(
                        onClick = { showSettingsDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("revenue_settings_btn")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp), tint = GuddiTextPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("API & FX", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiTextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            val csv = RevenueCsvExporter.buildReportCsv(
                                period = state.revenuePeriod,
                                adRecords = state.adRevenueRecords,
                                premiumSales = state.premiumSales
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "GUDDI Revenue Report - ${state.revenuePeriod.label}")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export Revenue CSV"))
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("revenue_export_csv_btn")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = GuddiTextPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("EXPORT CSV", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiTextPrimary)
                    }
                }
            }
        }

        // 2. Executive Revenue KPI Cards
        item {
            val startSummary = report.networkSummaries[RevenueAdNetwork.START_IO]
            val adverticaSummary = report.networkSummaries[RevenueAdNetwork.ADVERTICA]
            val adsterraSummary = report.networkSummaries[RevenueAdNetwork.ADSTERRA]

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RevenueKpiCard(
                        title = "CONFIRMED AD REVENUE",
                        primaryValue = RevenueAggregator.formatUsd(report.totalConfirmedAdUsd),
                        subtitle = "API: ${RevenueAggregator.formatUsd(report.totalApiConfirmedAdUsd)} • Manual: ${RevenueAggregator.formatUsd(report.totalManualVerifiedAdUsd)}",
                        accent = GuddiGreen,
                        modifier = Modifier.weight(1f)
                    )
                    RevenueKpiCard(
                        title = "PREMIUM SALES (BDT)",
                        primaryValue = RevenueAggregator.formatBdt(report.approvedPremiumSalesBdt),
                        subtitle = "${report.approvedSalesCount} Approved • ${report.pendingPaymentsExcludedCount} Pending / ${report.rejectedPaymentsExcludedCount} Rejected excluded",
                        accent = GuddiGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RevenueKpiCard(
                        title = "START.IO (211277591)",
                        primaryValue = RevenueAggregator.formatUsd(startSummary?.totalConfirmedUsd ?: 0.0),
                        subtitle = "Est: ${RevenueAggregator.formatUsd(startSummary?.estimatedUsd ?: 0.0)} • ${startSummary?.recordCount ?: 0} rows",
                        accent = GuddiBlue,
                        modifier = Modifier.weight(1f)
                    )
                    RevenueKpiCard(
                        title = "ADVERTICA",
                        primaryValue = RevenueAggregator.formatUsd(adverticaSummary?.totalConfirmedUsd ?: 0.0),
                        subtitle = "Est: ${RevenueAggregator.formatUsd(adverticaSummary?.estimatedUsd ?: 0.0)} • ${adverticaSummary?.recordCount ?: 0} rows",
                        accent = GuddiBlue,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RevenueKpiCard(
                        title = "ADSTERRA (32678615)",
                        primaryValue = RevenueAggregator.formatUsd(adsterraSummary?.totalConfirmedUsd ?: 0.0),
                        subtitle = "Est: ${RevenueAggregator.formatUsd(adsterraSummary?.estimatedUsd ?: 0.0)} • ${adsterraSummary?.recordCount ?: 0} rows",
                        accent = GuddiBlue,
                        modifier = Modifier.weight(1f)
                    )
                    RevenueKpiCard(
                        title = "ESTIMATED AD REVENUE",
                        primaryValue = RevenueAggregator.formatUsd(report.totalEstimatedAdUsd),
                        subtitle = "Unconfirmed estimates (excluded from confirmed totals)",
                        accent = GuddiTextMuted,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Consolidated BDT card or explicit currency separation notice
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "CONSOLIDATED REVENUE & SYNC SUMMARY (${report.period.label.uppercase(Locale.US)})",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 16.sp,
                        color = GuddiTextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    if (report.consolidatedConfirmedBdt != null && report.usdToBdtRate != null) {
                        Text(
                            text = "Consolidated Confirmed Total: ${RevenueAggregator.formatBdt(report.consolidatedConfirmedBdt)} (at 1 USD = ৳${String.format(Locale.US, "%.2f", report.usdToBdtRate)} BDT)",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = GuddiGreen
                        )
                    } else {
                        Text(
                            text = "Confirmed Totals Kept by Currency: ${RevenueAggregator.formatUsd(report.totalConfirmedAdUsd)} USD (Ads) + ${RevenueAggregator.formatBdt(report.approvedPremiumSalesBdt)} BDT (Premium). Configure a verified FX rate in API & FX Settings to consolidate.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 12.sp,
                            color = GuddiTextSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Last Successful API Sync: ${formatMillis(report.lastSuccessSyncMillis)}",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
            }
        }

        // 3. Per-Network Integration & API Sync Cards
        item {
            Text(
                text = "AD NETWORK INTEGRATIONS & REPORTING STATUS",
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = GuddiTextPrimary
            )
        }

        items(RevenueAdNetwork.entries, key = { it.id }) { network ->
            val syncStatus = state.networkSyncStatuses.firstOrNull { it.network == network }
                ?: AdNetworkSyncStatus(network = network)
            val netSummary = report.networkSummaries[network]
            NetworkSyncStatusCard(
                network = network,
                syncStatus = syncStatus,
                summary = netSummary
            )
        }

        // 3.5 Payment Gateway Configuration (bKash & Nagad Official Settings)
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PAYMENT GATEWAYS & RECIPIENT ACCOUNTS",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 18.sp,
                        color = GuddiTextPrimary
                    )
                    Text(
                        text = "Official bKash Merchant Payment & Nagad Send Money routing.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = GuddiTextMuted
                    )
                }
                OutlinedButton(
                    onClick = { showPaymentSettingsDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GuddiRedPrimary),
                    modifier = Modifier.testTag("open_payment_settings_dialog_btn")
                ) {
                    Text("CONFIGURE", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = GuddiRedPrimary)
                }
            }

            Spacer(Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GuddiSurface)
                    .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // bKash Merchant Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.payment.OfficialBkashLogo(width = 54, height = 34)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "bKash Payment",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "MERCHANT ONLY",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = GuddiRedPrimary
                            )
                        }
                        Text(
                            text = if (state.paymentSettings.bkashMerchantNumber.isNotBlank()) {
                                "Merchant Number: ${state.paymentSettings.bkashMerchantNumber} (${state.paymentSettings.bkashMerchantName})"
                            } else {
                                "Merchant Number: NOT CONFIGURED (Tap Configure to set)"
                            },
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = if (state.paymentSettings.bkashMerchantNumber.isNotBlank()) GuddiGreen else GuddiGold
                        )
                    }
                }

                // Nagad Recipient Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.payment.OfficialNagadLogo(width = 54, height = 34)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Nagad Send Money",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "SEND MONEY ONLY",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = GuddiGold
                            )
                        }
                        Text(
                            text = "Recipient: ${state.paymentSettings.nagadRecipientNumber.ifBlank { "+8801817921821" }} (Account: ${state.paymentSettings.nagadRecipientAccountName})",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }
            }
        }

        // 4. Manual bKash / Nagad Payment Verification Queue
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "PENDING PREMIUM PAYMENT APPROVALS (${pendingPayments.size})",
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = GuddiTextPrimary
            )
            Text(
                text = "Only approved bKash / Nagad transactions are recorded as verified Premium Subscription sales.",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
        }

        if (pendingPayments.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "No pending bKash/Nagad payment requests waiting for approval.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                }
            }
        } else {
            items(pendingPayments, key = { "pending_${it.paymentId}" }) { payment ->
                PendingPaymentApprovalCard(
                    payment = payment,
                    onApprove = { onApprovePayment(payment) },
                    onRejectRequest = { rejectingPayment = payment }
                )
            }
        }

        // 5. Verified Premium Sales Ledger
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "VERIFIED PREMIUM SALES LEDGER (${filteredSales.size})",
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = GuddiTextPrimary
            )
        }

        if (filteredSales.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "No approved premium sales recorded in ${state.revenuePeriod.label}.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                }
            }
        } else {
            items(filteredSales, key = { "sale_${it.saleId}" }) { sale ->
                PremiumSaleRowCard(sale = sale)
            }
        }

        // 6. Ad Revenue Ledger & Audited Corrections
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "AD REVENUE LEDGER (${filteredAdRecords.size})",
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = GuddiTextPrimary
            )
        }

        if (filteredAdRecords.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "No ad revenue entries recorded for ${state.revenuePeriod.label}. Run Sync APIs once backend credentials are configured, or add a verified manual report entry.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextMuted
                    )
                }
            }
        } else {
            items(filteredAdRecords, key = { "adrev_${it.recordId}" }) { record ->
                AdRevenueRecordCard(
                    record = record,
                    onEditClick = { editingRecord = record }
                )
            }
        }
    }

    if (showManualDialog) {
        ManualRevenueEditorDialog(
            existing = null,
            onDismiss = { showManualDialog = false },
            onSave = { newRecord, _ ->
                showManualDialog = false
                onSaveManualRecord(newRecord)
            }
        )
    }

    editingRecord?.let { target ->
        ManualRevenueEditorDialog(
            existing = target,
            onDismiss = { editingRecord = null },
            onSave = { updatedRecord, reason ->
                editingRecord = null
                onCorrectManualRecord(target, updatedRecord, reason)
            }
        )
    }

    if (showSettingsDialog) {
        RevenueSettingsDialog(
            current = state.revenueSettings,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated ->
                showSettingsDialog = false
                onSaveSettings(updated)
            }
        )
    }

    rejectingPayment?.let { target ->
        RejectPaymentDialog(
            payment = target,
            onDismiss = { rejectingPayment = null },
            onConfirmReject = { reason ->
                rejectingPayment = null
                onRejectPayment(target, reason)
            }
        )
    }

    if (showPaymentSettingsDialog) {
        PaymentSettingsDialog(
            current = state.paymentSettings,
            onDismiss = { showPaymentSettingsDialog = false },
            onSave = { bkashNum, bkashName, nagadNum, nagadName ->
                showPaymentSettingsDialog = false
                onUpdatePaymentSettings(bkashNum, bkashName, nagadNum, nagadName)
            }
        )
    }
}

@Composable
private fun RevenueKpiCard(
    title: String,
    primaryValue: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(title, fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = GuddiTextMuted)
        Spacer(Modifier.height(2.dp))
        Text(primaryValue, fontFamily = BebasNeueFontFamily, fontSize = 24.sp, color = accent)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, fontFamily = OutfitFontFamily, fontSize = 11.sp, color = GuddiTextSecondary)
    }
}

@Composable
private fun NetworkSyncStatusCard(
    network: RevenueAdNetwork,
    syncStatus: AdNetworkSyncStatus,
    summary: NetworkRevenueSummary?
) {
    val badgeColor = when (syncStatus.apiStatus) {
        NetworkSyncState.ACTIVE_SYNCED -> GuddiGreen
        NetworkSyncState.MANUAL_ONLY -> GuddiGold
        NetworkSyncState.CREDENTIALS_MISSING,
        NetworkSyncState.API_UNAVAILABLE -> GuddiGold
        NetworkSyncState.SYNC_ERROR -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val adProvider = when (network) {
                RevenueAdNetwork.START_IO -> com.example.ads.AdProvider.START_IO
                RevenueAdNetwork.ADVERTICA -> com.example.ads.AdProvider.ADVERTICA
                RevenueAdNetwork.ADSTERRA -> com.example.ads.AdProvider.ADSTERRA
            }
            com.example.ads.OfficialAdNetworkLogo(
                provider = adProvider,
                width = 58,
                height = 32
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${network.displayName} • ${network.identifierLabel}",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = GuddiTextPrimary
                )
                Text(
                    text = network.placementsDescription,
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (syncStatus.apiStatus == NetworkSyncState.ACTIVE_SYNCED) {
                        Icons.Default.CheckCircle
                    } else {
                        Icons.Default.Warning
                    },
                    contentDescription = syncStatus.apiStatus.label,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = syncStatus.apiStatus.label,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = badgeColor
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = GuddiBorder)
        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricMiniColumn("Confirmed", RevenueAggregator.formatUsd(summary?.totalConfirmedUsd ?: 0.0))
            MetricMiniColumn("Estimated", RevenueAggregator.formatUsd(summary?.estimatedUsd ?: 0.0))
            MetricMiniColumn("Impressions", summary?.impressions?.toString() ?: "—")
            MetricMiniColumn("Clicks", summary?.clicks?.toString() ?: "—")
            MetricMiniColumn(
                "eCPM",
                summary?.weightedEcpmUsd?.let { String.format(Locale.US, "$%.2f", it) } ?: "—"
            )
        }

        val placements = summary?.placementBreakdown.orEmpty()
        if (placements.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Placements: " + placements.entries.joinToString(" | ") { (name, usd) ->
                    "$name: ${RevenueAggregator.formatUsd(usd)}"
                },
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextSecondary
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Endpoint: ${network.officialApiEndpoint} • Last Sync: ${formatMillis(syncStatus.lastSuccessAtMillis)}",
            fontFamily = OutfitFontFamily,
            fontSize = 10.sp,
            color = GuddiTextMuted
        )
        if (syncStatus.lastErrorMessage.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = syncStatus.lastErrorMessage,
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = badgeColor
            )
        }
    }
}

@Composable
private fun MetricMiniColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
        Text(value, fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GuddiTextPrimary)
    }
}

@Composable
private fun PendingPaymentApprovalCard(
    payment: PendingPaymentReviewItem,
    onApprove: () -> Unit,
    onRejectRequest: () -> Unit
) {
    val isNagad = payment.method.contains("Nagad", ignoreCase = true)
    val methodTitle = if (isNagad) "Nagad Send Money" else "bKash Payment"
    val ruleBadge = if (isNagad) "SEND MONEY ONLY" else "MERCHANT PAYMENT ONLY"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
            .padding(14.dp)
            .testTag("pending_payment_${payment.paymentId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isNagad) {
                    com.example.payment.OfficialNagadLogo(width = 46, height = 30)
                } else {
                    com.example.payment.OfficialBkashLogo(width = 46, height = 30)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = methodTitle,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    Text(
                        text = ruleBadge,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (isNagad) GuddiGold else GuddiRedPrimary
                    )
                }
            }

            Text(
                text = RevenueAggregator.formatBdt(payment.amount),
                fontFamily = BebasNeueFontFamily,
                fontSize = 20.sp,
                color = GuddiGold
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "${payment.planName} • TrxID: ${payment.transactionId}",
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = GuddiTextPrimary
        )
        Text(
            text = "User ID: ${payment.userId} • Submitted: ${formatMillis(payment.createdAtMillis)}",
            fontFamily = OutfitFontFamily,
            fontSize = 11.sp,
            color = GuddiTextMuted
        )

        if (payment.screenshotUrl.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(GuddiSurfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = GuddiGreen,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Receipt Attached: ${payment.screenshotUrl.take(30)}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiGreen
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onApprove,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen, contentColor = Color.Black),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("approve_payment_${payment.paymentId}")
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("APPROVE SALE", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
            }
            OutlinedButton(
                onClick = onRejectRequest,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("reject_payment_${payment.paymentId}")
            ) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(6.dp))
                Text("REJECT", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun PremiumSaleRowCard(sale: PremiumSaleRecord) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "${sale.subscriptionPackage} (${sale.paymentMethod})",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = GuddiTextPrimary
            )
            Text(
                text = RevenueAggregator.formatBdt(sale.approvedAmountBdt),
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = GuddiGreen
            )
        }
        Text(
            text = "User: ${sale.userId} • TrxRef: ${sale.transactionReference}",
            fontFamily = OutfitFontFamily,
            fontSize = 11.sp,
            color = GuddiTextSecondary
        )
        Text(
            text = "Duration: ${sale.durationDays} days • Approved: ${formatMillis(sale.approvedAtMillis)} • By: ${sale.approvedBy}",
            fontFamily = OutfitFontFamily,
            fontSize = 10.sp,
            color = GuddiTextMuted
        )
    }
}

@Composable
private fun AdRevenueRecordCard(
    record: AdRevenueRecord,
    onEditClick: () -> Unit
) {
    val badgeColor = when (record.verificationStatus) {
        RevenueVerificationStatus.API_CONFIRMED -> GuddiGreen
        RevenueVerificationStatus.MANUAL_VERIFIED -> GuddiBlue
        RevenueVerificationStatus.ESTIMATED -> GuddiGold
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuddiSurface)
            .border(1.dp, GuddiBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${record.network.displayName} • ${record.reportDate}",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = GuddiTextPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = record.verificationStatus.label.uppercase(Locale.US),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = badgeColor
                )
            }
            Text(
                text = "${record.placementName.ifBlank { record.network.identifierLabel }} • ${RevenueAggregator.formatUsd(record.revenueUsd)} ${record.currency}",
                fontFamily = OutfitFontFamily,
                fontSize = 12.sp,
                color = GuddiTextSecondary
            )
            val metricsParts = buildList {
                record.impressions?.let { add("Imp: $it") }
                record.clicks?.let { add("Clicks: $it") }
                record.ecpmUsd?.let { add("eCPM: $${String.format(Locale.US, "%.2f", it)}") }
                if (record.enteredBy.isNotBlank()) add("By: ${record.enteredBy}")
            }
            if (metricsParts.isNotEmpty()) {
                Text(
                    text = metricsParts.joinToString(" • "),
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    color = GuddiTextMuted
                )
            }
            if (record.isCorrected && record.correctionReason.isNotBlank()) {
                Text(
                    text = "Amended: ${record.correctionReason}",
                    fontFamily = OutfitFontFamily,
                    fontSize = 10.sp,
                    color = GuddiGold
                )
            }
        }

        if (record.verificationStatus == RevenueVerificationStatus.API_CONFIRMED) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "API confirmed records cannot be manually edited",
                tint = GuddiTextMuted,
                modifier = Modifier.padding(8.dp).size(18.dp)
            )
        } else {
            IconButton(
                onClick = onEditClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("edit_revenue_${record.recordId}")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Amend manual revenue record",
                    tint = GuddiTextPrimary
                )
            }
        }
    }
}

@Composable
private fun ManualRevenueEditorDialog(
    existing: AdRevenueRecord?,
    onDismiss: () -> Unit,
    onSave: (AdRevenueRecord, String) -> Unit
) {
    var selectedNetwork by remember { mutableStateOf(existing?.network ?: RevenueAdNetwork.ADVERTICA) }
    var placement by remember { mutableStateOf(existing?.placementName ?: "") }
    var reportDate by remember { mutableStateOf(existing?.reportDate?.ifBlank { RevenuePeriod.todayYyyyMmDd() } ?: RevenuePeriod.todayYyyyMmDd()) }
    var revenueUsdText by remember { mutableStateOf(existing?.revenueUsd?.toString() ?: "") }
    var impressionsText by remember { mutableStateOf(existing?.impressions?.toString() ?: "") }
    var clicksText by remember { mutableStateOf(existing?.clicks?.toString() ?: "") }
    var verificationStatus by remember {
        mutableStateOf(
            existing?.verificationStatus?.takeIf { it != RevenueVerificationStatus.API_CONFIRMED }
                ?: RevenueVerificationStatus.MANUAL_VERIFIED
        )
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var correctionReason by remember { mutableStateOf("") }

    val parsedAmount = revenueUsdText.toDoubleOrNull()
    val validDate = Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(reportDate.trim())
    val validReason = existing == null || correctionReason.trim().length >= 3
    val canSubmit = parsedAmount != null && parsedAmount >= 0.0 && validDate && validReason

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = {
            Text(
                text = if (existing == null) "ADD MANUAL AD REVENUE" else "CORRECT MANUAL REVENUE",
                fontFamily = BebasNeueFontFamily,
                fontSize = 20.sp,
                color = GuddiTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Ad Network", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RevenueAdNetwork.entries.forEach { net ->
                        FilterChip(
                            selected = selectedNetwork == net,
                            onClick = { selectedNetwork = net },
                            label = { Text(net.displayName, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = GuddiTextPrimary
                            )
                        )
                    }
                }

                Text("Classification", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        RevenueVerificationStatus.MANUAL_VERIFIED,
                        RevenueVerificationStatus.ESTIMATED
                    ).forEach { statusOpt ->
                        FilterChip(
                            selected = verificationStatus == statusOpt,
                            onClick = { verificationStatus = statusOpt },
                            label = { Text(statusOpt.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiBlue,
                                selectedLabelColor = GuddiTextPrimary
                            )
                        )
                    }
                }

                RevenueInputField(
                    value = reportDate,
                    onValueChange = { reportDate = it },
                    label = "Report Date (YYYY-MM-DD)"
                )
                RevenueInputField(
                    value = revenueUsdText,
                    onValueChange = { revenueUsdText = it },
                    label = "Revenue (USD)",
                    keyboardType = KeyboardType.Decimal
                )
                RevenueInputField(
                    value = placement,
                    onValueChange = { placement = it },
                    label = "Placement (optional, e.g. Smartlink_2)"
                )
                RevenueInputField(
                    value = impressionsText,
                    onValueChange = { impressionsText = it },
                    label = "Impressions (optional)",
                    keyboardType = KeyboardType.Number
                )
                RevenueInputField(
                    value = clicksText,
                    onValueChange = { clicksText = it },
                    label = "Clicks (optional)",
                    keyboardType = KeyboardType.Number
                )
                RevenueInputField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Notes / Statement Reference"
                )
                if (existing != null) {
                    RevenueInputField(
                        value = correctionReason,
                        onValueChange = { correctionReason = it },
                        label = "Audit Correction Reason (min 3 chars)*"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = parsedAmount ?: 0.0
                    val imp = impressionsText.trim().toLongOrNull()
                    val clicks = clicksText.trim().toLongOrNull()
                    val computedEcpm = if (imp != null && imp > 0L) (amount / imp.toDouble()) * 1000.0 else existing?.ecpmUsd
                    val updated = AdRevenueRecord(
                        recordId = existing?.recordId ?: "",
                        network = selectedNetwork,
                        placementName = placement.trim().ifBlank { selectedNetwork.identifierLabel },
                        reportDate = reportDate.trim(),
                        currency = "USD",
                        revenueUsd = amount,
                        verificationStatus = verificationStatus,
                        impressions = imp,
                        clicks = clicks,
                        ecpmUsd = computedEcpm,
                        notes = notes.trim()
                    )
                    onSave(updated, correctionReason.trim())
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = GuddiTextMuted)
            }
        }
    )
}

@Composable
private fun RevenueSettingsDialog(
    current: RevenueSettingsConfig,
    onDismiss: () -> Unit,
    onSave: (RevenueSettingsConfig) -> Unit
) {
    var endpointUrl by remember { mutableStateOf(current.backendSyncEndpointUrl) }
    var fxRateText by remember { mutableStateOf(current.usdToBdtRate?.toString() ?: "") }
    val trimmedUrl = endpointUrl.trim()
    val urlValid = trimmedUrl.isEmpty() || RevenueSyncClient.isValidTrustedBackendUrl(trimmedUrl)
    val parsedFx = fxRateText.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    val fxValid = fxRateText.trim().isEmpty() || (parsedFx != null && parsedFx > 0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = {
            Text(
                text = "TRUSTED API SYNC & FX SETTINGS",
                fontFamily = BebasNeueFontFamily,
                fontSize = 20.sp,
                color = GuddiTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ad network API keys remain strictly server-side in Cloud Functions. Enter your deployed HTTPS syncAdRevenue Cloud Function URL below.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextSecondary
                )
                RevenueInputField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = "Backend Sync HTTPS URL"
                )
                RevenueInputField(
                    value = fxRateText,
                    onValueChange = { fxRateText = it },
                    label = "Optional USD -> BDT Rate (e.g. 120.0)",
                    keyboardType = KeyboardType.Decimal
                )
                if (!urlValid) {
                    Text(
                        text = "URL must be a valid external https:// endpoint.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        current.copy(
                            backendSyncEndpointUrl = trimmedUrl,
                            usdToBdtRate = parsedFx
                        )
                    )
                },
                enabled = urlValid && fxValid,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text("SAVE SETTINGS", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = GuddiTextMuted)
            }
        }
    )
}

@Composable
private fun RejectPaymentDialog(
    payment: PendingPaymentReviewItem,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember { mutableStateOf("Transaction ID could not be verified.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = {
            Text("REJECT PAYMENT?", fontFamily = BebasNeueFontFamily, color = GuddiTextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reject ${payment.method} TrxID ${payment.transactionId} (৳${payment.amount.toInt()})? Rejected payments are excluded from Premium Sales revenue.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextSecondary
                )
                RevenueInputField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Rejection Reason"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReject(reason) },
                enabled = reason.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("CONFIRM REJECT", fontFamily = BebasNeueFontFamily)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = GuddiTextMuted)
            }
        }
    )
}

@Composable
private fun RevenueInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GuddiRedPrimary,
            unfocusedBorderColor = GuddiBorder,
            focusedTextColor = GuddiTextPrimary,
            unfocusedTextColor = GuddiTextPrimary,
            focusedLabelColor = GuddiTextSecondary,
            unfocusedLabelColor = GuddiTextMuted,
            cursorColor = GuddiRedPrimary,
            focusedContainerColor = GuddiSurfaceVariant,
            unfocusedContainerColor = GuddiSurfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun formatMillis(millis: Long?): String {
    if (millis == null || millis <= 0L) return "Never synced"
    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
    return fmt.format(Date(millis))
}

@Composable
private fun PaymentSettingsDialog(
    current: com.example.payment.PaymentSettingsConfig,
    onDismiss: () -> Unit,
    onSave: (bkashNumber: String, bkashName: String, nagadNumber: String, nagadName: String) -> Unit
) {
    var bkashNum by remember { mutableStateOf(current.bkashMerchantNumber) }
    var bkashName by remember { mutableStateOf(current.bkashMerchantName) }
    var nagadNum by remember { mutableStateOf(current.nagadRecipientNumber.ifBlank { "+8801817921821" }) }
    var nagadName by remember { mutableStateOf(current.nagadRecipientAccountName.ifBlank { "GUDDI" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "PAYMENT GATEWAY CONFIGURATION",
                fontFamily = BebasNeueFontFamily,
                fontSize = 20.sp,
                color = GuddiTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // bKash Merchant
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.example.payment.OfficialBkashLogo(width = 46, height = 28)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "bKash (Merchant Payment Only)",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
                RevenueInputField(
                    value = bkashNum,
                    onValueChange = { bkashNum = it },
                    label = "bKash Merchant Account Number (Changeable)",
                    keyboardType = KeyboardType.Phone
                )
                RevenueInputField(
                    value = bkashName,
                    onValueChange = { bkashName = it },
                    label = "bKash Merchant Display Name (e.g. GUDDI)"
                )

                Spacer(Modifier.height(4.dp))

                // Nagad Send Money
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.example.payment.OfficialNagadLogo(width = 46, height = 28)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Nagad (Send Money Only)",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
                RevenueInputField(
                    value = nagadNum,
                    onValueChange = { nagadNum = it },
                    label = "Nagad Recipient Number (+8801817921821)",
                    keyboardType = KeyboardType.Phone
                )
                RevenueInputField(
                    value = nagadName,
                    onValueChange = { nagadName = it },
                    label = "Nagad Account Name (GUDDI)"
                )

                Text(
                    text = "Rule Enforcement: bKash is strictly Payment (Merchant) only. Nagad is strictly Send Money only. Number changes take effect immediately across all user screens.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(bkashNum.trim(), bkashName.trim(), nagadNum.trim(), nagadName.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("save_payment_settings_btn")
            ) {
                Text("SAVE GATEWAY SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = GuddiTextMuted)
            }
        },
        containerColor = GuddiSurface
    )
}
