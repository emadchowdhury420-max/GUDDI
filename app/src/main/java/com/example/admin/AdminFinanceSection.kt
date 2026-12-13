package com.example.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BebasNeueFontFamily
import com.example.ui.theme.GuddiBorder
import com.example.ui.theme.GuddiGold
import com.example.ui.theme.GuddiGreen
import com.example.ui.theme.GuddiRedPrimary
import com.example.ui.theme.GuddiSurface
import com.example.ui.theme.GuddiSurfaceVariant
import com.example.ui.theme.GuddiTextMuted
import com.example.ui.theme.GuddiTextSecondary
import com.example.ui.theme.OutfitFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminFinanceSection(
    state: AdminUiState,
    onSelectPeriod: (FinancePeriod) -> Unit,
    onRefresh: () -> Unit,
    onSaveExpense: (BusinessExpenseRecord) -> Unit,
    onSaveFinanceSettings: (FinanceSettingsConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val report = remember(
        state.financePeriod,
        state.adRevenueRecords,
        state.businessExpenses,
        state.revenueSettings
    ) {
        FinanceCalculator.summarize(
            period = state.financePeriod,
            adRecords = state.adRevenueRecords,
            expenses = state.businessExpenses,
            revenueSettings = state.revenueSettings
        )
    }

    var financeEndpointInput by remember(state.financeSettings) {
        mutableStateOf(state.financeSettings.backendFinanceEndpointUrl)
    }

    var editingExpense by remember { mutableStateOf<BusinessExpenseRecord?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_finance_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header & Period Filter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = GuddiRedPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "EXPENSES & NET PROFIT",
                        fontFamily = BebasNeueFontFamily,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Finance Data", tint = Color.White)
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinancePeriod.entries.forEach { period ->
                    FilterChip(
                        selected = state.financePeriod == period,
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
                            selectedLabelColor = Color.White,
                            containerColor = GuddiSurfaceVariant,
                            labelColor = GuddiTextSecondary
                        ),
                        modifier = Modifier.testTag("finance_period_${period.name.lowercase(Locale.US)}")
                    )
                }
            }
        }

        // 2. FX / Zero-Profit Guard Banner
        if (report.unconvertedExpensesUsd > 0.0 || report.usdToBdtRate == null || report.actualNetProfitBdt <= 0.0) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2B2108))
                        .border(1.dp, GuddiGold, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = GuddiGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ACCOUNTING SAFEGUARD NOTICE",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFFFFE082)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    if (report.usdToBdtRate == null) {
                        Text(
                            text = "• USD->BDT FX rate is unset in Revenue Settings. Confirmed ad USD ($${String.format(Locale.US, "%.2f", report.confirmedAdRevenueUsd)}) and unconverted USD expenses ($${String.format(Locale.US, "%.2f", report.unconvertedExpensesUsd)}) are excluded from BDT totals until configured.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                    }
                    if (report.actualNetProfitBdt <= 0.0) {
                        Text(
                            text = "• Net profit for ${state.financePeriod.label} is ${FinanceCalculator.formatBdtExact(report.actualNetProfitBdt)}.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }
            }
        }

        // 3. Core Financial KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinanceKpiTile(
                        title = "Total Collected Revenue",
                        value = FinanceCalculator.formatBdtExact(report.totalCollectedRevenueBdt),
                        subtitle = "Confirmed Ad Revenue (${FinanceCalculator.formatBdtExact(report.confirmedAdRevenueBdt)})",
                        accent = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    FinanceKpiTile(
                        title = "Business Expenses",
                        value = FinanceCalculator.formatBdtExact(report.totalExpensesBdt),
                        subtitle = "Exp ${FinanceCalculator.formatBdtExact(report.confirmedBusinessExpensesBdt)} • Fee/Tax/Adj ${FinanceCalculator.formatBdtExact(report.confirmedDeductionsBdt)}",
                        accent = Color(0xFFFF8A80),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinanceKpiTile(
                        title = "Actual Net Profit",
                        value = FinanceCalculator.formatBdtExact(report.actualNetProfitBdt),
                        subtitle = "Revenue − Confirmed Expenses & Deductions",
                        accent = if (report.actualNetProfitBdt > 0.0) GuddiGreen else Color(0xFFFF5252),
                        modifier = Modifier.weight(1f)
                    )
                    FinanceKpiTile(
                        title = "Pending Adjustments",
                        value = FinanceCalculator.formatBdtExact(report.pendingAdjustmentExpensesBdt),
                        subtitle = "Estimated Ad USD: $${String.format(Locale.US, "%.2f", report.estimatedAdRevenueUsd)}",
                        accent = GuddiGold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Finance Configuration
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
                    text = "FINANCE ENDPOINT SETTINGS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 17.sp,
                    color = Color.White
                )
                OutlinedTextField(
                    value = financeEndpointInput,
                    onValueChange = { financeEndpointInput = it },
                    label = { Text("Trusted Finance HTTPS Endpoint", fontFamily = OutfitFontFamily) },
                    placeholder = { Text("https://.../finance", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = financeTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("finance_endpoint_input")
                )

                Button(
                    onClick = {
                        onSaveFinanceSettings(
                            state.financeSettings.copy(
                                backendFinanceEndpointUrl = financeEndpointInput.trim()
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("save_finance_settings_btn")
                ) {
                    Text("SAVE SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                }
            }
        }

        // 5. Business Expenses Header & Add Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MANUAL EXPENSE LEDGER (${state.businessExpenses.size})",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 18.sp,
                    color = Color.White
                )
                Button(
                    onClick = {
                        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        editingExpense = BusinessExpenseRecord(paymentDate = today)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("add_expense_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ADD EXPENSE", fontFamily = BebasNeueFontFamily, fontSize = 13.sp)
                }
            }
        }

        if (state.businessExpenses.isEmpty()) {
            item {
                Text("No manual expenses or deductions recorded yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.businessExpenses.forEach { exp ->
                        val badgeColor = when (exp.status) {
                            ExpenseStatus.CONFIRMED -> Color(0xFFFF8A80)
                            ExpenseStatus.PENDING_ADJUSTMENT -> GuddiGold
                            ExpenseStatus.VOIDED -> GuddiTextMuted
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GuddiSurface)
                                .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${exp.category.label} • ${exp.paymentDate}",
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = exp.description,
                                        fontFamily = OutfitFontFamily,
                                        fontSize = 11.sp,
                                        color = GuddiTextSecondary
                                    )
                                    if (exp.receiptReference.isNotBlank()) {
                                        Text("Receipt: ${exp.receiptReference}", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${exp.amount} ${exp.currency}",
                                        fontFamily = BebasNeueFontFamily,
                                        fontSize = 18.sp,
                                        color = badgeColor
                                    )
                                    Text(exp.status.label, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = badgeColor)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { editingExpense = exp }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Expense", tint = GuddiTextSecondary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("EDIT / ADJUST", fontFamily = BebasNeueFontFamily, fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    // Expense Create / Edit Dialog
    editingExpense?.let { initial ->
        ExpenseEditDialog(
            initial = initial,
            onDismiss = { editingExpense = null },
            onSave = { updated: BusinessExpenseRecord ->
                editingExpense = null
                onSaveExpense(updated)
            }
        )
    }
}

@Composable
fun ExpenseEditDialog(
    initial: BusinessExpenseRecord,
    onDismiss: () -> Unit,
    onSave: (BusinessExpenseRecord) -> Unit
) {
    val isUpdate = initial.expenseId.isNotBlank()
    var category by remember { mutableStateOf(initial.category) }
    var status by remember { mutableStateOf(initial.status) }
    var currency by remember { mutableStateOf(initial.currency) }
    var amountInput by remember { mutableStateOf(if (initial.amount > 0.0) initial.amount.toString() else "") }
    var dateInput by remember { mutableStateOf(initial.paymentDate) }
    var descInput by remember { mutableStateOf(initial.description) }
    var receiptInput by remember { mutableStateOf(initial.receiptReference) }
    var editReasonInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuddiSurface,
        title = {
            Text(
                text = if (isUpdate) "EDIT EXPENSE RECORD" else "RECORD BUSINESS EXPENSE",
                fontFamily = BebasNeueFontFamily,
                color = Color.White
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.name, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("BDT", "USD").forEach { cur ->
                        FilterChip(
                            selected = currency == cur,
                            onClick = { currency = cur },
                            label = { Text(cur, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Amount ($currency)", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = financeTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateInput,
                    onValueChange = { dateInput = it },
                    label = { Text("Date (YYYY-MM-DD)", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = financeTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descInput,
                    onValueChange = { descInput = it },
                    label = { Text("Description", fontFamily = OutfitFontFamily) },
                    colors = financeTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiptInput,
                    onValueChange = { receiptInput = it },
                    label = { Text("Receipt / Ref (optional)", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = financeTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.name, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GuddiRedPrimary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                if (isUpdate) {
                    OutlinedTextField(
                        value = editReasonInput,
                        onValueChange = { editReasonInput = it },
                        label = { Text("Audit Edit Reason (required)", fontFamily = OutfitFontFamily) },
                        colors = financeTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val parsedAmt = amountInput.trim().toDoubleOrNull() ?: 0.0
            val valid = parsedAmt > 0.0 && descInput.trim().length >= 2 &&
                Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateInput.trim()) &&
                (!isUpdate || editReasonInput.trim().length >= 3)
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            category = category,
                            currency = currency,
                            amount = parsedAmt,
                            paymentDate = dateInput.trim(),
                            description = descInput.trim(),
                            receiptReference = receiptInput.trim(),
                            status = status,
                            editReason = editReasonInput.trim()
                        )
                    )
                },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
            ) {
                Text(if (isUpdate) "SAVE CHANGES" else "CREATE EXPENSE", fontFamily = BebasNeueFontFamily)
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
fun FinanceKpiTile(
    title: String,
    value: String,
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
        Text(text = title, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
        Spacer(Modifier.height(2.dp))
        Text(text = value, fontFamily = BebasNeueFontFamily, fontSize = 22.sp, color = accent)
        Text(text = subtitle, fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextSecondary, lineHeight = 13.sp)
    }
}

@Composable
fun financeTextFieldColors(): androidx.compose.material3.TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GuddiRedPrimary,
        unfocusedBorderColor = GuddiBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White
    )
}
