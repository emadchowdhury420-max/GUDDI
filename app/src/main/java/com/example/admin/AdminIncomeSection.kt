package com.example.admin

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminIncomeSection(
    records: List<IncomeRecord>,
    payments: List<IncomePaymentRecord>,
    selectedRange: Step02DateRange,
    isReadOnlyPreview: Boolean,
    onSelectRange: (Step02DateRange) -> Unit,
    onSaveRecord: (IncomeRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onSavePayment: (IncomePaymentRecord) -> Unit,
    onDeletePayment: (String) -> Unit,
    onExportStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val summary = remember(records, payments, selectedRange) {
        Step02AdminRepository.computeIncomeSummary(records, payments, selectedRange)
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0=Overview/Records, 1=Payments
    var editingRecord by remember { mutableStateOf<IncomeRecord?>(null) }
    var showNewRecord by remember { mutableStateOf(false) }
    var editingPayment by remember { mutableStateOf<IncomePaymentRecord?>(null) }
    var showNewPayment by remember { mutableStateOf(false) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(buildIncomeCsv(records, payments).toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onExportStatus("Exported Income Report CSV.")
            }.onFailure {
                onExportStatus("CSV export failed: ${it.localizedMessage}")
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val pdf = buildIncomePdf(summary, records, payments, selectedRange.label)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    pdf.writeTo(out)
                }
                pdf.close()
            }.onSuccess {
                onExportStatus("Exported Income Report PDF.")
            }.onFailure {
                onExportStatus("PDF export failed: ${it.localizedMessage}")
            }
        }
    }

    val filteredRecords = remember(records, selectedRange) {
        records.filter { selectedRange.matchesDateKey(it.reportDate) }
    }
    val filteredPayments = remember(payments, selectedRange) {
        payments.filter { selectedRange.matchesDateKey(it.paymentDate) }
    }
    val allCurrencies = remember(filteredRecords, filteredPayments) {
        (filteredRecords.map { it.currency.trim().uppercase(Locale.US) } +
            filteredPayments.map { it.currency.trim().uppercase(Locale.US) })
            .filter { it.isNotBlank() }
            .distinct()
    }
    val primaryCurrency = if (allCurrencies.size == 1) allCurrencies.first() else "USD"
    val hasMixedCurrencies = allCurrencies.size > 1

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_income_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("INCOME TRACKING (OWNER ONLY)", fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = Color.White)
            Text(
                "Estimated, Confirmed, Pending, and Received figures are strictly separated. Zero fabricated revenue.",
                fontFamily = OutfitFontFamily,
                fontSize = 11.sp,
                color = GuddiTextMuted
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { csvLauncher.launch("guddi_income_${todayIso()}.csv") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = GuddiRedPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("EXPORT CSV", fontFamily = BebasNeueFontFamily, color = Color.White)
                }
                OutlinedButton(
                    onClick = { pdfLauncher.launch("guddi_income_${todayIso()}.pdf") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = GuddiRedPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("EXPORT PDF", fontFamily = BebasNeueFontFamily, color = Color.White)
                }
            }
        }

        item {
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
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                    )
                }
            }
        }

        if (hasMixedCurrencies) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF332200))
                        .border(1.dp, Color(0xFFFFB300), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Mixed currencies detected (${allCurrencies.joinToString(", ")}). KPI tiles show un-converted sums — review individual rows or filter records in the same currency for exact totals.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        color = Color(0xFFFFECB3)
                    )
                }
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 2
            ) {
                MetricTile("Estimated Revenue", formatMoney(summary.totalEstimatedRevenue, primaryCurrency), Modifier.weight(1f), Color(0xFFFFB300))
                MetricTile("Confirmed Income", formatMoney(summary.totalConfirmedIncome, primaryCurrency), Modifier.weight(1f), Color(0xFF00E676))
                MetricTile("Pending Payments", formatMoney(summary.pendingPayments, primaryCurrency), Modifier.weight(1f), Color(0xFFFFB300))
                MetricTile("Received Payments", formatMoney(summary.receivedPayments, primaryCurrency), Modifier.weight(1f), Color(0xFF00E676))
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3
            ) {
                MetricTile("Today", formatMoney(summary.todayIncome, primaryCurrency), Modifier.weight(1f))
                MetricTile("Yesterday", formatMoney(summary.yesterdayIncome, primaryCurrency), Modifier.weight(1f))
                MetricTile("Weekly", formatMoney(summary.weeklyIncome, primaryCurrency), Modifier.weight(1f))
                MetricTile("Monthly", formatMoney(summary.monthlyIncome, primaryCurrency), Modifier.weight(1f))
                MetricTile("Yearly", formatMoney(summary.yearlyIncome, primaryCurrency), Modifier.weight(1f))
            }
        }

        item {
            AdminChartCard(
                title = "CONFIRMED INCOME TREND",
                subtitle = "Network-verified/recorded confirmed amounts by date ($primaryCurrency)",
                emptyText = "Add real ad network income entries below to visualize trends.",
                hasData = summary.dailyTrend.isNotEmpty()
            ) {
                Step02LineChart(summary.dailyTrend, Color(0xFF00E676))
            }
        }

        if (summary.networkBreakdown.isNotEmpty()) {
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
                    Text("NETWORK-WISE CONFIRMED INCOME", fontFamily = BebasNeueFontFamily, fontSize = 16.sp, color = Color.White)
                    summary.networkBreakdown.forEach { (net, amt) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(net, fontFamily = OutfitFontFamily, fontSize = 12.sp, color = Color.White)
                            Text(formatMoney(amt), fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E676))
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Income Records (${filteredRecords.size})", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Payments (${filteredPayments.size})", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                )
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { if (activeTab == 0) showNewRecord = true else showNewPayment = true },
                    enabled = !isReadOnlyPreview,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("add_income_entry_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("ADD", fontFamily = BebasNeueFontFamily)
                }
            }
        }

        if (activeTab == 0) {
            if (filteredRecords.isEmpty()) {
                item { EmptyHintCard("No income records in this period yet.") }
            } else {
                items(filteredRecords, key = { it.recordId }) { rec ->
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
                            Text("${rec.networkName} • ${rec.reportDate}", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                            Text(
                                "Est: ${formatMoney(rec.estimatedAmount, rec.currency)}  |  Conf: ${formatMoney(rec.confirmedAmount, rec.currency)}",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xFF00E676)
                            )
                            if (rec.notes.isNotBlank()) {
                                Text(rec.notes, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                            }
                        }
                        IconButton(onClick = { editingRecord = rec }, enabled = !isReadOnlyPreview) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Income", tint = Color.White)
                        }
                        IconButton(onClick = { onDeleteRecord(rec.recordId) }, enabled = !isReadOnlyPreview) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Income", tint = Color(0xFFFF5252))
                        }
                    }
                }
            }
        } else {
            if (filteredPayments.isEmpty()) {
                item { EmptyHintCard("No payment records in this period yet.") }
            } else {
                items(filteredPayments, key = { it.paymentId }) { pay ->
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
                            Text("${pay.networkName} • ${pay.paymentDate}", fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                            Text(
                                "${formatMoney(pay.amount, pay.currency)} • ${pay.status}",
                                fontFamily = OutfitFontFamily,
                                fontSize = 11.sp,
                                color = if (pay.status.equals("RECEIVED", true)) Color(0xFF00E676) else Color(0xFFFFB300)
                            )
                            if (pay.notes.isNotBlank()) {
                                Text(pay.notes, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                            }
                        }
                        IconButton(onClick = { editingPayment = pay }, enabled = !isReadOnlyPreview) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Payment", tint = Color.White)
                        }
                        IconButton(onClick = { onDeletePayment(pay.paymentId) }, enabled = !isReadOnlyPreview) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Payment", tint = Color(0xFFFF5252))
                        }
                    }
                }
            }
        }
    }

    if (showNewRecord || editingRecord != null) {
        IncomeRecordDialog(
            existing = editingRecord,
            onDismiss = { showNewRecord = false; editingRecord = null },
            onSave = { showNewRecord = false; editingRecord = null; onSaveRecord(it) }
        )
    }

    if (showNewPayment || editingPayment != null) {
        IncomePaymentDialog(
            existing = editingPayment,
            onDismiss = { showNewPayment = false; editingPayment = null },
            onSave = { showNewPayment = false; editingPayment = null; onSavePayment(it) }
        )
    }
}

@Composable
private fun IncomeRecordDialog(
    existing: IncomeRecord?,
    onDismiss: () -> Unit,
    onSave: (IncomeRecord) -> Unit
) {
    var network by remember { mutableStateOf(existing?.networkName ?: "") }
    var date by remember { mutableStateOf(existing?.reportDate ?: todayIso()) }
    var currency by remember { mutableStateOf(existing?.currency ?: "USD") }
    var estimated by remember { mutableStateOf(existing?.estimatedAmount?.toString() ?: "0") }
    var confirmed by remember { mutableStateOf(existing?.confirmedAmount?.toString() ?: "0") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (existing == null) "ADD INCOME RECORD" else "EDIT INCOME RECORD", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IncField("Ad Network Name *", network) { network = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IncField("Date (YYYY-MM-DD)", date, Modifier.weight(1f)) { date = it }
                    IncField("Currency", currency, Modifier.weight(0.6f)) { currency = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IncField("Estimated", estimated, Modifier.weight(1f)) { estimated = it }
                    IncField("Confirmed", confirmed, Modifier.weight(1f)) { confirmed = it }
                }
                IncField("Notes", notes) { notes = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        IncomeRecord(
                            recordId = existing?.recordId ?: "",
                            networkName = network.trim().ifBlank { "Manual" },
                            reportDate = date.trim().ifBlank { todayIso() },
                            currency = currency.trim().ifBlank { "USD" }.uppercase(Locale.US),
                            estimatedAmount = (estimated.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            confirmedAmount = (confirmed.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            notes = notes.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) { Text("SAVE", fontFamily = BebasNeueFontFamily) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) } }
    )
}

@Composable
private fun IncomePaymentDialog(
    existing: IncomePaymentRecord?,
    onDismiss: () -> Unit,
    onSave: (IncomePaymentRecord) -> Unit
) {
    var network by remember { mutableStateOf(existing?.networkName ?: "") }
    var date by remember { mutableStateOf(existing?.paymentDate ?: todayIso()) }
    var currency by remember { mutableStateOf(existing?.currency ?: "USD") }
    var amount by remember { mutableStateOf(existing?.amount?.toString() ?: "0") }
    var status by remember { mutableStateOf(existing?.status ?: "PENDING") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = { Text(if (existing == null) "ADD PAYMENT RECORD" else "EDIT PAYMENT RECORD", fontFamily = BebasNeueFontFamily, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IncField("Ad Network Name *", network) { network = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IncField("Date (YYYY-MM-DD)", date, Modifier.weight(1f)) { date = it }
                    IncField("Currency", currency, Modifier.weight(0.6f)) { currency = it }
                }
                IncField("Amount", amount) { amount = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PENDING", "RECEIVED").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GuddiRedPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                IncField("Notes", notes) { notes = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        IncomePaymentRecord(
                            paymentId = existing?.paymentId ?: "",
                            networkName = network.trim().ifBlank { "Manual" },
                            paymentDate = date.trim().ifBlank { todayIso() },
                            currency = currency.trim().ifBlank { "USD" }.uppercase(Locale.US),
                            amount = (amount.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                            status = status,
                            notes = notes.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) { Text("SAVE", fontFamily = BebasNeueFontFamily) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL", color = GuddiTextMuted) } }
    )
}

@Composable
private fun IncField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontFamily = OutfitFontFamily, fontSize = 11.sp) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GuddiRedPrimary,
            unfocusedBorderColor = GuddiBorder,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = modifier.fillMaxWidth()
    )
}

private fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

private fun buildIncomeCsv(records: List<IncomeRecord>, payments: List<IncomePaymentRecord>): String {
    val sb = StringBuilder()
    sb.append("Type,Network,Date,Currency,EstimatedOrAmount,Confirmed,Status,Notes\n")
    records.forEach { r ->
        sb.append("INCOME,\"${r.networkName.replace("\"", "\"\"")}\",${r.reportDate},${r.currency},${r.estimatedAmount},${r.confirmedAmount},RECORDED,\"${r.notes.replace("\"", "\"\"")}\"\n")
    }
    payments.forEach { p ->
        sb.append("PAYMENT,\"${p.networkName.replace("\"", "\"\"")}\",${p.paymentDate},${p.currency},${p.amount},,${p.status},\"${p.notes.replace("\"", "\"\"")}\"\n")
    }
    return sb.toString()
}

private fun buildIncomePdf(
    summary: IncomeSummaryReport,
    records: List<IncomeRecord>,
    payments: List<IncomePaymentRecord>,
    rangeLabel: String
): PdfDocument {
    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = doc.startPage(pageInfo)
    val canvas = page.canvas
    val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true }
    val bodyPaint = Paint().apply { textSize = 11f }

    var y = 48f
    canvas.drawText("GUDDI Official — Income & Payment Report ($rangeLabel)", 40f, y, titlePaint)
    y += 26f
    canvas.drawText("Estimated Revenue: ${formatMoney(summary.totalEstimatedRevenue)}   Confirmed Income: ${formatMoney(summary.totalConfirmedIncome)}", 40f, y, bodyPaint)
    y += 18f
    canvas.drawText("Pending Payments: ${formatMoney(summary.pendingPayments)}   Received Payments: ${formatMoney(summary.receivedPayments)}", 40f, y, bodyPaint)
    y += 26f
    canvas.drawText("Income Records (${records.size}):", 40f, y, titlePaint.apply { textSize = 13f })
    y += 18f
    records.take(18).forEach { r ->
        canvas.drawText("${r.reportDate} | ${r.networkName} | Est: ${formatMoney(r.estimatedAmount, r.currency)} | Conf: ${formatMoney(r.confirmedAmount, r.currency)}", 40f, y, bodyPaint)
        y += 15f
    }
    y += 14f
    canvas.drawText("Payment Records (${payments.size}):", 40f, y, titlePaint)
    y += 18f
    payments.take(15).forEach { p ->
        canvas.drawText("${p.paymentDate} | ${p.networkName} | ${formatMoney(p.amount, p.currency)} | ${p.status}", 40f, y, bodyPaint)
        y += 15f
    }
    doc.finishPage(page)
    return doc
}
