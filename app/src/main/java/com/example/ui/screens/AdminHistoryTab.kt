package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.ui.components.AttendDeskDatePickerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.components.SelfiePreviewDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Amber700
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo
import com.example.viewmodel.HistoryFilterMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminHistoryTab(
    employees: List<Employee>,
    supabase: SupabaseClient
) {
    val scope = rememberCoroutineScope()
    var selectedEmpId by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var filterMode by remember { mutableStateOf(HistoryFilterMode.LAST_10) }
    var filterMonth by remember { mutableStateOf(TimeAndGeo.getCurrentMonthIST()) }
    var filterYear by remember { mutableStateOf(TimeAndGeo.getCurrentYearIST()) }
    var rangeStart by remember { mutableStateOf("${TimeAndGeo.getCurrentMonthIST()}-01") }
    var rangeEnd by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }

    var records by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var previewRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    var empDropdownExpanded by remember { mutableStateOf(false) }
    var statusDropdownExpanded by remember { mutableStateOf(false) }
    var showMonthDialog by remember { mutableStateOf(false) }
    var showStartDateDialog by remember { mutableStateOf(false) }
    var showEndDateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(employees) {
        if (selectedEmpId.isBlank() && employees.isNotEmpty()) {
            selectedEmpId = employees.first().id
        }
    }

    val selectedEmployee = remember(employees, selectedEmpId) {
        employees.firstOrNull { it.id == selectedEmpId }
    }

    suspend fun loadHistory() {
        if (selectedEmpId.isBlank()) {
            records = emptyList()
            return
        }
        loading = true
        errorMsg = null
        runCatching {
            when (filterMode) {
                HistoryFilterMode.LAST_10 -> supabase.fetchAttendanceForEmployee(
                    employeeId = selectedEmpId,
                    limit = 10,
                    statusFilter = statusFilter
                )
                HistoryFilterMode.MONTH -> {
                    val lastDay = TimeAndGeo.getDaysInMonth(filterMonth)
                    supabase.fetchAttendanceForEmployee(
                        employeeId = selectedEmpId,
                        limit = 400,
                        startDate = "$filterMonth-01",
                        endDate = "$filterMonth-${lastDay.toString().padStart(2, '0')}",
                        statusFilter = statusFilter
                    )
                }
                HistoryFilterMode.YEAR -> {
                    val yr = filterYear.trim().ifBlank { TimeAndGeo.getCurrentYearIST() }
                    supabase.fetchAttendanceForEmployee(
                        employeeId = selectedEmpId,
                        limit = 500,
                        startDate = "$yr-01-01",
                        endDate = "$yr-12-31",
                        statusFilter = statusFilter
                    )
                }
                HistoryFilterMode.RANGE -> supabase.fetchAttendanceForEmployee(
                    employeeId = selectedEmpId,
                    limit = 500,
                    startDate = rangeStart,
                    endDate = rangeEnd,
                    statusFilter = statusFilter
                )
            }
        }.onSuccess {
            records = it
        }.onFailure { err ->
            errorMsg = err.message ?: "Failed to load history."
        }
        loading = false
    }

    LaunchedEffect(selectedEmpId, statusFilter, filterMode, filterMonth, filterYear, rangeStart, rangeEnd) {
        loadHistory()
    }

    val totals = remember(records) {
        var present = 0
        var halfDay = 0
        var leave = 0
        var absentRejected = 0
        var totalMins = 0L
        for (r in records) {
            when (r.status) {
                "present" -> present++
                "half_day" -> halfDay++
                "leave" -> leave++
                "absent", "rejected" -> absentRejected++
            }
            val start = TimeAndGeo.parseEpochMillis(r.checkInTime)
            val end = TimeAndGeo.parseEpochMillis(r.checkOutTime)
            if (start != null && end != null && end > start) {
                totalMins += (end - start) / 60000L
            }
        }
        val hrs = totalMins / 60
        val mins = totalMins % 60
        listOf(present, halfDay, leave, absentRejected) to "${hrs}h ${mins.toString().padStart(2, '0')}m"
    }

    val statusOptions = remember {
        listOf(
            "all" to "All Statuses",
            "present" to "Present",
            "half_day" to "Half Day",
            "leave" to "Leave",
            "absent" to "Absent",
            "rejected" to "Rejected"
        )
    }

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
                    ExposedDropdownMenuBox(
                        expanded = empDropdownExpanded,
                        onExpandedChange = { empDropdownExpanded = !empDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedEmployee?.let { "${it.employeeCode} - ${it.fullName}" } ?: "Select employee",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Choose Employee") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = empDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = empDropdownExpanded,
                            onDismissRequest = { empDropdownExpanded = false }
                        ) {
                            employees.forEach { emp ->
                                DropdownMenuItem(
                                    text = { Text("${emp.employeeCode} - ${emp.fullName}") },
                                    onClick = {
                                        selectedEmpId = emp.id
                                        empDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ExposedDropdownMenuBox(
                            expanded = statusDropdownExpanded,
                            onExpandedChange = { statusDropdownExpanded = !statusDropdownExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = statusOptions.firstOrNull { it.first == statusFilter }?.second ?: "All Statuses",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Status Filter") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusDropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = statusDropdownExpanded,
                                onDismissRequest = { statusDropdownExpanded = false }
                            ) {
                                statusOptions.forEach { (key, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            statusFilter = key
                                            statusDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { scope.launch { loadHistory() } },
                            enabled = !loading,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(10.dp))
                            .background(Slate100)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HistoryFilterMode.entries.forEach { mode ->
                            val selected = filterMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .clickable { filterMode = mode }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (mode == HistoryFilterMode.RANGE) "Custom Range" else mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) Slate900 else Slate600
                                )
                            }
                        }
                    }

                    when (filterMode) {
                        HistoryFilterMode.MONTH -> {
                            OutlinedButton(onClick = { showMonthDialog = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Month: $filterMonth", fontFamily = MonoFontFamily)
                            }
                        }
                        HistoryFilterMode.YEAR -> {
                            OutlinedTextField(
                                value = filterYear,
                                onValueChange = { filterYear = it.filter(Char::isDigit).take(4) },
                                label = { Text("Year") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HistoryFilterMode.RANGE -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showStartDateDialog = true }, modifier = Modifier.weight(1f)) {
                                    Text(rangeStart, fontFamily = MonoFontFamily, fontSize = 12.sp)
                                }
                                OutlinedButton(onClick = { showEndDateDialog = true }, modifier = Modifier.weight(1f)) {
                                    Text(rangeEnd, fontFamily = MonoFontFamily, fontSize = 12.sp)
                                }
                            }
                        }
                        HistoryFilterMode.LAST_10 -> Unit
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminStatMini("Present", totals.first[0].toString(), Emerald700, Modifier.weight(1f))
                        AdminStatMini("Half Day", totals.first[1].toString(), Amber700, Modifier.weight(1f))
                        AdminStatMini("Leave", totals.first[2].toString(), Slate900, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminStatMini("Absent / Rej", totals.first[3].toString(), Red700, Modifier.weight(1f))
                        AdminStatMini("Total Hours", totals.second, Teal800, Modifier.weight(1f))
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        FeedbackBanner(FeedbackMessage(errorMsg!!, isError = true))
                    }
                }
            }
        }

        if (loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Teal700)
                }
            }
        } else if (records.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "No attendance records",
                    subtitle = "No attendance records found for this employee and filter."
                )
            }
        } else {
            items(records, key = { it.id }) { rec ->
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = rec.attendanceDate,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = Slate900
                            )
                            Text(
                                text = "In: ${TimeAndGeo.formatTimeIST(rec.checkInTime)} · Out: ${TimeAndGeo.formatTimeIST(rec.checkOutTime)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600
                            )
                            Text(
                                text = "Dur: ${TimeAndGeo.formatDurationBetween(rec.checkInTime, rec.checkOutTime)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                            val adminAttr = TimeAndGeo.extractAdminAttribution(rec)
                            if (!adminAttr.isNullOrBlank()) {
                                Surface(
                                    color = Teal50,
                                    border = BorderStroke(1.dp, Teal200),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = adminAttr,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Teal800,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(rec.status)
                            if (!rec.selfieUrl.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { previewRecord = rec },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Teal50,
                                        contentColor = Teal800
                                    ),
                                    border = BorderStroke(1.dp, Teal200),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("View Selfie", fontSize = 11.sp)
                                }
                            } else {
                                Text("No selfie", style = MaterialTheme.typography.bodySmall, color = Slate400)
                            }
                        }
                    }
                }
            }
        }
    }

    SelfiePreviewDialog(
        record = previewRecord,
        employee = selectedEmployee,
        supabase = supabase,
        onDismiss = { previewRecord = null }
    )

    if (showMonthDialog) {
        MonthYearPickerDialog(filterMonth, { showMonthDialog = false }, { filterMonth = it })
    }
    if (showStartDateDialog) {
        AttendDeskDatePickerDialog(rangeStart, { showStartDateDialog = false }, { rangeStart = it })
    }
    if (showEndDateDialog) {
        AttendDeskDatePickerDialog(rangeEnd, { showEndDateDialog = false }, { rangeEnd = it })
    }
}

@Composable
private fun AdminStatMini(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Slate50,
        border = BorderStroke(1.dp, Slate200),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Slate500)
            Spacer(Modifier.height(2.dp))
            Text(value, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = valueColor)
        }
    }
}
