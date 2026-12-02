package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red200
import com.example.ui.theme.Red50
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch
import java.time.Instant

@Composable
fun SelfiePreviewDialog(
    record: AttendanceRecord?,
    employee: Employee?,
    supabase: SupabaseClient,
    onDismiss: () -> Unit
) {
    if (record == null || employee == null) return

    val context = LocalContext.current
    var checkInUrl by remember(record.id) { mutableStateOf<String?>(null) }
    var checkOutUrl by remember(record.id) { mutableStateOf<String?>(null) }
    var loading by remember(record.id) { mutableStateOf(true) }

    LaunchedEffect(record.id) {
        loading = true
        checkInUrl = null
        checkOutUrl = null
        val checkoutPath = TimeAndGeo.extractCheckoutSelfiePath(record.remarks)
        if (!record.selfieUrl.isNullOrBlank()) {
            checkInUrl = runCatching { supabase.createSignedSelfieUrl(record.selfieUrl, 180) }.getOrNull()
        }
        if (!checkoutPath.isNullOrBlank()) {
            checkOutUrl = runCatching { supabase.createSignedSelfieUrl(checkoutPath, 180) }.getOrNull()
        }
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color.White
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(employee.fullName, style = MaterialTheme.typography.titleMedium, color = Slate900)
                        Text(
                            "${employee.employeeCode} · ${record.attendanceDate}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close selfie preview")
                    }
                }
                HorizontalDivider(color = Slate200)

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (loading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Teal700)
                        }
                    } else {
                        SelfieCardSlot(
                            title = "Check-In Selfie · ${TimeAndGeo.formatTimeIST(record.checkInTime)}",
                            imageUrl = checkInUrl,
                            emptyText = "No check-in selfie",
                            onOpenExternal = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        )
                        SelfieCardSlot(
                            title = "Check-Out Selfie · ${TimeAndGeo.formatTimeIST(record.checkOutTime)}",
                            imageUrl = checkOutUrl,
                            emptyText = "No check-out selfie yet",
                            onOpenExternal = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        )
                    }

                    AdminAttributionBadge(record = record)

                    if (record.lat != null && record.lng != null) {
                        HorizontalDivider(color = Slate100)
                        Text(
                            text = "GPS: ${record.lat}, ${record.lng} (±${record.accuracyM ?: "-"}m)",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate600
                        )
                    }
                    val cleanRemarks = TimeAndGeo.stripAdminAttributionFromRemarks(record.remarks)
                    if (cleanRemarks.isNotBlank()) {
                        Text(
                            text = cleanRemarks,
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelfieCardSlot(
    title: String,
    imageUrl: String?,
    emptyText: String,
    onOpenExternal: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Slate200),
        color = Slate50,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = Slate700)
                if (imageUrl != null) {
                    TextButton(onClick = { onOpenExternal(imageUrl) }) {
                        Text("Open", fontSize = 12.sp, color = Teal700)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Teal700, modifier = Modifier.size(14.dp))
                    }
                }
            }
            HorizontalDivider(color = Slate200)
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Slate900)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.NoPhotography, contentDescription = null, tint = Slate400, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(emptyText, style = MaterialTheme.typography.bodySmall, color = Slate400)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceEditDialog(
    employee: Employee?,
    record: AttendanceRecord?,
    defaultDate: String,
    currentAdmin: Employee?,
    supabase: SupabaseClient,
    onDismiss: () -> Unit,
    onSaved: suspend () -> Unit
) {
    if (employee == null) return

    val scope = rememberCoroutineScope()
    var attDate by remember(record, defaultDate) { mutableStateOf(record?.attendanceDate ?: defaultDate) }
    var inTime by remember(record) { mutableStateOf(TimeAndGeo.toTimeInputValue(record?.checkInTime)) }
    var outTime by remember(record) { mutableStateOf(TimeAndGeo.toTimeInputValue(record?.checkOutTime)) }
    var status by remember(record) { mutableStateOf(AttendanceStatus.fromString(record?.status)) }
    var remarks by remember(record) {
        mutableStateOf(TimeAndGeo.stripAdminAttributionFromRemarks(record?.remarks))
    }
    var reason by remember(record) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var statusMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showInPicker by remember { mutableStateOf(false) }
    var showOutPicker by remember { mutableStateOf(false) }

    fun submitCorrection(
        overrideStatus: AttendanceStatus? = null,
        explicitActionType: String? = null
    ) {
        errorMsg = null
        val trimmedReason = reason.trim()
        if (trimmedReason.isBlank()) {
            errorMsg = "Correction reason is required."
            return
        }
        val finalStatus = overrideStatus ?: status
        val checkInIso = TimeAndGeo.combineDateAndTimeToISO(attDate, inTime)
        val checkOutIso = TimeAndGeo.combineDateAndTimeToISO(attDate, outTime)
        val attribution = TimeAndGeo.resolveAdminAction(
            admin = currentAdmin,
            previousRecord = record,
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
            saving = true
            runCatching {
                supabase.adminUpsertAttendance(
                    id = record?.id,
                    employeeId = employee.id,
                    attendanceDate = attDate,
                    checkInTime = checkInIso,
                    checkOutTime = checkOutIso,
                    status = finalStatus.apiValue,
                    remarks = finalRemarks,
                    reason = trimmedReason,
                    actionById = attribution.actionById,
                    actionByName = attribution.actionByName,
                    actionByCode = attribution.actionByCode,
                    actionByRole = attribution.actionByRole,
                    actionType = attribution.actionType,
                    actionLabel = attribution.actionLabel,
                    actionAt = attribution.actionAtIso
                )
                onSaved()
                onDismiss()
            }.onFailure { err ->
                errorMsg = err.message ?: "Save failed."
            }
            saving = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color.White
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Edit Attendance · ${employee.fullName}", style = MaterialTheme.typography.titleMedium, color = Slate900)
                        Text(employee.employeeCode, fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Slate500)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close modal")
                    }
                }
                HorizontalDivider(color = Slate200)

                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AdminAttributionBadge(
                        record = record,
                        prefixLabel = "Last Audit: "
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                        ) {
                            Text(attDate, fontFamily = MonoFontFamily, fontSize = 13.sp)
                        }

                        ExposedDropdownMenuBox(
                            expanded = statusMenuExpanded,
                            onExpandedChange = { statusMenuExpanded = !statusMenuExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = status.apiValue,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Status") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = statusMenuExpanded,
                                onDismissRequest = { statusMenuExpanded = false }
                            ) {
                                AttendanceStatus.entries.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st.apiValue) },
                                        onClick = {
                                            status = st
                                            statusMenuExpanded = false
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
                            Text("In: ${inTime.ifBlank { "--:--" }}", fontFamily = MonoFontFamily, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { showOutPicker = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Out: ${outTime.ifBlank { "--:--" }}", fontFamily = MonoFontFamily, fontSize = 13.sp)
                        }
                    }

                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Remarks (optional)") },
                        placeholder = { Text("Optional note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Correction Reason (required)") },
                        placeholder = { Text("e.g. Missed punch-out / Field duty") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!errorMsg.isNullOrBlank()) {
                        FeedbackBanner(FeedbackMessage(errorMsg!!, isError = true))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                submitCorrection(
                                    overrideStatus = AttendanceStatus.PRESENT,
                                    explicitActionType = "approved"
                                )
                            },
                            enabled = !saving,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Emerald50,
                                contentColor = Emerald700
                            ),
                            border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_dialog_approve_button")
                        ) {
                            Text("Approve", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                submitCorrection(
                                    overrideStatus = AttendanceStatus.REJECTED,
                                    explicitActionType = "rejected"
                                )
                            },
                            enabled = !saving,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Red50,
                                contentColor = Red700
                            ),
                            border = BorderStroke(1.dp, Red200),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_dialog_reject_button")
                        ) {
                            Text("Reject", fontSize = 13.sp)
                        }
                    }
                    Button(
                        onClick = { submitCorrection() },
                        enabled = !saving,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("edit_dialog_save_button")
                    ) {
                        Text(if (saving) "Saving..." else "Save Changes")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AttendDeskDatePickerDialog(
            initialDateIso = attDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { attDate = it }
        )
    }
    if (showInPicker) {
        AttendDeskTimePickerDialog(
            initialTime24 = inTime.ifBlank { "09:00" },
            onDismiss = { showInPicker = false },
            onTimeSelected = { inTime = it }
        )
    }
    if (showOutPicker) {
        AttendDeskTimePickerDialog(
            initialTime24 = outTime.ifBlank { "18:00" },
            onDismiss = { showOutPicker = false },
            onTimeSelected = { outTime = it }
        )
    }
}

private const val REALTIME_SQL = """-- Run once in Supabase SQL Editor to enable live WebSocket broadcasts
ALTER PUBLICATION supabase_realtime
  ADD TABLE public.attendance, public.employees, public.monthly_leave_calendar;

-- Recommended so UPDATE/DELETE events include full row identifiers
ALTER TABLE public.attendance REPLICA IDENTITY FULL;"""

@Composable
fun RealtimeGuideDialog(
    isOpen: Boolean,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Supabase Realtime Setup Guide", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close setup guide")
                    }
                }
                HorizontalDivider(color = Slate200)
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "This dashboard uses supabase.channel().on('postgres_changes'). Whenever an employee checks in or checks out, the admin screen updates immediately without refreshing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate700
                    )
                    Text(
                        "1. Open the SQL Editor in your Supabase Dashboard.\n2. Run the SQL below (or enable replication under Database -> Replication).\n3. Verify that your admin user has SELECT RLS access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate600
                    )
                    Surface(
                        color = Slate900,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Realtime SQL", REALTIME_SQL))
                                    copied = true
                                }) {
                                    Icon(
                                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        tint = if (copied) Emerald600 else Slate200,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (copied) "Copied" else "Copy SQL",
                                        color = Slate100,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Text(
                                text = REALTIME_SQL,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = Slate100
                            )
                        }
                    }
                }
            }
        }
    }
}
