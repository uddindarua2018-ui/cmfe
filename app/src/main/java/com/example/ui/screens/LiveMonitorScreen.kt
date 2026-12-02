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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.RealtimeActivityEvent
import com.example.model.RealtimeStatus
import com.example.ui.components.AdminAttributionBadge
import com.example.ui.components.AttendDeskDatePickerDialog
import com.example.ui.components.AttendanceEditDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.RealtimeGuideDialog
import com.example.ui.components.SelfiePreviewDialog
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red600
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo
import com.example.viewmodel.MonitorFilter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LiveMonitorScreen(
    employees: List<Employee>,
    attendanceRows: List<AttendanceRecord>,
    selectedDate: String,
    onChangeDate: (String) -> Unit,
    realtimeStatus: RealtimeStatus,
    lastSyncedAt: String?,
    activityEvents: List<RealtimeActivityEvent>,
    loading: Boolean,
    currentAdmin: Employee? = null,
    supabase: SupabaseClient,
    onRefresh: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MonitorFilter.ALL) }
    var showActivityStream by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var previewTarget by remember { mutableStateOf<Pair<AttendanceRecord, Employee>?>(null) }
    var editTarget by remember { mutableStateOf<Pair<AttendanceRecord?, Employee>?>(null) }
    var showGuide by remember { mutableStateOf(false) }
    var showDateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val attMap = remember(attendanceRows) {
        attendanceRows.associateBy { it.employeeId }
    }

    val metrics = remember(employees, attMap) {
        var onShift = 0
        var completed = 0
        var notMarked = 0
        var leaveAbsent = 0
        employees.filter { it.isActive }.forEach { emp ->
            val rec = attMap[emp.id]
            when {
                rec == null -> notMarked++
                rec.status == "leave" || rec.status == "absent" || rec.status == "rejected" -> leaveAbsent++
                !rec.checkInTime.isNullOrBlank() && rec.checkOutTime.isNullOrBlank() -> onShift++
                !rec.checkInTime.isNullOrBlank() && !rec.checkOutTime.isNullOrBlank() -> completed++
                else -> onShift++
            }
        }
        listOf(onShift, completed, notMarked, leaveAbsent)
    }

    val filteredRows = remember(employees, attMap, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        employees.map { it to attMap[it.id] }.filter { (emp, rec) ->
            val matchesQuery = q.isEmpty() ||
                emp.fullName.lowercase().contains(q) ||
                emp.employeeCode.lowercase().contains(q)
            if (!matchesQuery) return@filter false

            when (filter) {
                MonitorFilter.ALL -> true
                MonitorFilter.NOT_MARKED -> rec == null && emp.isActive
                MonitorFilter.LEAVE_ABSENT -> rec != null && (rec.status == "leave" || rec.status == "absent" || rec.status == "rejected")
                MonitorFilter.ON_SHIFT -> rec != null &&
                    rec.status !in listOf("leave", "absent", "rejected") &&
                    !rec.checkInTime.isNullOrBlank() &&
                    rec.checkOutTime.isNullOrBlank()
                MonitorFilter.COMPLETED -> rec != null &&
                    rec.status !in listOf("leave", "absent", "rejected") &&
                    !rec.checkInTime.isNullOrBlank() &&
                    !rec.checkOutTime.isNullOrBlank()
            }
        }
    }

    val isToday = selectedDate == TimeAndGeo.getTodayISO()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header & Telemetry
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Real-Time Attendance Monitor",
                    style = MaterialTheme.typography.titleLarge,
                    color = Slate900
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    when (realtimeStatus) {
                        RealtimeStatus.LIVE -> {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Emerald600)
                            )
                            Icon(Icons.Filled.Wifi, contentDescription = null, tint = Emerald700, modifier = Modifier.size(15.dp))
                            Text("Realtime Connected", style = MaterialTheme.typography.labelMedium, color = Slate700)
                        }
                        RealtimeStatus.CONNECTING -> {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Amber500)
                            )
                            Text("Connecting Realtime...", style = MaterialTheme.typography.labelMedium, color = Slate700)
                        }
                        else -> {
                            Icon(Icons.Filled.WifiOff, contentDescription = null, tint = Red600, modifier = Modifier.size(15.dp))
                            Text("Realtime Disconnected", style = MaterialTheme.typography.labelMedium, color = Red700)
                        }
                    }
                    Text("·", color = Slate400)
                    Text(
                        text = if (lastSyncedAt != null) "Synced ${TimeAndGeo.formatTimeIST(lastSyncedAt)}" else "Syncing...",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                    Text("·", color = Slate400)
                    Text(
                        text = if (isToday) "Live Today (IST)" else "Archive: $selectedDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDateDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("monitor_date_button")
                    ) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(selectedDate, fontFamily = MonoFontFamily, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { scope.launch { onRefresh() } },
                        enabled = !loading,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("monitor_sync_button")
                    ) {
                        if (loading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Sync", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { showGuide = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Teal50,
                            contentColor = Teal800
                        ),
                        border = BorderStroke(1.dp, Teal200),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("realtime_sql_guide_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("SQL", fontSize = 12.sp)
                    }
                }
            }
        }

        // 4 KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Active On Shift",
                        value = metrics[0].toString(),
                        subtitle = "Checked in, running",
                        icon = Icons.Filled.Schedule,
                        iconTint = Teal700,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Completed Shift",
                        value = metrics[1].toString(),
                        subtitle = "Checked in & out",
                        icon = Icons.Filled.CheckCircle,
                        iconTint = Emerald600,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Not Marked",
                        value = metrics[2].toString(),
                        subtitle = "Active staff pending",
                        icon = Icons.Filled.PersonOff,
                        iconTint = Amber500,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Leave / Absent / Rej",
                        value = metrics[3].toString(),
                        subtitle = "Off-duty or rejected",
                        icon = Icons.Filled.LocationOn,
                        iconTint = Slate500,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // View Toggle: Workforce vs Live Activity Stream
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Slate100)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (!showActivityStream) Color.White else Color.Transparent)
                        .clickable { showActivityStream = false }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Workforce (${filteredRows.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (!showActivityStream) Slate900 else Slate600
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (showActivityStream) Color.White else Color.Transparent)
                        .clickable { showActivityStream = true }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Live Stream (${activityEvents.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (showActivityStream) Slate900 else Slate600
                    )
                }
            }
        }

        if (!showActivityStream) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search code or name...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("monitor_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(10.dp))
                            .background(Slate100)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MonitorFilter.entries.forEach { tab ->
                            val selected = filter == tab
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .clickable { filter = tab }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) Slate900 else Slate600
                                )
                            }
                        }
                    }
                }
            }

            if (loading && employees.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Teal700)
                    }
                }
            } else if (filteredRows.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Search,
                        title = "No matching records",
                        subtitle = "No matching employee records for this filter."
                    )
                }
            } else {
                items(filteredRows, key = { it.first.id }) { (emp, rec) ->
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
                                    Text(emp.fullName, style = MaterialTheme.typography.titleSmall, color = Slate900)
                                    Text(
                                        text = "${emp.employeeCode} · ${emp.role}${if (!emp.isActive) " · Inactive" else ""}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500
                                    )
                                }
                                StatusBadge(rec?.status)
                            }

                            if (rec != null) {
                                val duration = rec.checkInTime?.let {
                                    TimeAndGeo.formatDurationBetween(it, rec.checkOutTime, nowMs)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "In: ${TimeAndGeo.formatTimeIST(rec.checkInTime)} · Out: ${TimeAndGeo.formatTimeIST(rec.checkOutTime)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate700
                                    )
                                    if (duration != null) {
                                        Text(
                                            text = duration,
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Teal800
                                        )
                                    }
                                }
                                if (rec.lat != null && rec.lng != null) {
                                    Text(
                                        text = "GPS: ${"%.5f".format(rec.lat)}, ${"%.5f".format(rec.lng)} (±${rec.accuracyM ?: "-"}m)${rec.markedVia?.let { " · via $it" } ?: ""}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500
                                    )
                                }
                                AdminAttributionBadge(record = rec)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!rec?.selfieUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { previewTarget = rec!! to emp },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Teal50,
                                            contentColor = Teal800
                                        ),
                                        border = BorderStroke(1.dp, Teal200),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Selfie", fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                }

                                OutlinedButton(
                                    onClick = { editTarget = rec to emp },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (activityEvents.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Wifi,
                        title = "Waiting for live punches",
                        subtitle = "Real-time updates appear here immediately whenever an employee checks in, checks out, or an admin updates a record."
                    )
                }
            } else {
                items(activityEvents, key = { it.id }) { ev ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, Slate200),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ev.employeeName, style = MaterialTheme.typography.titleSmall, color = Slate900)
                                Text(
                                    text = TimeAndGeo.formatTimeIST(ev.occurredAt),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate400
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${ev.employeeCode} · ${ev.actionLabel} · ${TimeAndGeo.statusLabelText(ev.status)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600
                            )
                            if (!ev.adminAttribution.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    color = if (ev.status == "rejected") com.example.ui.theme.Red50 else Teal50,
                                    border = BorderStroke(1.dp, if (ev.status == "rejected") com.example.ui.theme.Red200 else Teal200),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = ev.adminAttribution,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = if (ev.status == "rejected") Red700 else Teal800,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    SelfiePreviewDialog(
        record = previewTarget?.first,
        employee = previewTarget?.second,
        supabase = supabase,
        onDismiss = { previewTarget = null }
    )

    AttendanceEditDialog(
        employee = editTarget?.second,
        record = editTarget?.first,
        defaultDate = selectedDate,
        currentAdmin = currentAdmin,
        supabase = supabase,
        onDismiss = { editTarget = null },
        onSaved = onRefresh
    )

    RealtimeGuideDialog(
        isOpen = showGuide,
        onDismiss = { showGuide = false }
    )

    if (showDateDialog) {
        AttendDeskDatePickerDialog(
            initialDateIso = selectedDate,
            onDismiss = { showDateDialog = false },
            onDateSelected = onChangeDate
        )
    }
}
