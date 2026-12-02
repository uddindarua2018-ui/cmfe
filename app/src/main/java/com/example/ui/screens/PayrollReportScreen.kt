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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SupabaseClient
import com.example.model.FeedbackMessage
import com.example.model.MonthlyReportRow
import com.example.model.SalaryProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.CsvExporter
import com.example.util.TimeAndGeo
import com.example.viewmodel.PayrollUiState
import com.example.viewmodel.formatDayCount
import kotlinx.coroutines.launch

@Composable
fun PayrollReportScreen(
    payroll: PayrollUiState,
    supabase: SupabaseClient? = null,
    salaryProfiles: Map<String, SalaryProfile> = emptyMap(),
    onProfileSaved: (SalaryProfile) -> Unit = {},
    onLoadReport: (monthKey: String, startDay: Int, endDay: Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var monthKey by remember(payroll.monthKey) { mutableStateOf(payroll.monthKey) }
    var startDayText by remember(payroll.startDay) { mutableStateOf(payroll.startDay.toString()) }
    var endDayText by remember(payroll.endDay) { mutableStateOf(payroll.endDay.toString()) }
    var searchQuery by remember { mutableStateOf("") }
    var localFeedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }

    var editPayTarget by remember { mutableStateOf<MonthlyReportRow?>(null) }
    var editBaseSalary by remember { mutableStateOf("") }
    var editAllowances by remember { mutableStateOf("") }
    var editPf by remember { mutableStateOf("") }
    var editGratuity by remember { mutableStateOf("") }
    var editOtherDed by remember { mutableStateOf("") }
    var editBusy by remember { mutableStateOf(false) }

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

    val totalNetPayable = remember(filteredRows) {
        filteredRows.sumOf { it.netPayable }
    }
    val totalDeductionsAll = remember(filteredRows) {
        filteredRows.sumOf { it.totalDeductions }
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Net Payable", style = MaterialTheme.typography.labelLarge, color = Slate600)
                            Text(
                                text = TimeAndGeo.formatInr(totalNetPayable),
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = Slate900
                            )
                        }
                        if (totalDeductionsAll > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Statutory Deductions (PF + Gratuity + Other)", style = MaterialTheme.typography.bodySmall, color = Slate500)
                                Text(
                                    text = "-${TimeAndGeo.formatInr(totalDeductionsAll)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Red700
                                )
                            }
                        }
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
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = TimeAndGeo.formatInr(r.netPayable),
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = Teal800
                                )
                                Text(
                                    text = "Net Payable",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Slate500
                                )
                            }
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

                        Surface(
                            color = Slate50,
                            border = BorderStroke(1.dp, Slate200),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Base Est. (${TimeAndGeo.formatInr(r.monthlySalary)}/mo)", style = MaterialTheme.typography.labelSmall, color = Slate600)
                                    Text(TimeAndGeo.formatInr(r.estimatedSalary), fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = Slate900)
                                }
                                if (r.adjustedPayable != null) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Shortfall Adjusted Payable", style = MaterialTheme.typography.labelSmall, color = Emerald700, fontWeight = FontWeight.SemiBold)
                                        Text(TimeAndGeo.formatInr(r.adjustedPayable), fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = Emerald700, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (r.allowances > 0) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Allowances", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                                        Text("+${TimeAndGeo.formatInr(r.allowances)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = Emerald700)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = "PF: ${TimeAndGeo.formatInr(r.pfDeduction)} · Gratuity: ${TimeAndGeo.formatInr(r.gratuityDeduction)} · Other: ${TimeAndGeo.formatInr(r.otherDeductions)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Slate600
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Deductions", style = MaterialTheme.typography.labelSmall, color = Red700)
                                    Text("-${TimeAndGeo.formatInr(r.totalDeductions)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = Red700)
                                }
                            }
                        }

                        if (supabase != null && !r.employeeId.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val prof = salaryProfiles[r.employeeId]
                                        editPayTarget = r
                                        editBaseSalary = (prof?.monthlySalary ?: r.monthlySalary).let { if (it > 0) it.toString() else "" }
                                        editAllowances = (prof?.allowances ?: r.allowances).let { if (it > 0) it.toString() else "0" }
                                        editPf = (prof?.pfDeduction ?: r.pfDeduction).let { if (it > 0) it.toString() else "0" }
                                        editGratuity = (prof?.gratuityDeduction ?: r.gratuityDeduction).let { if (it > 0) it.toString() else "0" }
                                        editOtherDed = (prof?.otherDeductions ?: r.otherDeductions).let { if (it > 0) it.toString() else "0" }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Teal50,
                                        contentColor = Teal800
                                    ),
                                    border = BorderStroke(1.dp, Teal200),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit Statutory / Pay", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val target = editPayTarget
    if (target != null && supabase != null && !target.employeeId.isNullOrBlank()) {
        val baseVal = editBaseSalary.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val allowVal = editAllowances.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val pfVal = editPf.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val gratVal = editGratuity.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val otherVal = editOtherDed.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val totalDedPreview = pfVal + gratVal + otherVal
        val netPreview = (baseVal + allowVal - totalDedPreview).coerceAtLeast(0.0)

        Dialog(
            onDismissRequest = { editPayTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.White
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Statutory Pay · ${target.fullName}", style = MaterialTheme.typography.titleMedium, color = Slate900)
                            Text(target.employeeCode, fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                        IconButton(onClick = { editPayTarget = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close statutory modal")
                        }
                    }
                    HorizontalDivider(color = Slate200)

                    OutlinedTextField(
                        value = editBaseSalary,
                        onValueChange = { editBaseSalary = it },
                        label = { Text("Base Monthly Salary (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = editAllowances,
                            onValueChange = { editAllowances = it },
                            label = { Text("Allowances (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editPf,
                            onValueChange = { editPf = it },
                            label = { Text("PF (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = editGratuity,
                            onValueChange = { editGratuity = it },
                            label = { Text("Gratuity (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editOtherDed,
                            onValueChange = { editOtherDed = it },
                            label = { Text("Other Ded. (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        color = Emerald50,
                        border = BorderStroke(1.dp, Slate200),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total Deductions", style = MaterialTheme.typography.bodySmall, color = Red700)
                                Text("-${TimeAndGeo.formatInr(totalDedPreview)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Red700)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Net Monthly Salary", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Slate900)
                                Text(TimeAndGeo.formatInr(netPreview), fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = Emerald700)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (editBusy) return@Button
                            scope.launch {
                                editBusy = true
                                runCatching {
                                    val quota = salaryProfiles[target.employeeId]?.monthlyLeaveQuota ?: 1.5
                                    supabase.adminSetSalaryProfile(
                                        employeeId = target.employeeId,
                                        monthlySalary = baseVal,
                                        monthlyLeaveQuota = quota,
                                        reason = "Updated statutory payroll fields ($monthKey)",
                                        allowances = allowVal,
                                        pfDeduction = pfVal,
                                        gratuityDeduction = gratVal,
                                        otherDeductions = otherVal
                                    )
                                    onProfileSaved(
                                        SalaryProfile(
                                            employeeId = target.employeeId,
                                            monthlySalary = baseVal,
                                            monthlyLeaveQuota = quota,
                                            allowances = allowVal,
                                            pfDeduction = pfVal,
                                            gratuityDeduction = gratVal,
                                            otherDeductions = otherVal,
                                            netSalary = netPreview
                                        )
                                    )
                                    localFeedback = FeedbackMessage(
                                        "Saved statutory fields for ${target.fullName} (Net Monthly: ${TimeAndGeo.formatInr(netPreview)}).",
                                        isError = false
                                    )
                                    editPayTarget = null
                                }.onFailure { err ->
                                    localFeedback = FeedbackMessage("Save failed: ${err.message}", isError = true)
                                }
                                editBusy = false
                            }
                        },
                        enabled = !editBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(if (editBusy) "Saving..." else "Save Statutory Fields")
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
