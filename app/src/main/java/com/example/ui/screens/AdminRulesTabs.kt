package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SupabaseClient
import com.example.model.AttendanceStatus
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.MonthlyLeaveCalendarRow
import com.example.model.SalaryProfile
import com.example.ui.components.AttendDeskDatePickerDialog
import com.example.ui.components.AttendDeskTimePickerDialog
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red200
import com.example.ui.theme.Red50
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo
import com.example.viewmodel.formatDayCount
import kotlinx.coroutines.launch
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCorrectionTab(
    employees: List<Employee>,
    currentAdmin: Employee? = null,
    supabase: SupabaseClient,
    onDataChanged: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var empId by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }
    var inTime by remember { mutableStateOf("") }
    var outTime by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(AttendanceStatus.PRESENT) }
    var remarks by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<FeedbackMessage?>(null) }

    var empExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showInPicker by remember { mutableStateOf(false) }
    var showOutPicker by remember { mutableStateOf(false) }

    fun submit(
        overrideStatus: AttendanceStatus? = null,
        explicitActionType: String? = null
    ) {
        if (busy) return
        msg = null
        if (empId.isBlank()) {
            msg = FeedbackMessage("Please select an employee.", true)
            return
        }
        if (reason.trim().isBlank()) {
            msg = FeedbackMessage("Correction reason is required.", true)
            return
        }
        val finalStatus = overrideStatus ?: status
        val checkInIso = TimeAndGeo.combineDateAndTimeToISO(date, inTime)
        val checkOutIso = TimeAndGeo.combineDateAndTimeToISO(date, outTime)
        val attribution = TimeAndGeo.resolveAdminAction(
            admin = currentAdmin,
            previousRecord = null,
            newStatus = finalStatus.apiValue,
            newCheckInIso = checkInIso,
            newCheckOutIso = checkOutIso,
            explicitActionType = explicitActionType
        )
        val finalRemarks = TimeAndGeo.mergeRemarksWithAdminAttribution(
            remarks = remarks.trim().ifBlank { null },
            actionLabel = attribution.actionLabel,
            actionAtIso = attribution.actionAtIso,
            adminCode = attribution.actionByCode,
            adminRole = attribution.actionByRole
        )
        scope.launch {
            busy = true
            runCatching {
                supabase.adminUpsertAttendance(
                    id = null,
                    employeeId = empId,
                    attendanceDate = date,
                    checkInTime = checkInIso,
                    checkOutTime = checkOutIso,
                    status = finalStatus.apiValue,
                    remarks = finalRemarks,
                    reason = reason.trim(),
                    actionById = attribution.actionById,
                    actionByName = attribution.actionByName,
                    actionByCode = attribution.actionByCode,
                    actionByRole = attribution.actionByRole,
                    actionType = attribution.actionType,
                    actionLabel = attribution.actionLabel,
                    actionAt = attribution.actionAtIso
                )
                msg = FeedbackMessage("Attendance (${finalStatus.apiValue}) saved (${attribution.actionLabel}).", false)
                inTime = ""
                outTime = ""
                remarks = ""
                reason = ""
                onDataChanged()
            }.onFailure { err ->
                msg = FeedbackMessage("Attendance correction error: ${err.message}", true)
            }
            busy = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, Slate200),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Manual Attendance Add / Approve / Reject", style = MaterialTheme.typography.titleMedium, color = Slate900)

                ExposedDropdownMenuBox(expanded = empExpanded, onExpandedChange = { empExpanded = !empExpanded }) {
                    val selected = employees.firstOrNull { it.id == empId }
                    OutlinedTextField(
                        value = selected?.let { "${it.employeeCode} - ${it.fullName}" } ?: "Select employee",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Employee") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = empExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = empExpanded, onDismissRequest = { empExpanded = false }) {
                        employees.forEach { e ->
                            DropdownMenuItem(
                                text = { Text("${e.employeeCode} - ${e.fullName}") },
                                onClick = {
                                    empId = e.id
                                    empExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Text(date, fontFamily = MonoFontFamily)
                    }

                    ExposedDropdownMenuBox(
                        expanded = statusExpanded,
                        onExpandedChange = { statusExpanded = !statusExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = status.apiValue,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Status") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                            AttendanceStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.apiValue) },
                                    onClick = {
                                        status = st
                                        statusExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showInPicker = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Check In: ${inTime.ifBlank { "--:--" }}", fontFamily = MonoFontFamily, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showOutPicker = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Check Out: ${outTime.ifBlank { "--:--" }}", fontFamily = MonoFontFamily, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Correction Reason (required)") },
                    placeholder = { Text("e.g. Missed check-in") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FeedbackBanner(msg)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { submit(AttendanceStatus.PRESENT, explicitActionType = "approved") },
                        enabled = !busy,
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Emerald50, contentColor = Emerald700),
                        border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("correction_approve_button")
                    ) {
                        Text("Approve", fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { submit(AttendanceStatus.REJECTED, explicitActionType = "rejected") },
                        enabled = !busy,
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Red50, contentColor = Red700),
                        border = BorderStroke(1.dp, Red200),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("correction_reject_button")
                    ) {
                        Text("Reject", fontSize = 13.sp)
                    }
                }
                Button(
                    onClick = { submit() },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("correction_save_button")
                ) {
                    Text("Save Attendance")
                }
            }
        }
    }

    if (showDatePicker) AttendDeskDatePickerDialog(date, { showDatePicker = false }, { date = it })
    if (showInPicker) AttendDeskTimePickerDialog(inTime.ifBlank { "09:00" }, { showInPicker = false }, { inTime = it })
    if (showOutPicker) AttendDeskTimePickerDialog(outTime.ifBlank { "18:00" }, { showOutPicker = false }, { outTime = it })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLeaveAndSalaryTab(
    employees: List<Employee>,
    currentEmployeeId: String,
    salaryProfiles: Map<String, SalaryProfile> = emptyMap(),
    supabase: SupabaseClient,
    onSalaryProfileUpdated: (SalaryProfile) -> Unit = {},
    onDataChanged: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var empId by remember { mutableStateOf("") }
    var leaveDelta by remember { mutableStateOf("") }
    var monthlySalary by remember { mutableStateOf("") }
    var allowancesText by remember { mutableStateOf("") }
    var pfText by remember { mutableStateOf("") }
    var gratuityText by remember { mutableStateOf("") }
    var otherDeductionsText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<FeedbackMessage?>(null) }
    var empExpanded by remember { mutableStateOf(false) }

    fun populateProfileFields(targetEmpId: String) {
        val prof = salaryProfiles[targetEmpId]
        if (prof != null) {
            monthlySalary = if (prof.monthlySalary > 0) prof.monthlySalary.toString() else ""
            allowancesText = if (prof.allowances > 0) prof.allowances.toString() else ""
            pfText = if (prof.pfDeduction > 0) prof.pfDeduction.toString() else ""
            gratuityText = if (prof.gratuityDeduction > 0) prof.gratuityDeduction.toString() else ""
            otherDeductionsText = if (prof.otherDeductions > 0) prof.otherDeductions.toString() else ""
        } else {
            monthlySalary = ""
            allowancesText = ""
            pfText = ""
            gratuityText = ""
            otherDeductionsText = ""
        }
    }

    val baseSalVal = monthlySalary.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val allowancesVal = allowancesText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val pfVal = pfText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val gratuityVal = gratuityText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val otherDedVal = otherDeductionsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalDeductionsVal = pfVal + gratuityVal + otherDedVal
    val netSalaryPreview = (baseSalVal + allowancesVal - totalDeductionsVal).coerceAtLeast(0.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, Slate200),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Leave Adjustment (+/-) & Statutory Salary Setup", style = MaterialTheme.typography.titleMedium, color = Slate900)

                ExposedDropdownMenuBox(expanded = empExpanded, onExpandedChange = { empExpanded = !empExpanded }) {
                    val selected = employees.firstOrNull { it.id == empId }
                    OutlinedTextField(
                        value = selected?.let { "${it.employeeCode} - ${it.fullName}" } ?: "Select employee",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Employee") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = empExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = empExpanded, onDismissRequest = { empExpanded = false }) {
                        employees.forEach { e ->
                            DropdownMenuItem(
                                text = { Text("${e.employeeCode} - ${e.fullName}") },
                                onClick = {
                                    empId = e.id
                                    populateProfileFields(e.id)
                                    empExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = leaveDelta,
                        onValueChange = { leaveDelta = it },
                        label = { Text("Leave +/- Days") },
                        placeholder = { Text("e.g. 2 or -1") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = monthlySalary,
                        onValueChange = { monthlySalary = it },
                        label = { Text("Base Salary (₹)") },
                        placeholder = { Text("25000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = allowancesText,
                        onValueChange = { allowancesText = it },
                        label = { Text("Allowances (₹)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pfText,
                        onValueChange = { pfText = it },
                        label = { Text("PF (₹)") },
                        placeholder = { Text("1800") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = gratuityText,
                        onValueChange = { gratuityText = it },
                        label = { Text("Gratuity (₹)") },
                        placeholder = { Text("1200") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = otherDeductionsText,
                        onValueChange = { otherDeductionsText = it },
                        label = { Text("Other Ded. (₹)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (baseSalVal > 0 || allowancesVal > 0 || totalDeductionsVal > 0) {
                    androidx.compose.material3.Surface(
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Gross (Base + Allowances)", style = MaterialTheme.typography.bodySmall, color = Slate600)
                                Text(TimeAndGeo.formatInr(baseSalVal + allowancesVal), fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Slate900)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total Deductions (PF + Gratuity + Other)", style = MaterialTheme.typography.bodySmall, color = Red700)
                                Text("-${TimeAndGeo.formatInr(totalDeductionsVal)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Red700)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Net Monthly Salary", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Slate900)
                                Text(TimeAndGeo.formatInr(netSalaryPreview), fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, color = Emerald700)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (required for leave adjustment)") },
                    placeholder = { Text("Opening balance / Statutory salary setup") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FeedbackBanner(msg)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (busy) return@Button
                            msg = null
                            val delta = leaveDelta.toDoubleOrNull()
                            when {
                                empId.isBlank() -> msg = FeedbackMessage("Please select an employee.", true)
                                delta == null || delta == 0.0 -> msg = FeedbackMessage("Enter a valid non-zero leave adjustment.", true)
                                reason.trim().isBlank() -> msg = FeedbackMessage("Reason is required for leave adjustment.", true)
                                else -> scope.launch {
                                    busy = true
                                    runCatching {
                                        supabase.adminAdjustLeave(empId, delta, reason.trim())
                                        msg = FeedbackMessage(
                                            "Leave ledger updated (${if (delta > 0) "+$delta" else delta} days).",
                                            false
                                        )
                                        leaveDelta = ""
                                        reason = ""
                                        if (empId == currentEmployeeId) onDataChanged()
                                    }.onFailure { err ->
                                        msg = FeedbackMessage("Leave adjustment error: ${err.message}", true)
                                    }
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Adjust Leave", fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            if (busy) return@Button
                            msg = null
                            val sal = monthlySalary.toDoubleOrNull()
                            val allow = allowancesText.ifBlank { "0" }.toDoubleOrNull()
                            val pf = pfText.ifBlank { "0" }.toDoubleOrNull()
                            val grat = gratuityText.ifBlank { "0" }.toDoubleOrNull()
                            val other = otherDeductionsText.ifBlank { "0" }.toDoubleOrNull()
                            when {
                                empId.isBlank() -> msg = FeedbackMessage("Please select an employee.", true)
                                sal == null || sal < 0 -> msg = FeedbackMessage("Enter a valid monthly salary.", true)
                                allow == null || allow < 0 || pf == null || pf < 0 || grat == null || grat < 0 || other == null || other < 0 ->
                                    msg = FeedbackMessage("Enter valid non-negative statutory amounts.", true)
                                else -> scope.launch {
                                    busy = true
                                    runCatching {
                                        val existingQuota = salaryProfiles[empId]?.monthlyLeaveQuota ?: 1.5
                                        supabase.adminSetSalaryProfile(
                                            employeeId = empId,
                                            monthlySalary = sal,
                                            monthlyLeaveQuota = existingQuota,
                                            reason = reason.trim().ifBlank { "Statutory salary profile updated" },
                                            allowances = allow,
                                            pfDeduction = pf,
                                            gratuityDeduction = grat,
                                            otherDeductions = other
                                        )
                                        val net = (sal + allow - pf - grat - other).coerceAtLeast(0.0)
                                        onSalaryProfileUpdated(
                                            SalaryProfile(
                                                employeeId = empId,
                                                monthlySalary = sal,
                                                monthlyLeaveQuota = existingQuota,
                                                allowances = allow,
                                                pfDeduction = pf,
                                                gratuityDeduction = grat,
                                                otherDeductions = other,
                                                netSalary = net
                                            )
                                        )
                                        msg = FeedbackMessage(
                                            "Salary saved. Net Payable: ${TimeAndGeo.formatInr(net)}/month (Ded: ${TimeAndGeo.formatInr(pf + grat + other)}).",
                                            false
                                        )
                                        onDataChanged()
                                    }.onFailure { err ->
                                        msg = FeedbackMessage("Salary save error: ${err.message}", true)
                                    }
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Slate800),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Save Salary", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminLeaveCalendarTab(
    calendarRows: List<MonthlyLeaveCalendarRow>,
    supabase: SupabaseClient,
    onReload: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var calMonth by remember { mutableStateOf(TimeAndGeo.getCurrentMonthIST()) }
    var calLeaves by remember { mutableStateOf("") }
    var calNotes by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<FeedbackMessage?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Month-Wise Leave Calendar", style = MaterialTheme.typography.titleMedium, color = Slate900)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showMonthPicker = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                        ) {
                            Text(calMonth, fontFamily = MonoFontFamily)
                        }
                        OutlinedTextField(
                            value = calLeaves,
                            onValueChange = { calLeaves = it },
                            label = { Text("Allowed Leaves") },
                            placeholder = { Text("e.g. 4") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = calNotes,
                        onValueChange = { calNotes = it },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("Festival / Monthly leave quota") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FeedbackBanner(msg)

                    Button(
                        onClick = {
                            if (busy) return@Button
                            msg = null
                            val leavesVal = calLeaves.toDoubleOrNull()
                            when {
                                calMonth.isBlank() -> msg = FeedbackMessage("Please select a month.", true)
                                leavesVal == null || leavesVal < 0 -> msg = FeedbackMessage("Enter valid allowed leave days.", true)
                                else -> scope.launch {
                                    busy = true
                                    runCatching {
                                        supabase.adminSetMonthLeaveQuota(calMonth, leavesVal, calNotes.trim().ifBlank { null })
                                        msg = FeedbackMessage("Saved ${formatDayCount(leavesVal)} allowed leave day(s) for $calMonth.", false)
                                        calNotes = ""
                                        onReload()
                                    }.onFailure { err ->
                                        msg = FeedbackMessage("Calendar save error: ${err.message}", true)
                                    }
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Save Month Leave Rule")
                    }
                }
            }
        }

        item {
            Text("Saved Month Rules", style = MaterialTheme.typography.titleSmall, color = Slate900)
        }

        if (calendarRows.isEmpty()) {
            item {
                Text("No monthly leave rules have been set yet.", style = MaterialTheme.typography.bodySmall, color = Slate500)
            }
        } else {
            items(calendarRows, key = { it.monthKey }) { row ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.monthKey, fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold, color = Slate900)
                            Text(row.notes ?: "-", style = MaterialTheme.typography.bodySmall, color = Slate600)
                        }
                        Text(
                            text = "${formatDayCount(row.allowedLeaves)}d",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Teal800
                        )
                    }
                }
            }
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(calMonth, { showMonthPicker = false }, { calMonth = it })
    }
}
