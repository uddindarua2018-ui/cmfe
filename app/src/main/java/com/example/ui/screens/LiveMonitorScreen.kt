package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.model.AttendanceStatus
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.RealtimeActivityEvent
import com.example.model.RealtimeStatus
import com.example.theme.AmberBorder
import com.example.theme.AmberContainer
import com.example.theme.AmberWarning
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedBorder
import com.example.theme.RedContainer
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.ui.components.AdminAttributionBadge
import com.example.ui.components.AttendanceEditDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.RealtimeGuideDialog
import com.example.ui.components.SelfiePreviewDialog
import com.example.ui.components.StatusBadge
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch

private enum class MonitorFilter(val label: String) {
    ALL("All"),
    ON_SHIFT("On Shift"),
    COMPLETED("Completed"),
    NOT_MARKED("Not Marked"),
    LEAVE_ABSENT("Leave/Abs")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveMonitorScreen(
    currentEmployee: Employee?,
    monitorDate: String,
    monitorLoading: Boolean,
    realtimeStatus: RealtimeStatus,
    lastSyncedAt: String?,
    allEmployees: List<Employee>,
    monitorAttendance: List<AttendanceRecord>,
    activityEvents: List<RealtimeActivityEvent>,
    supabaseClient: SupabaseClient,
    onUpdateMonitorDate: (String) -> Unit,
    onRefreshAll: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MonitorFilter.ALL) }
    var quickBusyId by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var dateDraft by remember(monitorDate) { mutableStateOf(monitorDate) }

    var selfieTarget by remember { mutableStateOf<Pair<Employee, AttendanceRecord>?>(null) }
    var editTarget by remember { mutableStateOf<Pair<Employee, AttendanceRecord?>?>(null) }
    var showRealtimeGuide by remember { mutableStateOf(false) }

    val activeEmployees = remember(allEmployees) { allEmployees.filter { it.isActive } }
    val recordByEmployee = remember(monitorAttendance) {
        monitorAttendance.associateBy { it.employeeId }
    }

    val metrics = remember(activeEmployees, recordByEmployee) {
        var onShift = 0
        var completed = 0
        var notMarked = 0
        var leaveAbs = 0
        for (emp in activeEmployees) {
            val rec = recordByEmployee[emp.id]
            when {
                rec == null -> notMarked += 1
                rec.status in listOf("leave", "absent", "rejected") -> leaveAbs += 1
                !rec.checkInTime.isNullOrBlank() && rec.checkOutTime.isNullOrBlank() -> onShift += 1
                !rec.checkOutTime.isNullOrBlank() || rec.status in listOf("present", "half_day") -> completed += 1
                else -> notMarked += 1
            }
        }
        listOf(onShift, completed, notMarked, leaveAbs)
    }

    val filteredEmployees = remember(activeEmployees, recordByEmployee, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        activeEmployees.filter { emp ->
            val matchesQuery = q.isEmpty() ||
                emp.fullName.lowercase().contains(q) ||
                emp.employeeCode.lowercase().contains(q)
            if (!matchesQuery) return@filter false
            val rec = recordByEmployee[emp.id]
            when (filter) {
                MonitorFilter.ALL -> true
                MonitorFilter.ON_SHIFT -> !rec?.checkInTime.isNullOrBlank() && rec?.checkOutTime.isNullOrBlank() && rec?.status != "rejected"
                MonitorFilter.COMPLETED -> rec != null && (!rec.checkOutTime.isNullOrBlank() || ((rec.status == "present" || rec.status == "half_day") && rec.checkInTime.isNullOrBlank()))
                MonitorFilter.NOT_MARKED -> rec == null
                MonitorFilter.LEAVE_ABSENT -> rec != null && rec.status in listOf("leave", "absent", "rejected")
            }
        }
    }

    fun performQuickAction(emp: Employee, rec: AttendanceRecord?, approve: Boolean) {
        scope.launch {
            quickBusyId = emp.id
            feedback = null
            val nextStatus = if (approve) AttendanceStatus.PRESENT.apiValue else AttendanceStatus.REJECTED.apiValue
            val adminAction = TimeAndGeo.resolveAdminAction(
                admin = currentEmployee,
                previousRecord = rec,
                newStatus = nextStatus,
                newCheckInIso = rec?.checkInTime,
                newCheckOutIso = rec?.checkOutTime,
                explicitActionType = if (approve) "approved" else "rejected"
            )
            val combinedRemarks = TimeAndGeo.mergeRemarksWithAdminAttribution(
                remarks = rec?.remarks,
                actionLabel = adminAction.actionLabel,
                actionAtIso = adminAction.actionAtIso,
                adminCode = adminAction.actionByCode,
                adminRole = adminAction.actionByRole
            )
            runCatching {
                supabaseClient.adminUpsertAttendance(
                    id = rec?.id,
                    employeeId = emp.id,
                    attendanceDate = monitorDate,
                    checkInTime = rec?.checkInTime,
                    checkOutTime = rec?.checkOutTime,
                    status = nextStatus,
                    remarks = combinedRemarks,
                    reason = if (approve) "Quick approved in Live Monitor" else "Rejected in Live Monitor",
                    actionById = adminAction.actionById,
                    actionByName = adminAction.actionByName,
                    actionByCode = adminAction.actionByCode,
                    actionByRole = adminAction.actionByRole,
                    actionType = adminAction.actionType,
                    actionLabel = adminAction.actionLabel,
                    actionAt = adminAction.actionAtIso
                )
                onRefreshAll()
                feedback = FeedbackMessage(
                    "${emp.fullName} marked ${if (approve) "Approved" else "Rejected"}.",
                    isError = false
                )
            }.onFailure { err ->
                feedback = FeedbackMessage(err.message ?: "Quick action failed.", isError = true)
            }
            quickBusyId = null
        }
    }

    val (badgeBg, badgeBorder, badgeText, badgeLabel) = when (realtimeStatus) {
        RealtimeStatus.LIVE -> listOf(EmeraldContainer, EmeraldBorder, EmeraldSuccess, "Live")
        RealtimeStatus.CONNECTING -> listOf(AmberContainer, AmberBorder, AmberWarning, "Connecting")
        RealtimeStatus.ERROR -> listOf(RedContainer, RedBorder, RedDanger, "Realtime Error")
        RealtimeStatus.OFFLINE -> listOf(SlateSurfaceAlt, SlateBorder, SlateTextSecondary, "Offline")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Live Attendance Monitor",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                color = badgeBg as androidx.compose.ui.graphics.Color,
                                border = BorderStroke(1.dp, badgeBorder as androidx.compose.ui.graphics.Color),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Radio, contentDescription = null, tint = badgeText as androidx.compose.ui.graphics.Color, modifier = Modifier.size(12.dp))
                                    Text(badgeLabel as String, style = MaterialTheme.typography.labelSmall, color = badgeText, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(
                            text = if (!lastSyncedAt.isNullOrBlank()) {
                                "Last synced: ${TimeAndGeo.formatDateTimeIST(lastSyncedAt)}"
                            } else "Awaiting sync...",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = SlateTextMuted
                        )
                    }
                    IconButton(onClick = { showRealtimeGuide = true }) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = "Realtime setup guide", tint = SlateTextSecondary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = dateDraft,
                        onValueChange = {
                            dateDraft = it
                            if (it.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                                onUpdateMonitorDate(it)
                            }
                        },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { scope.launch { onRefreshAll() } },
                        enabled = !monitorLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("monitor_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (monitorLoading) "Syncing..." else "Refresh")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiMetricCard("On Shift", metrics[0].toString(), Modifier.weight(1f), EmeraldSuccess)
                    KpiMetricCard("Completed", metrics[1].toString(), Modifier.weight(1f), MarineTealDark)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiMetricCard("Not Marked", metrics[2].toString(), Modifier.weight(1f), AmberWarning)
                    KpiMetricCard("Leave / Abs", metrics[3].toString(), Modifier.weight(1f), RedDanger)
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search staff name or code") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monitor_search_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MonitorFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MarineTealPrimary,
                                selectedLabelColor = SlateSurface
                            )
                        )
                    }
                }

                FeedbackBanner(feedback = feedback, onDismiss = { feedback = null })
            }
        }

        if (activityEvents.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateSurface),
                border = BorderStroke(1.dp, SlateBorder),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Timeline, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Recent Live Events",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activityEvents.take(10), key = { it.id }) { ev ->
                            Surface(
                                color = SlateSurfaceAlt,
                                border = BorderStroke(1.dp, SlateBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.width(190.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = ev.employeeName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ev.actionLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MarineTealDark
                                    )
                                    if (!ev.adminAttribution.isNullOrBlank()) {
                                        Text(
                                            text = ev.adminAttribution,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = TimeAndGeo.formatTimeIST(ev.occurredAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = SlateTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filteredEmployees.isEmpty()) {
            EmptyStateCard(
                title = "No matching employees",
                subtitle = "Adjust the monitor filter or search query to view staff attendance."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filteredEmployees.forEach { emp ->
                    val rec = recordByEmployee[emp.id]
                    val adminInfo = TimeAndGeo.extractAdminAttributionInfo(rec)
                    val isBusy = quickBusyId == emp.id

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
                                            text = emp.fullName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = emp.employeeCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = SlateTextMuted
                                        )
                                    }
                                    Text(
                                        text = "In: ${TimeAndGeo.formatTimeIST(rec?.checkInTime)} · Out: ${TimeAndGeo.formatTimeIST(rec?.checkOutTime)} · Dur: ${TimeAndGeo.formatDurationBetween(rec?.checkInTime, rec?.checkOutTime)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = SlateTextSecondary
                                    )
                                }
                                StatusBadge(status = rec?.status)
                            }

                            if (adminInfo != null) {
                                AdminAttributionBadge(info = adminInfo)
                            }

                            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (!rec?.selfieUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { selfieTarget = emp to rec!! },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Selfies", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { editTarget = emp to rec },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, MarineTealLight),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MarineTealSoft,
                                        contentColor = MarineTealDark
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { performQuickAction(emp, rec, approve = true) },
                                    enabled = !isBusy,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, EmeraldBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = EmeraldContainer,
                                        contentColor = EmeraldSuccess
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { performQuickAction(emp, rec, approve = false) },
                                    enabled = !isBusy,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    border = BorderStroke(1.dp, RedBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = RedContainer,
                                        contentColor = RedDanger
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selfieTarget?.let { (emp, rec) ->
        SelfiePreviewDialog(
            employee = emp,
            record = rec,
            supabaseClient = supabaseClient,
            onDismiss = { selfieTarget = null }
        )
    }

    editTarget?.let { (emp, rec) ->
        AttendanceEditDialog(
            employee = emp,
            currentAdmin = currentEmployee,
            dateStr = monitorDate,
            existingRecord = rec,
            supabaseClient = supabaseClient,
            onDismiss = { editTarget = null },
            onSaved = { onRefreshAll() }
        )
    }

    if (showRealtimeGuide) {
        RealtimeGuideDialog(onDismiss = { showRealtimeGuide = false })
    }
}
