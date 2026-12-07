package com.example.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.max

enum class UserRole(val apiValue: String) {
    EMPLOYEE("employee"),
    ADMIN("admin"),
    SUPER_ADMIN("super_admin");

    companion object {
        fun fromApi(value: String?): UserRole = when (value?.lowercase()) {
            "admin" -> ADMIN
            "super_admin" -> SUPER_ADMIN
            else -> EMPLOYEE
        }
    }
}

enum class AttendanceStatus(val apiValue: String, val label: String) {
    PRESENT("present", "Present"),
    HALF_DAY("half_day", "Half Day"),
    LEAVE("leave", "Leave"),
    ABSENT("absent", "Absent"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromApi(value: String?): AttendanceStatus = when (value?.lowercase()) {
            "present" -> PRESENT
            "half_day" -> HALF_DAY
            "leave" -> LEAVE
            "absent" -> ABSENT
            "rejected" -> REJECTED
            else -> PRESENT
        }
    }
}

@Serializable
data class Employee(
    val id: String,
    @SerialName("employee_code") val employeeCode: String = "",
    @SerialName("full_name") val fullName: String = "",
    val role: String = "employee",
    @SerialName("joining_date") val joiningDate: String? = null,
    @SerialName("auth_user_id") val authUserId: String? = null,
    @SerialName("is_active") val isActive: Boolean = true
) {
    val isAdmin: Boolean
        get() = role.equals("admin", ignoreCase = true) ||
            role.equals("super_admin", ignoreCase = true)
}

@Serializable
data class AttendanceRecord(
    val id: String = "",
    @SerialName("employee_id") val employeeId: String = "",
    @SerialName("attendance_date") val attendanceDate: String = "",
    @SerialName("check_in_time") val checkInTime: String? = null,
    @SerialName("check_out_time") val checkOutTime: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    @SerialName("accuracy_m") val accuracyM: Double? = null,
    @SerialName("selfie_url") val selfieUrl: String? = null,
    val status: String = "present",
    @SerialName("marked_via") val markedVia: String? = null,
    val remarks: String? = null,
    @SerialName("action_by_id") val actionById: String? = null,
    @SerialName("action_by_name") val actionByName: String? = null,
    @SerialName("action_by_code") val actionByCode: String? = null,
    @SerialName("action_by_role") val actionByRole: String? = null,
    @SerialName("action_type") val actionType: String? = null,
    @SerialName("action_label") val actionLabel: String? = null,
    @SerialName("action_at") val actionAt: String? = null
)

@Serializable
data class WorkLocation(
    val id: String? = null,
    val name: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    @SerialName("radius_m") val radiusM: Double = 150.0,
    @SerialName("is_active") val isActive: Boolean = true
)

@Serializable
data class MonthlyLeaveCalendarRow(
    @SerialName("month_key") val monthKey: String = "",
    @SerialName("allowed_leaves") val allowedLeaves: Double = 1.5,
    val notes: String? = null
)

@Serializable
data class SalaryProfile(
    @SerialName("employee_id") val employeeId: String = "",
    @SerialName("monthly_salary") val monthlySalary: Double = 0.0,
    @SerialName("monthly_leave_quota") val monthlyLeaveQuota: Double = 1.5,
    val allowances: Double = 0.0,
    @SerialName("pf_deduction") val pfDeduction: Double = 0.0,
    @SerialName("gratuity_deduction") val gratuityDeduction: Double = 0.0,
    @SerialName("other_deductions") val otherDeductions: Double = 0.0,
    @SerialName("net_salary") val netSalary: Double = 0.0
)

@Serializable
data class ShortfallAdjustment(
    val id: String? = null,
    @SerialName("month_key") val monthKey: String = "",
    @SerialName("employee_id") val employeeId: String = "",
    @SerialName("leave_delta") val leaveDelta: Double = 0.0,
    @SerialName("previous_leave_balance") val previousLeaveBalance: Double = 0.0,
    @SerialName("new_leave_balance") val newLeaveBalance: Double = 0.0,
    @SerialName("original_payable") val originalPayable: Double = 0.0,
    @SerialName("adjusted_payable") val adjustedPayable: Double = 0.0,
    val reason: String? = null,
    @SerialName("adjusted_by_name") val adjustedByName: String? = null,
    @SerialName("adjusted_at") val adjustedAt: String = ""
)

@Serializable
data class MonthlyReportRow(
    @SerialName("employee_id") val employeeId: String? = null,
    @SerialName("month_key") val monthKey: String = "",
    @SerialName("employee_code") val employeeCode: String = "",
    @SerialName("full_name") val fullName: String = "",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("present_days") val presentDays: Double = 0.0,
    @SerialName("half_days") val halfDays: Double = 0.0,
    @SerialName("leave_days") val leaveDays: Double = 0.0,
    @SerialName("rejected_days") val rejectedDays: Double = 0.0,
    @SerialName("holiday_days") val holidayDays: Double = 0.0,
    @SerialName("paid_leave_used") val paidLeaveUsed: Double = 0.0,
    @SerialName("unpaid_leave_days") val unpaidLeaveDays: Double = 0.0,
    @SerialName("payable_days") val payableDays: Double = 0.0,
    @SerialName("monthly_salary") val monthlySalary: Double = 0.0,
    @SerialName("estimated_salary") val estimatedSalary: Double = 0.0,
    @SerialName("leave_balance") val leaveBalance: Double = 0.0,
    @SerialName("absent_days") val absentDays: Double? = null,
    @SerialName("payout_amount") val payoutAmount: Double? = null,
    val allowances: Double = 0.0,
    @SerialName("pf_deduction") val pfDeduction: Double = 0.0,
    @SerialName("gratuity_deduction") val gratuityDeduction: Double = 0.0,
    @SerialName("other_deductions") val otherDeductions: Double = 0.0,
    @SerialName("adjusted_payable") val adjustedPayable: Double? = null,
    @SerialName("is_shortfall_adjusted") val isShortfallAdjusted: Boolean = false
) {
    val totalDeductions: Double
        get() = pfDeduction + gratuityDeduction + otherDeductions

    val effectiveBasePayable: Double
        get() = adjustedPayable ?: payoutAmount ?: estimatedSalary

    val netPayable: Double
        get() = max(0.0, effectiveBasePayable + allowances - totalDeductions)
}

enum class RealtimeStatus {
    CONNECTING,
    LIVE,
    ERROR,
    OFFLINE
}

data class RealtimeActivityEvent(
    val id: String,
    val eventType: String,
    val employeeName: String,
    val employeeCode: String,
    val status: String,
    val actionLabel: String,
    val occurredAt: String,
    val adminAttribution: String? = null
)

data class GpsCoords(
    val lat: Double,
    val lng: Double,
    val accuracyM: Double
)

data class GeofenceResult(
    val allowed: Boolean,
    val locName: String,
    val distanceM: Int,
    val radiusM: Int,
    val warning: String? = null,
    val usedException: Boolean = false
)

data class SupabaseConfigState(
    val url: String,
    val key: String,
    val isCustom: Boolean
)

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String? = null
)

data class FeedbackMessage(
    val text: String,
    val isError: Boolean = false
)

enum class AppTab(val label: String) {
    MONITOR("Monitor"),
    PUNCH("Punch"),
    COMMUNITY("Community"),
    MY_MONTH("Summary"),
    PAYROLL("Payroll"),
    ADMIN("Admin")
}
