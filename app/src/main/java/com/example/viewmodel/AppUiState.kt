package com.example.viewmodel

import com.example.model.AdminAuditLog
import com.example.model.Announcement
import com.example.model.AnnouncementRead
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

enum class NavTab(val label: String, val adminOnly: Boolean = false) {
    LIVE_MONITOR("Monitor", adminOnly = true),
    PUNCH_CLOCK("Punch", adminOnly = false),
    COMMUNITY("Community", adminOnly = false),
    MY_SUMMARY("Summary", adminOnly = false),
    PAYROLL("Payroll", adminOnly = true),
    ADMIN_CONTROLS("Admin", adminOnly = true)
}

enum class HistoryFilterMode(val label: String) {
    LAST_10("Last 10 Days"),
    MONTH("Month"),
    YEAR("Year"),
    RANGE("Date Range")
}

enum class MonitorFilter(val label: String) {
    ALL("All"),
    ON_SHIFT("On Shift"),
    COMPLETED("Completed"),
    NOT_MARKED("Not Marked"),
    LEAVE_ABSENT("Leave/Abs")
}

data class MonthlySummaryUiState(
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

data class PayrollUiState(
    val monthKey: String = TimeAndGeo.getCurrentMonthIST(),
    val startDay: Int = 1,
    val endDay: Int = 31,
    val rows: List<MonthlyReportRow> = emptyList(),
    val loading: Boolean = false,
    val feedback: FeedbackMessage? = null
)

data class CommunityUiState(
    val announcements: List<Announcement> = emptyList(),
    val announcementReads: List<AnnouncementRead> = emptyList(),
    val communityMessages: List<CommunityMessage> = emptyList(),
    val personalMessages: List<PersonalMessage> = emptyList(),
    val blockedUsers: List<BlockedUser> = emptyList(),
    val chatSettings: ChatSettings = ChatSettings(),
    val auditLogs: List<AdminAuditLog> = emptyList(),
    val lastCommunitySeenAt: String? = null,
    val loading: Boolean = false,
    val sending: Boolean = false,
    val schemaMissing: Boolean = false,
    val feedback: FeedbackMessage? = null,
    val dismissedPopupIds: Set<String> = emptySet()
) {
    fun publishedAnnouncements(nowMs: Long = System.currentTimeMillis()): List<Announcement> {
        return announcements.filter { ann ->
            val schedMs = TimeAndGeo.parseEpochMillis(ann.scheduledAt)
            schedMs == null || schedMs <= nowMs
        }
    }

    fun scheduledAnnouncements(nowMs: Long = System.currentTimeMillis()): List<Announcement> {
        return announcements.filter { ann ->
            val schedMs = TimeAndGeo.parseEpochMillis(ann.scheduledAt)
            schedMs != null && schedMs > nowMs
        }
    }

    fun activeMessages(nowMs: Long = System.currentTimeMillis()): List<CommunityMessage> {
        val windowMs = chatSettings.expiryHours.toLong() * 3_600_000L
        val cutoffMs = nowMs - windowMs
        return communityMessages.filter { msg ->
            val expMs = TimeAndGeo.parseEpochMillis(msg.expiresAt) ?: Long.MAX_VALUE
            val createdMs = TimeAndGeo.parseEpochMillis(msg.createdAt) ?: nowMs
            expMs > nowMs && createdMs >= cutoffMs
        }
    }

    fun acknowledgedAnnouncementIds(employeeId: String): Set<String> {
        return announcementReads
            .asSequence()
            .filter { it.employeeId == employeeId }
            .map { it.announcementId }
            .toSet()
    }

    fun unacknowledgedAnnouncements(
        employeeId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<Announcement> {
        val acked = acknowledgedAnnouncementIds(employeeId)
        return publishedAnnouncements(nowMs).filter { it.id !in acked }
    }

    fun stickyAnnouncement(nowMs: Long = System.currentTimeMillis()): Announcement? {
        val published = publishedAnnouncements(nowMs)
        return published.firstOrNull { it.isPinned } ?: published.firstOrNull()
    }

    fun pinnedCommunityMessages(nowMs: Long = System.currentTimeMillis()): List<CommunityMessage> {
        return activeMessages(nowMs).filter { it.isPinned }
    }

    fun isUserBlocked(employeeId: String): Boolean {
        return blockedUsers.any { it.employeeId == employeeId }
    }

    fun unreadPersonalDmsCount(employeeId: String): Int {
        return personalMessages.count { it.recipientId == employeeId && !it.isRead }
    }

    fun unreadCommunityMessagesCount(
        employeeId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val seenMs = TimeAndGeo.parseEpochMillis(lastCommunitySeenAt) ?: 0L
        return activeMessages(nowMs).count { msg ->
            msg.senderId != employeeId &&
                (TimeAndGeo.parseEpochMillis(msg.createdAt) ?: 0L) > seenMs
        }
    }

    fun totalUnreadCount(
        employeeId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        return unacknowledgedAnnouncements(employeeId, nowMs).size +
            unreadPersonalDmsCount(employeeId) +
            unreadCommunityMessagesCount(employeeId, nowMs)
    }
}

data class AppUiState(
    val authChecked: Boolean = false,
    val currentEmployee: Employee? = null,
    val authError: String? = null,
    val loginLoading: Boolean = false,
    val rememberedEmail: String = "",
    val rememberedPassword: String = "",
    val supabaseConfig: SupabaseConfigState = SupabaseConfigState("", "", false),
    val activeTab: NavTab = NavTab.PUNCH_CLOCK,

    // Self-service
    val leaveBalance: Double = 0.0,
    val recentHistory: List<AttendanceRecord> = emptyList(),
    val activeLocations: List<WorkLocation> = emptyList(),

    // Admin monitor
    val allEmployees: List<Employee> = emptyList(),
    val monitorDate: String = TimeAndGeo.getTodayISO(),
    val monitorAttendance: List<AttendanceRecord> = emptyList(),
    val monitorLoading: Boolean = false,
    val realtimeStatus: RealtimeStatus = RealtimeStatus.OFFLINE,
    val lastSyncedAt: String? = null,
    val activityEvents: List<RealtimeActivityEvent> = emptyList(),

    // Monthly summary
    val summary: MonthlySummaryUiState = MonthlySummaryUiState(),

    // Payroll
    val payroll: PayrollUiState = PayrollUiState(),

    // Admin controls shared data
    val allLocations: List<WorkLocation> = emptyList(),
    val calendarRows: List<MonthlyLeaveCalendarRow> = emptyList(),
    val shortfallRows: List<MonthlyReportRow> = emptyList(),
    val shortfallLoading: Boolean = false,
    val shortfallMonthKey: String = TimeAndGeo.getCurrentMonthIST(),
    val shortfallAdjustments: Map<String, ShortfallAdjustment> = emptyMap(),
    val salaryProfiles: Map<String, SalaryProfile> = emptyMap(),

    // Announcements & Community
    val community: CommunityUiState = CommunityUiState()
) {
    val isAdmin: Boolean
        get() = currentEmployee?.isAdmin == true

    val todayRecord: AttendanceRecord?
        get() {
            val today = TimeAndGeo.getTodayISO()
            return recentHistory.firstOrNull { it.attendanceDate == today }
        }

    val communityUnreadCount: Int
        get() {
            val emp = currentEmployee ?: return 0
            return community.totalUnreadCount(emp.id)
        }
}
