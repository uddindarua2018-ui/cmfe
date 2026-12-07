package com.example.viewmodel

import com.example.data.AppPreferences
import com.example.data.CommunityRepository
import com.example.data.SupabaseException
import com.example.model.AdminAuditLog
import com.example.model.Announcement
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.PendingAttachment
import com.example.model.PersonalMessage
import com.example.util.TimeAndGeo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class CommunityController(
    private val repo: CommunityRepository,
    private val prefs: AppPreferences,
    private val stateFlow: MutableStateFlow<AppUiState>
) {
    private fun currentEmployee(): Employee? = stateFlow.value.currentEmployee

    private fun isSchemaMissingError(err: Throwable?): Boolean {
        if (err == null) return false
        val code = (err as? SupabaseException)?.statusCode
        val msg = (err.message ?: "").lowercase()
        return code == 404 ||
            msg.contains("42p01") ||
            msg.contains("pgrst205") ||
            msg.contains("could not find the table") ||
            msg.contains("does not exist")
    }

    suspend fun loadCommunityData(emp: Employee) {
        updateCommunity { it.copy(loading = true) }
        val lastSeen = prefs.getCommunityLastSeenAt(emp.id)
        try {
            var settings = stateFlow.value.community.chatSettings
            val settingsResult = runCatching { repo.fetchChatSettings() }
            if (settingsResult.isSuccess) {
                settings = settingsResult.getOrThrow()
            } else if (isSchemaMissingError(settingsResult.exceptionOrNull())) {
                updateCommunity { comm ->
                    comm.copy(
                        loading = false,
                        schemaMissing = true,
                        lastCommunitySeenAt = lastSeen ?: comm.lastCommunitySeenAt
                    )
                }
                return
            }

            runCatching { repo.cleanupExpiredCommunityMessages(settings.expiryHours) }

            val admin = emp.isAdmin
            coroutineScope {
                val annDef = async { runCatching { repo.fetchAnnouncements(admin) } }
                val readsDef = async { runCatching { repo.fetchAnnouncementReads() } }
                val msgsDef = async { runCatching { repo.fetchCommunityMessages(settings.expiryHours) } }
                val dmsDef = async { runCatching { repo.fetchPersonalMessages(emp.id, admin) } }
                val blockedDef = async { runCatching { repo.fetchBlockedUsers() } }
                val logsDef = async {
                    if (admin) runCatching { repo.fetchAuditLogs() } else Result.success(emptyList())
                }

                val annRes = annDef.await()
                val readsRes = readsDef.await()
                val msgsRes = msgsDef.await()
                val dmsRes = dmsDef.await()
                val blockedRes = blockedDef.await()
                val logsRes = logsDef.await()

                val firstFailure = listOf(annRes, readsRes, msgsRes, dmsRes, blockedRes)
                    .firstOrNull { it.isFailure }
                    ?.exceptionOrNull()

                updateCommunity { comm ->
                    comm.copy(
                        announcements = annRes.getOrElse { comm.announcements },
                        announcementReads = readsRes.getOrElse { comm.announcementReads },
                        communityMessages = msgsRes.getOrElse { comm.communityMessages },
                        personalMessages = dmsRes.getOrElse { comm.personalMessages },
                        blockedUsers = blockedRes.getOrElse { comm.blockedUsers },
                        chatSettings = settings,
                        auditLogs = logsRes.getOrElse { comm.auditLogs },
                        lastCommunitySeenAt = lastSeen ?: comm.lastCommunitySeenAt,
                        loading = false,
                        schemaMissing = isSchemaMissingError(firstFailure)
                    )
                }
            }
        } catch (_: Throwable) {
            updateCommunity { it.copy(loading = false) }
        }
    }

    fun clearFeedback() {
        updateCommunity { it.copy(feedback = null) }
    }

    fun dismissAcknowledgePopup(announcementId: String) {
        updateCommunity { it.copy(dismissedPopupIds = it.dismissedPopupIds + announcementId) }
    }

    fun markCommunityFeedSeen(emp: Employee) {
        val nowIso = TimeAndGeo.nowIso()
        prefs.setCommunityLastSeenAt(emp.id, nowIso)
        updateCommunity { it.copy(lastCommunitySeenAt = nowIso) }
    }

    suspend fun acknowledgeAnnouncement(announcementId: String) {
        val emp = currentEmployee() ?: return
        runCatching {
            repo.acknowledgeAnnouncement(announcementId, emp)
            loadCommunityData(emp)
        }.onFailure { err ->
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Could not acknowledge.", isError = true))
            }
        }
    }

    suspend fun sendCommunityMessage(text: String, attachment: PendingAttachment?): Boolean {
        val emp = currentEmployee() ?: return false
        val trimmed = text.trim()
        val comm = stateFlow.value.community
        if (comm.isUserBlocked(emp.id)) {
            updateCommunity {
                it.copy(feedback = FeedbackMessage("You are currently blocked from posting.", isError = true))
            }
            return false
        }
        val canAttach = emp.isAdmin && attachment != null
        if (trimmed.isEmpty() && !canAttach) return false

        updateCommunity { it.copy(sending = true, feedback = null) }
        return try {
            var attUrl: String? = null
            var attName: String? = null
            var attMime: String? = null
            if (canAttach && attachment != null) {
                attUrl = repo.uploadCommunityAttachment(
                    folder = "chat/${emp.id}",
                    fileName = attachment.fileName,
                    bytes = attachment.bytes,
                    mimeType = attachment.mimeType
                )
                attName = attachment.fileName
                attMime = attachment.mimeType
            }
            repo.sendCommunityMessage(
                sender = emp,
                content = trimmed,
                expiryHours = comm.chatSettings.expiryHours,
                attachmentUrl = attUrl,
                attachmentName = attName,
                attachmentMime = attMime
            )
            loadCommunityData(emp)
            true
        } catch (err: Throwable) {
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Failed to send message.", isError = true))
            }
            false
        } finally {
            updateCommunity { it.copy(sending = false) }
        }
    }

    suspend fun postAnnouncement(
        title: String,
        body: String,
        isPinned: Boolean,
        scheduledAtIso: String?,
        attachment: PendingAttachment?
    ): Boolean {
        val emp = currentEmployee() ?: return false
        if (!emp.isAdmin) return false
        if (title.isBlank() || body.isBlank()) {
            updateCommunity {
                it.copy(feedback = FeedbackMessage("Announcement title and message are required.", isError = true))
            }
            return false
        }
        updateCommunity { it.copy(sending = true, feedback = null) }
        return try {
            var attUrl: String? = null
            var attName: String? = null
            var attMime: String? = null
            if (attachment != null) {
                attUrl = repo.uploadCommunityAttachment(
                    folder = "announcements/${emp.id}",
                    fileName = attachment.fileName,
                    bytes = attachment.bytes,
                    mimeType = attachment.mimeType
                )
                attName = attachment.fileName
                attMime = attachment.mimeType
            }
            repo.createAnnouncement(
                author = emp,
                title = title,
                body = body,
                isPinned = isPinned,
                scheduledAtIso = scheduledAtIso,
                attachmentUrl = attUrl,
                attachmentName = attName,
                attachmentMime = attMime
            )
            loadCommunityData(emp)
            updateCommunity {
                it.copy(
                    feedback = FeedbackMessage(
                        if (!scheduledAtIso.isNullOrBlank()) "Announcement scheduled successfully."
                        else "Announcement published to all staff.",
                        isError = false
                    )
                )
            }
            true
        } catch (err: Throwable) {
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Failed to post announcement.", isError = true))
            }
            false
        } finally {
            updateCommunity { it.copy(sending = false) }
        }
    }

    suspend fun toggleAnnouncementPin(announcement: Announcement) {
        val emp = currentEmployee() ?: return
        if (!emp.isAdmin) return
        runCatching {
            repo.setAnnouncementPinned(emp, announcement, !announcement.isPinned)
            loadCommunityData(emp)
        }.onFailure { err ->
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Pin update failed.", isError = true))
            }
        }
    }

    suspend fun deleteAnnouncement(announcement: Announcement) {
        val emp = currentEmployee() ?: return
        if (!emp.isAdmin) return
        runCatching {
            repo.deleteAnnouncement(emp, announcement)
            loadCommunityData(emp)
        }.onFailure { err ->
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Delete failed.", isError = true))
            }
        }
    }

    suspend fun toggleMessagePin(message: CommunityMessage) {
        val emp = currentEmployee() ?: return
        if (!emp.isAdmin) return
        runCatching {
            repo.setCommunityMessagePinned(emp, message, !message.isPinned)
            loadCommunityData(emp)
        }.onFailure { err ->
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Pin toggle failed.", isError = true))
            }
        }
    }

    suspend fun deleteMessage(message: CommunityMessage): Boolean {
        val emp = currentEmployee() ?: return false
        return try {
            repo.deleteCommunityMessage(emp, message)
            updateCommunity { comm ->
                comm.copy(
                    communityMessages = comm.communityMessages.filter { it.id != message.id },
                    feedback = FeedbackMessage("Message deleted.", isError = false)
                )
            }
            loadCommunityData(emp)
            true
        } catch (err: Throwable) {
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Delete message failed.", isError = true))
            }
            false
        }
    }

    suspend fun blockUser(targetEmployee: Employee, reason: String?) {
        val emp = currentEmployee() ?: return
        if (!emp.isAdmin) return
        runCatching {
            repo.blockUser(emp, targetEmployee, reason)
            loadCommunityData(emp)
            updateCommunity {
                it.copy(
                    feedback = FeedbackMessage(
                        "${targetEmployee.fullName} blocked from community chat.",
                        isError = false
                    )
                )
            }
        }.onFailure { err ->
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Block failed.", isError = true))
            }
        }
    }

    suspend fun unblockUser(employeeId: String, employeeName: String) {
        val emp = currentEmployee() ?: return
        if (!emp.isAdmin) return
        runCatching {
            repo.unblockUser(emp, employeeId, employeeName)
            loadCommunityData(emp)
            updateCommunity {
                it.copy(feedback = FeedbackMessage("$employeeName unblocked.", isError = false))
            }
        }.onFailure { err ->
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Unblock failed.", isError = true))
            }
        }
    }

    suspend fun setExpiryHours(hours: Int) {
        val emp = currentEmployee() ?: return
        if (!emp.isAdmin) return
        runCatching {
            repo.updateChatExpiryHours(emp, hours)
            loadCommunityData(emp)
            updateCommunity {
                it.copy(feedback = FeedbackMessage("Auto-expiry updated to ${hours}h.", isError = false))
            }
        }.onFailure { err ->
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Expiry update failed.", isError = true))
            }
        }
    }

    suspend fun sendPersonalDm(
        recipient: Employee,
        content: String,
        attachment: PendingAttachment?
    ): Boolean {
        val emp = currentEmployee() ?: return false
        if (!emp.isAdmin) return false
        if (content.isBlank() && attachment == null) return false

        updateCommunity { it.copy(sending = true, feedback = null) }
        return try {
            var attUrl: String? = null
            var attName: String? = null
            var attMime: String? = null
            if (attachment != null) {
                attUrl = repo.uploadCommunityAttachment(
                    folder = "dm/${emp.id}",
                    fileName = attachment.fileName,
                    bytes = attachment.bytes,
                    mimeType = attachment.mimeType
                )
                attName = attachment.fileName
                attMime = attachment.mimeType
            }
            repo.sendPersonalMessage(
                sender = emp,
                recipient = recipient,
                content = content,
                attachmentUrl = attUrl,
                attachmentName = attName,
                attachmentMime = attMime
            )
            loadCommunityData(emp)
            updateCommunity {
                it.copy(feedback = FeedbackMessage("Personal DM sent to ${recipient.fullName}.", isError = false))
            }
            true
        } catch (err: Throwable) {
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Failed to send DM.", isError = true))
            }
            false
        } finally {
            updateCommunity { it.copy(sending = false) }
        }
    }

    suspend fun markPersonalMessageRead(messageId: String) {
        val emp = currentEmployee() ?: return
        runCatching {
            repo.markPersonalMessageRead(messageId)
            loadCommunityData(emp)
        }
    }

    suspend fun markAllUnreadDmsRead() {
        val emp = currentEmployee() ?: return
        val unread = stateFlow.value.community.personalMessages.filter {
            it.recipientId == emp.id && !it.isRead
        }
        if (unread.isEmpty()) return
        runCatching {
            unread.forEach { repo.markPersonalMessageRead(it.id) }
            loadCommunityData(emp)
        }
    }

    suspend fun deletePersonalDm(dm: PersonalMessage): Boolean {
        val emp = currentEmployee() ?: return false
        return try {
            repo.deletePersonalMessage(emp, dm)
            updateCommunity { comm ->
                comm.copy(
                    personalMessages = comm.personalMessages.filter { it.id != dm.id },
                    feedback = FeedbackMessage("Direct message deleted.", isError = false)
                )
            }
            loadCommunityData(emp)
            true
        } catch (err: Throwable) {
            updateCommunity {
                it.copy(feedback = FeedbackMessage(err.message ?: "Failed to delete DM.", isError = true))
            }
            false
        }
    }

    suspend fun refreshAuditLogs() {
        val emp = currentEmployee() ?: return
        if (!emp.isAdmin) return
        val logs = runCatching { repo.fetchAuditLogs() }.getOrElse { emptyList() }
        updateCommunity { it.copy(auditLogs = logs) }
    }

    suspend fun createSignedAttachmentUrl(path: String): String? =
        repo.createSignedCommunityFileUrl(path, 300)

    private inline fun updateCommunity(transform: (CommunityState) -> CommunityState) {
        stateFlow.update { state -> state.copy(community = transform(state.community)) }
    }
}
