package com.example.viewmodel

import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.MonthlyLeaveCalendarRow
import com.example.model.MonthlyReportRow
import com.example.model.RealtimeActivityEvent
import com.example.model.RealtimeStatus
import com.example.model.SupabaseConfigState
import com.example.model.WorkLocation
import com.example.util.TimeAndGeo

enum class NavTab(val label: String, val adminOnly: Boolean = false) {
    LIVE_MONITOR("Monitor", adminOnly = true),
    PUNCH_CLOCK("Punch", adminOnly = false),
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
    val detail: String = "Select a month to view your summary."
)

data class PayrollUiState(
    val monthKey: String = TimeAndGeo.getCurrentMonthIST(),
    val startDay: Int = 1,
    val endDay: Int = 31,
    val rows: List<MonthlyReportRow> = emptyList(),
    val loading: Boolean = false,
    val feedback: FeedbackMessage? = null
)

data class AppUiState(
    val authChecked: Boolean = false,
    val currentEmployee: Employee? = null,
    val authError: String? = null,
    val loginLoading: Boolean = false,
    val rememberedEmail: String = "",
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
    val shortfallLoading: Boolean = false
) {
    val isAdmin: Boolean
        get() = currentEmployee?.isAdmin == true

    val todayRecord: AttendanceRecord?
        get() {
            val today = TimeAndGeo.getTodayISO()
            return recentHistory.firstOrNull { it.attendanceDate == today }
        }
}
