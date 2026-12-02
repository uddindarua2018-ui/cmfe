package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CommunityRepository
import com.example.model.Announcement
import com.example.model.CommunityFeedFilter
import com.example.model.Employee
import com.example.model.PendingAttachment
import com.example.model.UnifiedFeedEntry
import com.example.ui.components.AdminAuditLogDialog
import com.example.ui.components.AnnouncementAcknowledgeDialog
import com.example.ui.components.AnnouncementCard
import com.example.ui.components.BlockedUsersDialog
import com.example.ui.components.CommunityMessageCard
import com.example.ui.components.CommunitySqlGuideDialog
import com.example.ui.components.CreateAnnouncementDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.PersonalDmCard
import com.example.ui.components.ReadReceiptsDialog
import com.example.ui.components.SendPersonalDmDialog
import com.example.ui.components.StickyAnnouncementBanner
import com.example.ui.components.readUriAsPendingAttachment
import com.example.ui.theme.Amber50
import com.example.ui.theme.Amber700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red50
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo
import com.example.viewmodel.CommunityController
import com.example.viewmodel.CommunityUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CommunityScreen(
    employee: Employee,
    allEmployees: List<Employee>,
    communityState: CommunityUiState,
    repo: CommunityRepository,
    controller: CommunityController,
    onRefreshAll: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CommunityFeedFilter.UNIFIED) }
    var draftMessage by remember { mutableStateOf("") }
    var pendingAttachment by remember { mutableStateOf<PendingAttachment?>(null) }

    // Modal states
    var showCreateAnnouncement by remember { mutableStateOf(false) }
    var showSendDm by remember { mutableStateOf(false) }
    var showBlockedUsers by remember { mutableStateOf(false) }
    var showAuditLog by remember { mutableStateOf(false) }
    var showSqlGuide by remember { mutableStateOf(false) }
    var receiptsTarget by remember { mutableStateOf<Announcement?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val picked = readUriAsPendingAttachment(context, uri)
            if (picked != null) {
                pendingAttachment = picked
            }
        }
    }

    // Periodic tick for scheduled announcements & expiry countdowns
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    // Ensure community data is fresh & marked seen on open
    LaunchedEffect(employee.id) {
        controller.markCommunityFeedSeen(employee)
        controller.loadCommunityData(employee)
    }

    // Mark DMs as read when employee opens Personal DMs tab
    LaunchedEffect(activeFilter, communityState.personalMessages.size) {
        if (activeFilter == CommunityFeedFilter.PERSONAL_DMS) {
            controller.markAllUnreadDmsRead()
        }
    }

    val ackedIds = remember(communityState.announcementReads, employee.id) {
        communityState.acknowledgedAnnouncementIds(employee.id)
    }
    val unackedAnnouncements = remember(communityState.announcements, ackedIds, nowMs) {
        communityState.unacknowledgedAnnouncements(employee.id, nowMs)
    }
    val pendingPopupAnnouncement = remember(unackedAnnouncements, communityState.dismissedPopupIds) {
        unackedAnnouncements.firstOrNull { it.id !in communityState.dismissedPopupIds }
    }
    val stickyAnnouncement = remember(communityState.announcements, nowMs) {
        communityState.stickyAnnouncement(nowMs)
    }
    val pinnedMessages = remember(communityState.communityMessages, communityState.chatSettings.expiryHours, nowMs) {
        communityState.pinnedCommunityMessages(nowMs)
    }
    val isBlocked = remember(communityState.blockedUsers, employee.id) {
        communityState.isUserBlocked(employee.id)
    }
    val unreadDmCount = remember(communityState.personalMessages, employee.id) {
        communityState.unreadPersonalDmsCount(employee.id)
    }

    val readsCountByAnnouncement = remember(communityState.announcementReads) {
        communityState.announcementReads.groupingBy { it.announcementId }.eachCount()
    }
    val activeEmployeeCount = remember(allEmployees) {
        allEmployees.count { it.isActive }
    }
    val blockedIds = remember(communityState.blockedUsers) {
        communityState.blockedUsers.map { it.employeeId }.toSet()
    }
    val employeesById = remember(allEmployees) {
        allEmployees.associateBy { it.id }
    }

    val query = searchQuery.trim().lowercase()

    val visibleAnnouncements = remember(communityState.announcements, employee.isAdmin, nowMs, query) {
        val base = if (employee.isAdmin) {
            communityState.announcements
        } else {
            communityState.publishedAnnouncements(nowMs)
        }
        if (query.isEmpty()) base else base.filter { ann ->
            ann.title.lowercase().contains(query) ||
                ann.body.lowercase().contains(query) ||
                ann.authorName.lowercase().contains(query)
        }
    }

    val visibleMessages = remember(
        communityState.communityMessages,
        communityState.chatSettings.expiryHours,
        nowMs,
        query
    ) {
        val active = communityState.activeMessages(nowMs)
        if (query.isEmpty()) active else active.filter { msg ->
            msg.content.lowercase().contains(query) ||
                msg.senderName.lowercase().contains(query) ||
                msg.senderCode.lowercase().contains(query) ||
                (msg.attachmentName?.lowercase()?.contains(query) == true)
        }
    }

    val unifiedEntries = remember(visibleAnnouncements, visibleMessages, nowMs) {
        val annEntries = visibleAnnouncements.map { ann ->
            val ts = TimeAndGeo.parseEpochMillis(ann.scheduledAt ?: ann.createdAt) ?: nowMs
            UnifiedFeedEntry.AnnouncementEntry(ann, ts)
        }
        val msgEntries = visibleMessages.map { msg ->
            val ts = TimeAndGeo.parseEpochMillis(msg.createdAt) ?: nowMs
            UnifiedFeedEntry.MessageEntry(msg, ts)
        }
        (annEntries + msgEntries).sortedByDescending { it.sortKeyMillis }
    }

    val visibleDms = remember(communityState.personalMessages, employee.id, employee.isAdmin, query) {
        val base = if (employee.isAdmin) {
            communityState.personalMessages
        } else {
            communityState.personalMessages.filter { it.recipientId == employee.id }
        }
        if (query.isEmpty()) base else base.filter { dm ->
            dm.content.lowercase().contains(query) ||
                dm.senderName.lowercase().contains(query) ||
                dm.recipientName.lowercase().contains(query)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Admin Toolbar + Search + Filter Tabs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Announcements & Community",
                        style = MaterialTheme.typography.titleLarge,
                        color = Slate900
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(color = Slate100, shape = RoundedCornerShape(6.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = Teal700,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Auto-expiry ${communityState.chatSettings.expiryHours}h",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    color = Slate700
                                )
                            }
                        }
                        if (unackedAnnouncements.isNotEmpty()) {
                            Surface(color = Amber50, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "${unackedAnnouncements.size} unread notice",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Amber700,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (employee.isAdmin) {
                        IconButton(
                            onClick = { showSqlGuide = true },
                            modifier = Modifier.testTag("community_sql_guide_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "Community SQL Setup",
                                tint = Slate600
                            )
                        }
                    }
                    IconButton(
                        onClick = { scope.launch { onRefreshAll() } },
                        modifier = Modifier.testTag("community_refresh_btn")
                    ) {
                        if (communityState.loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Teal700)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh community", tint = Teal700)
                        }
                    }
                }
            }

            // Admin-only Action Strip
            if (employee.isAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { showCreateAnnouncement = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("admin_post_announcement_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Announce", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { showSendDm = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("admin_send_dm_btn")
                    ) {
                        Icon(Icons.Filled.Mail, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send DM", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { showBlockedUsers = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("admin_moderation_btn")
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Blocked (${communityState.blockedUsers.size})", fontSize = 12.sp)
                    }

                    // 12h / 24h Auto-expiry switch
                    Surface(
                        color = Slate100,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Row(
                            modifier = Modifier.padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(12, 24).forEach { hrs ->
                                val selected = communityState.chatSettings.expiryHours == hrs
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) Teal700 else Color.Transparent)
                                        .clickable {
                                            if (!selected) controller.setExpiryHours(hrs)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("expiry_${hrs}h_btn")
                                ) {
                                    Text(
                                        text = "${hrs}h",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else Slate700
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            controller.refreshAuditLogs()
                            showAuditLog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("admin_audit_log_btn")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Audit Log", fontSize = 12.sp)
                    }
                }
            }

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search announcements, messages, or sender...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search", tint = Slate400) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = Slate500)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("community_search_input")
            )

            // View Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Slate100)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CommunityFeedFilter.entries.forEach { tab ->
                    val selected = activeFilter == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color.White else Color.Transparent)
                            .clickable { activeFilter = tab }
                            .padding(vertical = 8.dp)
                            .testTag("community_filter_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) Slate900 else Slate600,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tab == CommunityFeedFilter.PERSONAL_DMS && unreadDmCount > 0) {
                                Surface(color = Teal700, shape = CircleShape) {
                                    Text(
                                        text = unreadDmCount.toString(),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Slate200)

        // Feedback / Schema warning banners
        if (communityState.schemaMissing || communityState.feedback != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (communityState.schemaMissing) {
                    Surface(
                        color = Amber50,
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Supabase Community tables not detected. Run supabase_community_schema.sql in Supabase SQL Editor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Amber700,
                                modifier = Modifier.weight(1f)
                            )
                            if (employee.isAdmin) {
                                TextButton(onClick = { showSqlGuide = true }) {
                                    Text("SQL Guide", color = Teal800, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                FeedbackBanner(feedback = communityState.feedback)
            }
        }

        // Sticky Pinned Announcement & Pinned Messages (shown on Unified & Announcements views)
        if (activeFilter != CommunityFeedFilter.PERSONAL_DMS &&
            (stickyAnnouncement != null || pinnedMessages.isNotEmpty())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                StickyAnnouncementBanner(
                    announcement = stickyAnnouncement,
                    pinnedMessages = pinnedMessages,
                    isAcknowledged = stickyAnnouncement?.let { it.id in ackedIds } ?: true,
                    isAdmin = employee.isAdmin,
                    readCount = stickyAnnouncement?.let { readsCountByAnnouncement[it.id] ?: 0 } ?: 0,
                    onAcknowledge = { annId -> controller.acknowledgeAnnouncement(annId) },
                    onOpenReceipts = { ann -> receiptsTarget = ann },
                    onTogglePinMessage = { msg -> controller.toggleMessagePin(msg) }
                )
            }
        }

        // Main Feed List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeFilter) {
                CommunityFeedFilter.UNIFIED -> {
                    if (unifiedEntries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Forum,
                                title = if (query.isEmpty()) "No Announcements or Messages Yet" else "No Matching Results",
                                subtitle = if (query.isEmpty()) {
                                    "Official announcements and active community messages (${communityState.chatSettings.expiryHours}h window) appear here."
                                } else {
                                    "Try another keyword or sender name."
                                }
                            )
                        }
                    } else {
                        items(unifiedEntries, key = { it.entryKey }) { entry ->
                            when (entry) {
                                is UnifiedFeedEntry.AnnouncementEntry -> {
                                    val ann = entry.announcement
                                    val schedMs = TimeAndGeo.parseEpochMillis(ann.scheduledAt)
                                    val isScheduledFuture = schedMs != null && schedMs > nowMs
                                    AnnouncementCard(
                                        announcement = ann,
                                        isAdmin = employee.isAdmin,
                                        isAcknowledged = ann.id in ackedIds,
                                        isScheduledFuture = isScheduledFuture,
                                        readCount = readsCountByAnnouncement[ann.id] ?: 0,
                                        repo = repo,
                                        onAcknowledge = { controller.acknowledgeAnnouncement(ann.id) },
                                        onTogglePin = { controller.toggleAnnouncementPin(ann) },
                                        onDelete = { controller.deleteAnnouncement(ann) },
                                        onViewReceipts = { receiptsTarget = ann }
                                    )
                                }
                                is UnifiedFeedEntry.MessageEntry -> {
                                    val msg = entry.message
                                    val senderBlocked = msg.senderId in blockedIds
                                    CommunityMessageCard(
                                        message = msg,
                                        isOwnMessage = msg.senderId == employee.id,
                                        viewerIsAdmin = employee.isAdmin,
                                        isSenderBlocked = senderBlocked,
                                        nowMs = nowMs,
                                        repo = repo,
                                        onTogglePin = { controller.toggleMessagePin(msg) },
                                        onDelete = { controller.deleteMessage(msg) },
                                        onToggleBlockSender = {
                                            if (senderBlocked) {
                                                controller.unblockUser(msg.senderId, msg.senderName)
                                            } else {
                                                val target = employeesById[msg.senderId] ?: Employee(
                                                    id = msg.senderId,
                                                    employeeCode = msg.senderCode,
                                                    fullName = msg.senderName,
                                                    role = msg.senderRole
                                                )
                                                controller.blockUser(target, "Moderated from community chat")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                CommunityFeedFilter.ANNOUNCEMENTS -> {
                    if (visibleAnnouncements.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Campaign,
                                title = "No Announcements Found",
                                subtitle = if (employee.isAdmin) {
                                    "Tap Announce above to publish or schedule an official update."
                                } else {
                                    "Official company notices will appear here when published."
                                }
                            )
                        }
                    } else {
                        items(visibleAnnouncements, key = { it.id }) { ann ->
                            val schedMs = TimeAndGeo.parseEpochMillis(ann.scheduledAt)
                            val isScheduledFuture = schedMs != null && schedMs > nowMs
                            AnnouncementCard(
                                announcement = ann,
                                isAdmin = employee.isAdmin,
                                isAcknowledged = ann.id in ackedIds,
                                isScheduledFuture = isScheduledFuture,
                                readCount = readsCountByAnnouncement[ann.id] ?: 0,
                                repo = repo,
                                onAcknowledge = { controller.acknowledgeAnnouncement(ann.id) },
                                onTogglePin = { controller.toggleAnnouncementPin(ann) },
                                onDelete = { controller.deleteAnnouncement(ann) },
                                onViewReceipts = { receiptsTarget = ann }
                            )
                        }
                    }
                }

                CommunityFeedFilter.PERSONAL_DMS -> {
                    if (visibleDms.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Mail,
                                title = "No Personal Direct Messages",
                                subtitle = if (employee.isAdmin) {
                                    "Use Send DM above to send a private message or file to any employee."
                                } else {
                                    "Private messages sent to you by administrators appear here (read-only)."
                                }
                            )
                        }
                    } else {
                        items(visibleDms, key = { it.id }) { dm ->
                            PersonalDmCard(
                                dm = dm,
                                currentEmployeeId = employee.id,
                                isAdmin = employee.isAdmin,
                                repo = repo,
                                onMarkRead = { controller.markPersonalMessageRead(dm.id) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom Community Chat Composer / Guard Bar
        if (activeFilter != CommunityFeedFilter.PERSONAL_DMS) {
            Surface(color = Color.White, shadowElevation = 4.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = Slate200)
                    when {
                        isBlocked -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Red50)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Block, contentDescription = null, tint = Red700)
                                Text(
                                    text = "You have been restricted from posting in community chat by an administrator.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Red700,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        unackedAnnouncements.isNotEmpty() -> {
                            val nextAnn = unackedAnnouncements.first()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Teal50)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = Teal700, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Acknowledge \"${nextAnn.title}\" before messaging.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Teal800,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = { controller.acknowledgeAnnouncement(nextAnn.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("bottom_acknowledge_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Acknowledge & Continue to Chat", fontSize = 11.sp)
                                }
                            }
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (employee.isAdmin && pendingAttachment != null) {
                                    Surface(color = Teal50, shape = RoundedCornerShape(8.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Filled.AttachFile, contentDescription = null, tint = Teal700, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = pendingAttachment!!.fileName,
                                                fontSize = 12.sp,
                                                color = Teal800,
                                                modifier = Modifier.weight(1f, fill = false),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            IconButton(
                                                onClick = { pendingAttachment = null },
                                                modifier = Modifier.size(22.dp)
                                            ) {
                                                Icon(Icons.Filled.Close, contentDescription = "Remove file", modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Strict Role Rule: Only Admins can attach/send files
                                    if (employee.isAdmin) {
                                        IconButton(
                                            onClick = { filePicker.launch(arrayOf("*/*")) },
                                            enabled = !communityState.sending,
                                            modifier = Modifier.testTag("community_attach_file_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AttachFile,
                                                contentDescription = "Attach file (Admin only)",
                                                tint = Teal700
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = draftMessage,
                                        onValueChange = { draftMessage = it },
                                        placeholder = {
                                            Text(
                                                text = if (employee.isAdmin) {
                                                    "Message community or attach file..."
                                                } else {
                                                    "Write a text message to community..."
                                                },
                                                fontSize = 13.sp
                                            )
                                        },
                                        maxLines = 3,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("community_message_input")
                                    )

                                    IconButton(
                                        enabled = !communityState.sending &&
                                            (draftMessage.isNotBlank() || (employee.isAdmin && pendingAttachment != null)),
                                        onClick = {
                                            val textToSend = draftMessage
                                            val fileToSend = if (employee.isAdmin) pendingAttachment else null
                                            draftMessage = ""
                                            pendingAttachment = null
                                            controller.sendCommunityMessage(textToSend, fileToSend)
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (!communityState.sending &&
                                                    (draftMessage.isNotBlank() || (employee.isAdmin && pendingAttachment != null))
                                                ) Teal700 else Slate200
                                            )
                                            .testTag("community_send_button")
                                    ) {
                                        if (communityState.sending) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Send message",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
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
    }

    // Mandatory Announcement Popup when unacknowledged published announcement exists
    AnnouncementAcknowledgeDialog(
        announcement = pendingPopupAnnouncement,
        repo = repo,
        onAcknowledgeAndContinue = { annId -> controller.acknowledgeAnnouncement(annId) },
        onDismissLater = { annId -> controller.dismissAcknowledgePopup(annId) }
    )

    // Admin Modals
    if (employee.isAdmin) {
        CreateAnnouncementDialog(
            isOpen = showCreateAnnouncement,
            sending = communityState.sending,
            onDismiss = { showCreateAnnouncement = false },
            onPublish = { title, body, pinned, schedIso, att ->
                controller.postAnnouncement(title, body, pinned, schedIso, att) {
                    showCreateAnnouncement = false
                }
            }
        )

        ReadReceiptsDialog(
            announcement = receiptsTarget,
            reads = communityState.announcementReads,
            totalActiveEmployees = activeEmployeeCount,
            onDismiss = { receiptsTarget = null }
        )

        SendPersonalDmDialog(
            isOpen = showSendDm,
            employees = allEmployees,
            currentAdminId = employee.id,
            sending = communityState.sending,
            onDismiss = { showSendDm = false },
            onSend = { recipient, content, att ->
                controller.sendPersonalDm(recipient, content, att) {
                    showSendDm = false
                    activeFilter = CommunityFeedFilter.PERSONAL_DMS
                }
            }
        )

        BlockedUsersDialog(
            isOpen = showBlockedUsers,
            employees = allEmployees,
            blockedUsers = communityState.blockedUsers,
            currentAdminId = employee.id,
            onDismiss = { showBlockedUsers = false },
            onBlockUser = { empTarget, reason -> controller.blockUser(empTarget, reason) },
            onUnblockUser = { empId, empName -> controller.unblockUser(empId, empName) }
        )

        AdminAuditLogDialog(
            isOpen = showAuditLog,
            logs = communityState.auditLogs,
            onDismiss = { showAuditLog = false }
        )

        CommunitySqlGuideDialog(
            isOpen = showSqlGuide,
            onDismiss = { showSqlGuide = false }
        )
    }
}
