package com.example.viewmodel

import com.example.model.AdminAuditLog
import com.example.model.Announcement
import com.example.model.AnnouncementRead
import com.example.model.AppTab
import com.example.model.AttendanceRecord
import com.example.model.BlockedUser
import com.example.model.ChatSettings
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.MonthlyLeaveCalendarRow
import com.example.model.MonthlyReportRow
import com.example.model.PersonalMessage
import com.example.model.RealtimeActivityEvent
import com.example.model.RealtimeStatus
import com.example.model.SalaryProfile
import com.example.model.ShortfallAdjustment
import com.example.model.SupabaseConfigState
import com.example.model.WorkLocation
import com.example.util.TimeAndGeo

data class MonthlySummaryState(
    val monthKey: String = TimeAndGeo.getCurrentMonthIST(),
    val loading: Boolean = false,
    val errorMsg: String? = null,
    val attendance: String = "--",
    val leave: String = "--",
    val absent: String = "--",
    val balance: Double = 0.0,
    val payout: String = "--",
    val detail: String = "Select a month to view your summary.",
    val baseSalary: Double = 0.0,
    val allowances: Double = 0.0,
    val pfDeduction: Double = 0.0,
    val gratuityDeduction: Double = 0.0,
    val otherDeductions: Double = 0.0,
    val totalDeductions: Double = 0.0,
    val adjustedPayable: Double? = null
)

data class PayrollState(
    val monthKey: String = TimeAndGeo.getCurrentMonthIST(),
    val startDay: Int = 1,
    val endDay: Int = 31,
    val rows: List<MonthlyReportRow> = emptyList(),
    val loading: Boolean = false,
    val feedback: FeedbackMessage? = null
)

data class CommunityState(
    val announcements: List<Announcement> = emptyList(),
    val announcementReads: List<AnnouncementRead> = emptyList(),
    val communityMessages: List<CommunityMessage> = emptyList(),
    val personalMessages: List<PersonalMessage> = emptyList(),
    val blockedUsers: List<BlockedUser> = emptyList(),
    val chatSettings: ChatSettings = ChatSettings(id = 1, expiryHours = 24),
    val auditLogs: List<AdminAuditLog> = emptyList(),
    val lastCommunitySeenAt: String? = null,
    val loading: Boolean = false,
    val sending: Boolean = false,
    val schemaMissing: Boolean = false,
    val feedback: FeedbackMessage? = null,
    val dismissedPopupIds: Set<String> = emptySet()
) {
    fun getPublishedAnnouncements(nowMs: Long = System.currentTimeMillis()): List<Announcement> =
        announcements.filter { ann ->
            val schedMs = TimeAndGeo.parseEpochMillis(ann.scheduledAt)
            schedMs == null || schedMs <= nowMs
        }

    fun getScheduledAnnouncements(nowMs: Long = System.currentTimeMillis()): List<Announcement> =
        announcements.filter { ann ->
            val schedMs = TimeAndGeo.parseEpochMillis(ann.scheduledAt)
            schedMs != null && schedMs > nowMs
        }

    fun getActiveMessages(nowMs: Long = System.currentTimeMillis()): List<CommunityMessage> {
        val windowMs = (chatSettings.expiryHours.takeIf { it > 0 } ?: 24) * 3_600_000L
        val cutoffMs = nowMs - windowMs
        return communityMessages.filter { msg ->
            val expMs = TimeAndGeo.parseEpochMillis(msg.expiresAt) ?: Long.MAX_VALUE
            val createdMs = TimeAndGeo.parseEpochMillis(msg.createdAt) ?: nowMs
            expMs > nowMs && createdMs >= cutoffMs
        }
    }

    fun getAcknowledgedIds(employeeId: String): Set<String> =
        announcementReads.filter { it.employeeId == employeeId }.map { it.announcementId }.toSet()

    fun getUnacknowledgedAnnouncements(
        employeeId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<Announcement> {
        val acked = getAcknowledgedIds(employeeId)
        return getPublishedAnnouncements(nowMs).filter { it.id !in acked }
    }

    fun getStickyAnnouncement(nowMs: Long = System.currentTimeMillis()): Announcement? {
        val published = getPublishedAnnouncements(nowMs)
        return published.firstOrNull { it.isPinned } ?: published.firstOrNull()
    }

    fun getPinnedMessages(nowMs: Long = System.currentTimeMillis()): List<CommunityMessage> =
        getActiveMessages(nowMs).filter { it.isPinned }

    fun isUserBlocked(employeeId: String): Boolean =
        blockedUsers.any { it.employeeId == employeeId }

    fun getUnreadDmsCount(employeeId: String): Int =
        personalMessages.count { it.recipientId == employeeId && !it.isRead }

    fun getUnreadMessagesCount(employeeId: String, nowMs: Long = System.currentTimeMillis()): Int {
        val seenMs = TimeAndGeo.parseEpochMillis(lastCommunitySeenAt) ?: 0L
        return getActiveMessages(nowMs).count { msg ->
            val createdMs = TimeAndGeo.parseEpochMillis(msg.createdAt) ?: 0L
            msg.senderId != employeeId && createdMs > seenMs
        }
    }

    fun getTotalUnreadCount(employeeId: String, nowMs: Long = System.currentTimeMillis()): Int =
        getUnacknowledgedAnnouncements(employeeId, nowMs).size +
            getUnreadDmsCount(employeeId) +
            getUnreadMessagesCount(employeeId, nowMs)
}

data class AppUiState(
    val authChecked: Boolean = false,
    val currentEmployee: Employee? = null,
    val authError: String? = null,
    val loginLoading: Boolean = false,
    val rememberedEmail: String = "",
    val rememberedPassword: String = "",
    val supabaseConfig: SupabaseConfigState = SupabaseConfigState("", "", false),
    val activeTab: AppTab = AppTab.PUNCH,
    val leaveBalance: Double = 0.0,
    val recentHistory: List<AttendanceRecord> = emptyList(),
    val activeLocations: List<WorkLocation> = emptyList(),
    val allEmployees: List<Employee> = emptyList(),
    val monitorDate: String = TimeAndGeo.getTodayISO(),
    val monitorAttendance: List<AttendanceRecord> = emptyList(),
    val monitorLoading: Boolean = false,
    val realtimeStatus: RealtimeStatus = RealtimeStatus.OFFLINE,
    val lastSyncedAt: String? = null,
    val activityEvents: List<RealtimeActivityEvent> = emptyList(),
    val summary: MonthlySummaryState = MonthlySummaryState(),
    val payroll: PayrollState = PayrollState(),
    val allLocations: List<WorkLocation> = emptyList(),
    val calendarRows: List<MonthlyLeaveCalendarRow> = emptyList(),
    val shortfallRows: List<MonthlyReportRow> = emptyList(),
    val shortfallLoading: Boolean = false,
    val shortfallMonthKey: String = TimeAndGeo.getCurrentMonthIST(),
    val shortfallAdjustments: Map<String, ShortfallAdjustment> = emptyMap(),
    val salaryProfiles: Map<String, SalaryProfile> = emptyMap(),
    val community: CommunityState = CommunityState(),
    val christmasThemeEnabled: Boolean = true
)
