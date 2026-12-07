package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AdminAuditLog
import com.example.model.Announcement
import com.example.model.AnnouncementRead
import com.example.model.BlockedUser
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.PendingAttachment
import com.example.model.PersonalMessage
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
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch

const val MAX_ATTACHMENT_BYTES = 8L * 1024L * 1024L

fun readUriToPendingAttachment(context: Context, uri: Uri): PendingAttachment {
    val resolver = context.contentResolver
    var fileName = "attachment_${System.currentTimeMillis()}"
    var sizeBytes = -1L
    resolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0) {
                fileName = cursor.getString(nameIdx) ?: fileName
            }
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                sizeBytes = cursor.getLong(sizeIdx)
            }
        }
    }
    if (sizeBytes > MAX_ATTACHMENT_BYTES) {
        throw IllegalArgumentException("Attachment exceeds 8 MB limit.")
    }
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Unable to read selected file.")
    if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
        throw IllegalArgumentException("Attachment exceeds 8 MB limit.")
    }
    val mimeType = resolver.getType(uri) ?: "application/octet-stream"
    return PendingAttachment(
        fileName = fileName,
        mimeType = mimeType,
        bytes = bytes,
        sizeBytes = bytes.size.toLong()
    )
}

@Composable
fun AnnouncementAcknowledgeDialog(
    announcement: Announcement,
    onAcknowledge: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Mandatory Announcement Notice",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Posted by ${announcement.authorName} · ${TimeAndGeo.formatDateTimeIST(announcement.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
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
                Surface(
                    color = MarineTealSoft,
                    border = BorderStroke(1.dp, MarineTealLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = announcement.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = announcement.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                }
                Text(
                    text = "Please acknowledge reading this announcement before posting in community chat.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAcknowledge,
                colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                modifier = Modifier.testTag("acknowledge_continue_button")
            ) {
                Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Acknowledge & Continue to Chat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        }
    )
}

@Composable
fun CreateAnnouncementDialog(
    sending: Boolean,
    onDismiss: () -> Unit,
    onSubmit: suspend (title: String, body: String, isPinned: Boolean, scheduledAtIso: String?, attachment: PendingAttachment?) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(true) }
    var enableSchedule by remember { mutableStateOf(false) }
    var schedDate by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }
    var schedTime by remember { mutableStateOf("09:00") }
    var attachment by remember { mutableStateOf<PendingAttachment?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            localError = null
            runCatching { readUriToPendingAttachment(context, uri) }
                .onSuccess { attachment = it }
                .onFailure { localError = it.message ?: "Invalid file." }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = {
            Column {
                Text(
                    text = "New Announcement",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Broadcast notice to all staff",
                    style = MaterialTheme.typography.labelSmall,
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text("e.g., Shift Timing Update") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { isPinned = !isPinned }
                ) {
                    Checkbox(checked = isPinned, onCheckedChange = { isPinned = it })
                    Icon(Icons.Filled.PushPin, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pin to top notice board", style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { enableSchedule = !enableSchedule }
                ) {
                    Checkbox(checked = enableSchedule, onCheckedChange = { enableSchedule = it })
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Schedule publish (IST)", style = MaterialTheme.typography.bodySmall)
                }

                if (enableSchedule) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = schedDate,
                            onValueChange = { schedDate = it },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = schedTime,
                            onValueChange = { schedTime = it },
                            label = { Text("Time (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Surface(
                    color = SlateSurfaceAlt,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { filePicker.launch("*/*") }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = attachment?.fileName ?: "Attach document / image (max 8 MB)",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (attachment != null) {
                            TextButton(onClick = { attachment = null }) {
                                Text("Remove", color = RedDanger)
                            }
                        }
                    }
                }

                if (!localError.isNullOrBlank()) {
                    FeedbackBanner(feedback = FeedbackMessage(localError!!, isError = true))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    localError = null
                    if (title.isBlank() || body.isBlank()) {
                        localError = "Title and announcement message are required."
                        return@Button
                    }
                    val scheduledAtIso = if (enableSchedule) {
                        TimeAndGeo.combineDateAndTimeToIso(schedDate, schedTime) ?: run {
                            localError = "Enter a valid schedule date and IST time."
                            return@Button
                        }
                    } else null
                    scope.launch {
                        val ok = onSubmit(title, body, isPinned, scheduledAtIso, attachment)
                        if (ok) onDismiss()
                    }
                },
                enabled = !sending,
                colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                modifier = Modifier.testTag("publish_announcement_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        sending -> "Publishing..."
                        enableSchedule -> "Schedule"
                        else -> "Publish Now"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !sending) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ReadReceiptsDialog(
    announcement: Announcement,
    reads: List<AnnouncementRead>,
    employees: List<Employee>,
    onDismiss: () -> Unit
) {
    val readIds = remember(reads) { reads.map { it.employeeId }.toSet() }
    val pending = remember(employees, readIds) {
        employees.filter { it.isActive && it.id !in readIds }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Announcement Read Receipts",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.labelSmall,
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
                    Surface(
                        color = EmeraldContainer,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = reads.size.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                            Text("Acknowledged", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                        }
                    }
                    Surface(
                        color = AmberContainer,
                        border = BorderStroke(1.dp, AmberBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = pending.size.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning
                            )
                            Text("Pending Read", style = MaterialTheme.typography.labelSmall, color = AmberWarning)
                        }
                    }
                }

                reads.forEach { r ->
                    Surface(
                        color = SlateSurface,
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${r.employeeName} (${r.employeeCode})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = TimeAndGeo.formatDateTimeIST(r.readAt),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = EmeraldSuccess
                            )
                        }
                    }
                }

                pending.forEach { emp ->
                    Surface(
                        color = SlateSurfaceAlt,
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${emp.fullName} (${emp.employeeCode})",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Unread",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AmberWarning
                            )
                        }
                    }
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
fun SendPersonalDmDialog(
    employees: List<Employee>,
    currentEmployeeId: String,
    sending: Boolean,
    onDismiss: () -> Unit,
    onSend: suspend (recipient: Employee, content: String, attachment: PendingAttachment?) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val candidates = remember(employees, currentEmployeeId) {
        employees.filter { it.isActive && it.id != currentEmployeeId }
    }
    var selectedRecipient by remember(candidates) { mutableStateOf(candidates.firstOrNull()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var content by remember { mutableStateOf("") }
    var attachment by remember { mutableStateOf<PendingAttachment?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            localError = null
            runCatching { readUriToPendingAttachment(context, uri) }
                .onSuccess { attachment = it }
                .onFailure { localError = it.message ?: "Invalid file." }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = {
            Column {
                Text(
                    text = "Send Personal Direct Message",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Private admin-to-employee dispatch",
                    style = MaterialTheme.typography.labelSmall,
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
                Box {
                    OutlinedButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = selectedRecipient?.let { "${it.fullName} (${it.employeeCode})" }
                                ?: "Select recipient employee",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        candidates.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text("${emp.fullName} (${emp.employeeCode})") },
                                onClick = {
                                    selectedRecipient = emp
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Message") },
                    placeholder = { Text("Write a private message or payroll/shift note...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = SlateSurfaceAlt,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { filePicker.launch("*/*") }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = attachment?.fileName ?: "Attach document / image (max 8 MB)",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (attachment != null) {
                            TextButton(onClick = { attachment = null }) {
                                Text("Remove", color = RedDanger)
                            }
                        }
                    }
                }

                if (!localError.isNullOrBlank()) {
                    FeedbackBanner(feedback = FeedbackMessage(localError!!, isError = true))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedRecipient
                    if (target == null) {
                        localError = "Select a recipient employee."
                        return@Button
                    }
                    if (content.isBlank() && attachment == null) {
                        localError = "Enter a message or attach a file."
                        return@Button
                    }
                    scope.launch {
                        val ok = onSend(target, content, attachment)
                        if (ok) onDismiss()
                    }
                },
                enabled = !sending,
                colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                modifier = Modifier.testTag("send_personal_dm_confirm_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (sending) "Sending..." else "Send DM")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !sending) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun BlockedUsersDialog(
    blockedUsers: List<BlockedUser>,
    employees: List<Employee>,
    currentEmployeeId: String,
    onBlock: (Employee, String?) -> Unit,
    onUnblock: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val blockedIds = remember(blockedUsers) { blockedUsers.map { it.employeeId }.toSet() }
    val blockable = remember(employees, blockedIds, currentEmployeeId) {
        employees.filter { it.isActive && it.id != currentEmployeeId && it.id !in blockedIds }
    }
    var selectedTarget by remember(blockable) { mutableStateOf(blockable.firstOrNull()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Chat Moderation & Blocked Staff",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${blockedUsers.size} currently restricted",
                    style = MaterialTheme.typography.labelSmall,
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
                if (blockable.isNotEmpty()) {
                    Surface(
                        color = SlateSurfaceAlt,
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Block Staff From Community Chat",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Box {
                                OutlinedButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = selectedTarget?.let { "${it.fullName} (${it.employeeCode})" }
                                            ?: "Select staff",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    blockable.forEach { emp ->
                                        DropdownMenuItem(
                                            text = { Text("${emp.fullName} (${emp.employeeCode})") },
                                            onClick = {
                                                selectedTarget = emp
                                                menuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = { Text("Reason (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    selectedTarget?.let { target ->
                                        onBlock(target, reason.trim().ifEmpty { null })
                                        reason = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Block Selected User")
                            }
                        }
                    }
                }

                if (blockedUsers.isEmpty()) {
                    Text(
                        text = "No blocked users.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted
                    )
                } else {
                    blockedUsers.forEach { b ->
                        Surface(
                            color = RedContainer,
                            border = BorderStroke(1.dp, RedBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = b.employeeName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Blocked by ${b.blockedByName} · ${TimeAndGeo.formatDateTimeIST(b.blockedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateTextSecondary
                                    )
                                    if (!b.reason.isNullOrBlank()) {
                                        Text(
                                            text = b.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RedDanger
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onUnblock(b.employeeId, b.employeeName) },
                                    border = BorderStroke(1.dp, EmeraldBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = EmeraldContainer,
                                        contentColor = EmeraldSuccess
                                    )
                                ) {
                                    Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Unblock")
                                }
                            }
                        }
                    }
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
fun AdminAuditLogDialog(
    logs: List<AdminAuditLog>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Community Audit Logs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Recent moderation & broadcast events",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateTextSecondary
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh audit logs", tint = MarineTealPrimary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = "No audit entries recorded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted
                    )
                } else {
                    logs.forEach { log ->
                        Surface(
                            color = SlateSurfaceAlt,
                            border = BorderStroke(1.dp, SlateBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = log.action,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MarineTealDark
                                    )
                                    Text(
                                        text = TimeAndGeo.formatDateTimeIST(log.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = SlateTextMuted
                                    )
                                }
                                Text(text = log.details, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Admin: ${log.adminName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }
                    }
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
fun CommunitySqlGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberWarning) },
        title = {
            Text(
                text = "Community Schema Setup Required",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Run supabase_community_schema.sql in your Supabase SQL Editor to create announcements, announcement_reads, community_messages, personal_messages, blocked_users, chat_settings, and the community-files storage bucket.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateTextSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

sealed interface CommunityDeleteTarget {
    data class MessageTarget(val item: CommunityMessage) : CommunityDeleteTarget
    data class DmTarget(val item: PersonalMessage) : CommunityDeleteTarget
}

@Composable
fun CommunityDeleteConfirmDialog(
    target: CommunityDeleteTarget,
    deleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDm = target is CommunityDeleteTarget.DmTarget
    val previewText = when (target) {
        is CommunityDeleteTarget.MessageTarget ->
            target.item.content.ifBlank { "Attachment: ${target.item.attachmentName ?: "File"}" }
        is CommunityDeleteTarget.DmTarget ->
            target.item.content.ifBlank { "Attachment: ${target.item.attachmentName ?: "File"}" }
    }
    val sub = when (target) {
        is CommunityDeleteTarget.MessageTarget -> "Posted by ${target.item.senderName}"
        is CommunityDeleteTarget.DmTarget -> "From ${target.item.senderName} to ${target.item.recipientName}"
    }

    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = {
            Column {
                Text(
                    text = if (isDm) "Delete Direct Message?" else "Delete Community Message?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(text = sub, style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "This will permanently remove the selected message from the feed and database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                Surface(
                    color = SlateSurfaceAlt,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !deleting,
                colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                modifier = Modifier.testTag("confirm_delete_community_msg_button")
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (deleting) "Deleting..." else "Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !deleting) {
                Text("Cancel")
            }
        }
    )
}
