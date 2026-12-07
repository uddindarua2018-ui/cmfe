package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealPrimary
import com.example.theme.RedBorder
import com.example.theme.RedContainer
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.util.TimeAndGeo
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun SelfiePreviewDialog(
    employee: Employee,
    record: AttendanceRecord,
    supabaseClient: SupabaseClient,
    onDismiss: () -> Unit
) {
    var checkInUrl by remember(record) { mutableStateOf<String?>(null) }
    var checkOutUrl by remember(record) { mutableStateOf<String?>(null) }
    var loading by remember(record) { mutableStateOf(true) }

    LaunchedEffect(record) {
        loading = true
        val checkOutPath = TimeAndGeo.extractCheckoutSelfiePath(record.remarks)
        val inDef = async {
            record.selfieUrl?.takeIf { it.isNotBlank() }?.let {
                supabaseClient.createSignedSelfieUrl(it, 180)
            }
        }
        val outDef = async {
            checkOutPath?.let { supabaseClient.createSignedSelfieUrl(it, 180) }
        }
        checkInUrl = inDef.await()
        checkOutUrl = outDef.await()
        loading = false
    }

    val adminInfo = remember(record) { TimeAndGeo.extractAdminAttributionInfo(record) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "${employee.fullName} · Selfies",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${employee.employeeCode} · ${TimeAndGeo.formatDateReadable(record.attendanceDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = SlateTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (adminInfo != null) {
                    AdminAttributionBadge(info = adminInfo)
                }

                if (loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = MarineTealPrimary, modifier = Modifier.size(28.dp))
                            Text(
                                text = "Signing selfie preview URLs...",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary
                            )
                        }
                    }
                } else {
                    SelfieImageCard(title = "Check-In Selfie", url = checkInUrl)
                    SelfieImageCard(title = "Check-Out Selfie", url = checkOutUrl)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun SelfieImageCard(title: String, url: String?) {
    Surface(
        color = SlateSurfaceAlt,
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = MarineTealPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SlateSurface)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SlateSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No selfie captured",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceEditDialog(
    employee: Employee,
    currentAdmin: Employee?,
    dateStr: String,
    existingRecord: AttendanceRecord?,
    supabaseClient: SupabaseClient,
    onDismiss: () -> Unit,
    onSaved: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var status by remember(existingRecord) {
        mutableStateOf(existingRecord?.status ?: AttendanceStatus.PRESENT.apiValue)
    }
    var checkInTime by remember(existingRecord) {
        mutableStateOf(TimeAndGeo.toTimeInputValue(existingRecord?.checkInTime))
    }
    var checkOutTime by remember(existingRecord) {
        mutableStateOf(TimeAndGeo.toTimeInputValue(existingRecord?.checkOutTime))
    }
    var remarks by remember(existingRecord) {
        mutableStateOf(TimeAndGeo.stripAdminAttributionFromRemarks(existingRecord?.remarks))
    }
    var reason by remember(existingRecord) { mutableStateOf("Admin verification update") }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    fun submitSave(
        overrideStatus: String? = null,
        overrideReason: String? = null,
        explicitActionType: String? = null
    ) {
        val finalStatus = overrideStatus ?: status
        val finalReason = (overrideReason ?: reason).trim()
        if (finalReason.isEmpty()) {
            feedback = FeedbackMessage("Reason / audit note is required.", isError = true)
            return
        }
        val checkInIso = TimeAndGeo.combineDateAndTimeToIso(dateStr, checkInTime)
        val checkOutIso = TimeAndGeo.combineDateAndTimeToIso(dateStr, checkOutTime)
        val adminAction = TimeAndGeo.resolveAdminAction(
            admin = currentAdmin,
            previousRecord = existingRecord,
            newStatus = finalStatus,
            newCheckInIso = checkInIso,
            newCheckOutIso = checkOutIso,
            explicitActionType = explicitActionType
        )
        val combinedRemarks = TimeAndGeo.mergeRemarksWithAdminAttribution(
            remarks = remarks,
            actionLabel = adminAction.actionLabel,
            actionAtIso = adminAction.actionAtIso,
            adminCode = adminAction.actionByCode,
            adminRole = adminAction.actionByRole
        )

        scope.launch {
            busy = true
            feedback = null
            runCatching {
                supabaseClient.adminUpsertAttendance(
                    id = existingRecord?.id,
                    employeeId = employee.id,
                    attendanceDate = dateStr,
                    checkInTime = checkInIso,
                    checkOutTime = checkOutIso,
                    status = finalStatus,
                    remarks = combinedRemarks,
                    reason = finalReason,
                    actionById = adminAction.actionById,
                    actionByName = adminAction.actionByName,
                    actionByCode = adminAction.actionByCode,
                    actionByRole = adminAction.actionByRole,
                    actionType = adminAction.actionType,
                    actionLabel = adminAction.actionLabel,
                    actionAt = adminAction.actionAtIso
                )
                onSaved()
                onDismiss()
            }.onFailure { err ->
                feedback = FeedbackMessage(err.message ?: "Failed to save attendance.", isError = true)
            }
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Column {
                Text(
                    text = "Edit Attendance · ${employee.fullName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${employee.employeeCode} · ${TimeAndGeo.formatDateReadable(dateStr)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = SlateTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            submitSave(
                                overrideStatus = AttendanceStatus.PRESENT.apiValue,
                                overrideReason = "Approved by admin",
                                explicitActionType = "approved"
                            )
                        },
                        enabled = !busy,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldSuccess
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("edit_quick_approve_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Approve", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            submitSave(
                                overrideStatus = AttendanceStatus.REJECTED.apiValue,
                                overrideReason = "Rejected by admin",
                                explicitActionType = "rejected"
                            )
                        },
                        enabled = !busy,
                        border = BorderStroke(1.dp, RedBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = RedContainer,
                            contentColor = RedDanger
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("edit_quick_reject_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject", maxLines = 1)
                    }
                }

                Text(
                    text = "Attendance Status",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AttendanceStatus.entries.forEach { st ->
                        val selected = status == st.apiValue
                        FilterChip(
                            selected = selected,
                            onClick = { status = st.apiValue },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MarineTealPrimary,
                                selectedLabelColor = SlateSurface
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = checkInTime,
                        onValueChange = { checkInTime = it },
                        label = { Text("In (HH:mm IST)") },
                        placeholder = { Text("09:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = checkOutTime,
                        onValueChange = { checkOutTime = it },
                        label = { Text("Out (HH:mm IST)") },
                        placeholder = { Text("18:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    placeholder = { Text("Shift notes, gate pass, or location note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Audit Reason (required)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FeedbackBanner(feedback = feedback)
            }
        },
        confirmButton = {
            Button(
                onClick = { submitSave() },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                modifier = Modifier.testTag("edit_save_changes_button")
            ) {
                Text(if (busy) "Saving..." else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun RealtimeGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Radio,
                contentDescription = null,
                tint = MarineTealPrimary
            )
        },
        title = {
            Text(
                text = "Supabase Realtime Monitor",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Live Postgres Change Streaming",
                    style = MaterialTheme.typography.labelLarge,
                    color = MarineTealDark,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "The monitor listens to live INSERT, UPDATE, and DELETE events on attendance, employees, and community tables over Phoenix Channels WebSocket.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                Text(
                    text = "If the badge shows Error or Offline, ensure your Supabase publication supabase_realtime includes attendance and community tables, or tap Refresh to sync manually.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got It")
            }
        }
    )
}
