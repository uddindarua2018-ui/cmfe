package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SupabaseClient
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.MonthlyLeaveCalendarRow
import com.example.model.SalaryProfile
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealDeep
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateTextSecondary
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.MonthYearPickerDialog
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch
import kotlin.math.max

@Composable
fun AdminLeaveAdjustmentTab(
    allEmployees: List<Employee>,
    supabaseClient: SupabaseClient,
    onRefreshAll: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var empId by remember(allEmployees) { mutableStateOf(allEmployees.firstOrNull()?.id.orEmpty()) }
    var empDropdownExpanded by remember { mutableStateOf(false) }
    var deltaDays by remember { mutableStateOf("") }
    var entryType by remember { mutableStateOf("manual_adjustment") }
    var entryTypeExpanded by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    val selectedEmp = allEmployees.firstOrNull { it.id == empId }
    val entryOptions = listOf(
        "manual_adjustment" to "Manual Adjustment",
        "opening_balance" to "Opening Balance",
        "bonus_credit" to "Bonus Credit"
    )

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Balance, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Manual Leave Ledger Adjustment",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { empDropdownExpanded = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = selectedEmp?.let { "${it.fullName} (${it.employeeCode})" } ?: "Select employee",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select employee")
                }
                DropdownMenu(
                    expanded = empDropdownExpanded,
                    onDismissRequest = { empDropdownExpanded = false }
                ) {
                    allEmployees.forEach { emp ->
                        DropdownMenuItem(
                            text = { Text("${emp.fullName} (${emp.employeeCode})") },
                            onClick = {
                                empId = emp.id
                                empDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = deltaDays,
                    onValueChange = { deltaDays = it },
                    label = { Text("Delta Days (+/-)") },
                    placeholder = { Text("+1.5 or -2") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )

                Box(modifier = Modifier.weight(1.2f)) {
                    OutlinedButton(
                        onClick = { entryTypeExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                    ) {
                        Text(
                            text = entryOptions.firstOrNull { it.first == entryType }?.second ?: entryType,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select entry type")
                    }
                    DropdownMenu(
                        expanded = entryTypeExpanded,
                        onDismissRequest = { entryTypeExpanded = false }
                    ) {
                        entryOptions.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    entryType = key
                                    entryTypeExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Reason") },
                placeholder = { Text("Comp-off credit or balance correction") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FeedbackBanner(feedback = feedback)

            Button(
                onClick = {
                    val delta = deltaDays.trim().toDoubleOrNull()
                    if (empId.isBlank() || delta == null || delta == 0.0 || reason.isBlank()) {
                        feedback = FeedbackMessage("Select employee, non-zero days (+/-), and reason.", isError = true)
                        return@Button
                    }
                    scope.launch {
                        busy = true
                        feedback = null
                        runCatching {
                            supabaseClient.adminAdjustLeave(
                                employeeId = empId,
                                deltaDays = delta,
                                reason = reason.trim(),
                                entryType = entryType
                            )
                            onRefreshAll()
                            val label = if (delta > 0) "+${TimeAndGeo.formatDayCount(delta)}" else TimeAndGeo.formatDayCount(delta)
                            feedback = FeedbackMessage("Adjusted leave balance by ${label}d.", isError = false)
                            deltaDays = ""
                            reason = ""
                        }.onFailure { err ->
                            feedback = FeedbackMessage(err.message ?: "Leave adjustment failed.", isError = true)
                        }
                        busy = false
                    }
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("admin_apply_leave_button")
            ) {
                Text(if (busy) "Applying..." else "Apply Leave Adjustment")
            }
        }
    }
}

@Composable
fun AdminSalaryProfileTab(
    allEmployees: List<Employee>,
    salaryProfiles: Map<String, SalaryProfile>,
    supabaseClient: SupabaseClient,
    onUpdateSalaryProfileLocally: (SalaryProfile) -> Unit,
    onReloadLocations: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var empId by remember(allEmployees) { mutableStateOf(allEmployees.firstOrNull()?.id.orEmpty()) }
    var empDropdownExpanded by remember { mutableStateOf(false) }
    var monthlySalary by remember { mutableStateOf("") }
    var leaveQuota by remember { mutableStateOf("1.5") }
    var allowances by remember { mutableStateOf("0") }
    var pfDeduction by remember { mutableStateOf("0") }
    var gratuityDeduction by remember { mutableStateOf("0") }
    var otherDeductions by remember { mutableStateOf("0") }
    var reason by remember { mutableStateOf("Salary profile update") }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    LaunchedEffect(empId, salaryProfiles) {
        val prof = salaryProfiles[empId]
        if (prof != null) {
            monthlySalary = TimeAndGeo.formatDayCount(prof.monthlySalary)
            leaveQuota = TimeAndGeo.formatDayCount(prof.monthlyLeaveQuota)
            allowances = TimeAndGeo.formatDayCount(prof.allowances)
            pfDeduction = TimeAndGeo.formatDayCount(prof.pfDeduction)
            gratuityDeduction = TimeAndGeo.formatDayCount(prof.gratuityDeduction)
            otherDeductions = TimeAndGeo.formatDayCount(prof.otherDeductions)
        }
    }

    val salVal = monthlySalary.trim().toDoubleOrNull() ?: 0.0
    val allowVal = allowances.trim().toDoubleOrNull() ?: 0.0
    val pfVal = pfDeduction.trim().toDoubleOrNull() ?: 0.0
    val gratVal = gratuityDeduction.trim().toDoubleOrNull() ?: 0.0
    val otherVal = otherDeductions.trim().toDoubleOrNull() ?: 0.0
    val netPreview = max(0.0, salVal + allowVal - pfVal - gratVal - otherVal)
    val selectedEmp = allEmployees.firstOrNull { it.id == empId }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.CurrencyRupee, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                Text(
                    text = "Salary Profile & Statutory Deductions",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { empDropdownExpanded = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = selectedEmp?.let { "${it.fullName} (${it.employeeCode})" } ?: "Select employee",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select employee")
                }
                DropdownMenu(
                    expanded = empDropdownExpanded,
                    onDismissRequest = { empDropdownExpanded = false }
                ) {
                    allEmployees.forEach { emp ->
                        DropdownMenuItem(
                            text = { Text("${emp.fullName} (${emp.employeeCode})") },
                            onClick = {
                                empId = emp.id
                                empDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = monthlySalary,
                    onValueChange = { monthlySalary = it },
                    label = { Text("Monthly Base Salary (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = leaveQuota,
                    onValueChange = { leaveQuota = it },
                    label = { Text("Leave Quota (days)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = allowances,
                    onValueChange = { allowances = it },
                    label = { Text("Allowances (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pfDeduction,
                    onValueChange = { pfDeduction = it },
                    label = { Text("PF Deduction (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = gratuityDeduction,
                    onValueChange = { gratuityDeduction = it },
                    label = { Text("Gratuity Deduction (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = otherDeductions,
                    onValueChange = { otherDeductions = it },
                    label = { Text("Other Deductions (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = MarineTealSoft,
                border = BorderStroke(1.dp, MarineTealLight),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Net Monthly Package Preview",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MarineTealDeep
                    )
                    Text(
                        text = TimeAndGeo.formatInr(netPreview),
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = MarineTealDark
                    )
                }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Audit Reason") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            FeedbackBanner(feedback = feedback)

            Button(
                onClick = {
                    if (empId.isBlank() || salVal < 0.0 || reason.isBlank()) {
                        feedback = FeedbackMessage("Select employee, valid monthly salary, and reason.", isError = true)
                        return@Button
                    }
                    val quotaVal = leaveQuota.trim().toDoubleOrNull() ?: 1.5
                    scope.launch {
                        busy = true
                        feedback = null
                        runCatching {
                            supabaseClient.adminSetSalaryProfile(
                                employeeId = empId,
                                monthlySalary = salVal,
                                monthlyLeaveQuota = quotaVal,
                                reason = reason.trim(),
                                allowances = allowVal,
                                pfDeduction = pfVal,
                                gratuityDeduction = gratVal,
                                otherDeductions = otherVal
                            )
                            onUpdateSalaryProfileLocally(
                                SalaryProfile(
                                    employeeId = empId,
                                    monthlySalary = salVal,
                                    monthlyLeaveQuota = quotaVal,
                                    allowances = allowVal,
                                    pfDeduction = pfVal,
                                    gratuityDeduction = gratVal,
                                    otherDeductions = otherVal,
                                    netSalary = netPreview
                                )
                            )
                            onReloadLocations()
                            feedback = FeedbackMessage(
                                "Saved salary profile (Net ${TimeAndGeo.formatInr(netPreview)}).",
                                isError = false
                            )
                        }.onFailure { err ->
                            feedback = FeedbackMessage(err.message ?: "Failed to save salary profile.", isError = true)
                        }
                        busy = false
                    }
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("admin_save_salary_profile_button")
            ) {
                Text(if (busy) "Saving..." else "Save Salary Profile")
            }
        }
    }
}

@Composable
fun AdminMonthlyQuotaTab(
    calendarRows: List<MonthlyLeaveCalendarRow>,
    supabaseClient: SupabaseClient,
    onReloadLocations: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var monthKey by remember { mutableStateOf(TimeAndGeo.getCurrentMonthIST()) }
    var allowedLeaves by remember { mutableStateOf("1.5") }
    var notes by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }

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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Monthly Leave Calendar Rule",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showPicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(monthKey, fontFamily = FontFamily.Monospace)
                    }
                    OutlinedTextField(
                        value = allowedLeaves,
                        onValueChange = { allowedLeaves = it },
                        label = { Text("Allowed Paid Leaves") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.2f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    placeholder = { Text("Festival holidays or monthly leave policy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FeedbackBanner(feedback = feedback)

                Button(
                    onClick = {
                        val valDays = allowedLeaves.trim().toDoubleOrNull()
                        if (valDays == null || valDays < 0.0) {
                            feedback = FeedbackMessage("Enter valid allowed leave days.", isError = true)
                            return@Button
                        }
                        scope.launch {
                            busy = true
                            feedback = null
                            runCatching {
                                supabaseClient.adminSetMonthLeaveQuota(
                                    monthKey = monthKey,
                                    allowedLeaves = valDays,
                                    notes = notes.trim().takeIf { it.isNotEmpty() }
                                )
                                onReloadLocations()
                                feedback = FeedbackMessage(
                                    "Updated $monthKey leave calendar quota to ${TimeAndGeo.formatDayCount(valDays)}d.",
                                    isError = false
                                )
                            }.onFailure { err ->
                                feedback = FeedbackMessage(err.message ?: "Failed to update monthly rule.", isError = true)
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("admin_save_quota_button")
                ) {
                    Text(if (busy) "Saving..." else "Save Monthly Rule")
                }
            }
        }

        calendarRows.forEach { row ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateSurface),
                border = BorderStroke(1.dp, SlateBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.monthKey,
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        if (!row.notes.isNullOrBlank()) {
                            Text(
                                text = row.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary
                            )
                        }
                    }
                    Surface(
                        color = MarineTealSoft,
                        border = BorderStroke(1.dp, MarineTealLight),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${TimeAndGeo.formatDayCount(row.allowedLeaves)}d allowed",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = MarineTealDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    if (showPicker) {
        MonthYearPickerDialog(
            initialMonthKey = monthKey,
            onDismiss = { showPicker = false },
            onSelect = { monthKey = it }
        )
    }
}
