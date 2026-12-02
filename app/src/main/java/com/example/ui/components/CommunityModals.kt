package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CommunityRepository
import com.example.model.AdminAuditLog
import com.example.model.Announcement
import com.example.model.AnnouncementRead
import com.example.model.BlockedUser
import com.example.model.Employee
import com.example.model.PendingAttachment
import com.example.ui.theme.Amber50
import com.example.ui.theme.Amber700
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red50
import com.example.ui.theme.Red600
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo

@Composable
fun AnnouncementAcknowledgeDialog(
    announcement: Announcement?,
    repo: CommunityRepository,
    onAcknowledgeAndContinue: (String) -> Unit,
    onDismissLater: (String) -> Unit
) {
    if (announcement == null) return

    Dialog(
        onDismissRequest = { onDismissLater(announcement.id) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            shape = RoundedCornerShape(16.dp),
            color = Color.White
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Teal50)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = Teal700
                        )
                        Text(
                            text = "New Official Announcement",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Teal800
                        )
                    }
                    IconButton(onClick = { onDismissLater(announcement.id) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close announcement popup")
                    }
                }
                HorizontalDivider(color = Slate200)

                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = announcement.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                    Text(
                        text = "Posted by ${announcement.authorName} · ${
                            TimeAndGeo.formatDateTimeIST(announcement.scheduledAt ?: announcement.createdAt)
                        }",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = Slate500
                    )
                    Surface(
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = announcement.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate700,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    if (!announcement.attachmentUrl.isNullOrBlank()) {
                        AttachmentChip(
                            filePath = announcement.attachmentUrl,
                            fileName = announcement.attachmentName ?: "Attachment",
                            repo = repo
                        )
                    }

                    Button(
                        onClick = { onAcknowledgeAndContinue(announcement.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("acknowledge_continue_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Acknowledge & Continue to Chat", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun CreateAnnouncementDialog(
    isOpen: Boolean,
    sending: Boolean,
    onDismiss: () -> Unit,
    onPublish: (
        title: String,
        body: String,
        isPinned: Boolean,
        scheduledAtIso: String?,
        attachment: PendingAttachment?
    ) -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(true) }
    var scheduleEnabled by remember { mutableStateOf(false) }
    var schedDate by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }
    var schedTime by remember { mutableStateOf("09:00") }
    var attachment by remember { mutableStateOf<PendingAttachment?>(null) }
    var fileError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val picked = readUriAsPendingAttachment(context, uri)
            if (picked == null) {
                fileError = "Could not read file or file exceeds 8 MB limit."
            } else {
                fileError = null
                attachment = picked
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!sending) onDismiss() },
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
                    Text("Publish Announcement", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    IconButton(onClick = { if (!sending) onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = Slate200)

                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcement_title_input")
                    )

                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Announcement Message") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcement_body_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pin to top", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Keep sticky above community messages", fontSize = 12.sp, color = Slate500)
                        }
                        Switch(
                            checked = isPinned,
                            onCheckedChange = { isPinned = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Teal700)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Schedule for later", style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text("Hidden from employees until scheduled IST time", fontSize = 12.sp, color = Slate500)
                        }
                        Switch(
                            checked = scheduleEnabled,
                            onCheckedChange = { scheduleEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Teal700)
                        )
                    }

                    if (scheduleEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(schedDate, fontFamily = MonoFontFamily, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { showTimePicker = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("$schedTime IST", fontFamily = MonoFontFamily, fontSize = 12.sp)
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                            enabled = !sending
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (attachment == null) "Attach File" else "Change File")
                        }
                        if (attachment != null) {
                            Surface(color = Teal50, shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = attachment!!.fileName,
                                        fontSize = 12.sp,
                                        color = Teal800,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    IconButton(
                                        onClick = { attachment = null },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (!fileError.isNullOrBlank()) {
                        Text(text = fileError!!, color = Red700, fontSize = 12.sp)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(onClick = onDismiss, enabled = !sending) {
                            Text("Cancel")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = !sending && title.isNotBlank() && body.isNotBlank(),
                            onClick = {
                                val schedIso = if (scheduleEnabled) {
                                    TimeAndGeo.combineDateAndTimeToISO(schedDate, schedTime)
                                } else {
                                    null
                                }
                                if (scheduleEnabled && schedIso == null) {
                                    fileError = "Invalid schedule date or time."
                                } else {
                                    onPublish(title, body, isPinned, schedIso, attachment)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                            modifier = Modifier.testTag("publish_announcement_button")
                        ) {
                            Text(
                                when {
                                    sending -> "Publishing..."
                                    scheduleEnabled -> "Schedule Announcement"
                                    else -> "Publish Now"
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AttendDeskDatePickerDialog(
            initialDateIso = schedDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { schedDate = it }
        )
    }
    if (showTimePicker) {
        AttendDeskTimePickerDialog(
            initialTime24 = schedTime,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { schedTime = it }
        )
    }
}

@Composable
fun ReadReceiptsDialog(
    announcement: Announcement?,
    reads: List<AnnouncementRead>,
    totalActiveEmployees: Int,
    onDismiss: () -> Unit
) {
    if (announcement == null) return

    val list = remember(announcement.id, reads) {
        reads.filter { it.announcementId == announcement.id }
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
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Read Receipts", style = MaterialTheme.typography.titleMedium, color = Slate900)
                        Text(
                            text = "${list.size} of ${maxOf(totalActiveEmployees, list.size)} acknowledged",
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            color = Teal700
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = Slate200)

                if (list.isEmpty()) {
                    Box(modifier = Modifier.padding(24.dp)) {
                        Text("No employees have acknowledged this announcement yet.", color = Slate600)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(list, key = { "${it.announcementId}_${it.employeeId}" }) { r ->
                            Surface(
                                color = Slate50,
                                border = BorderStroke(1.dp, Slate200),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(r.employeeName, fontWeight = FontWeight.SemiBold, color = Slate900)
                                        Text(r.employeeCode, fontFamily = MonoFontFamily, fontSize = 11.sp, color = Slate500)
                                    }
                                    Text(
                                        text = TimeAndGeo.formatDateTimeIST(r.readAt),
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = Emerald700
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendPersonalDmDialog(
    isOpen: Boolean,
    employees: List<Employee>,
    currentAdminId: String,
    sending: Boolean,
    onDismiss: () -> Unit,
    onSend: (recipient: Employee, content: String, attachment: PendingAttachment?) -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    val targets = remember(employees, currentAdminId) {
        employees.filter { it.isActive && it.id != currentAdminId }
    }
    var selectedEmp by remember(targets) { mutableStateOf(targets.firstOrNull()) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var attachment by remember { mutableStateOf<PendingAttachment?>(null) }
    var fileError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val picked = readUriAsPendingAttachment(context, uri)
            if (picked == null) {
                fileError = "File could not be loaded or exceeds 8 MB."
            } else {
                fileError = null
                attachment = picked
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!sending) onDismiss() },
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
                    Text("Send Personal DM", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    IconButton(onClick = { if (!sending) onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = Slate200)

                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedEmp?.let { "${it.fullName} (${it.employeeCode})" } ?: "Select employee",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Recipient Employee") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            targets.forEach { emp ->
                                DropdownMenuItem(
                                    text = { Text("${emp.fullName} (${emp.employeeCode})") },
                                    onClick = {
                                        selectedEmp = emp
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Direct Message") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                            enabled = !sending
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (attachment == null) "Attach File" else "Change File")
                        }
                        if (attachment != null) {
                            Text(attachment!!.fileName, fontSize = 12.sp, color = Teal800, modifier = Modifier.weight(1f))
                        }
                    }
                    if (!fileError.isNullOrBlank()) {
                        Text(fileError!!, fontSize = 12.sp, color = Red700)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = onDismiss, enabled = !sending) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = !sending && selectedEmp != null && (message.isNotBlank() || attachment != null),
                            onClick = {
                                selectedEmp?.let { target ->
                                    onSend(target, message, attachment)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Teal700)
                        ) {
                            Text(if (sending) "Sending..." else "Send DM")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BlockedUsersDialog(
    isOpen: Boolean,
    employees: List<Employee>,
    blockedUsers: List<BlockedUser>,
    currentAdminId: String,
    onDismiss: () -> Unit,
    onBlockUser: (Employee, String?) -> Unit,
    onUnblockUser: (employeeId: String, employeeName: String) -> Unit
) {
    if (!isOpen) return

    var reason by remember { mutableStateOf("") }
    val blockedMap = remember(blockedUsers) { blockedUsers.associateBy { it.employeeId } }
    val manageList = remember(employees, currentAdminId) {
        employees.filter { it.isActive && it.id != currentAdminId && !it.isAdmin }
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
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Community Chat Moderation", style = MaterialTheme.typography.titleMedium, color = Slate900)
                        Text(
                            text = "${blockedUsers.size} blocked employee(s)",
                            fontSize = 12.sp,
                            color = Slate500
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = Slate200)

                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Block Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(manageList, key = { it.id }) { emp ->
                            val blockInfo = blockedMap[emp.id]
                            Surface(
                                color = if (blockInfo != null) Red50 else Slate50,
                                border = BorderStroke(1.dp, if (blockInfo != null) Color(0xFFFECACA) else Slate200),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(emp.fullName, fontWeight = FontWeight.SemiBold, color = Slate900)
                                        Text(emp.employeeCode, fontFamily = MonoFontFamily, fontSize = 11.sp, color = Slate500)
                                        if (blockInfo != null) {
                                            Text(
                                                text = "Blocked${blockInfo.reason?.let { ": $it" } ?: ""}",
                                                fontSize = 11.sp,
                                                color = Red700
                                            )
                                        }
                                    }
                                    if (blockInfo != null) {
                                        OutlinedButton(onClick = { onUnblockUser(emp.id, emp.fullName) }) {
                                            Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Unblock", fontSize = 12.sp)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { onBlockUser(emp, reason.ifBlank { null }) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Red600)
                                        ) {
                                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Block", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAuditLogDialog(
    isOpen: Boolean,
    logs: List<AdminAuditLog>,
    onDismiss: () -> Unit
) {
    if (!isOpen) return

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
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = Teal700)
                        Text("Admin Audit Log", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close audit log")
                    }
                }
                HorizontalDivider(color = Slate200)

                if (logs.isEmpty()) {
                    Box(modifier = Modifier.padding(24.dp)) {
                        Text("No moderation or announcement audit entries yet.", color = Slate600)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(logs, key = { it.id.ifBlank { "${it.adminId}_${it.createdAt}_${it.action}" } }) { log ->
                            Surface(
                                color = Slate50,
                                border = BorderStroke(1.dp, Slate200),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(color = Amber50, shape = RoundedCornerShape(5.dp)) {
                                            Text(
                                                text = log.action,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Amber700,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = TimeAndGeo.formatDateTimeIST(log.createdAt),
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp,
                                            color = Slate500
                                        )
                                    }
                                    Text(
                                        text = log.details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate900
                                    )
                                    Text(
                                        text = "Admin: ${log.adminName} (${log.adminId.take(8)}…)",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = Slate500
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val COMMUNITY_SQL_SUMMARY = """-- Full script saved in supabase_community_schema.sql
-- Tables: announcements, announcement_reads, community_messages,
-- personal_messages, blocked_users, chat_settings, admin_audit_logs
-- Plus storage bucket 'community-files' & Realtime publication.
-- Open supabase_community_schema.sql in the repo and run in Supabase SQL Editor."""

@Composable
fun CommunitySqlGuideDialog(
    isOpen: Boolean,
    sqlText: String = COMMUNITY_SQL_SUMMARY,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Supabase Community SQL Setup", style = MaterialTheme.typography.titleMedium, color = Slate900)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = Slate200)
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Run supabase_community_schema.sql from your repository in the Supabase SQL Editor to create all 7 tables, RLS policies, the community-files bucket, and Realtime channels.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate700
                    )
                    Surface(color = Slate900, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Community SQL", sqlText))
                                    copied = true
                                }) {
                                    Icon(
                                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        tint = if (copied) Emerald600 else Slate200,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (copied) "Copied" else "Copy Note", color = Slate100, fontSize = 12.sp)
                                }
                            }
                            Text(text = sqlText, fontFamily = MonoFontFamily, fontSize = 11.sp, color = Slate100)
                        }
                    }
                }
            }
        }
    }
}
