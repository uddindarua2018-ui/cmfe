package com.example.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Announcement(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    @SerialName("author_id") val authorId: String = "",
    @SerialName("author_name") val authorName: String = "",
    @SerialName("attachment_url") val attachmentUrl: String? = null,
    @SerialName("attachment_name") val attachmentName: String? = null,
    @SerialName("attachment_mime") val attachmentMime: String? = null,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("scheduled_at") val scheduledAt: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class AnnouncementRead(
    val id: String? = null,
    @SerialName("announcement_id") val announcementId: String = "",
    @SerialName("employee_id") val employeeId: String = "",
    @SerialName("employee_name") val employeeName: String = "",
    @SerialName("employee_code") val employeeCode: String = "",
    @SerialName("read_at") val readAt: String = ""
)

@Serializable
data class CommunityMessage(
    val id: String = "",
    @SerialName("sender_id") val senderId: String = "",
    @SerialName("sender_name") val senderName: String = "",
    @SerialName("sender_code") val senderCode: String = "",
    @SerialName("sender_role") val senderRole: String = "employee",
    val content: String = "",
    @SerialName("attachment_url") val attachmentUrl: String? = null,
    @SerialName("attachment_name") val attachmentName: String? = null,
    @SerialName("attachment_mime") val attachmentMime: String? = null,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("expires_at") val expiresAt: String = ""
)

@Serializable
data class PersonalMessage(
    val id: String = "",
    @SerialName("sender_id") val senderId: String = "",
    @SerialName("sender_name") val senderName: String = "",
    @SerialName("recipient_id") val recipientId: String = "",
    @SerialName("recipient_name") val recipientName: String = "",
    val content: String = "",
    @SerialName("attachment_url") val attachmentUrl: String? = null,
    @SerialName("attachment_name") val attachmentName: String? = null,
    @SerialName("attachment_mime") val attachmentMime: String? = null,
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class BlockedUser(
    @SerialName("employee_id") val employeeId: String = "",
    @SerialName("employee_name") val employeeName: String = "",
    @SerialName("blocked_by_id") val blockedById: String = "",
    @SerialName("blocked_by_name") val blockedByName: String = "",
    val reason: String? = null,
    @SerialName("blocked_at") val blockedAt: String = ""
)

@Serializable
data class ChatSettings(
    val id: Int = 1,
    @SerialName("expiry_hours") val expiryHours: Int = 24,
    @SerialName("updated_by_id") val updatedById: String? = null,
    @SerialName("updated_by_name") val updatedByName: String? = null,
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class AdminAuditLog(
    val id: String? = null,
    @SerialName("admin_id") val adminId: String = "",
    @SerialName("admin_name") val adminName: String = "",
    val action: String = "",
    @SerialName("target_type") val targetType: String? = null,
    @SerialName("target_id") val targetId: String? = null,
    val details: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

data class PendingAttachment(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val sizeBytes: Long
)

enum class CommunityFeedFilter(val label: String) {
    UNIFIED("Unified Feed"),
    ANNOUNCEMENTS("Announcements"),
    PERSONAL_DMS("Personal DMs")
}

sealed interface UnifiedFeedEntry {
    val entryKey: String
    val sortKeyMillis: Long

    data class AnnouncementItem(
        override val entryKey: String,
        override val sortKeyMillis: Long,
        val announcement: Announcement
    ) : UnifiedFeedEntry

    data class MessageItem(
        override val entryKey: String,
        override val sortKeyMillis: Long,
        val message: CommunityMessage
    ) : UnifiedFeedEntry
}
