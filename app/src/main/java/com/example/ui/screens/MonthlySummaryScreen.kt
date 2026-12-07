package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.FeedbackMessage
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealDeep
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.RedDanger
import com.example.theme.SkyInfo
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateTextSecondary
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MonthYearPickerDialog
import com.example.util.TimeAndGeo
import com.example.viewmodel.MonthlySummaryState
import kotlin.math.max

@Composable
fun MonthlySummaryScreen(
    summary: MonthlySummaryState,
    onLoadSummary: (String) -> Unit
) {
    var monthKey by remember { mutableStateOf(summary.monthKey) }
    var showMonthPicker by remember { mutableStateOf(false) }

    LaunchedEffect(monthKey) {
        onLoadSummary(monthKey)
    }

    val netCalc = max(0.0, summary.baseSalary + summary.allowances - summary.totalDeductions)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, SlateBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "My Monthly Summary",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Attendance totals, leave balance, and net payable breakdown.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showMonthPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("summary_month_picker_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(monthKey, fontFamily = FontFamily.Monospace)
                    }
                    Button(
                        onClick = { onLoadSummary(monthKey) },
                        enabled = !summary.loading,
                        colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("summary_load_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (summary.loading) "Loading..." else "Load")
                    }
                }

                if (!summary.errorMsg.isNullOrBlank()) {
                    FeedbackBanner(feedback = FeedbackMessage(summary.errorMsg, isError = true))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiMetricCard(
                title = "Attendance",
                value = summary.attendance,
                valueColor = EmeraldSuccess,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                title = "Leave",
                value = summary.leave,
                valueColor = SkyInfo,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiMetricCard(
                title = "Absent",
                value = summary.absent,
                valueColor = RedDanger,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                title = "Leave Balance",
                value = "${TimeAndGeo.formatDayCount(summary.balance)}d",
                valueColor = if (summary.balance < 0) RedDanger else MarineTealDark,
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(MarineTealDeep, MarineTealPrimary)))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CurrencyRupee,
                            contentDescription = null,
                            tint = MarineTealLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ESTIMATED NET PAYOUT (${summary.monthKey})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MarineTealLight
                        )
                    }
                    if (summary.adjustedPayable != null) {
                        Surface(
                            color = EmeraldContainer.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, EmeraldBorder.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Shortfall Settled",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateSurface,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = summary.payout,
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = SlateSurface
                )
                Text(
                    text = summary.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MarineTealLight
                )
            }
        }

        if (summary.baseSalary > 0 || summary.allowances > 0 || summary.totalDeductions > 0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateSurface),
                border = BorderStroke(1.dp, SlateBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Salary Breakdown",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    SalaryLine("Base Payable", TimeAndGeo.formatInr(summary.baseSalary), SlateTextSecondary)
                    SalaryLine("Allowances (+)", "+${TimeAndGeo.formatInr(summary.allowances)}", EmeraldSuccess)
                    SalaryLine("PF Deduction (-)", "-${TimeAndGeo.formatInr(summary.pfDeduction)}", RedDanger)
                    SalaryLine("Gratuity (-)", "-${TimeAndGeo.formatInr(summary.gratuityDeduction)}", RedDanger)
                    SalaryLine("Other Deductions (-)", "-${TimeAndGeo.formatInr(summary.otherDeductions)}", RedDanger)
                    HorizontalDivider(color = SlateBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Net Payable",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = TimeAndGeo.formatInr(netCalc),
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = MarineTealDark
                        )
                    }
                }
            }
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonthKey = monthKey,
            onDismiss = { showMonthPicker = false },
            onSelect = { monthKey = it }
        )
    }
}

@Composable
private fun SalaryLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = color)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}
