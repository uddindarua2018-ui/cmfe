package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Announcement
import com.example.model.AnnouncementRead
import com.example.model.CommunityMessage
import com.example.model.PersonalMessage
import com.example.theme.AmberBorder
import com.example.theme.AmberContainer
import com.example.theme.AmberWarning
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealDeep
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextPrimary
import com.example.theme.SlateTextSecondary
import com.example.util.TimeAndGeo

@Composable
fun AttachmentChip(
    url: String?,
    name: String?,
    mime: String?,
    onOpen: (path: String, fileName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (url.isNullOrBlank()) return
    val label = name?.takeIf { it.isNotBlank() } ?: "Attachment"
    val isImage = mime?.startsWith("image/") == true

    Surface(
        color = SlateSurfaceAlt,
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .padding(top = 6.dp)
            .defaultMinSize(minHeight = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onOpen(url, label) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isImage) Icons.Filled.Image else Icons.Filled.Description,
                contentDescription = "Attachment type",
                tint = MarineTealPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = SlateTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = "Download attachment",
                tint = SlateTextMuted,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun StickyAnnouncementBanner(
    announcement: Announcement,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MarineTealDeep,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .testTag("sticky_announcement_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MarineTealPrimary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = "Notice Board",
                    tint = SlateSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (announcement.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = MarineTealLight,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = "PINNED NOTICE BOARD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MarineTealLight
                    )
                }
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = SlateSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "View announcements",
                tint = MarineTealLight,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnnouncementCard(
    announcement: Announcement,
    reads: List<AnnouncementRead>,
    totalStaffCount: Int,
    currentEmployeeId: String,
    isAdmin: Boolean,
    onAcknowledge: (String) -> Unit,
    onTogglePin: (Announcement) -> Unit,
    onDelete: (Announcement) -> Unit,
    onViewReads: (Announcement) -> Unit,
    onOpenAttachment: (path: String, name: String) -> Unit
) {
    val isAcked = reads.any { it.employeeId == currentEmployeeId }
    val schedMs = TimeAndGeo.parseEpochMillis(announcement.scheduledAt)
    val isScheduled = schedMs != null && schedMs > System.currentTimeMillis()

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (announcement.isPinned) AmberContainer else SlateSurface
        ),
        border = BorderStroke(1.dp, if (announcement.isPinned) AmberBorder else SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MarineTealSoft,
                    border = BorderStroke(1.dp, MarineTealLight),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = MarineTealDark, modifier = Modifier.size(12.dp))
                        Text("ANNOUNCEMENT", style = MaterialTheme.typography.labelSmall, color = MarineTealDark, fontWeight = FontWeight.Bold)
                    }
                }
                if (announcement.isPinned) {
                    Surface(
                        color = AmberBorder.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.PushPin, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(12.dp))
                            Text("PINNED", style = MaterialTheme.typography.labelSmall, color = AmberWarning, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (isScheduled) {
                    Surface(
                        color = SlateSurfaceAlt,
                        border = BorderStroke(1.dp, SlateBorder),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = SlateTextSecondary, modifier = Modifier.size(12.dp))
                            Text(
                                "Scheduled ${TimeAndGeo.formatDateTimeIST(announcement.scheduledAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = announcement.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = announcement.body,
                style = MaterialTheme.typography.bodySmall,
                color = SlateTextSecondary
            )

            AttachmentChip(
                url = announcement.attachmentUrl,
                name = announcement.attachmentName,
                mime = announcement.attachmentMime,
                onOpen = onOpenAttachment
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "By ${announcement.authorName}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = TimeAndGeo.formatDateTimeIST(announcement.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = SlateTextMuted
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!isAcked) {
                        Button(
                            onClick = { onAcknowledge(announcement.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("acknowledge_announcement_btn_${announcement.id}")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Acknowledge", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Surface(
                            color = EmeraldContainer,
                            border = BorderStroke(1.dp, EmeraldBorder),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(13.dp))
                                Text("Acked", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (isAdmin) {
                        Surface(
                            color = SlateSurface,
                            border = BorderStroke(1.dp, SlateBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onViewReads(announcement) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = "View receipts", tint = SlateTextSecondary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (totalStaffCount > 0) "${reads.size}/$totalStaffCount" else "${reads.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        IconButton(onClick = { onTogglePin(announcement) }) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = if (announcement.isPinned) "Unpin announcement" else "Pin announcement",
                                tint = if (announcement.isPinned) AmberWarning else SlateTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onDelete(announcement) }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete announcement",
                                tint = RedDanger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityMessageCard(
    message: CommunityMessage,
    isOwn: Boolean,
    isAdmin: Boolean,
    onTogglePin: (CommunityMessage) -> Unit,
    onDelete: (CommunityMessage) -> Unit,
    onBlockSender: (CommunityMessage) -> Unit,
    onOpenAttachment: (path: String, name: String) -> Unit
) {
    val isSenderAdmin = message.senderRole.equals("admin", true) ||
        message.senderRole.equals("super_admin", true)
    val remaining = TimeAndGeo.formatRemainingExpiry(message.expiresAt)

    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                message.isPinned -> MarineTealSoft
                isOwn -> SlateSurfaceAlt
                else -> SlateSurface
            }
        ),
        border = BorderStroke(1.dp, if (message.isPinned) MarineTealLight else SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(color = SlateSurfaceAlt, shape = RoundedCornerShape(5.dp)) {
                        Text(
                            text = message.senderCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = SlateTextSecondary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    if (isSenderAdmin) {
                        Surface(color = MarineTealLight, shape = RoundedCornerShape(5.dp)) {
                            Text(
                                text = "ADMIN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MarineTealDeep,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (message.isPinned) {
                        Surface(color = AmberContainer, border = BorderStroke(1.dp, AmberBorder), shape = RoundedCornerShape(5.dp)) {
                            Text(
                                text = "Pinned",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = TimeAndGeo.formatTimeIST(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = SlateTextMuted
                )
            }

            if (message.content.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextPrimary
                )
            }

            AttachmentChip(
                url = message.attachmentUrl,
                name = message.attachmentName,
                mime = message.attachmentMime,
                onOpen = onOpenAttachment
            )

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (remaining.isNotEmpty()) "Expires: $remaining" else "",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = SlateTextMuted
                )
                if (isAdmin || isOwn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAdmin) {
                            IconButton(onClick = { onTogglePin(message) }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = if (message.isPinned) "Unpin message" else "Pin message",
                                    tint = if (message.isPinned) AmberWarning else SlateTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (!isOwn) {
                                IconButton(onClick = { onBlockSender(message) }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        imageVector = Icons.Filled.Block,
                                        contentDescription = "Block sender",
                                        tint = RedDanger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { onDelete(message) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete message",
                                tint = SlateTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalDmCard(
    dm: PersonalMessage,
    currentEmployeeId: String,
    canDelete: Boolean,
    onMarkRead: (String) -> Unit,
    onDelete: (PersonalMessage) -> Unit,
    onOpenAttachment: (path: String, name: String) -> Unit
) {
    val isIncoming = dm.recipientId == currentEmployeeId
    val unreadIncoming = isIncoming && !dm.isRead

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (unreadIncoming) MarineTealSoft else SlateSurface
        ),
        border = BorderStroke(1.dp, if (unreadIncoming) MarineTealPrimary else SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MarineTealSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Mail, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isIncoming) "From ${dm.senderName}" else "To ${dm.recipientName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = TimeAndGeo.formatDateTimeIST(dm.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = SlateTextMuted
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (unreadIncoming) {
                        Button(
                            onClick = { onMarkRead(dm.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                            modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                        ) {
                            Text("Mark Read", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Surface(color = SlateSurfaceAlt, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = if (dm.isRead) "Read" else "Sent",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = { onDelete(dm) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete direct message",
                                tint = RedDanger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (dm.content.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = dm.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextPrimary
                )
            }

            AttachmentChip(
                url = dm.attachmentUrl,
                name = dm.attachmentName,
                mime = dm.attachmentMime,
                onOpen = onOpenAttachment
            )
        }
    }
}
