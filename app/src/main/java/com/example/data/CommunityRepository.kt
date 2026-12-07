package com.example.data

import com.example.model.AdminAuditLog
import com.example.model.Announcement
import com.example.model.AnnouncementRead
import com.example.model.BlockedUser
import com.example.model.ChatSettings
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.PersonalMessage
import com.example.util.TimeAndGeo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant

@Serializable
private data class CommunitySignedUrlDto(
    val signedURL: String? = null,
    val signedUrl: String? = null
)

class CommunityRepository(private val client: SupabaseClient) {

    // --- Announcements ---

    suspend fun fetchAnnouncements(isAdmin: Boolean): List<Announcement> {
        val nowIso = TimeAndGeo.nowIso()
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val urlBuilder = "${config.url}/rest/v1/announcements".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
            if (!isAdmin) {
                urlBuilder.addQueryParameter("or", "(scheduled_at.is.null,scheduled_at.lte.$nowIso)")
            }
            urlBuilder.addQueryParameter("order", "is_pinned.desc,created_at.desc")
            urlBuilder.addQueryParameter("limit", "100")
            client.applyAuthHeaders(Request.Builder().url(urlBuilder.build()).get(), config, token).build()
        }
        return client.json.decodeFromString<List<Announcement>>(body)
    }

    suspend fun createAnnouncement(
        author: Employee,
        title: String,
        body: String,
        isPinned: Boolean,
        scheduledAtIso: String? = null,
        attachmentUrl: String? = null,
        attachmentName: String? = null,
        attachmentMime: String? = null
    ): Announcement {
        val payload = buildJsonObject {
            put("title", title.trim())
            put("body", body.trim())
            put("author_id", author.id)
            put("author_name", author.fullName)
            put("is_pinned", isPinned)
            put("scheduled_at", scheduledAtIso?.trim()?.takeIf { it.isNotEmpty() })
            put("attachment_url", attachmentUrl?.trim()?.takeIf { it.isNotEmpty() })
            put("attachment_name", attachmentName?.trim()?.takeIf { it.isNotEmpty() })
            put("attachment_mime", attachmentMime?.trim()?.takeIf { it.isNotEmpty() })
        }.toString()

        val (_, respBody) = client.executeWithAuthRetry { config, token ->
            client.applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/rest/v1/announcements")
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=representation")
            ).build()
        }
        val created = client.json.decodeFromString<List<Announcement>>(respBody).firstOrNull()
            ?: throw SupabaseException("Failed to create announcement.")

        val action = if (!scheduledAtIso.isNullOrBlank()) "SCHEDULE_ANNOUNCEMENT" else "POST_ANNOUNCEMENT"
        val details = if (!scheduledAtIso.isNullOrBlank()) {
            "Scheduled announcement \"${created.title}\" for $scheduledAtIso"
        } else {
            "Posted announcement \"${created.title}\""
        }
        runCatching {
            insertAuditLog(author, action, "announcement", created.id, details)
        }
        return created
    }

    suspend fun setAnnouncementPinned(admin: Employee, announcement: Announcement, pinned: Boolean) {
        val payload = buildJsonObject { put("is_pinned", pinned) }.toString()
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/announcements".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.${announcement.id}")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url)
                    .patch(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
        }
        runCatching {
            insertAuditLog(
                admin,
                if (pinned) "PIN_ANNOUNCEMENT" else "UNPIN_ANNOUNCEMENT",
                "announcement",
                announcement.id,
                "${if (pinned) "Pinned" else "Unpinned"} announcement \"${announcement.title}\""
            )
        }
    }

    suspend fun deleteAnnouncement(admin: Employee, announcement: Announcement) {
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/announcements".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.${announcement.id}")
                .build()
            client.applyAuthHeaders(Request.Builder().url(url).delete(), config, token).build()
        }
        runCatching {
            insertAuditLog(
                admin,
                "DELETE_ANNOUNCEMENT",
                "announcement",
                announcement.id,
                "Deleted announcement \"${announcement.title}\""
            )
        }
    }

    // --- Announcement Reads ---

    suspend fun fetchAnnouncementReads(): List<AnnouncementRead> {
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/announcement_reads".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("order", "read_at.desc")
                .addQueryParameter("limit", "1000")
                .build()
            client.applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return client.json.decodeFromString<List<AnnouncementRead>>(body)
    }

    suspend fun acknowledgeAnnouncement(announcementId: String, employee: Employee) {
        val payload = buildJsonObject {
            put("announcement_id", announcementId)
            put("employee_id", employee.id)
            put("employee_name", employee.fullName)
            put("employee_code", employee.employeeCode)
            put("read_at", TimeAndGeo.nowIso())
        }.toString()
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/announcement_reads".toHttpUrl().newBuilder()
                .addQueryParameter("on_conflict", "announcement_id,employee_id")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url)
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "resolution=merge-duplicates,return=minimal")
            ).build()
        }
    }

    // --- Community Messages ---

    suspend fun fetchCommunityMessages(expiryHours: Int): List<CommunityMessage> {
        val nowMs = System.currentTimeMillis()
        val nowIso = Instant.ofEpochMilli(nowMs).toString()
        val cutoffIso = Instant.ofEpochMilli(nowMs - expiryHours * 3_600_000L).toString()
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/community_messages".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("expires_at", "gt.$nowIso")
                .addQueryParameter("created_at", "gte.$cutoffIso")
                .addQueryParameter("order", "created_at.asc")
                .addQueryParameter("limit", "250")
                .build()
            client.applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return client.json.decodeFromString<List<CommunityMessage>>(body)
    }

    suspend fun cleanupExpiredCommunityMessages(expiryHours: Int) {
        val nowMs = System.currentTimeMillis()
        val nowIso = Instant.ofEpochMilli(nowMs).toString()
        val cutoffIso = Instant.ofEpochMilli(nowMs - expiryHours * 3_600_000L).toString()
        val rpcOk = runCatching {
            client.executeWithAuthRetry { config, token ->
                client.applyAuthHeaders(
                    Request.Builder()
                        .url("${config.url}/rest/v1/rpc/cleanup_expired_community_messages")
                        .post("{}".toRequestBody("application/json".toMediaType())),
                    config,
                    token,
                    mapOf("Content-Type" to "application/json")
                ).build()
            }
            true
        }.getOrDefault(false)

        if (!rpcOk) {
            runCatching {
                client.executeWithAuthRetry { config, token ->
                    val url = "${config.url}/rest/v1/community_messages".toHttpUrl().newBuilder()
                        .addQueryParameter("or", "(expires_at.lte.$nowIso,created_at.lt.$cutoffIso)")
                        .build()
                    client.applyAuthHeaders(Request.Builder().url(url).delete(), config, token).build()
                }
            }
        }
    }

    suspend fun sendCommunityMessage(
        sender: Employee,
        content: String,
        expiryHours: Int,
        attachmentUrl: String? = null,
        attachmentName: String? = null,
        attachmentMime: String? = null
    ) {
        val expiresAt = Instant.ofEpochMilli(System.currentTimeMillis() + expiryHours * 3_600_000L).toString()
        val canAttach = sender.isAdmin && !attachmentUrl.isNullOrBlank()
        val payload = buildJsonObject {
            put("sender_id", sender.id)
            put("sender_name", sender.fullName)
            put("sender_code", sender.employeeCode)
            put("sender_role", sender.role)
            put("content", content.trim())
            put("attachment_url", if (canAttach) attachmentUrl else null)
            put("attachment_name", if (canAttach) (attachmentName ?: "Attachment") else null)
            put("attachment_mime", if (canAttach && !attachmentMime.isNullOrBlank()) attachmentMime else null)
            put("is_pinned", false)
            put("expires_at", expiresAt)
        }.toString()
        client.executeWithAuthRetry { config, token ->
            client.applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/rest/v1/community_messages")
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
        }
    }

    suspend fun setCommunityMessagePinned(admin: Employee, message: CommunityMessage, pinned: Boolean) {
        val payload = buildJsonObject { put("is_pinned", pinned) }.toString()
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/community_messages".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.${message.id}")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url)
                    .patch(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
        }
        val snippet = message.content.take(40).ifBlank { message.attachmentName ?: "message" }
        runCatching {
            insertAuditLog(
                admin,
                if (pinned) "PIN_MESSAGE" else "UNPIN_MESSAGE",
                "community_message",
                message.id,
                "${if (pinned) "Pinned" else "Unpinned"} message from ${message.senderName}: \"$snippet\""
            )
        }
    }

    suspend fun deleteCommunityMessage(actor: Employee, message: CommunityMessage) {
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/community_messages".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.${message.id}")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url).delete(),
                config,
                token,
                mapOf("Prefer" to "return=representation")
            ).build()
        }
        val deleted = runCatching { client.json.decodeFromString<List<CommunityMessage>>(body) }.getOrDefault(emptyList())
        if (deleted.isEmpty()) {
            throw IllegalStateException("Message could not be deleted (permission denied or already removed).")
        }
        if (actor.isAdmin) {
            val snippet = message.content.take(50).ifBlank { message.attachmentName ?: "attachment" }
            runCatching {
                insertAuditLog(
                    actor,
                    "DELETE_MESSAGE",
                    "community_message",
                    message.id,
                    "Deleted message by ${message.senderName} (${message.senderCode}): \"$snippet\""
                )
            }
        }
    }

    // --- Personal Direct Messages ---

    suspend fun fetchPersonalMessages(employeeId: String, isAdmin: Boolean): List<PersonalMessage> {
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val urlBuilder = "${config.url}/rest/v1/personal_messages".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
            if (!isAdmin) {
                urlBuilder.addQueryParameter("recipient_id", "eq.$employeeId")
            }
            urlBuilder.addQueryParameter("order", "created_at.desc")
            urlBuilder.addQueryParameter("limit", "150")
            client.applyAuthHeaders(Request.Builder().url(urlBuilder.build()).get(), config, token).build()
        }
        return client.json.decodeFromString<List<PersonalMessage>>(body)
    }

    suspend fun sendPersonalMessage(
        sender: Employee,
        recipient: Employee,
        content: String,
        attachmentUrl: String? = null,
        attachmentName: String? = null,
        attachmentMime: String? = null
    ) {
        val payload = buildJsonObject {
            put("sender_id", sender.id)
            put("sender_name", sender.fullName)
            put("recipient_id", recipient.id)
            put("recipient_name", recipient.fullName)
            put("content", content.trim())
            put("attachment_url", attachmentUrl?.trim()?.takeIf { it.isNotEmpty() })
            put("attachment_name", attachmentName?.trim()?.takeIf { it.isNotEmpty() })
            put("attachment_mime", attachmentMime?.trim()?.takeIf { it.isNotEmpty() })
            put("is_read", false)
        }.toString()
        client.executeWithAuthRetry { config, token ->
            client.applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/rest/v1/personal_messages")
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
        }
        runCatching {
            insertAuditLog(
                sender,
                "SEND_DM",
                "employee",
                recipient.id,
                "Sent personal DM to ${recipient.fullName} (${recipient.employeeCode})"
            )
        }
    }

    suspend fun markPersonalMessageRead(messageId: String) {
        val payload = buildJsonObject {
            put("is_read", true)
            put("read_at", TimeAndGeo.nowIso())
        }.toString()
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/personal_messages".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.$messageId")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url)
                    .patch(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
        }
    }

    suspend fun deletePersonalMessage(actor: Employee, dm: PersonalMessage) {
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/personal_messages".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.${dm.id}")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url).delete(),
                config,
                token,
                mapOf("Prefer" to "return=representation")
            ).build()
        }
        val deleted = runCatching { client.json.decodeFromString<List<PersonalMessage>>(body) }.getOrDefault(emptyList())
        if (deleted.isEmpty()) {
            throw IllegalStateException("Direct message could not be deleted (permission denied or already removed).")
        }
        if (actor.isAdmin) {
            val snippet = dm.content.take(50).ifBlank { dm.attachmentName ?: "attachment" }
            runCatching {
                insertAuditLog(
                    actor,
                    "DELETE_DM",
                    "personal_message",
                    dm.id,
                    "Deleted DM (${dm.senderName} -> ${dm.recipientName}): \"$snippet\""
                )
            }
        }
    }

    // --- Blocked Users ---

    suspend fun fetchBlockedUsers(): List<BlockedUser> {
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/blocked_users".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("order", "blocked_at.desc")
                .build()
            client.applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return client.json.decodeFromString<List<BlockedUser>>(body)
    }

    suspend fun blockUser(admin: Employee, targetEmployee: Employee, reason: String?) {
        val cleanReason = reason?.trim()?.takeIf { it.isNotEmpty() }
        val payload = buildJsonObject {
            put("employee_id", targetEmployee.id)
            put("employee_name", targetEmployee.fullName)
            put("blocked_by_id", admin.id)
            put("blocked_by_name", admin.fullName)
            put("reason", cleanReason)
            put("blocked_at", TimeAndGeo.nowIso())
        }.toString()
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/blocked_users".toHttpUrl().newBuilder()
                .addQueryParameter("on_conflict", "employee_id")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url)
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "resolution=merge-duplicates,return=minimal")
            ).build()
        }
        runCatching {
            insertAuditLog(
                admin,
                "BLOCK_USER",
                "employee",
                targetEmployee.id,
                "Blocked ${targetEmployee.fullName} (${targetEmployee.employeeCode}) from chat${if (cleanReason != null) ": $cleanReason" else ""}"
            )
        }
    }

    suspend fun unblockUser(admin: Employee, targetEmployeeId: String, targetEmployeeName: String) {
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/blocked_users".toHttpUrl().newBuilder()
                .addQueryParameter("employee_id", "eq.$targetEmployeeId")
                .build()
            client.applyAuthHeaders(Request.Builder().url(url).delete(), config, token).build()
        }
        runCatching {
            insertAuditLog(
                admin,
                "UNBLOCK_USER",
                "employee",
                targetEmployeeId,
                "Unblocked $targetEmployeeName in community chat"
            )
        }
    }

    // --- Chat Settings ---

    suspend fun fetchChatSettings(): ChatSettings {
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/chat_settings".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("id", "eq.1")
                .addQueryParameter("limit", "1")
                .build()
            client.applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return client.json.decodeFromString<List<ChatSettings>>(body).firstOrNull()
            ?: ChatSettings(id = 1, expiryHours = 24)
    }

    suspend fun updateChatExpiryHours(admin: Employee, expiryHours: Int) {
        val clamped = if (expiryHours == 12) 12 else 24
        val payload = buildJsonObject {
            put("id", 1)
            put("expiry_hours", clamped)
            put("updated_by_id", admin.id)
            put("updated_by_name", admin.fullName)
            put("updated_at", TimeAndGeo.nowIso())
        }.toString()
        client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/chat_settings".toHttpUrl().newBuilder()
                .addQueryParameter("on_conflict", "id")
                .build()
            client.applyAuthHeaders(
                Request.Builder().url(url)
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "resolution=merge-duplicates,return=minimal")
            ).build()
        }
        runCatching {
            insertAuditLog(
                admin,
                "EXPIRY_CHANGE",
                "chat_settings",
                "1",
                "Switched community message auto-expiry timer to ${clamped}h"
            )
        }
        cleanupExpiredCommunityMessages(clamped)
    }

    // --- Admin Audit Logs ---

    suspend fun fetchAuditLogs(): List<AdminAuditLog> {
        val (_, body) = client.executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/admin_audit_logs".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("order", "created_at.desc")
                .addQueryParameter("limit", "150")
                .build()
            client.applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return client.json.decodeFromString<List<AdminAuditLog>>(body)
    }

    suspend fun insertAuditLog(
        admin: Employee,
        action: String,
        targetType: String? = null,
        targetId: String? = null,
        details: String
    ) {
        val payload = buildJsonObject {
            put("admin_id", admin.id)
            put("admin_name", admin.fullName)
            put("action", action)
            put("target_type", targetType?.trim()?.takeIf { it.isNotEmpty() })
            put("target_id", targetId?.trim()?.takeIf { it.isNotEmpty() })
            put("details", details)
        }.toString()
        client.executeWithAuthRetry { config, token ->
            client.applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/rest/v1/admin_audit_logs")
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
        }
    }

    // --- Storage (community-files) ---

    suspend fun uploadCommunityAttachment(
        folder: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String
    ): String {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val filePath = "$folder/${System.currentTimeMillis()}_$safeName"
        val encoded = client.encodeStoragePath(filePath)
        val mediaType = (mimeType.ifBlank { "application/octet-stream" }).toMediaType()
        client.executeWithAuthRetry { config, token ->
            client.applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/storage/v1/object/community-files/$encoded")
                    .post(bytes.toRequestBody(mediaType)),
                config,
                token,
                mapOf("Content-Type" to mimeType.ifBlank { "application/octet-stream" }, "x-upsert" to "false")
            ).build()
        }
        return filePath
    }

    suspend fun createSignedCommunityFileUrl(filePath: String, expiresInSeconds: Int = 300): String? {
        val config = client.getConfig()
        val encoded = client.encodeStoragePath(filePath)
        val payload = buildJsonObject { put("expiresIn", expiresInSeconds) }.toString()
        val bodyText = runCatching {
            client.executeWithAuthRetry { cfg, token ->
                client.applyAuthHeaders(
                    Request.Builder()
                        .url("${cfg.url}/storage/v1/object/sign/community-files/$encoded")
                        .post(payload.toRequestBody("application/json".toMediaType())),
                    cfg,
                    token,
                    mapOf("Content-Type" to "application/json")
                ).build()
            }.second
        }.getOrNull() ?: return null

        return runCatching {
            val dto = client.json.decodeFromString<CommunitySignedUrlDto>(bodyText)
            val signedPath = dto.signedURL ?: dto.signedUrl ?: return@runCatching null
            if (signedPath.startsWith("http")) return@runCatching signedPath
            val normalized = if (signedPath.startsWith("/")) signedPath else "/$signedPath"
            if (normalized.startsWith("/storage/v1")) "${config.url}$normalized"
            else "${config.url}/storage/v1$normalized"
        }.getOrNull()
    }
}
