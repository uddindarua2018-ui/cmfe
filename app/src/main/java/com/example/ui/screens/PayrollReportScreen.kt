package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealPrimary
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MonthYearPickerDialog
import com.example.util.CsvExporter
import com.example.util.TimeAndGeo
import com.example.viewmodel.PayrollState

@Composable
fun PayrollReportScreen(
    payroll: PayrollState,
    onLoadPayroll: (monthKey: String, startDay: Int, endDay: Int) -> Unit
) {
    val context = LocalContext.current
    var monthKey by remember { mutableStateOf(payroll.monthKey) }
    var startDay by remember { mutableStateOf(payroll.startDay.toString()) }
    var endDay by remember { mutableStateOf(payroll.endDay.toString()) }
    var searchQuery by remember { mutableStateOf("") }
    var showMonthPicker by remember { mutableStateOf(false) }

    fun triggerLoad(targetMonth: String = monthKey) {
        val s = (startDay.toIntOrNull() ?: 1).coerceIn(1, 31)
        val e = (endDay.toIntOrNull() ?: 31).coerceIn(s, 31)
        onLoadPayroll(targetMonth, s, e)
    }

    LaunchedEffect(Unit) {
        if (payroll.rows.isEmpty() && !payroll.loading) {
            triggerLoad(payroll.monthKey)
        }
    }

    val filteredRows = remember(payroll.rows, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) payroll.rows
        else payroll.rows.filter {
            it.fullName.lowercase().contains(q) || it.employeeCode.lowercase().contains(q)
        }
    }

    val totals = remember(filteredRows) {
        var gross = 0.0
        var deductions = 0.0
        var net = 0.0
        for (r in filteredRows) {
            gross += r.effectiveBasePayable + r.allowances
            deductions += r.totalDeductions
            net += r.netPayable
        }
        Triple(gross, deductions, net)
    }

    fun exportCsv() {
        val headers = listOf(
            "Employee Code",
            "Full Name",
            "Month",
            "Present",
            "Half Days",
            "Paid Leave",
            "Unpaid Leave",
            "Payable Days",
            "Monthly Salary",
            "Base Payable",
            "Allowances",
            "PF Deduction",
            "Gratuity Deduction",
            "Other Deductions",
            "Net Payable",
            "Leave Balance",
            "Shortfall Settled"
        )
        val rows = filteredRows.map { r ->
            listOf(
                r.employeeCode,
                r.fullName,
                r.monthKey.ifBlank { monthKey },
                TimeAndGeo.formatDayCount(r.presentDays),
                TimeAndGeo.formatDayCount(r.halfDays),
                TimeAndGeo.formatDayCount(r.paidLeaveUsed),
                TimeAndGeo.formatDayCount(r.unpaidLeaveDays),
                TimeAndGeo.formatDayCount(r.payableDays),
                r.monthlySalary.toString(),
                r.effectiveBasePayable.toString(),
                r.allowances.toString(),
                r.pfDeduction.toString(),
                r.gratuityDeduction.toString(),
                r.otherDeductions.toString(),
                r.netPayable.toString(),
                TimeAndGeo.formatDayCount(r.leaveBalance),
                if (r.isShortfallAdjusted) "Yes" else "No"
            )
        }
        CsvExporter.exportAndShareCsv(
            context = context,
            fileName = "cmfe_payroll_${monthKey}_${startDay}-${endDay}.csv",
            headers = headers,
            rows = rows
        )
    }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Payroll & Monthly Report",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Statutory deductions, shortfall settlements, and CSV export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { exportCsv() },
                        enabled = filteredRows.isNotEmpty(),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("export_payroll_csv_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showMonthPicker = true },
                        modifier = Modifier
                            .weight(1.2f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(monthKey, fontFamily = FontFamily.Monospace)
                    }
                    OutlinedTextField(
                        value = startDay,
                        onValueChange = { startDay = it.filter(Char::isDigit).take(2) },
                        label = { Text("From") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = endDay,
                        onValueChange = { endDay = it.filter(Char::isDigit).take(2) },
                        label = { Text("To") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                Button(
                    onClick = { triggerLoad() },
                    enabled = !payroll.loading,
                    colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("load_payroll_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (payroll.loading) "Loading Report..." else "Load Report")
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filter by employee name or code") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiMetricCard("Gross Payable", TimeAndGeo.formatInr(totals.first), Modifier.weight(1f))
                    KpiMetricCard("Deductions", TimeAndGeo.formatInr(totals.second), Modifier.weight(1f), RedDanger)
                }
                KpiMetricCard(
                    title = "Total Net Payout",
                    value = TimeAndGeo.formatInr(totals.third),
                    valueColor = EmeraldSuccess,
                    modifier = Modifier.fillMaxWidth()
                )

                FeedbackBanner(feedback = payroll.feedback)
            }
        }

        if (filteredRows.isEmpty()) {
            EmptyStateCard(
                title = "No payroll records",
                subtitle = "Select a month window and tap Load Report to calculate payouts."
            )
        } else {
            filteredRows.forEach { row ->
                val basePay = row.effectiveBasePayable
                val totalDed = row.totalDeductions
                val netPay = row.netPayable
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = row.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = row.employeeCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = SlateTextMuted
                                    )
                                }
                                if (row.isShortfallAdjusted) {
                                    Surface(
                                        color = EmeraldContainer,
                                        border = BorderStroke(1.dp, EmeraldBorder),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Text(
                                            text = "Shortfall Settled",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = TimeAndGeo.formatInr(netPay),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = EmeraldSuccess
                                )
                                Text(
                                    text = buildString {
                                        append("Base ${TimeAndGeo.formatInr(basePay)}")
                                        if (row.allowances > 0) append(" + ${TimeAndGeo.formatInr(row.allowances)}")
                                        if (totalDed > 0) append(" - ${TimeAndGeo.formatInr(totalDed)}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlateTextMuted
                                )
                            }
                        }

                        Text(
                            text = "P: ${TimeAndGeo.formatDayCount(row.presentDays)}d · H: ${TimeAndGeo.formatDayCount(row.halfDays)}d · Leave: ${TimeAndGeo.formatDayCount(if (row.leaveDays > 0) row.leaveDays else row.paidLeaveUsed)}d · Pay: ${TimeAndGeo.formatDayCount(row.payableDays)}d · Bal: ${TimeAndGeo.formatDayCount(row.leaveBalance)}d",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = SlateTextSecondary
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
            onSelect = { next ->
                monthKey = next
                triggerLoad(next)
            }
        )
    }
}
