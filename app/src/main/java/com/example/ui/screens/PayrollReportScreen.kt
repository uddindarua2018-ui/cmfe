package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FeedbackMessage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.CsvExporter
import com.example.util.TimeAndGeo
import com.example.viewmodel.PayrollUiState
import com.example.viewmodel.formatDayCount

@Composable
fun PayrollReportScreen(
    payroll: PayrollUiState,
    onLoadReport: (monthKey: String, startDay: Int, endDay: Int) -> Unit
) {
    val context = LocalContext.current
    var monthKey by remember(payroll.monthKey) { mutableStateOf(payroll.monthKey) }
    var startDayText by remember(payroll.startDay) { mutableStateOf(payroll.startDay.toString()) }
    var endDayText by remember(payroll.endDay) { mutableStateOf(payroll.endDay.toString()) }
    var searchQuery by remember { mutableStateOf("") }
    var localFeedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (payroll.rows.isEmpty()) {
            onLoadReport(monthKey, startDayText.toIntOrNull() ?: 1, endDayText.toIntOrNull() ?: 31)
        }
    }

    val filteredRows = remember(payroll.rows, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) payroll.rows
        else payroll.rows.filter {
            it.fullName.lowercase().contains(q) || it.employeeCode.lowercase().contains(q)
        }
    }

    val totalEstSalary = remember(filteredRows) {
        filteredRows.sumOf { it.estimatedSalary }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Monthly Attendance Report & Payroll",
                    style = MaterialTheme.typography.titleLarge,
                    color = Slate900
                )
                Text(
                    text = "Review monthly attendance summaries, paid/unpaid leave, and export estimated salary to CSV.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showMonthPicker = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(54.dp)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(monthKey, fontFamily = MonoFontFamily)
                    }

                    OutlinedTextField(
                        value = startDayText,
                        onValueChange = { startDayText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Start") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(0.8f)
                    )

                    OutlinedTextField(
                        value = endDayText,
                        onValueChange = { endDayText = it.filter(Char::isDigit).take(2) },
                        label = { Text("End") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            localFeedback = null
                            onLoadReport(
                                monthKey,
                                (startDayText.toIntOrNull() ?: 1).coerceIn(1, 31),
                                (endDayText.toIntOrNull() ?: 31).coerceIn(1, 31)
                            )
                        },
                        enabled = !payroll.loading,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("payroll_load_button")
                    ) {
                        if (payroll.loading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Load Report")
                    }

                    OutlinedButton(
                        onClick = {
                            if (payroll.rows.isEmpty()) {
                                localFeedback = FeedbackMessage("Please load the monthly report first.", isError = true)
                            } else {
                                localFeedback = null
                                CsvExporter.sharePayrollCsv(context, monthKey, payroll.rows)
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Teal800),
                        border = BorderStroke(1.dp, Teal700),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("payroll_export_csv_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                }

                FeedbackBanner(localFeedback ?: payroll.feedback)
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter employee...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    color = Slate50,
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Est. Payout", style = MaterialTheme.typography.labelLarge, color = Slate600)
                        Text(
                            text = TimeAndGeo.formatInr(totalEstSalary),
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Slate900
                        )
                    }
                }
            }
        }

        if (payroll.loading && payroll.rows.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Teal700)
                }
            }
        } else if (filteredRows.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.FilePresent,
                    title = "No payroll records",
                    subtitle = "No payroll records found for this month."
                )
            }
        } else {
            items(filteredRows, key = { it.employeeCode }) { r ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.fullName, style = MaterialTheme.typography.titleSmall, color = Slate900)
                                Text(
                                    text = "${r.employeeCode} · ${if (r.isActive) "Active" else "Inactive"}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate500
                                )
                            }
                            Text(
                                text = TimeAndGeo.formatInr(r.estimatedSalary),
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Teal800
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "P:${formatDayCount(r.presentDays)} · H:${formatDayCount(r.halfDays)} · L:${formatDayCount(r.leaveDays)} · R:${formatDayCount(r.rejectedDays)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate700
                            )
                            Text(
                                text = "Payable: ${formatDayCount(r.payableDays)}d",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate900
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Rule ${formatDayCount(r.holidayDays)}d · Paid ${formatDayCount(r.paidLeaveUsed)}d · Unpaid ${formatDayCount(r.unpaidLeaveDays)}d",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600
                            )
                            Text(
                                text = "Bal: ${formatDayCount(r.leaveBalance)}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (r.leaveBalance < 0) Red700 else Slate700
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonthKey = monthKey,
            onDismiss = { showMonthPicker = false },
            onMonthSelected = {
                monthKey = it
                onLoadReport(it, startDayText.toIntOrNull() ?: 1, endDayText.toIntOrNull() ?: 31)
            }
        )
    }
}
