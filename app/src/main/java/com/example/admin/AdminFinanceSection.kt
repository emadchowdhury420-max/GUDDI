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
import com.example.referral.RewardedAdSettingsConfig
import com.example.referral.WithdrawalRequestRecord
import com.example.referral.WithdrawalStatus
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
    onSaveRewardedAdSettings: (RewardedAdSettingsConfig) -> Unit,
    onTriggerProfitRewardCalc: (FinancePeriod) -> Unit,
    onApproveProfitReward: (ReferralProfitRewardRecord) -> Unit,
    onRejectProfitReward: (ReferralProfitRewardRecord, String) -> Unit,
    onApproveWithdrawal: (WithdrawalRequestRecord, String) -> Unit,
    onRejectWithdrawal: (WithdrawalRequestRecord, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val report = remember(
        state.financePeriod,
        state.adRevenueRecords,
        state.premiumSales,
        state.businessExpenses,
        state.profitRewards,
        state.withdrawalRequests,
        state.allWallets,
        state.referralTransactions,
        state.revenueSettings,
        state.financeSettings
    ) {
        FinanceCalculator.summarize(
            period = state.financePeriod,
            adRecords = state.adRevenueRecords,
            premiumSales = state.premiumSales,
            expenses = state.businessExpenses,
            profitRewards = state.profitRewards,
            withdrawals = state.withdrawalRequests,
            wallets = state.allWallets,
            referralTransactions = state.referralTransactions,
            revenueSettings = state.revenueSettings,
            financeSettings = state.financeSettings
        )
    }

    var rateInput by remember(state.financeSettings) {
        mutableStateOf(state.financeSettings.referralRewardRatePercent.toString())
    }
    var minWdrInput by remember(state.financeSettings) {
        mutableStateOf(state.financeSettings.minWithdrawalBdt.toInt().toString())
    }
    var passPriceInput by remember(state.financeSettings) {
        mutableStateOf(state.financeSettings.walletPremiumPriceBdt.toInt().toString())
    }
    var financeEndpointInput by remember(state.financeSettings) {
        mutableStateOf(state.financeSettings.backendFinanceEndpointUrl)
    }

    var rewardedEnabled by remember(state.rewardedAdSettings) {
        mutableStateOf(state.rewardedAdSettings.isEnabled)
    }
    var rewardedCountInput by remember(state.rewardedAdSettings) {
        mutableStateOf(state.rewardedAdSettings.requiredAdsCount.toString())
    }
    var rewardedHoursInput by remember(state.rewardedAdSettings) {
        mutableStateOf(state.rewardedAdSettings.rewardDurationHours.toString())
    }
    var rewardedEndpointInput by remember(state.rewardedAdSettings) {
        mutableStateOf(state.rewardedAdSettings.verificationEndpointUrl)
    }

    var editingExpense by remember { mutableStateOf<BusinessExpenseRecord?>(null) }
    var rejectingRewardTarget by remember { mutableStateOf<ReferralProfitRewardRecord?>(null) }
    var rewardRejectReason by remember { mutableStateOf("") }
    var payingWithdrawalTarget by remember { mutableStateOf<WithdrawalRequestRecord?>(null) }
    var payoutRefInput by remember { mutableStateOf("") }
    var rejectingWithdrawalTarget by remember { mutableStateOf<WithdrawalRequestRecord?>(null) }
    var withdrawalRejectReason by remember { mutableStateOf("") }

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
                        text = "EXPENSES, NET PROFIT & PAYOUTS",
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
                            text = "• Net profit for ${state.financePeriod.label} is ${FinanceCalculator.formatBdtExact(report.actualNetProfitBdt)}. Dynamic profit-share referral cash rewards strictly remain ৳0.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextSecondary
                        )
                    }
                }
            }
        }

        // 3. Core Financial KPI Grid (9 Required Summary Figures)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinanceKpiTile(
                        title = "Total Collected Revenue",
                        value = FinanceCalculator.formatBdtExact(report.totalCollectedRevenueBdt),
                        subtitle = "Ads ${FinanceCalculator.formatBdtExact(report.confirmedAdRevenueBdt)} + Sales ${FinanceCalculator.formatBdtExact(report.approvedPremiumSalesBdt)} (${report.approvedSalesCount})",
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
                        title = "Profit-Share Pool (${report.referralRewardRatePercent}%)",
                        value = FinanceCalculator.formatBdtExact(report.calculatedProfitPoolPreviewBdt),
                        subtitle = "Pending Adj Exp: ${FinanceCalculator.formatBdtExact(report.pendingAdjustmentExpensesBdt)}",
                        accent = GuddiGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinanceKpiTile(
                        title = "Pending Profit Rewards",
                        value = FinanceCalculator.formatBdtExact(report.pendingProfitRewardLiabilitiesBdt),
                        subtitle = "Awaiting manual Admin approval",
                        accent = GuddiGold,
                        modifier = Modifier.weight(1f)
                    )
                    FinanceKpiTile(
                        title = "Approved & Paid Rewards",
                        value = FinanceCalculator.formatBdtExact(report.approvedAndPaidReferralRewardsBdt),
                        subtitle = "Credited to Referral Wallets",
                        accent = GuddiGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinanceKpiTile(
                        title = "Pending Withdrawals (${report.pendingWithdrawalRequestsCount})",
                        value = FinanceCalculator.formatBdtExact(report.pendingWithdrawalAmountBdt),
                        subtitle = "Held in wallets pending payout",
                        accent = GuddiGold,
                        modifier = Modifier.weight(1f)
                    )
                    FinanceKpiTile(
                        title = "Completed Withdrawals (${report.completedWithdrawalPaymentsCount})",
                        value = FinanceCalculator.formatBdtExact(report.completedWithdrawalAmountBdt),
                        subtitle = "Total Wallet Liabilities: ${FinanceCalculator.formatBdtExact(report.totalWalletLiabilitiesBdt)}",
                        accent = GuddiGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Finance & Profit-Share Configuration + Trusted Server Calculation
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
                    text = "PROFIT-SHARE & PAYOUT SETTINGS",
                    fontFamily = BebasNeueFontFamily,
                    fontSize = 17.sp,
                    color = Color.White
                )
                Text(
                    text = "Default referral reward pool is 20% of Actual Net Profit (never gross revenue). Server-calculated rewards remain PENDING until approved.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 11.sp,
                    color = GuddiTextMuted
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = { rateInput = it },
                        label = { Text("Share % (0-100)", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = financeTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("finance_rate_input")
                    )
                    OutlinedTextField(
                        value = minWdrInput,
                        onValueChange = { minWdrInput = it },
                        label = { Text("Min Wdr (৳)", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = financeTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = passPriceInput,
                        onValueChange = { passPriceInput = it },
                        label = { Text("Pass Price (৳)", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = financeTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = financeEndpointInput,
                    onValueChange = { financeEndpointInput = it },
                    label = { Text("Trusted Profit Calculation HTTPS Endpoint", fontFamily = OutfitFontFamily) },
                    placeholder = { Text("https://.../calculateReferralProfitRewards", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = financeTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("finance_endpoint_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveFinanceSettings(
                                state.financeSettings.copy(
                                    referralRewardRatePercent = rateInput.trim().toDoubleOrNull() ?: 20.0,
                                    minWithdrawalBdt = (minWdrInput.trim().toDoubleOrNull() ?: 500.0).coerceAtLeast(500.0),
                                    walletPremiumPriceBdt = (passPriceInput.trim().toDoubleOrNull() ?: 99.0).coerceAtLeast(1.0),
                                    backendFinanceEndpointUrl = financeEndpointInput.trim()
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(46.dp).testTag("save_finance_settings_btn")
                    ) {
                        Text("SAVE SETTINGS", fontFamily = BebasNeueFontFamily, fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = { onTriggerProfitRewardCalc(state.financePeriod) },
                        border = BorderStroke(1.dp, GuddiGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(46.dp).testTag("trigger_profit_calc_btn")
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = null, tint = GuddiGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("RUN CALC (${state.financePeriod.label})", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        }

        // 5. Rewarded Ads Rules Configuration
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("REWARDED ADS (AD-FREE ACCESS ONLY)", fontFamily = BebasNeueFontFamily, fontSize = 17.sp, color = Color.White)
                        Text(
                            text = "Never unlocks paid content or creates sales revenue. Requires server nonce verification.",
                            fontFamily = OutfitFontFamily,
                            fontSize = 11.sp,
                            color = GuddiTextMuted
                        )
                    }
                    Switch(
                        checked = rewardedEnabled,
                        onCheckedChange = { rewardedEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GuddiRedPrimary)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rewardedCountInput,
                        onValueChange = { rewardedCountInput = it },
                        label = { Text("Ads Required (X)", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = financeTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rewardedHoursInput,
                        onValueChange = { rewardedHoursInput = it },
                        label = { Text("Ad-Free Hours (Y)", fontFamily = OutfitFontFamily) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = financeTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = rewardedEndpointInput,
                    onValueChange = { rewardedEndpointInput = it },
                    label = { Text("Trusted Rewarded-Ad Verification Endpoint (HTTPS)", fontFamily = OutfitFontFamily) },
                    placeholder = { Text("https://.../verifyRewardedAdCredit", fontFamily = OutfitFontFamily) },
                    singleLine = true,
                    colors = financeTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onSaveRewardedAdSettings(
                            state.rewardedAdSettings.copy(
                                isEnabled = rewardedEnabled,
                                requiredAdsCount = (rewardedCountInput.trim().toIntOrNull() ?: 3).coerceIn(1, 50),
                                rewardDurationHours = (rewardedHoursInput.trim().toIntOrNull() ?: 6).coerceIn(1, 168),
                                verificationEndpointUrl = rewardedEndpointInput.trim()
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiSurfaceVariant),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("save_rewarded_ad_settings_btn")
                ) {
                    Text("SAVE REWARDED AD RULE", fontFamily = BebasNeueFontFamily, fontSize = 14.sp, color = Color.White)
                }
            }
        }

        // 6. Business Expenses Header & Add Button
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
            items(state.businessExpenses, key = { it.expenseId }) { exp ->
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
            }
        }

        // 7. Dynamic Profit-Share Referral Rewards Queue
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "PROFIT-SHARE REFERRAL REWARDS (${state.profitRewards.size})",
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = Color.White
            )
        }
        if (state.profitRewards.isEmpty()) {
            item {
                Text(
                    text = "No server-calculated profit-share rewards staged yet. Configure endpoint and run calculation when net profit > 0.",
                    fontFamily = OutfitFontFamily,
                    fontSize = 12.sp,
                    color = GuddiTextMuted
                )
            }
        } else {
            items(state.profitRewards, key = { it.rewardCalcId }) { reward ->
                val statusColor = when (reward.status) {
                    ProfitRewardStatus.APPROVED -> GuddiGreen
                    ProfitRewardStatus.PENDING -> GuddiGold
                    ProfitRewardStatus.REJECTED -> Color(0xFFFF5252)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${reward.referrerDisplayName.ifBlank { reward.referrerUserId }} • ${reward.periodKey}",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Attr Rev: ${FinanceCalculator.formatBdtExact(reward.attributableRevenueBdt)} | Exp: ${FinanceCalculator.formatBdtExact(reward.attributableExpensesBdt)} | Net: ${FinanceCalculator.formatBdtExact(reward.attributableNetProfitBdt)}",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                color = GuddiTextSecondary
                            )
                            Text(
                                text = "Rate: ${reward.rewardRatePercent}% • Qualified Refs: ${reward.eligibleReferralsCount} • Status: ${reward.status.label}",
                                fontFamily = OutfitFontFamily,
                                fontSize = 10.sp,
                                color = statusColor
                            )
                        }
                        Text(
                            text = FinanceCalculator.formatBdtExact(reward.calculatedRewardBdt),
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            color = statusColor
                        )
                    }

                    if (reward.status == ProfitRewardStatus.REJECTED && reward.rejectionReason.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Rejected: ${reward.rejectionReason}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = Color(0xFFFF8A80))
                    }

                    if (reward.status == ProfitRewardStatus.PENDING) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApproveProfitReward(reward) },
                                enabled = reward.calculatedRewardBdt > 0.0,
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.Black, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("APPROVE & CREDIT", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.Black)
                            }
                            OutlinedButton(
                                onClick = {
                                    rejectingRewardTarget = reward
                                    rewardRejectReason = ""
                                },
                                border = BorderStroke(1.dp, Color(0xFFFF5252)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Block, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("REJECT", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color(0xFFFF5252))
                            }
                        }
                    }
                }
            }
        }

        // 8. Withdrawal Requests Queue
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "CASH WITHDRAWAL REQUESTS (${state.withdrawalRequests.size})",
                fontFamily = BebasNeueFontFamily,
                fontSize = 18.sp,
                color = Color.White
            )
        }
        if (state.withdrawalRequests.isEmpty()) {
            item {
                Text("No withdrawal requests submitted yet.", fontFamily = OutfitFontFamily, fontSize = 12.sp, color = GuddiTextMuted)
            }
        } else {
            items(state.withdrawalRequests, key = { it.withdrawalId }) { req ->
                val statusColor = when (req.status) {
                    WithdrawalStatus.PAID, WithdrawalStatus.APPROVED -> GuddiGreen
                    WithdrawalStatus.PENDING -> GuddiGold
                    WithdrawalStatus.REJECTED -> Color(0xFFFF5252)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuddiSurface)
                        .border(1.dp, GuddiBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${req.method} • ${req.accountNumber}",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                            Text("User: ${req.userId} • Status: ${req.status.label}", fontFamily = OutfitFontFamily, fontSize = 11.sp, color = statusColor)
                            if (req.payoutReference.isNotBlank()) {
                                Text("Payout Ref: ${req.payoutReference}", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = GuddiTextMuted)
                            }
                            if (req.status == WithdrawalStatus.REJECTED && req.rejectionReason.isNotBlank()) {
                                Text("Reason: ${req.rejectionReason} (Refunded)", fontFamily = OutfitFontFamily, fontSize = 10.sp, color = Color(0xFFFF8A80))
                            }
                        }
                        Text(
                            text = FinanceCalculator.formatBdtExact(req.amountBdt),
                            fontFamily = BebasNeueFontFamily,
                            fontSize = 20.sp,
                            color = statusColor
                        )
                    }

                    if (req.status == WithdrawalStatus.PENDING) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    payingWithdrawalTarget = req
                                    payoutRefInput = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("MARK PAID", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color.Black)
                            }
                            OutlinedButton(
                                onClick = {
                                    rejectingWithdrawalTarget = req
                                    withdrawalRejectReason = ""
                                },
                                border = BorderStroke(1.dp, Color(0xFFFF5252)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("REJECT & REFUND", fontFamily = BebasNeueFontFamily, fontSize = 13.sp, color = Color(0xFFFF5252))
                            }
                        }
                    }
                }
            }
        }
    }

    // Expense Create / Edit Dialog
    editingExpense?.let { initial ->
        val isUpdate = initial.expenseId.isNotBlank()
        var category by remember(initial) { mutableStateOf(initial.category) }
        var status by remember(initial) { mutableStateOf(initial.status) }
        var currency by remember(initial) { mutableStateOf(initial.currency) }
        var amountInput by remember(initial) { mutableStateOf(if (initial.amount > 0.0) initial.amount.toString() else "") }
        var dateInput by remember(initial) { mutableStateOf(initial.paymentDate) }
        var descInput by remember(initial) { mutableStateOf(initial.description) }
        var receiptInput by remember(initial) { mutableStateOf(initial.receiptReference) }
        var editReasonInput by remember(initial) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { editingExpense = null },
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
                        editingExpense = null
                        onSaveExpense(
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
                TextButton(onClick = { editingExpense = null }) {
                    Text("CANCEL", color = GuddiTextMuted)
                }
            }
        )
    }

    // Reject Profit Reward Dialog
    rejectingRewardTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingRewardTarget = null },
            containerColor = GuddiSurface,
            title = { Text("Reject Profit Reward?", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = {
                Column {
                    Text(
                        text = "Reject staged reward (${FinanceCalculator.formatBdtExact(target.calculatedRewardBdt)}) for ${target.referrerUserId}. Reason is mandatory for audit log.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = rewardRejectReason,
                        onValueChange = { rewardRejectReason = it },
                        label = { Text("Rejection reason (min 3 chars)", fontFamily = OutfitFontFamily) },
                        colors = financeTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        rejectingRewardTarget = null
                        onRejectProfitReward(target, rewardRejectReason)
                    },
                    enabled = rewardRejectReason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("REJECT REWARD", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingRewardTarget = null }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }

    // Approve / Pay Withdrawal Dialog
    payingWithdrawalTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { payingWithdrawalTarget = null },
            containerColor = GuddiSurface,
            title = { Text("Confirm Withdrawal Payout", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = {
                Column {
                    Text(
                        text = "Mark ${FinanceCalculator.formatBdtExact(target.amountBdt)} to ${target.method} (${target.accountNumber}) as PAID.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = payoutRefInput,
                        onValueChange = { payoutRefInput = it },
                        label = { Text("Payout Transaction Reference", fontFamily = OutfitFontFamily) },
                        colors = financeTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        payingWithdrawalTarget = null
                        onApproveWithdrawal(target, payoutRefInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiGreen)
                ) {
                    Text("MARK PAID", fontFamily = BebasNeueFontFamily, color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { payingWithdrawalTarget = null }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }

    // Reject & Refund Withdrawal Dialog
    rejectingWithdrawalTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectingWithdrawalTarget = null },
            containerColor = GuddiSurface,
            title = { Text("Reject & Refund Withdrawal?", fontFamily = BebasNeueFontFamily, color = Color.White) },
            text = {
                Column {
                    Text(
                        text = "Reject ${FinanceCalculator.formatBdtExact(target.amountBdt)} withdrawal and refund balance back to user's Referral Wallet.",
                        fontFamily = OutfitFontFamily,
                        fontSize = 12.sp,
                        color = GuddiTextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = withdrawalRejectReason,
                        onValueChange = { withdrawalRejectReason = it },
                        label = { Text("Rejection reason (min 3 chars)", fontFamily = OutfitFontFamily) },
                        colors = financeTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        rejectingWithdrawalTarget = null
                        onRejectWithdrawal(target, withdrawalRejectReason)
                    },
                    enabled = withdrawalRejectReason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = GuddiRedPrimary)
                ) {
                    Text("REJECT & REFUND", fontFamily = BebasNeueFontFamily)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectingWithdrawalTarget = null }) { Text("CANCEL", color = GuddiTextMuted) }
            }
        )
    }
}

@Composable
private fun FinanceKpiTile(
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
private fun financeTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GuddiRedPrimary,
    unfocusedBorderColor = GuddiBorder,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White
)
