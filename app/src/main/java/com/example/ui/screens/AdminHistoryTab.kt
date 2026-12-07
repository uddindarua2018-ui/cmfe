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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateTextSecondary
import com.example.ui.components.AdminAttributionBadge
import com.example.ui.components.AttendanceEditDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.StatusBadge
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch

@Composable
fun AdminHistoryTab(
    currentAdmin: Employee?,
    allEmployees: List<Employee>,
    supabaseClient: SupabaseClient,
    onRefreshAll: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedEmpId by remember(allEmployees) { mutableStateOf(allEmployees.firstOrNull()?.id.orEmpty()) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var startDate by remember { mutableStateOf("${TimeAndGeo.getCurrentMonthIST()}-01") }
    var endDate by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }
    var records by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var editRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    val selectedEmployee = remember(allEmployees, selectedEmpId) {
        allEmployees.firstOrNull { it.id == selectedEmpId }
    }

    suspend fun loadEmployeeHistory() {
        if (selectedEmpId.isBlank()) return
        loading = true
        feedback = null
        runCatching {
            supabaseClient.fetchAttendanceForEmployee(
                employeeId = selectedEmpId,
                limit = 90,
                startDate = startDate.trim().takeIf { it.isNotEmpty() },
                endDate = endDate.trim().takeIf { it.isNotEmpty() }
            )
        }.onSuccess { rows ->
            records = rows
        }.onFailure { err ->
            feedback = FeedbackMessage(err.message ?: "Failed to load history.", isError = true)
        }
        loading = false
    }

    LaunchedEffect(selectedEmpId) {
        if (selectedEmpId.isNotBlank()) {
            loadEmployeeHistory()
        }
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Employee Attendance History",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Inspect and correct historical check-ins, statuses, and admin audit notes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dropdownExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("admin_history_employee_selector")
                    ) {
                        Text(
                            text = selectedEmployee?.let { "${it.fullName} (${it.employeeCode})" }
                                ?: "Select employee",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select employee")
                    }
                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        allEmployees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text("${emp.fullName} (${emp.employeeCode})") },
                                onClick = {
                                    selectedEmpId = emp.id
                                    dropdownExpanded = false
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
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("From (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("To (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = { scope.launch { loadEmployeeHistory() } },
                    enabled = !loading && selectedEmpId.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("admin_history_load_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (loading) "Loading History..." else "Load History")
                }

                FeedbackBanner(feedback = feedback)
            }
        }

        if (records.isEmpty()) {
            EmptyStateCard(
                title = "No records found",
                subtitle = "No attendance logs found for the selected employee and date range.",
                icon = Icons.Filled.History
            )
        } else {
            records.forEach { rec ->
                val adminInfo = remember(rec) { TimeAndGeo.extractAdminAttributionInfo(rec) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = TimeAndGeo.formatDateReadable(rec.attendanceDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusBadge(status = rec.status)
                                }
                                Text(
                                    text = "In: ${TimeAndGeo.formatTimeIST(rec.checkInTime)} · Out: ${TimeAndGeo.formatTimeIST(rec.checkOutTime)} · Dur: ${TimeAndGeo.formatDurationBetween(rec.checkInTime, rec.checkOutTime)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlateTextSecondary
                                )
                            }

                            if (selectedEmployee != null) {
                                OutlinedButton(
                                    onClick = { editRecord = rec },
                                    border = BorderStroke(1.dp, MarineTealLight),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MarineTealSoft,
                                        contentColor = MarineTealDark
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("admin_history_edit_${rec.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                        }

                        if (adminInfo != null) {
                            AdminAttributionBadge(info = adminInfo)
                        }
                    }
                }
            }
        }
    }

    if (editRecord != null && selectedEmployee != null) {
        AttendanceEditDialog(
            employee = selectedEmployee,
            currentAdmin = currentAdmin,
            dateStr = editRecord!!.attendanceDate,
            existingRecord = editRecord,
            supabaseClient = supabaseClient,
            onDismiss = { editRecord = null },
            onSaved = {
                loadEmployeeHistory()
                onRefreshAll()
            }
        )
    }
}
