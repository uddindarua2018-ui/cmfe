package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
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
import com.example.model.Announcement
import com.example.model.CommunityFeedFilter
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.PendingAttachment
import com.example.model.PersonalMessage
import com.example.model.UnifiedFeedEntry
import com.example.theme.AmberBorder
import com.example.theme.AmberContainer
import com.example.theme.AmberWarning
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.ui.components.AdminAuditLogDialog
import com.example.ui.components.AnnouncementAcknowledgeDialog
import com.example.ui.components.AnnouncementCard
import com.example.ui.components.BlockedUsersDialog
import com.example.ui.components.CommunityDeleteConfirmDialog
import com.example.ui.components.CommunityDeleteTarget
import com.example.ui.components.CommunityMessageCard
import com.example.ui.components.CommunitySqlGuideDialog
import com.example.ui.components.CreateAnnouncementDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.PersonalDmCard
import com.example.ui.components.ReadReceiptsDialog
import com.example.ui.components.SendPersonalDmDialog
import com.example.ui.components.StickyAnnouncementBanner
import com.example.ui.components.readUriToPendingAttachment
import com.example.update.openBrowserUrl
import com.example.util.TimeAndGeo
import com.example.viewmodel.CommunityState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityScreen(
    currentEmployee: Employee,
    allEmployees: List<Employee>,
    communityState: CommunityState,
    onClearFeedback: () -> Unit,
    onDismissAcknowledgePopup: (String) -> Unit,
    onAcknowledgeAnnouncement: (String) -> Unit,
    onSendCommunityMessage: (String, PendingAttachment?, (Boolean) -> Unit) -> Unit,
    onPostAnnouncement: suspend (String, String, Boolean, String?, PendingAttachment?) -> Boolean,
    onToggleAnnouncementPin: (Announcement) -> Unit,
    onDeleteAnnouncement: (Announcement) -> Unit,
    onToggleMessagePin: (CommunityMessage) -> Unit,
    onDeleteMessage: suspend (CommunityMessage) -> Boolean,
    onBlockUser: (Employee, String?) -> Unit,
    onUnblockUser: (String, String) -> Unit,
    onSetExpiryHours: (Int) -> Unit,
    onSendPersonalDm: suspend (Employee, String, PendingAttachment?) -> Boolean,
    onMarkPersonalDmRead: (String) -> Unit,
    onMarkAllUnreadDmsRead: () -> Unit,
    onDeletePersonalDm: suspend (PersonalMessage) -> Boolean,
    onRefreshAuditLogs: () -> Unit,
    onGetSignedAttachmentUrl: suspend (String) -> String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = currentEmployee.isAdmin

    var feedFilter by remember { mutableStateOf(CommunityFeedFilter.UNIFIED) }
    var searchQuery by remember { mutableStateOf("") }
    var composerText by remember { mutableStateOf("") }
    var composerAttachment by remember { mutableStateOf<PendingAttachment?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    var showCreateAnnouncement by remember { mutableStateOf(false) }
    var showSendDm by remember { mutableStateOf(false) }
    var showBlockedUsers by remember { mutableStateOf(false) }
    var showAuditLogs by remember { mutableStateOf(false) }
    var showSqlGuide by remember { mutableStateOf(false) }
    var readReceiptsTarget by remember { mutableStateOf<Announcement?>(null) }
    var deleteTarget by remember { mutableStateOf<CommunityDeleteTarget?>(null) }
    var deleting by remember { mutableStateOf(false) }

    val composerAttachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            localError = null
            runCatching { readUriToPendingAttachment(context, uri) }
                .onSuccess { composerAttachment = it }
                .onFailure { localError = it.message ?: "Invalid file." }
        }
    }

    val nowMs = System.currentTimeMillis()
    val publishedAnnouncements = remember(communityState.announcements, nowMs) {
        communityState.getPublishedAnnouncements(nowMs)
    }
    val scheduledAnnouncements = remember(communityState.announcements, isAdmin, nowMs) {
        if (isAdmin) communityState.getScheduledAnnouncements(nowMs) else emptyList()
    }
    val activeMessages = remember(communityState.communityMessages, communityState.chatSettings.expiryHours, nowMs) {
        communityState.getActiveMessages(nowMs)
    }
    val pinnedMessages = remember(communityState.communityMessages, communityState.chatSettings.expiryHours, nowMs) {
        communityState.getPinnedMessages(nowMs)
    }
    val stickyAnnouncement = remember(communityState.announcements, nowMs) {
        communityState.getStickyAnnouncement(nowMs)
    }
    val unacknowledged = remember(communityState.announcements, communityState.announcementReads, currentEmployee.id, nowMs) {
        communityState.getUnacknowledgedAnnouncements(currentEmployee.id, nowMs)
    }
    val popupAnnouncement = remember(unacknowledged, communityState.dismissedPopupIds) {
        unacknowledged.firstOrNull { it.id !in communityState.dismissedPopupIds }
    }
    val isBlocked = remember(communityState.blockedUsers, currentEmployee.id) {
        communityState.isUserBlocked(currentEmployee.id)
    }
    val unreadDmCount = remember(communityState.personalMessages, currentEmployee.id) {
        communityState.getUnreadDmsCount(currentEmployee.id)
    }

    val queryLower = searchQuery.trim().lowercase()
    val unifiedEntries = remember(publishedAnnouncements, activeMessages, queryLower) {
        val list = buildList {
            publishedAnnouncements.filter { ann ->
                queryLower.isEmpty() ||
                    ann.title.lowercase().contains(queryLower) ||
                    ann.body.lowercase().contains(queryLower) ||
                    ann.authorName.lowercase().contains(queryLower)
            }.forEach { ann ->
                val ms = TimeAndGeo.parseEpochMillis(ann.scheduledAt)
                    ?: TimeAndGeo.parseEpochMillis(ann.createdAt)
                    ?: 0L
                add(UnifiedFeedEntry.AnnouncementItem("ann_${ann.id}", ms, ann))
            }
            activeMessages.filter { msg ->
                queryLower.isEmpty() ||
                    msg.content.lowercase().contains(queryLower) ||
                    msg.senderName.lowercase().contains(queryLower) ||
                    msg.senderCode.lowercase().contains(queryLower)
            }.forEach { msg ->
                val ms = TimeAndGeo.parseEpochMillis(msg.createdAt) ?: 0L
                add(UnifiedFeedEntry.MessageItem("msg_${msg.id}", ms, msg))
            }
        }
        list.sortedBy { it.sortKeyMillis }
    }

    val filteredAnnouncements = remember(publishedAnnouncements, queryLower) {
        if (queryLower.isEmpty()) publishedAnnouncements
        else publishedAnnouncements.filter {
            it.title.lowercase().contains(queryLower) ||
                it.body.lowercase().contains(queryLower) ||
                it.authorName.lowercase().contains(queryLower)
        }
    }

    val filteredDms = remember(communityState.personalMessages, queryLower) {
        if (queryLower.isEmpty()) communityState.personalMessages
        else communityState.personalMessages.filter {
            it.content.lowercase().contains(queryLower) ||
                it.senderName.lowercase().contains(queryLower) ||
                it.recipientName.lowercase().contains(queryLower)
        }
    }

    val activeStaffCount = remember(allEmployees) { allEmployees.count { it.isActive } }

    fun openAttachment(path: String, fileName: String) {
        scope.launch {
            val signed = onGetSignedAttachmentUrl(path)
            if (signed.isNullOrBlank()) {
                localError = "Could not generate download link for $fileName."
            } else {
                openBrowserUrl(context, signed)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (communityState.schemaMissing) {
            Surface(
                color = AmberContainer,
                border = BorderStroke(1.dp, AmberBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Community tables not detected. Run supabase_community_schema.sql.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { showSqlGuide = true }) {
                        Text("Setup Guide")
                    }
                }
            }
        }

        if (stickyAnnouncement != null) {
            StickyAnnouncementBanner(
                announcement = stickyAnnouncement,
                onOpen = { feedFilter = CommunityFeedFilter.ANNOUNCEMENTS }
            )
        }

        // Filter, Search & Admin Controls Bar
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, SlateBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CommunityFeedFilter.entries.forEach { mode ->
                        FilterChip(
                            selected = feedFilter == mode,
                            onClick = { feedFilter = mode },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(mode.label)
                                    if (mode == CommunityFeedFilter.PERSONAL_DMS && unreadDmCount > 0) {
                                        Badge(containerColor = RedDanger, contentColor = SlateSurface) {
                                            Text(unreadDmCount.toString())
                                        }
                                    }
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MarineTealPrimary,
                                selectedLabelColor = SlateSurface
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filter by keyword or sender") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("community_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Auto-expiry: ${communityState.chatSettings.expiryHours}h",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = SlateTextSecondary
                        )
                    }
                    if (isAdmin) {
                        OutlinedButton(
                            onClick = {
                                val next = if (communityState.chatSettings.expiryHours == 12) 24 else 12
                                onSetExpiryHours(next)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("toggle_expiry_timer_button")
                        ) {
                            Text(
                                text = "Switch to ${if (communityState.chatSettings.expiryHours == 12) "24h" else "12h"}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                if (isAdmin) {
                    HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { showCreateAnnouncement = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("new_announcement_button")
                        ) {
                            Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Announcement", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { showSendDm = true },
                            border = BorderStroke(1.dp, MarineTealLight),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MarineTealSoft,
                                contentColor = MarineTealDark
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("send_dm_button")
                        ) {
                            Icon(Icons.Filled.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Send DM", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { showBlockedUsers = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("blocked_users_button")
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, tint = RedDanger, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Blocked (${communityState.blockedUsers.size})", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                onRefreshAuditLogs()
                                showAuditLogs = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("audit_logs_button")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Audit Logs", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                val fb = if (localError != null) FeedbackMessage(localError!!, isError = true) else communityState.feedback
                FeedbackBanner(
                    feedback = fb,
                    onDismiss = {
                        localError = null
                        onClearFeedback()
                    }
                )
            }
        }

        // Feed Body
        when (feedFilter) {
            CommunityFeedFilter.UNIFIED -> {
                if (pinnedMessages.isNotEmpty() && queryLower.isEmpty()) {
                    Text(
                        text = "PINNED COMMUNITY MESSAGES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MarineTealDark
                    )
                    pinnedMessages.forEach { msg ->
                        CommunityMessageCard(
                            message = msg,
                            isOwn = msg.senderId == currentEmployee.id,
                            isAdmin = isAdmin,
                            onTogglePin = onToggleMessagePin,
                            onDelete = { deleteTarget = CommunityDeleteTarget.MessageTarget(it) },
                            onBlockSender = { m ->
                                allEmployees.firstOrNull { it.id == m.senderId }?.let {
                                    onBlockUser(it, "Moderated from community chat")
                                }
                            },
                            onOpenAttachment = ::openAttachment
                        )
                    }
                }

                if (unifiedEntries.isEmpty()) {
                    EmptyStateCard(
                        title = "No announcements or chat messages",
                        subtitle = "Official Contai Marine notices and staff messages appear here."
                    )
                } else {
                    unifiedEntries.forEach { entry ->
                        when (entry) {
                            is UnifiedFeedEntry.AnnouncementItem -> {
                                val ann = entry.announcement
                                AnnouncementCard(
                                    announcement = ann,
                                    reads = communityState.announcementReads.filter { it.announcementId == ann.id },
                                    totalStaffCount = activeStaffCount,
                                    currentEmployeeId = currentEmployee.id,
                                    isAdmin = isAdmin,
                                    onAcknowledge = onAcknowledgeAnnouncement,
                                    onTogglePin = onToggleAnnouncementPin,
                                    onDelete = onDeleteAnnouncement,
                                    onViewReads = { readReceiptsTarget = it },
                                    onOpenAttachment = ::openAttachment
                                )
                            }
                            is UnifiedFeedEntry.MessageItem -> {
                                val msg = entry.message
                                CommunityMessageCard(
                                    message = msg,
                                    isOwn = msg.senderId == currentEmployee.id,
                                    isAdmin = isAdmin,
                                    onTogglePin = onToggleMessagePin,
                                    onDelete = { deleteTarget = CommunityDeleteTarget.MessageTarget(it) },
                                    onBlockSender = { m ->
                                        allEmployees.firstOrNull { it.id == m.senderId }?.let {
                                            onBlockUser(it, "Moderated from community chat")
                                        }
                                    },
                                    onOpenAttachment = ::openAttachment
                                )
                            }
                        }
                    }
                }

                // Composer Card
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
                        when {
                            isBlocked -> {
                                Text(
                                    text = "You are currently blocked from posting in community chat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RedDanger,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            unacknowledged.isNotEmpty() -> {
                                Surface(
                                    color = AmberContainer,
                                    border = BorderStroke(1.dp, AmberBorder),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Acknowledge the latest announcement before posting in chat.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AmberWarning,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = { onAcknowledgeAnnouncement(unacknowledged.first().id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                                            modifier = Modifier.testTag("inline_acknowledge_button")
                                        ) {
                                            Text("Acknowledge")
                                        }
                                    }
                                }
                            }
                            else -> {
                                if (isAdmin && composerAttachment != null) {
                                    Surface(
                                        color = MarineTealSoft,
                                        border = BorderStroke(1.dp, MarineTealLight),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = composerAttachment!!.fileName,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = { composerAttachment = null }) {
                                                Text("Remove", color = RedDanger)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isAdmin) {
                                        IconButton(
                                            onClick = { composerAttachmentPicker.launch("*/*") },
                                            modifier = Modifier.testTag("composer_attach_file_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AttachFile,
                                                contentDescription = "Attach file (admin only)",
                                                tint = MarineTealPrimary
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = composerText,
                                        onValueChange = { composerText = it },
                                        placeholder = {
                                            Text("Message channel (expires ${communityState.chatSettings.expiryHours}h)...")
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("community_chat_input")
                                    )
                                    Button(
                                        onClick = {
                                            val text = composerText
                                            val att = if (isAdmin) composerAttachment else null
                                            if (text.isBlank() && att == null) return@Button
                                            onSendCommunityMessage(text, att) { ok ->
                                                if (ok) {
                                                    composerText = ""
                                                    composerAttachment = null
                                                }
                                            }
                                        },
                                        enabled = !communityState.sending,
                                        colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 50.dp)
                                            .testTag("community_send_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CommunityFeedFilter.ANNOUNCEMENTS -> {
                if (scheduledAnnouncements.isNotEmpty()) {
                    Text(
                        text = "SCHEDULED ANNOUNCEMENTS (ADMIN PREVIEW)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextMuted
                    )
                    scheduledAnnouncements.forEach { ann ->
                        AnnouncementCard(
                            announcement = ann,
                            reads = communityState.announcementReads.filter { it.announcementId == ann.id },
                            totalStaffCount = activeStaffCount,
                            currentEmployeeId = currentEmployee.id,
                            isAdmin = isAdmin,
                            onAcknowledge = onAcknowledgeAnnouncement,
                            onTogglePin = onToggleAnnouncementPin,
                            onDelete = onDeleteAnnouncement,
                            onViewReads = { readReceiptsTarget = it },
                            onOpenAttachment = ::openAttachment
                        )
                    }
                }

                if (filteredAnnouncements.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Campaign,
                        title = "No announcements published",
                        subtitle = "Company notices and pinned HR circulars will appear here."
                    )
                } else {
                    filteredAnnouncements.forEach { ann ->
                        AnnouncementCard(
                            announcement = ann,
                            reads = communityState.announcementReads.filter { it.announcementId == ann.id },
                            totalStaffCount = activeStaffCount,
                            currentEmployeeId = currentEmployee.id,
                            isAdmin = isAdmin,
                            onAcknowledge = onAcknowledgeAnnouncement,
                            onTogglePin = onToggleAnnouncementPin,
                            onDelete = onDeleteAnnouncement,
                            onViewReads = { readReceiptsTarget = it },
                            onOpenAttachment = ::openAttachment
                        )
                    }
                }
            }

            CommunityFeedFilter.PERSONAL_DMS -> {
                if (unreadDmCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(onClick = onMarkAllUnreadDmsRead) {
                            Text("Mark All Read ($unreadDmCount)")
                        }
                    }
                }

                if (filteredDms.isEmpty()) {
                    EmptyStateCard(
                        title = "No personal messages",
                        subtitle = "Direct admin-to-employee messages appear here."
                    )
                } else {
                    filteredDms.forEach { dm ->
                        PersonalDmCard(
                            dm = dm,
                            currentEmployeeId = currentEmployee.id,
                            canDelete = isAdmin || dm.recipientId == currentEmployee.id || dm.senderId == currentEmployee.id,
                            onMarkRead = onMarkPersonalDmRead,
                            onDelete = { deleteTarget = CommunityDeleteTarget.DmTarget(it) },
                            onOpenAttachment = ::openAttachment
                        )
                    }
                }
            }
        }
    }

    if (popupAnnouncement != null) {
        AnnouncementAcknowledgeDialog(
            announcement = popupAnnouncement,
            onAcknowledge = { onAcknowledgeAnnouncement(popupAnnouncement.id) },
            onDismiss = { onDismissAcknowledgePopup(popupAnnouncement.id) }
        )
    }

    if (showCreateAnnouncement) {
        CreateAnnouncementDialog(
            sending = communityState.sending,
            onDismiss = { showCreateAnnouncement = false },
            onSubmit = onPostAnnouncement
        )
    }

    readReceiptsTarget?.let { targetAnn ->
        ReadReceiptsDialog(
            announcement = targetAnn,
            reads = communityState.announcementReads.filter { it.announcementId == targetAnn.id },
            employees = allEmployees,
            onDismiss = { readReceiptsTarget = null }
        )
    }

    if (showSendDm) {
        SendPersonalDmDialog(
            employees = allEmployees,
            currentEmployeeId = currentEmployee.id,
            sending = communityState.sending,
            onDismiss = { showSendDm = false },
            onSend = onSendPersonalDm
        )
    }

    if (showBlockedUsers) {
        BlockedUsersDialog(
            blockedUsers = communityState.blockedUsers,
            employees = allEmployees,
            currentEmployeeId = currentEmployee.id,
            onBlock = onBlockUser,
            onUnblock = onUnblockUser,
            onDismiss = { showBlockedUsers = false }
        )
    }

    if (showAuditLogs) {
        AdminAuditLogDialog(
            logs = communityState.auditLogs,
            onRefresh = onRefreshAuditLogs,
            onDismiss = { showAuditLogs = false }
        )
    }

    if (showSqlGuide) {
        CommunitySqlGuideDialog(onDismiss = { showSqlGuide = false })
    }

    deleteTarget?.let { target ->
        CommunityDeleteConfirmDialog(
            target = target,
            deleting = deleting,
            onConfirm = {
                scope.launch {
                    deleting = true
                    when (target) {
                        is CommunityDeleteTarget.MessageTarget -> onDeleteMessage(target.item)
                        is CommunityDeleteTarget.DmTarget -> onDeletePersonalDm(target.item)
                    }
                    deleting = false
                    deleteTarget = null
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
