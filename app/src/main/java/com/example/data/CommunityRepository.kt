package com.example.data

import com.example.model.AdminAuditLog
import com.example.model.Announcement
import com.example.model.AnnouncementRead
import com.example.model.BlockedUser
import com.example.model.ChatSettings
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.PersonalMessage
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit

class CommunityRepository(private val supabase: SupabaseClient) {

    // --- Announcements ---

    suspend fun fetchAnnouncements(isAdmin: Boolean): List<Announcement> {
        val nowIso = Instant.now().toString()
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.get("${config.url}/rest/v1/announcements") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("select", "*")
                if (!isAdmin) {
                    parameter("or", "(scheduled_at.is.null,scheduled_at.lte.$nowIso)")
                }
                parameter("order", "is_pinned.desc,created_at.desc")
                parameter("limit", "100")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        return supabase.json.decodeFromString(resp.bodyAsText())
    }

    suspend fun createAnnouncement(
        author: Employee,
        title: String,
        body: String,
        isPinned: Boolean,
        scheduledAtIso: String?,
        attachmentUrl: String?,
        attachmentName: String?,
        attachmentMime: String?
    ): Announcement {
        val payload = buildJsonObject {
            put("title", title.trim())
            put("body", body.trim())
            put("author_id", author.id)
            put("author_name", author.fullName)
            put("is_pinned", isPinned)
            if (scheduledAtIso.isNullOrBlank()) put("scheduled_at", JsonNull) else put("scheduled_at", scheduledAtIso)
            if (attachmentUrl.isNullOrBlank()) put("attachment_url", JsonNull) else put("attachment_url", attachmentUrl)
            if (attachmentName.isNullOrBlank()) put("attachment_name", JsonNull) else put("attachment_name", attachmentName)
            if (attachmentMime.isNullOrBlank()) put("attachment_mime", JsonNull) else put("attachment_mime", attachmentMime)
        }
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.post("${config.url}/rest/v1/announcements") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "return=representation")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        val createdList: List<Announcement> = supabase.json.decodeFromString(resp.bodyAsText())
        val created = createdList.firstOrNull()
            ?: throw SupabaseException("Failed to create announcement.")

        val action = if (scheduledAtIso.isNullOrBlank()) "POST_ANNOUNCEMENT" else "SCHEDULE_ANNOUNCEMENT"
        val details = if (scheduledAtIso.isNullOrBlank()) {
            "Posted announcement \"${created.title}\""
        } else {
            "Scheduled announcement \"${created.title}\" for $scheduledAtIso"
        }
        runCatching {
            insertAuditLog(author, action, "announcement", created.id, details)
        }
        return created
    }

    suspend fun setAnnouncementPinned(admin: Employee, announcement: Announcement, pinned: Boolean) {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.patch("${config.url}/rest/v1/announcements") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                parameter("id", "eq.${announcement.id}")
                setBody(buildJsonObject { put("is_pinned", pinned) })
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        runCatching {
            insertAuditLog(
                admin = admin,
                action = if (pinned) "PIN_ANNOUNCEMENT" else "UNPIN_ANNOUNCEMENT",
                targetType = "announcement",
                targetId = announcement.id,
                details = "${if (pinned) "Pinned" else "Unpinned"} announcement \"${announcement.title}\""
            )
        }
    }

    suspend fun deleteAnnouncement(admin: Employee, announcement: Announcement) {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.delete("${config.url}/rest/v1/announcements") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("id", "eq.${announcement.id}")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        runCatching {
            insertAuditLog(
                admin = admin,
                action = "DELETE_ANNOUNCEMENT",
                targetType = "announcement",
                targetId = announcement.id,
                details = "Deleted announcement \"${announcement.title}\""
            )
        }
    }

    // --- Announcement Reads ---

    suspend fun fetchAnnouncementReads(): List<AnnouncementRead> {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.get("${config.url}/rest/v1/announcement_reads") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("select", "*")
                parameter("order", "read_at.desc")
                parameter("limit", "1000")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        return supabase.json.decodeFromString(resp.bodyAsText())
    }

    suspend fun acknowledgeAnnouncement(announcementId: String, employee: Employee) {
        val payload = buildJsonObject {
            put("announcement_id", announcementId)
            put("employee_id", employee.id)
            put("employee_name", employee.fullName)
            put("employee_code", employee.employeeCode)
            put("read_at", Instant.now().toString())
        }
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.post("${config.url}/rest/v1/announcement_reads") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                parameter("on_conflict", "announcement_id,employee_id")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
    }

    // --- Community Messages ---

    suspend fun fetchCommunityMessages(expiryHours: Int): List<CommunityMessage> {
        val now = Instant.now()
        val nowIso = now.toString()
        val cutoffIso = now.minus(expiryHours.toLong(), ChronoUnit.HOURS).toString()

        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.get("${config.url}/rest/v1/community_messages") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("select", "*")
                parameter("expires_at", "gt.$nowIso")
                parameter("created_at", "gte.$cutoffIso")
                parameter("order", "created_at.asc")
                parameter("limit", "250")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        return supabase.json.decodeFromString(resp.bodyAsText())
    }

    suspend fun cleanupExpiredCommunityMessages(expiryHours: Int) {
        val now = Instant.now()
        val nowIso = now.toString()
        val cutoffIso = now.minus(expiryHours.toLong(), ChronoUnit.HOURS).toString()

        // Try RPC cleanup first (SECURITY DEFINER), then direct filter delete fallback for admins
        val rpcResp = runCatching {
            supabase.executeWithAuthRetry { config, token ->
                supabase.httpClient.post("${config.url}/rest/v1/rpc/cleanup_expired_community_messages") {
                    with(supabase) { applySupabaseHeaders(config, token) }
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject {})
                }
            }
        }.getOrNull()

        if (rpcResp == null || !rpcResp.status.isSuccess()) {
            runCatching {
                supabase.executeWithAuthRetry { config, token ->
                    supabase.httpClient.delete("${config.url}/rest/v1/community_messages") {
                        with(supabase) { applySupabaseHeaders(config, token) }
                        parameter("or", "(expires_at.lte.$nowIso,created_at.lt.$cutoffIso)")
                    }
                }
            }
        }
    }

    suspend fun sendCommunityMessage(
        sender: Employee,
        content: String,
        expiryHours: Int,
        attachmentUrl: String?,
        attachmentName: String?,
        attachmentMime: String?
    ) {
        val now = Instant.now()
        val expiresAt = now.plus(expiryHours.toLong(), ChronoUnit.HOURS).toString()
        val payload = buildJsonObject {
            put("sender_id", sender.id)
            put("sender_name", sender.fullName)
            put("sender_code", sender.employeeCode)
            put("sender_role", sender.role)
            put("content", content.trim())
            if (sender.isAdmin && !attachmentUrl.isNullOrBlank()) {
                put("attachment_url", attachmentUrl)
                put("attachment_name", attachmentName ?: "Attachment")
                if (!attachmentMime.isNullOrBlank()) put("attachment_mime", attachmentMime) else put("attachment_mime", JsonNull)
            } else {
                put("attachment_url", JsonNull)
                put("attachment_name", JsonNull)
                put("attachment_mime", JsonNull)
            }
            put("is_pinned", false)
            put("expires_at", expiresAt)
        }
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.post("${config.url}/rest/v1/community_messages") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
    }

    suspend fun setCommunityMessagePinned(admin: Employee, message: CommunityMessage, pinned: Boolean) {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.patch("${config.url}/rest/v1/community_messages") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                parameter("id", "eq.${message.id}")
                setBody(buildJsonObject { put("is_pinned", pinned) })
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        val snippet = message.content.take(40).ifBlank { message.attachmentName ?: "message" }
        runCatching {
            insertAuditLog(
                admin = admin,
                action = if (pinned) "PIN_MESSAGE" else "UNPIN_MESSAGE",
                targetType = "community_message",
                targetId = message.id,
                details = "${if (pinned) "Pinned" else "Unpinned"} message from ${message.senderName}: \"$snippet\""
            )
        }
    }

    suspend fun deleteCommunityMessage(admin: Employee, message: CommunityMessage) {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.delete("${config.url}/rest/v1/community_messages") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("id", "eq.${message.id}")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        val snippet = message.content.take(50).ifBlank { message.attachmentName ?: "attachment" }
        runCatching {
            insertAuditLog(
                admin = admin,
                action = "DELETE_MESSAGE",
                targetType = "community_message",
                targetId = message.id,
                details = "Deleted message by ${message.senderName} (${message.senderCode}): \"$snippet\""
            )
        }
    }

    // --- Personal Direct Messages ---

    suspend fun fetchPersonalMessages(employeeId: String, isAdmin: Boolean): List<PersonalMessage> {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.get("${config.url}/rest/v1/personal_messages") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("select", "*")
                if (!isAdmin) {
                    parameter("recipient_id", "eq.$employeeId")
                }
                parameter("order", "created_at.desc")
                parameter("limit", "150")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        return supabase.json.decodeFromString(resp.bodyAsText())
    }

    suspend fun sendPersonalMessage(
        sender: Employee,
        recipient: Employee,
        content: String,
        attachmentUrl: String?,
        attachmentName: String?,
        attachmentMime: String?
    ) {
        val payload = buildJsonObject {
            put("sender_id", sender.id)
            put("sender_name", sender.fullName)
            put("recipient_id", recipient.id)
            put("recipient_name", recipient.fullName)
            put("content", content.trim())
            if (attachmentUrl.isNullOrBlank()) put("attachment_url", JsonNull) else put("attachment_url", attachmentUrl)
            if (attachmentName.isNullOrBlank()) put("attachment_name", JsonNull) else put("attachment_name", attachmentName)
            if (attachmentMime.isNullOrBlank()) put("attachment_mime", JsonNull) else put("attachment_mime", attachmentMime)
            put("is_read", false)
        }
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.post("${config.url}/rest/v1/personal_messages") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        runCatching {
            insertAuditLog(
                admin = sender,
                action = "SEND_DM",
                targetType = "employee",
                targetId = recipient.id,
                details = "Sent personal DM to ${recipient.fullName} (${recipient.employeeCode})"
            )
        }
    }

    suspend fun markPersonalMessageRead(messageId: String) {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.patch("${config.url}/rest/v1/personal_messages") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                parameter("id", "eq.$messageId")
                setBody(
                    buildJsonObject {
                        put("is_read", true)
                        put("read_at", Instant.now().toString())
                    }
                )
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
    }

    // --- Blocked Users ---

    suspend fun fetchBlockedUsers(): List<BlockedUser> {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.get("${config.url}/rest/v1/blocked_users") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("select", "*")
                parameter("order", "blocked_at.desc")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        return supabase.json.decodeFromString(resp.bodyAsText())
    }

    suspend fun blockUser(admin: Employee, targetEmployee: Employee, reason: String?) {
        val cleanReason = reason?.trim()?.ifBlank { null }
        val payload = buildJsonObject {
            put("employee_id", targetEmployee.id)
            put("employee_name", targetEmployee.fullName)
            put("blocked_by_id", admin.id)
            put("blocked_by_name", admin.fullName)
            if (cleanReason == null) put("reason", JsonNull) else put("reason", cleanReason)
            put("blocked_at", Instant.now().toString())
        }
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.post("${config.url}/rest/v1/blocked_users") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                parameter("on_conflict", "employee_id")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        runCatching {
            insertAuditLog(
                admin = admin,
                action = "BLOCK_USER",
                targetType = "employee",
                targetId = targetEmployee.id,
                details = "Blocked ${targetEmployee.fullName} (${targetEmployee.employeeCode}) from chat${cleanReason?.let { ": $it" } ?: ""}"
            )
        }
    }

    suspend fun unblockUser(admin: Employee, targetEmployeeId: String, targetEmployeeName: String) {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.delete("${config.url}/rest/v1/blocked_users") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("employee_id", "eq.$targetEmployeeId")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        runCatching {
            insertAuditLog(
                admin = admin,
                action = "UNBLOCK_USER",
                targetType = "employee",
                targetId = targetEmployeeId,
                details = "Unblocked $targetEmployeeName in community chat"
            )
        }
    }

    // --- Chat Settings (12h / 24h Auto-Expiry) ---

    suspend fun fetchChatSettings(): ChatSettings {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.get("${config.url}/rest/v1/chat_settings") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("select", "*")
                parameter("id", "eq.1")
                parameter("limit", "1")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        val list: List<ChatSettings> = supabase.json.decodeFromString(resp.bodyAsText())
        return list.firstOrNull() ?: ChatSettings(id = 1, expiryHours = 24)
    }

    suspend fun updateChatExpiryHours(admin: Employee, expiryHours: Int) {
        val clamped = if (expiryHours == 12) 12 else 24
        val payload = buildJsonObject {
            put("id", 1)
            put("expiry_hours", clamped)
            put("updated_by_id", admin.id)
            put("updated_by_name", admin.fullName)
            put("updated_at", Instant.now().toString())
        }
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.post("${config.url}/rest/v1/chat_settings") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                parameter("on_conflict", "id")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        runCatching {
            insertAuditLog(
                admin = admin,
                action = "EXPIRY_CHANGE",
                targetType = "chat_settings",
                targetId = "1",
                details = "Switched community message auto-expiry timer to ${clamped}h"
            )
        }
        cleanupExpiredCommunityMessages(clamped)
    }

    // --- Admin Audit Logs ---

    suspend fun fetchAuditLogs(): List<AdminAuditLog> {
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.get("${config.url}/rest/v1/admin_audit_logs") {
                with(supabase) { applySupabaseHeaders(config, token) }
                parameter("select", "*")
                parameter("order", "created_at.desc")
                parameter("limit", "150")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
        return supabase.json.decodeFromString(resp.bodyAsText())
    }

    suspend fun insertAuditLog(
        admin: Employee,
        action: String,
        targetType: String?,
        targetId: String?,
        details: String
    ) {
        val payload = buildJsonObject {
            put("admin_id", admin.id)
            put("admin_name", admin.fullName)
            put("action", action)
            if (targetType.isNullOrBlank()) put("target_type", JsonNull) else put("target_type", targetType)
            if (targetId.isNullOrBlank()) put("target_id", JsonNull) else put("target_id", targetId)
            put("details", details)
        }
        val resp = supabase.executeWithAuthRetry { config, token ->
            supabase.httpClient.post("${config.url}/rest/v1/admin_audit_logs") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(supabase.parseError(resp), resp.status.value)
        }
    }

    // --- Storage (community-files bucket) ---

    suspend fun uploadCommunityAttachment(
        folder: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String
    ): String {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val filePath = "$folder/${System.currentTimeMillis()}_$safeName"
        val parsedContentType = runCatching { ContentType.parse(mimeType) }
            .getOrDefault(ContentType.Application.OctetStream)

        val resp = supabase.executeWithAuthRetry { config, token ->
            val encodedPath = filePath.split("/").joinToString("/") {
                URLEncoder.encode(it, "UTF-8").replace("+", "%20")
            }
            supabase.httpClient.post("${config.url}/storage/v1/object/community-files/$encodedPath") {
                with(supabase) { applySupabaseHeaders(config, token) }
                contentType(parsedContentType)
                header("x-upsert", "false")
                setBody(bytes)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException("Attachment upload failed: ${supabase.parseError(resp)}", resp.status.value)
        }
        return filePath
    }

    suspend fun createSignedCommunityFileUrl(filePath: String, expiresInSeconds: Int = 300): String? {
        val config = supabase.getConfig()
        val encodedPath = filePath.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val resp = supabase.executeWithAuthRetry { cfg, token ->
            supabase.httpClient.post("${cfg.url}/storage/v1/object/sign/community-files/$encodedPath") {
                with(supabase) { applySupabaseHeaders(cfg, token) }
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("expiresIn", expiresInSeconds) })
            }
        }
        if (!resp.status.isSuccess()) return null
        val obj = runCatching { supabase.json.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull() ?: return null
        val signedPath = obj["signedURL"]?.jsonPrimitive?.content
            ?: obj["signedUrl"]?.jsonPrimitive?.content
            ?: return null
        return if (signedPath.startsWith("http")) {
            signedPath
        } else {
            val normalized = if (signedPath.startsWith("/")) signedPath else "/$signedPath"
            if (normalized.startsWith("/storage/v1")) {
                "${config.url}$normalized"
            } else {
                "${config.url}/storage/v1$normalized"
            }
        }
    }
}
