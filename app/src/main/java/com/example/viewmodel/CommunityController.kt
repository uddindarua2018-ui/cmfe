package com.example.viewmodel

import com.example.data.AppPreferences
import com.example.data.CommunityRepository
import com.example.data.SupabaseException
import com.example.model.Announcement
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.PendingAttachment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

class CommunityController(
    private val prefs: AppPreferences,
    private val repo: CommunityRepository,
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<AppUiState>
) {

    fun clearFeedback() {
        uiState.update { it.copy(community = it.community.copy(feedback = null)) }
    }

    fun dismissAcknowledgePopup(announcementId: String) {
        uiState.update { state ->
            state.copy(
                community = state.community.copy(
                    dismissedPopupIds = state.community.dismissedPopupIds + announcementId
                )
            )
        }
    }

    fun markCommunityFeedSeen(employee: Employee) {
        val nowIso = Instant.now().toString()
        scope.launch {
            prefs.setLastCommunitySeenAt(employee.id, nowIso)
            uiState.update { state ->
                state.copy(community = state.community.copy(lastCommunitySeenAt = nowIso))
            }
        }
    }

    suspend fun loadCommunityData(emp: Employee) = coroutineScope {
        uiState.update { it.copy(community = it.community.copy(loading = true)) }
        try {
            val lastSeenDef = async { prefs.getLastCommunitySeenAt(emp.id) }
            val settingsRes = runCatching { repo.fetchChatSettings() }
            if (settingsRes.isFailure) {
                val err = settingsRes.exceptionOrNull()
                if (isSchemaMissingError(err)) {
                    uiState.update {
                        it.copy(
                            community = it.community.copy(
                                loading = false,
                                schemaMissing = true,
                                lastCommunitySeenAt = lastSeenDef.await()
                            )
                        )
                    }
                    return@coroutineScope
                }
            }

            val settings = settingsRes.getOrElse { uiState.value.community.chatSettings }
            // Run database cleanup of expired messages opportunistically
            runCatching { repo.cleanupExpiredCommunityMessages(settings.expiryHours) }

            val annDef = async { runCatching { repo.fetchAnnouncements(emp.isAdmin) } }
            val readsDef = async { runCatching { repo.fetchAnnouncementReads() } }
            val msgsDef = async { runCatching { repo.fetchCommunityMessages(settings.expiryHours) } }
            val dmsDef = async { runCatching { repo.fetchPersonalMessages(emp.id, emp.isAdmin) } }
            val blockedDef = async { runCatching { repo.fetchBlockedUsers() } }
            val logsDef = async {
                if (emp.isAdmin) runCatching { repo.fetchAuditLogs() } else Result.success(emptyList())
            }

            val annRes = annDef.await()
            val readsRes = readsDef.await()
            val msgsRes = msgsDef.await()
            val dmsRes = dmsDef.await()
            val blockedRes = blockedDef.await()
            val logsRes = logsDef.await()
            val lastSeen = lastSeenDef.await()

            val firstFailure = listOf(annRes, readsRes, msgsRes, dmsRes, blockedRes)
                .firstOrNull { it.isFailure }?.exceptionOrNull()
            val schemaMissing = isSchemaMissingError(firstFailure)

            uiState.update { state ->
                state.copy(
                    community = state.community.copy(
                        announcements = annRes.getOrElse { state.community.announcements },
                        announcementReads = readsRes.getOrElse { state.community.announcementReads },
                        communityMessages = msgsRes.getOrElse { state.community.communityMessages },
                        personalMessages = dmsRes.getOrElse { state.community.personalMessages },
                        blockedUsers = blockedRes.getOrElse { state.community.blockedUsers },
                        chatSettings = settings,
                        auditLogs = logsRes.getOrElse { state.community.auditLogs },
                        lastCommunitySeenAt = lastSeen ?: state.community.lastCommunitySeenAt,
                        loading = false,
                        schemaMissing = schemaMissing
                    )
                )
            }
        } finally {
            uiState.update { it.copy(community = it.community.copy(loading = false)) }
        }
    }

    fun acknowledgeAnnouncement(announcementId: String) {
        val emp = uiState.value.currentEmployee ?: return
        scope.launch {
            runCatching {
                repo.acknowledgeAnnouncement(announcementId, emp)
                loadCommunityData(emp)
            }.onFailure { err ->
                setFeedback("Could not record acknowledgment: ${err.message}", isError = true)
            }
        }
    }

    fun sendCommunityMessage(text: String, attachment: PendingAttachment?) {
        val emp = uiState.value.currentEmployee ?: return
        val state = uiState.value.community
        if (state.isUserBlocked(emp.id)) {
            setFeedback("You are currently blocked from posting in community chat.", isError = true)
            return
        }
        if (state.unacknowledgedAnnouncements(emp.id).isNotEmpty()) {
            setFeedback("Please acknowledge the latest announcement before messaging.", isError = true)
            return
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty() && (!emp.isAdmin || attachment == null)) return

        scope.launch {
            uiState.update { it.copy(community = it.community.copy(sending = true, feedback = null)) }
            try {
                var uploadedPath: String? = null
                var uploadedName: String? = null
                var uploadedMime: String? = null
                if (emp.isAdmin && attachment != null) {
                    uploadedPath = repo.uploadCommunityAttachment(
                        folder = "chat/${emp.id}",
                        fileName = attachment.fileName,
                        bytes = attachment.bytes,
                        mimeType = attachment.mimeType
                    )
                    uploadedName = attachment.fileName
                    uploadedMime = attachment.mimeType
                }
                repo.sendCommunityMessage(
                    sender = emp,
                    content = cleanText,
                    expiryHours = uiState.value.community.chatSettings.expiryHours,
                    attachmentUrl = uploadedPath,
                    attachmentName = uploadedName,
                    attachmentMime = uploadedMime
                )
                markCommunityFeedSeen(emp)
                loadCommunityData(emp)
            } catch (err: Throwable) {
                setFeedback("Message failed: ${err.message ?: "Unknown error"}", isError = true)
            } finally {
                uiState.update { it.copy(community = it.community.copy(sending = false)) }
            }
        }
    }

    fun postAnnouncement(
        title: String,
        body: String,
        isPinned: Boolean,
        scheduledAtIso: String?,
        attachment: PendingAttachment?,
        onSuccess: () -> Unit
    ) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        if (title.isBlank() || body.isBlank()) {
            setFeedback("Title and announcement message are required.", isError = true)
            return
        }

        scope.launch {
            uiState.update { it.copy(community = it.community.copy(sending = true, feedback = null)) }
            try {
                var uploadedPath: String? = null
                var uploadedName: String? = null
                var uploadedMime: String? = null
                if (attachment != null) {
                    uploadedPath = repo.uploadCommunityAttachment(
                        folder = "announcements/${emp.id}",
                        fileName = attachment.fileName,
                        bytes = attachment.bytes,
                        mimeType = attachment.mimeType
                    )
                    uploadedName = attachment.fileName
                    uploadedMime = attachment.mimeType
                }
                val created = repo.createAnnouncement(
                    author = emp,
                    title = title,
                    body = body,
                    isPinned = isPinned,
                    scheduledAtIso = scheduledAtIso,
                    attachmentUrl = uploadedPath,
                    attachmentName = uploadedName,
                    attachmentMime = uploadedMime
                )
                if (scheduledAtIso.isNullOrBlank()) {
                    runCatching { repo.acknowledgeAnnouncement(created.id, emp) }
                }
                loadCommunityData(emp)
                setFeedback(
                    if (scheduledAtIso.isNullOrBlank()) "Announcement published." else "Announcement scheduled.",
                    isError = false
                )
                onSuccess()
            } catch (err: Throwable) {
                setFeedback("Failed to publish announcement: ${err.message ?: "Unknown error"}", isError = true)
            } finally {
                uiState.update { it.copy(community = it.community.copy(sending = false)) }
            }
        }
    }

    fun toggleAnnouncementPin(announcement: Announcement) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        scope.launch {
            runCatching {
                repo.setAnnouncementPinned(emp, announcement, !announcement.isPinned)
                loadCommunityData(emp)
                setFeedback(
                    if (!announcement.isPinned) "Announcement pinned." else "Announcement unpinned.",
                    isError = false
                )
            }.onFailure { err ->
                setFeedback("Failed to update pin: ${err.message}", isError = true)
            }
        }
    }

    fun deleteAnnouncement(announcement: Announcement) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        scope.launch {
            runCatching {
                repo.deleteAnnouncement(emp, announcement)
                loadCommunityData(emp)
                setFeedback("Announcement deleted.", isError = false)
            }.onFailure { err ->
                setFeedback("Failed to delete announcement: ${err.message}", isError = true)
            }
        }
    }

    fun toggleMessagePin(message: CommunityMessage) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        scope.launch {
            runCatching {
                repo.setCommunityMessagePinned(emp, message, !message.isPinned)
                loadCommunityData(emp)
                setFeedback(
                    if (!message.isPinned) "Message pinned." else "Message unpinned.",
                    isError = false
                )
            }.onFailure { err ->
                setFeedback("Failed to update pin: ${err.message}", isError = true)
            }
        }
    }

    fun deleteMessage(message: CommunityMessage) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        scope.launch {
            runCatching {
                repo.deleteCommunityMessage(emp, message)
                loadCommunityData(emp)
                setFeedback("Message removed.", isError = false)
            }.onFailure { err ->
                setFeedback("Failed to delete message: ${err.message}", isError = true)
            }
        }
    }

    fun blockUser(targetEmployee: Employee, reason: String?) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        if (targetEmployee.id == emp.id) {
            setFeedback("You cannot block yourself.", isError = true)
            return
        }
        scope.launch {
            runCatching {
                repo.blockUser(emp, targetEmployee, reason)
                loadCommunityData(emp)
                setFeedback("${targetEmployee.fullName} blocked from community chat.", isError = false)
            }.onFailure { err ->
                setFeedback("Failed to block user: ${err.message}", isError = true)
            }
        }
    }

    fun unblockUser(employeeId: String, employeeName: String) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        scope.launch {
            runCatching {
                repo.unblockUser(emp, employeeId, employeeName)
                loadCommunityData(emp)
                setFeedback("$employeeName unblocked.", isError = false)
            }.onFailure { err ->
                setFeedback("Failed to unblock user: ${err.message}", isError = true)
            }
        }
    }

    fun setExpiryHours(hours: Int) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        scope.launch {
            runCatching {
                repo.updateChatExpiryHours(emp, hours)
                loadCommunityData(emp)
                setFeedback("Auto-expiry set to ${hours}h.", isError = false)
            }.onFailure { err ->
                setFeedback("Failed to update timer: ${err.message}", isError = true)
            }
        }
    }

    fun sendPersonalDm(
        recipient: Employee,
        content: String,
        attachment: PendingAttachment?,
        onSuccess: () -> Unit
    ) {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        val clean = content.trim()
        if (clean.isEmpty() && attachment == null) {
            setFeedback("Enter a message or attach a file.", isError = true)
            return
        }

        scope.launch {
            uiState.update { it.copy(community = it.community.copy(sending = true, feedback = null)) }
            try {
                var uploadedPath: String? = null
                var uploadedName: String? = null
                var uploadedMime: String? = null
                if (attachment != null) {
                    uploadedPath = repo.uploadCommunityAttachment(
                        folder = "dm/${emp.id}",
                        fileName = attachment.fileName,
                        bytes = attachment.bytes,
                        mimeType = attachment.mimeType
                    )
                    uploadedName = attachment.fileName
                    uploadedMime = attachment.mimeType
                }
                repo.sendPersonalMessage(
                    sender = emp,
                    recipient = recipient,
                    content = clean,
                    attachmentUrl = uploadedPath,
                    attachmentName = uploadedName,
                    attachmentMime = uploadedMime
                )
                loadCommunityData(emp)
                setFeedback("Personal message sent to ${recipient.fullName}.", isError = false)
                onSuccess()
            } catch (err: Throwable) {
                setFeedback("Failed to send DM: ${err.message ?: "Unknown error"}", isError = true)
            } finally {
                uiState.update { it.copy(community = it.community.copy(sending = false)) }
            }
        }
    }

    fun markPersonalMessageRead(messageId: String) {
        val emp = uiState.value.currentEmployee ?: return
        scope.launch {
            runCatching {
                repo.markPersonalMessageRead(messageId)
                loadCommunityData(emp)
            }
        }
    }

    fun markAllUnreadDmsRead() {
        val emp = uiState.value.currentEmployee ?: return
        val unread = uiState.value.community.personalMessages.filter {
            it.recipientId == emp.id && !it.isRead
        }
        if (unread.isEmpty()) return
        scope.launch {
            unread.forEach { msg ->
                runCatching { repo.markPersonalMessageRead(msg.id) }
            }
            loadCommunityData(emp)
        }
    }

    fun refreshAuditLogs() {
        val emp = uiState.value.currentEmployee ?: return
        if (!emp.isAdmin) return
        scope.launch {
            runCatching { repo.fetchAuditLogs() }.onSuccess { logs ->
                uiState.update { it.copy(community = it.community.copy(auditLogs = logs)) }
            }
        }
    }

    private fun setFeedback(text: String, isError: Boolean) {
        uiState.update {
            it.copy(community = it.community.copy(feedback = FeedbackMessage(text, isError)))
        }
    }

    private fun isSchemaMissingError(err: Throwable?): Boolean {
        if (err == null) return false
        val se = err as? SupabaseException
        val msg = err.message.orEmpty().lowercase()
        return se?.statusCode == 404 ||
            msg.contains("42p01") ||
            msg.contains("pgrst205") ||
            msg.contains("could not find the table") ||
            msg.contains("does not exist")
    }
}
