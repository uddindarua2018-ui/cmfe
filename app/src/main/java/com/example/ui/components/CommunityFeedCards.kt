package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CommunityRepository
import com.example.model.Announcement
import com.example.model.CommunityMessage
import com.example.model.PendingAttachment
import com.example.model.PersonalMessage
import com.example.ui.theme.Amber50
import com.example.ui.theme.Amber700
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red50
import com.example.ui.theme.Red600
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
import com.example.ui.theme.Teal100
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch

@Composable
fun StickyAnnouncementBanner(
    announcement: Announcement?,
    pinnedMessages: List<CommunityMessage>,
    isAcknowledged: Boolean,
    isAdmin: Boolean,
    readCount: Int,
    onAcknowledge: (String) -> Unit,
    onOpenReceipts: (Announcement) -> Unit,
    onTogglePinMessage: (CommunityMessage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (announcement != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sticky_announcement_banner"),
                color = Teal50,
                border = BorderStroke(1.dp, Teal200),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned Announcement",
                                tint = Teal700,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PINNED ANNOUNCEMENT",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Teal800
                            )
                        }
                        if (isAdmin) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, Teal200),
                                modifier = Modifier.clickable { onOpenReceipts(announcement) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Visibility,
                                        contentDescription = "Read receipts",
                                        tint = Teal700,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "$readCount read",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Teal800
                                    )
                                }
                            }
                        } else if (!isAcknowledged) {
                            TextButton(
                                onClick = { onAcknowledge(announcement.id) },
                                modifier = Modifier.testTag("sticky_acknowledge_button")
                            ) {
                                Text("Acknowledge", color = Teal700, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Acknowledged",
                                    tint = Emerald700,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("Read", fontSize = 11.sp, color = Emerald700, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = announcement.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = announcement.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate700,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        pinnedMessages.take(2).forEach { msg ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Amber50,
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned Message",
                        tint = Amber700,
                        modifier = Modifier.size(14.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${msg.senderName} (${msg.senderCode})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Amber700
                        )
                        Text(
                            text = msg.content.ifBlank { msg.attachmentName ?: "Pinned attachment" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate800,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { onTogglePinMessage(msg) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PushPin,
                                contentDescription = "Unpin message",
                                tint = Amber700,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnnouncementCard(
    announcement: Announcement,
    isAdmin: Boolean,
    isAcknowledged: Boolean,
    isScheduledFuture: Boolean,
    readCount: Int,
    repo: CommunityRepository,
    onAcknowledge: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onViewReceipts: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_card_${announcement.id}"),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(
            width = if (announcement.isPinned) 1.5.dp else 1.dp,
            color = if (announcement.isPinned) Teal200 else Slate200
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(color = Teal50, shape = RoundedCornerShape(6.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = Teal700,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "ANNOUNCEMENT",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Teal800
                            )
                        }
                    }
                    if (announcement.isPinned) {
                        Surface(color = Teal100, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "PINNED",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Teal800,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (isScheduledFuture) {
                        Surface(color = Amber50, shape = RoundedCornerShape(6.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = Amber700,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "SCHEDULED",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Amber700
                                )
                            }
                        }
                    }
                }

                if (isAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onTogglePin,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (announcement.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (announcement.isPinned) "Unpin announcement" else "Pin announcement",
                                tint = if (announcement.isPinned) Teal700 else Slate500,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete announcement",
                                tint = Red600,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = announcement.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )
            Text(
                text = announcement.body,
                style = MaterialTheme.typography.bodyMedium,
                color = Slate700
            )

            if (!announcement.attachmentUrl.isNullOrBlank()) {
                AttachmentChip(
                    filePath = announcement.attachmentUrl,
                    fileName = announcement.attachmentName ?: "Attachment",
                    repo = repo
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "By ${announcement.authorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate600
                    )
                    val timeStr = if (isScheduledFuture) {
                        "Publishes ${TimeAndGeo.formatDateTimeIST(announcement.scheduledAt)}"
                    } else {
                        TimeAndGeo.formatDateTimeIST(announcement.scheduledAt ?: announcement.createdAt)
                    }
                    Text(
                        text = timeStr,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = Slate500
                    )
                }

                if (isAdmin) {
                    Surface(
                        color = Slate100,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable(onClick = onViewReceipts)
                            .testTag("read_receipts_btn_${announcement.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "View read receipts",
                                tint = Teal700,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "$readCount Read Receipts",
                                style = MaterialTheme.typography.labelMedium,
                                color = Slate800,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (!isAcknowledged) {
                    Button(
                        onClick = onAcknowledge,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Acknowledge", fontSize = 12.sp)
                    }
                } else {
                    Surface(color = Emerald50, shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Acknowledged",
                                tint = Emerald700,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Acknowledged",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Emerald700
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CommunityMessageCard(
    message: CommunityMessage,
    isOwnMessage: Boolean,
    viewerIsAdmin: Boolean,
    isSenderBlocked: Boolean,
    nowMs: Long,
    repo: CommunityRepository,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    onToggleBlockSender: () -> Unit
) {
    val senderIsAdmin = message.senderRole == "admin" || message.senderRole == "super_admin"
    val expiryLabel = remember(message.expiresAt, nowMs) {
        TimeAndGeo.formatRemainingExpiry(message.expiresAt, nowMs)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("community_msg_${message.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isOwnMessage) Teal50 else Color.White
        ),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                message.isPinned -> Amber700.copy(alpha = 0.45f)
                isOwnMessage -> Teal200
                else -> Slate200
            }
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = message.senderCode,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = Slate500
                    )
                    if (senderIsAdmin) {
                        Surface(color = Slate800, shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = "ADMIN",
                                fontFamily = MonoFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (message.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = Amber700,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                if (viewerIsAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = if (message.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (message.isPinned) "Unpin message" else "Pin message",
                                tint = if (message.isPinned) Amber700 else Slate500,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (!isOwnMessage && !senderIsAdmin) {
                            IconButton(onClick = onToggleBlockSender, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.Block,
                                    contentDescription = if (isSenderBlocked) "Unblock sender" else "Block sender",
                                    tint = if (isSenderBlocked) Red700 else Slate500,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = Red600,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (message.content.isNotBlank()) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate800
                )
            }

            if (!message.attachmentUrl.isNullOrBlank()) {
                AttachmentChip(
                    filePath = message.attachmentUrl,
                    fileName = message.attachmentName ?: "Attachment",
                    repo = repo
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = TimeAndGeo.formatDateTimeIST(message.createdAt),
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = Slate500
                )
                if (expiryLabel.isNotBlank()) {
                    Text(
                        text = expiryLabel,
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = Slate500
                    )
                }
            }
        }
    }
}

@Composable
fun PersonalDmCard(
    dm: PersonalMessage,
    currentEmployeeId: String,
    isAdmin: Boolean,
    repo: CommunityRepository,
    onMarkRead: () -> Unit
) {
    val isRecipient = dm.recipientId == currentEmployeeId
    val isUnread = isRecipient && !dm.isRead

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("personal_dm_${dm.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnread) Teal50 else Color.White
        ),
        border = BorderStroke(1.dp, if (isUnread) Teal200 else Slate200),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Teal700)
                        )
                    }
                    Column {
                        Text(
                            text = if (isAdmin && !isRecipient) {
                                "To: ${dm.recipientName}"
                            } else {
                                "From Admin: ${dm.senderName}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )
                        Text(
                            text = TimeAndGeo.formatDateTimeIST(dm.createdAt),
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = Slate500
                        )
                    }
                }

                if (isUnread) {
                    TextButton(onClick = onMarkRead) {
                        Icon(
                            imageVector = Icons.Filled.MarkEmailUnread,
                            contentDescription = null,
                            tint = Teal700,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Mark Read", fontSize = 12.sp, color = Teal700)
                    }
                } else if (dm.isRead) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = "Read",
                            tint = Emerald700,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Read",
                            fontSize = 11.sp,
                            color = Emerald700,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (dm.content.isNotBlank()) {
                Text(
                    text = dm.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate800
                )
            }

            if (!dm.attachmentUrl.isNullOrBlank()) {
                AttachmentChip(
                    filePath = dm.attachmentUrl,
                    fileName = dm.attachmentName ?: "Attachment",
                    repo = repo
                )
            }
        }
    }
}

@Composable
fun AttachmentChip(
    filePath: String,
    fileName: String,
    repo: CommunityRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    var openError by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            color = Slate50,
            border = BorderStroke(1.dp, Slate200),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.clickable(enabled = !opening) {
                scope.launch {
                    opening = true
                    openError = null
                    val url = runCatching { repo.createSignedCommunityFileUrl(filePath, 300) }.getOrNull()
                    opening = false
                    if (url.isNullOrBlank()) {
                        openError = "Unable to generate download link."
                    } else {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            openError = "No viewer app found for this file."
                        }
                    }
                }
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (opening) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Teal700)
                } else {
                    Icon(
                        imageVector = Icons.Filled.AttachFile,
                        contentDescription = "Open attachment",
                        tint = Teal700,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.labelMedium,
                    color = Teal800,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!openError.isNullOrBlank()) {
            Text(text = openError!!, fontSize = 11.sp, color = Red700)
        }
    }
}

fun readUriAsPendingAttachment(context: Context, uri: Uri): PendingAttachment? {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    var name = "attachment"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                name = cursor.getString(idx) ?: name
            }
        }
    }
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    if (bytes.size > 8 * 1024 * 1024) {
        return null
    }
    return PendingAttachment(fileName = name, mimeType = mime, bytes = bytes)
}
