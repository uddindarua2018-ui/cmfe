package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.FeedbackMessage
import com.example.ui.components.AppUpdateSettingsCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal700
import com.example.update.UpdateCheckerController
import com.example.util.TimeAndGeo
import com.example.viewmodel.MonthlySummaryUiState
import com.example.viewmodel.formatDayCount

@Composable
fun MonthlySummaryScreen(
    summary: MonthlySummaryUiState,
    updateController: UpdateCheckerController? = null,
    onLoadSummary: (String) -> Unit
) {
    var selectedMonth by remember(summary.monthKey) { mutableStateOf(summary.monthKey) }
    var showMonthPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onLoadSummary(selectedMonth)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                text = "My Monthly Summary & Payout",
                style = MaterialTheme.typography.titleLarge,
                color = Slate900
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Select a month to view your attendance, leave, absences, and estimated payout.",
                style = MaterialTheme.typography.bodySmall,
                color = Slate500
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { showMonthPicker = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("summary_month_picker_button")
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(selectedMonth, fontFamily = MonoFontFamily)
            }

            Button(
                onClick = { onLoadSummary(selectedMonth) },
                enabled = !summary.loading,
                colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("summary_view_button")
            ) {
                if (summary.loading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("View")
            }
        }

        if (!summary.errorMsg.isNullOrBlank()) {
            FeedbackBanner(FeedbackMessage(summary.errorMsg, isError = true))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiMetricCard(
                title = "Attendance",
                value = summary.attendance,
                icon = Icons.Filled.CheckCircle,
                valueColor = Teal700,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                title = "Leave Used",
                value = summary.leave,
                icon = Icons.Filled.Schedule,
                iconTint = Slate500,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KpiMetricCard(
                title = "Unpaid / Absent",
                value = summary.absent,
                icon = Icons.Filled.EventBusy,
                iconTint = Slate500,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                title = "Leave Balance",
                value = formatDayCount(summary.balance),
                valueColor = if (summary.balance < 0) Red700 else Teal700,
                modifier = Modifier.weight(1f)
            )
        }

        KpiMetricCard(
            title = "Net Estimated Payout",
            value = summary.payout,
            icon = Icons.Filled.AccountBalanceWallet,
            iconTint = Teal700,
            modifier = Modifier.fillMaxWidth()
        )

        if (summary.baseSalary > 0 || summary.allowances > 0 || summary.totalDeductions > 0) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Salary & Statutory Breakdown", style = MaterialTheme.typography.titleSmall, color = Slate900)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Payable Base", style = MaterialTheme.typography.bodySmall, color = Slate600)
                        Text(TimeAndGeo.formatInr(summary.baseSalary), fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Slate900)
                    }
                    if (summary.adjustedPayable != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Shortfall Adjusted Payable", style = MaterialTheme.typography.bodySmall, color = Emerald700)
                            Text(TimeAndGeo.formatInr(summary.adjustedPayable), fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Emerald700)
                        }
                    }
                    if (summary.allowances > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Allowances", style = MaterialTheme.typography.bodySmall, color = Emerald700)
                            Text("+${TimeAndGeo.formatInr(summary.allowances)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Emerald700)
                        }
                    }
                    if (summary.pfDeduction > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("PF Deduction", style = MaterialTheme.typography.bodySmall, color = Slate600)
                            Text("-${TimeAndGeo.formatInr(summary.pfDeduction)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Red700)
                        }
                    }
                    if (summary.gratuityDeduction > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Gratuity Deduction", style = MaterialTheme.typography.bodySmall, color = Slate600)
                            Text("-${TimeAndGeo.formatInr(summary.gratuityDeduction)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Red700)
                        }
                    }
                    if (summary.otherDeductions > 0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Other Deductions", style = MaterialTheme.typography.bodySmall, color = Slate600)
                            Text("-${TimeAndGeo.formatInr(summary.otherDeductions)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Red700)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Deductions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Red700)
                        Text("-${TimeAndGeo.formatInr(summary.totalDeductions)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Red700)
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, Slate200),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = summary.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = Slate600,
                modifier = Modifier.padding(16.dp)
            )
        }

        if (updateController != null) {
            AppUpdateSettingsCard(controller = updateController)
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonthKey = selectedMonth,
            onDismiss = { showMonthPicker = false },
            onMonthSelected = {
                selectedMonth = it
                onLoadSummary(it)
            }
        )
    }
}
