package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.CommunityRepository
import com.example.data.RealtimePostgresChange
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.GeofenceResult
import com.example.model.GpsCoords
import com.example.model.MonthlyReportRow
import com.example.model.RealtimeActivityEvent
import com.example.model.RealtimeStatus
import com.example.model.SalaryProfile
import com.example.model.ShortfallAdjustment
import com.example.util.TimeAndGeo
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPreferences(application)
    val supabase = SupabaseClient(prefs)
    val communityRepo = CommunityRepository(supabase)

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    val community = CommunityController(prefs, communityRepo, viewModelScope, _uiState)

    private var realtimeJob: Job? = null

    init {
        viewModelScope.launch {
            val cfg = supabase.reloadConfig()
            val remEmail = prefs.getRememberedEmail().orEmpty()
            val remPassword = prefs.getRememberedPassword().orEmpty()
            _uiState.update {
                it.copy(
                    supabaseConfig = cfg,
                    rememberedEmail = remEmail,
                    rememberedPassword = remPassword
                )
            }
            hydrateSession()
        }
    }

    fun selectTab(tab: NavTab) {
        val emp = _uiState.value.currentEmployee ?: return
        if (tab.adminOnly && !emp.isAdmin) return
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == NavTab.COMMUNITY) {
            community.markCommunityFeedSeen(emp)
        }
    }

    fun updateMonitorDate(date: String) {
        val next = date.ifBlank { TimeAndGeo.getTodayISO() }
        _uiState.update { it.copy(monitorDate = next) }
        if (_uiState.value.isAdmin) {
            viewModelScope.launch { loadAdminMonitorData(next) }
        }
    }

    suspend fun hydrateSession() {
        _uiState.update { it.copy(authError = null) }
        val authUserId = runCatching { supabase.getCurrentAuthUserId() }.getOrNull()
        if (authUserId.isNullOrBlank()) {
            stopRealtime()
            _uiState.update { it.copy(currentEmployee = null, authChecked = true) }
            return
        }

        val empResult = runCatching { supabase.fetchEmployeeByAuthUserId(authUserId) }
        if (empResult.isFailure) {
            val msg = empResult.exceptionOrNull()?.message ?: "Unknown error"
            stopRealtime()
            _uiState.update {
                it.copy(
                    authError = "Profile fetch error: $msg",
                    currentEmployee = null,
                    authChecked = true
                )
            }
            return
        }

        val emp = empResult.getOrNull()
        if (emp == null || !emp.isActive) {
            stopRealtime()
            _uiState.update {
                it.copy(
                    authError = "Employee profile is not linked or is inactive. Please contact your admin.",
                    currentEmployee = null,
                    authChecked = true
                )
            }
            return
        }

        val adminUser = emp.isAdmin
        _uiState.update { state ->
            val nextTab = when {
                !adminUser && state.activeTab.adminOnly -> NavTab.PUNCH_CLOCK
                adminUser -> NavTab.LIVE_MONITOR
                else -> state.activeTab
            }
            state.copy(
                currentEmployee = emp,
                activeTab = nextTab,
                authChecked = true
            )
        }

        loadSelfData(emp)
        viewModelScope.launch { community.loadCommunityData(emp) }
        if (adminUser) {
            loadAdminMonitorData(_uiState.value.monitorDate)
            loadCalendarAndLocations()
        }
        startRealtime(emp)
    }

    fun signIn(email: String, password: String, rememberEmail: Boolean, rememberPassword: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(loginLoading = true, authError = null) }
            val trimmed = email.trim()
            prefs.setRememberedEmail(if (rememberEmail) trimmed else null)
            prefs.setRememberedPassword(if (rememberPassword) password else null)
            _uiState.update {
                it.copy(
                    rememberedEmail = if (rememberEmail) trimmed else "",
                    rememberedPassword = if (rememberPassword) password else ""
                )
            }

            val res = runCatching {
                supabase.signInWithPassword(trimmed, password)
                hydrateSession()
            }
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.message ?: "Login failed. Check your connection."
                _uiState.update { it.copy(authError = msg) }
            }
            _uiState.update { it.copy(loginLoading = false) }
        }
    }

    fun updateSupabaseConfig(url: String, key: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val cfg = prefs.updateSupabaseConfig(url, key)
            supabase.reloadConfig()
            _uiState.update { it.copy(supabaseConfig = cfg) }
            onDone("Supabase project updated. You can sign in now.")
        }
    }

    fun resetSupabaseConfig(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val cfg = prefs.resetSupabaseConfig()
            supabase.reloadConfig()
            _uiState.update { it.copy(supabaseConfig = cfg) }
            onDone("Restored default project credentials.")
        }
    }

    fun signOut() {
        viewModelScope.launch {
            stopRealtime()
            supabase.signOut()
            _uiState.update {
                it.copy(
                    currentEmployee = null,
                    authError = null,
                    allEmployees = emptyList(),
                    monitorAttendance = emptyList(),
                    activityEvents = emptyList(),
                    recentHistory = emptyList(),
                    leaveBalance = 0.0,
                    realtimeStatus = RealtimeStatus.OFFLINE,
                    community = CommunityUiState()
                )
            }
        }
    }

    suspend fun refreshAll() {
        val emp = _uiState.value.currentEmployee ?: return
        loadSelfData(emp)
        community.loadCommunityData(emp)
        if (emp.isAdmin) {
            loadAdminMonitorData(_uiState.value.monitorDate)
            loadCalendarAndLocations()
        }
    }

    private suspend fun loadSelfData(emp: Employee) = coroutineScope {
        val balDef = async { runCatching { supabase.getEmployeeLeaveBalance(emp.id) }.getOrNull() }
        val histDef = async {
            runCatching { supabase.fetchAttendanceForEmployee(emp.id, limit = 10) }.getOrNull()
        }
        val locDef = async {
            runCatching { supabase.fetchActiveWorkLocations() }.getOrNull()
        }
        val bal = balDef.await()
        val hist = histDef.await()
        val locs = locDef.await()
        _uiState.update { state ->
            state.copy(
                leaveBalance = bal ?: state.leaveBalance,
                recentHistory = hist ?: state.recentHistory,
                activeLocations = locs ?: state.activeLocations
            )
        }
    }

    private suspend fun loadAdminMonitorData(targetDate: String) = coroutineScope {
        _uiState.update { it.copy(monitorLoading = true) }
        try {
            val empDef = async { runCatching { supabase.fetchAllEmployees() }.getOrNull() }
            val attDef = async { runCatching { supabase.fetchAttendanceForDate(targetDate) }.getOrNull() }
            val emps = empDef.await()
            val atts = attDef.await()
            _uiState.update { state ->
                state.copy(
                    allEmployees = emps ?: state.allEmployees,
                    monitorAttendance = atts ?: state.monitorAttendance,
                    lastSyncedAt = Instant.now().toString()
                )
            }
        } finally {
            _uiState.update { it.copy(monitorLoading = false) }
        }
    }

    suspend fun loadCalendarAndLocations() = coroutineScope {
        val calDef = async { runCatching { supabase.fetchMonthlyLeaveCalendar() }.getOrNull() }
        val locDef = async { runCatching { supabase.fetchAllWorkLocations() }.getOrNull() }
        val salDef = async { runCatching { supabase.fetchSalaryProfiles() }.getOrNull() }
        val cals = calDef.await()
        val locs = locDef.await()
        val sals = salDef.await()
        _uiState.update { state ->
            state.copy(
                calendarRows = cals ?: state.calendarRows,
                allLocations = locs ?: state.allLocations,
                activeLocations = locs?.filter { it.isActive } ?: state.activeLocations,
                salaryProfiles = if (!sals.isNullOrEmpty()) sals.associateBy { it.employeeId } else state.salaryProfiles
            )
        }
    }

    fun removeWorkLocationLocally(locationId: String) {
        _uiState.update { state ->
            state.copy(
                allLocations = state.allLocations.filterNot { it.id == locationId },
                activeLocations = state.activeLocations.filterNot { it.id == locationId }
            )
        }
    }

    fun updateSalaryProfileLocally(profile: SalaryProfile) {
        _uiState.update { state ->
            val nextProfiles = state.salaryProfiles + (profile.employeeId to profile)
            val updatedPayrollRows = state.payroll.rows.map { row ->
                if (row.employeeId == profile.employeeId) {
                    row.copy(
                        monthlySalary = profile.monthlySalary,
                        allowances = profile.allowances,
                        pfDeduction = profile.pfDeduction,
                        gratuityDeduction = profile.gratuityDeduction,
                        otherDeductions = profile.otherDeductions
                    )
                } else {
                    row
                }
            }
            val updatedShortfallRows = state.shortfallRows.map { row ->
                if (row.employeeId == profile.employeeId) {
                    row.copy(
                        monthlySalary = profile.monthlySalary,
                        allowances = profile.allowances,
                        pfDeduction = profile.pfDeduction,
                        gratuityDeduction = profile.gratuityDeduction,
                        otherDeductions = profile.otherDeductions
                    )
                } else {
                    row
                }
            }
            state.copy(
                salaryProfiles = nextProfiles,
                payroll = state.payroll.copy(rows = updatedPayrollRows),
                shortfallRows = updatedShortfallRows
            )
        }
    }

    fun recordShortfallAdjustmentLocally(adjustment: ShortfallAdjustment) {
        _uiState.update { state ->
            val nextAdjustments = if (state.shortfallMonthKey == adjustment.monthKey) {
                state.shortfallAdjustments + (adjustment.employeeId to adjustment)
            } else {
                state.shortfallAdjustments
            }
            val updatedShortfallRows = state.shortfallRows.map { row ->
                if (row.employeeId == adjustment.employeeId) {
                    row.copy(
                        leaveBalance = adjustment.newLeaveBalance,
                        adjustedPayable = adjustment.adjustedPayable,
                        isShortfallAdjusted = true
                    )
                } else {
                    row
                }
            }
            val updatedPayrollRows = if (state.payroll.monthKey == adjustment.monthKey) {
                state.payroll.rows.map { row ->
                    if (row.employeeId == adjustment.employeeId) {
                        row.copy(
                            leaveBalance = adjustment.newLeaveBalance,
                            adjustedPayable = adjustment.adjustedPayable,
                            isShortfallAdjusted = true
                        )
                    } else {
                        row
                    }
                }
            } else {
                state.payroll.rows
            }
            state.copy(
                shortfallAdjustments = nextAdjustments,
                shortfallRows = updatedShortfallRows,
                payroll = state.payroll.copy(rows = updatedPayrollRows)
            )
        }
    }

    // --- Punch Clock Operations ---

    suspend fun verifyServerGeofence(coords: GpsCoords): GeofenceResult {
        TimeAndGeo.validateGPSAccuracy(coords)
        val locs = supabase.fetchActiveWorkLocations()
        _uiState.update { it.copy(activeLocations = locs) }
        val result = TimeAndGeo.evaluateGeofence(coords, locs)
        if (!result.allowed) {
            throw IllegalStateException(
                "You are ${result.distanceM}m away from allowed location (${result.locName}). Allowed radius is ${result.radiusM}m."
            )
        }
        return result
    }

    suspend fun performCheckIn(coords: GpsCoords, selfieBytes: ByteArray): GeofenceResult {
        val emp = _uiState.value.currentEmployee
            ?: throw IllegalStateException("Session expired. Please sign in again.")
        val locCheck = verifyServerGeofence(coords)
        val today = TimeAndGeo.getTodayISO()
        val filePath = "${emp.id}/${today}_checkin_${System.currentTimeMillis()}.jpg"
        supabase.uploadSelfie(filePath, selfieBytes)
        supabase.insertAttendanceCheckIn(
            employeeId = emp.id,
            attendanceDate = today,
            checkInTime = Instant.now().toString(),
            lat = coords.lat,
            lng = coords.lng,
            accuracyM = coords.accuracyM,
            selfieUrl = filePath
        )
        refreshAll()
        return locCheck
    }

    suspend fun performCheckOut(
        todayRecord: AttendanceRecord,
        coords: GpsCoords,
        selfieBytes: ByteArray
    ): GeofenceResult {
        val emp = _uiState.value.currentEmployee
            ?: throw IllegalStateException("Session expired. Please sign in again.")
        val locCheck = verifyServerGeofence(coords)
        val today = TimeAndGeo.getTodayISO()
        val filePath = "${emp.id}/${today}_checkout_${System.currentTimeMillis()}.jpg"
        supabase.uploadSelfie(filePath, selfieBytes)
        val combinedRemarks = listOfNotNull(
            todayRecord.remarks?.takeIf { it.isNotBlank() },
            "Checkout GPS: ${coords.lat},${coords.lng} (±${coords.accuracyM}m)",
            "Checkout Selfie: $filePath"
        ).joinToString(" | ")
        supabase.updateAttendanceCheckOut(
            recordId = todayRecord.id,
            attendanceDate = today,
            checkOutTime = Instant.now().toString(),
            remarks = combinedRemarks
        )
        refreshAll()
        return locCheck
    }

    // --- Monthly Summary ---

    fun loadMonthlySummary(monthKey: String) {
        val emp = _uiState.value.currentEmployee ?: return
        val targetMonth = monthKey.ifBlank { TimeAndGeo.getCurrentMonthIST() }
        viewModelScope.launch {
            _uiState.update {
                it.copy(summary = it.summary.copy(monthKey = targetMonth, loading = true, errorMsg = null))
            }
            try {
                var row: MonthlyReportRow? = runCatching {
                    supabase.getMyMonthlySummary(targetMonth)
                }.getOrNull()

                if (row == null) {
                    val repRows = runCatching {
                        supabase.getMonthlyReportAndPayroll(targetMonth, 1, 31)
                    }.getOrNull()
                    row = repRows?.firstOrNull {
                        it.employeeId == emp.id || it.employeeCode == emp.employeeCode
                    }
                }

                val profiles = runCatching { supabase.fetchSalaryProfiles() }.getOrDefault(emptyList())
                val adjustments = runCatching { supabase.fetchShortfallAdjustments(targetMonth) }.getOrDefault(emptyList())
                val profileMap = profiles.associateBy { it.employeeId }
                val adjMap = adjustments.associateBy { it.employeeId }
                val empProfile = profileMap[emp.id]
                val empAdj = adjMap[emp.id]

                if (row == null) {
                    val bal = runCatching { supabase.getEmployeeLeaveBalance(emp.id) }.getOrDefault(0.0)
                    val lastDay = TimeAndGeo.getDaysInMonth(targetMonth)
                    val startDate = "$targetMonth-01"
                    val endDate = "$targetMonth-${lastDay.toString().padStart(2, '0')}"
                    val attRows = supabase.fetchAttendanceForEmployee(
                        employeeId = emp.id,
                        limit = 100,
                        startDate = startDate,
                        endDate = endDate
                    )
                    var pDays = 0.0
                    var hDays = 0.0
                    var lDays = 0.0
                    var aDays = 0.0
                    for (item in attRows) {
                        when (item.status) {
                            "present" -> pDays += 1.0
                            "half_day" -> hDays += 0.5
                            "leave" -> lDays += 1.0
                            "absent" -> aDays += 1.0
                        }
                    }
                    _uiState.update {
                        it.copy(
                            summary = MonthlySummaryUiState(
                                monthKey = targetMonth,
                                loading = false,
                                attendance = "${formatDayCount(pDays + hDays)}d",
                                leave = "${formatDayCount(lDays)}d",
                                absent = "${formatDayCount(aDays)}d",
                                balance = bal,
                                payout = "Admin Setup Pending",
                                detail = "Estimated payout for $targetMonth will appear once your salary profile is configured by an admin."
                            )
                        )
                    }
                } else {
                    val mergedRow = mergeReportRowWithStatutoryAndShortfall(row, empProfile, empAdj)
                    val attTotal = mergedRow.presentDays + mergedRow.halfDays * 0.5
                    val leaveTotal = if (mergedRow.leaveDays > 0) mergedRow.leaveDays else mergedRow.paidLeaveUsed
                    val absentTotal = if (mergedRow.unpaidLeaveDays > 0) mergedRow.unpaidLeaveDays else (mergedRow.absentDays ?: 0.0)
                    val basePayable = mergedRow.effectiveBasePayable
                    val netPayable = mergedRow.netPayable
                    val detailParts = listOfNotNull(
                        "Month Rule: ${formatDayCount(mergedRow.holidayDays)}d",
                        "Payable: ${formatDayCount(mergedRow.payableDays)}d",
                        if (mergedRow.monthlySalary > 0) "Monthly Rate: ${TimeAndGeo.formatInr(mergedRow.monthlySalary)}" else null,
                        if (mergedRow.adjustedPayable != null) "Shortfall Adjusted: ${TimeAndGeo.formatInr(mergedRow.adjustedPayable)}" else null
                    )
                    _uiState.update {
                        it.copy(
                            summary = MonthlySummaryUiState(
                                monthKey = targetMonth,
                                loading = false,
                                attendance = "${formatDayCount(attTotal)}d",
                                leave = "${formatDayCount(leaveTotal)}d",
                                absent = "${formatDayCount(absentTotal)}d",
                                balance = mergedRow.leaveBalance,
                                payout = if (netPayable > 0 || basePayable > 0) TimeAndGeo.formatInr(netPayable) else "Admin Setup Pending",
                                detail = detailParts.joinToString(" · "),
                                baseSalary = basePayable,
                                allowances = mergedRow.allowances,
                                pfDeduction = mergedRow.pfDeduction,
                                gratuityDeduction = mergedRow.gratuityDeduction,
                                otherDeductions = mergedRow.otherDeductions,
                                totalDeductions = mergedRow.totalDeductions,
                                adjustedPayable = mergedRow.adjustedPayable
                            )
                        )
                    }
                }
            } catch (err: Throwable) {
                _uiState.update {
                    it.copy(
                        summary = it.summary.copy(
                            loading = false,
                            errorMsg = "Could not load summary: ${err.message ?: "Unknown error"}"
                        )
                    )
                }
            }
        }
    }

    // --- Payroll ---

    fun loadPayrollReport(monthKey: String, startDay: Int, endDay: Int) {
        val targetMonth = monthKey.ifBlank { TimeAndGeo.getCurrentMonthIST() }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    payroll = it.payroll.copy(
                        monthKey = targetMonth,
                        startDay = startDay,
                        endDay = endDay,
                        loading = true,
                        feedback = null
                    )
                )
            }
            try {
                val (rawList, profileMap, adjMap) = coroutineScope {
                    val repDef = async { supabase.getMonthlyReportAndPayroll(targetMonth, startDay, endDay) }
                    val profDef = async { runCatching { supabase.fetchSalaryProfiles() }.getOrDefault(emptyList()) }
                    val adjDef = async { runCatching { supabase.fetchShortfallAdjustments(targetMonth) }.getOrDefault(emptyList()) }
                    Triple(
                        repDef.await(),
                        profDef.await().associateBy { it.employeeId },
                        adjDef.await().associateBy { it.employeeId }
                    )
                }
                val merged = rawList.map { row ->
                    val empId = resolveEmployeeId(row)
                    mergeReportRowWithStatutoryAndShortfall(
                        row = row,
                        profile = empId?.let { profileMap[it] },
                        adjustment = empId?.let { adjMap[it] }
                    )
                }
                _uiState.update { cur ->
                    val mergedAdjustments = if (cur.shortfallMonthKey == targetMonth) {
                        cur.shortfallAdjustments + adjMap
                    } else {
                        adjMap
                    }
                    cur.copy(
                        salaryProfiles = if (profileMap.isNotEmpty()) profileMap else cur.salaryProfiles,
                        shortfallAdjustments = if (cur.shortfallMonthKey == targetMonth && mergedAdjustments.isNotEmpty()) mergedAdjustments else cur.shortfallAdjustments,
                        payroll = cur.payroll.copy(
                            rows = merged,
                            loading = false,
                            feedback = com.example.model.FeedbackMessage(
                                "Loaded report for $targetMonth (${merged.size} employees).",
                                isError = false
                            )
                        )
                    )
                }
            } catch (err: Throwable) {
                _uiState.update {
                    it.copy(
                        payroll = it.payroll.copy(
                            loading = false,
                            feedback = com.example.model.FeedbackMessage(
                                "Report error: ${err.message ?: "Unknown error"}",
                                isError = true
                            )
                        )
                    )
                }
            }
        }
    }

    // --- Shortfall ---

    fun loadShortfallReport(monthKey: String, onError: (String) -> Unit) {
        val targetMonth = monthKey.ifBlank { TimeAndGeo.getCurrentMonthIST() }
        viewModelScope.launch {
            _uiState.update { it.copy(shortfallLoading = true, shortfallMonthKey = targetMonth) }
            try {
                val (rawList, profileMap, adjMap) = coroutineScope {
                    val repDef = async { supabase.getMonthlyReportAndPayroll(targetMonth, 1, 31) }
                    val profDef = async { runCatching { supabase.fetchSalaryProfiles() }.getOrDefault(emptyList()) }
                    val adjDef = async { runCatching { supabase.fetchShortfallAdjustments(targetMonth) }.getOrDefault(emptyList()) }
                    Triple(
                        repDef.await(),
                        profDef.await().associateBy { it.employeeId },
                        adjDef.await().associateBy { it.employeeId }
                    )
                }
                val existingLocal = if (_uiState.value.shortfallMonthKey == targetMonth) {
                    _uiState.value.shortfallAdjustments
                } else {
                    emptyMap()
                }
                val combinedAdj = existingLocal + adjMap
                val merged = rawList.map { row ->
                    val empId = resolveEmployeeId(row)
                    mergeReportRowWithStatutoryAndShortfall(
                        row = row,
                        profile = empId?.let { profileMap[it] },
                        adjustment = empId?.let { combinedAdj[it] }
                    )
                }
                _uiState.update { state ->
                    state.copy(
                        shortfallRows = merged,
                        shortfallLoading = false,
                        shortfallMonthKey = targetMonth,
                        shortfallAdjustments = combinedAdj,
                        salaryProfiles = if (profileMap.isNotEmpty()) profileMap else state.salaryProfiles
                    )
                }
            } catch (err: Throwable) {
                _uiState.update { it.copy(shortfallLoading = false) }
                onError("Failed to load month-end settlement: ${err.message ?: "Unknown error"}")
            }
        }
    }

    private fun resolveEmployeeId(row: MonthlyReportRow): String? {
        if (!row.employeeId.isNullOrBlank()) return row.employeeId
        return _uiState.value.allEmployees.firstOrNull { it.employeeCode == row.employeeCode }?.id
    }

    private fun mergeReportRowWithStatutoryAndShortfall(
        row: MonthlyReportRow,
        profile: SalaryProfile?,
        adjustment: ShortfallAdjustment?
    ): MonthlyReportRow {
        val allowances = profile?.allowances ?: row.allowances
        val pf = profile?.pfDeduction ?: row.pfDeduction
        val gratuity = profile?.gratuityDeduction ?: row.gratuityDeduction
        val otherDed = profile?.otherDeductions ?: row.otherDeductions
        val monthlySal = profile?.monthlySalary?.takeIf { it > 0 } ?: row.monthlySalary
        val adjustedPay = adjustment?.adjustedPayable ?: row.adjustedPayable
        val isAdjusted = adjustment != null || row.isShortfallAdjusted
        val leaveBal = adjustment?.newLeaveBalance ?: row.leaveBalance
        return row.copy(
            monthlySalary = monthlySal,
            allowances = allowances,
            pfDeduction = pf,
            gratuityDeduction = gratuity,
            otherDeductions = otherDed,
            adjustedPayable = adjustedPay,
            isShortfallAdjusted = isAdjusted,
            leaveBalance = leaveBal
        )
    }

    // --- Realtime ---

    private fun startRealtime(emp: Employee) {
        stopRealtime()
        realtimeJob = supabase.startRealtime(
            scope = viewModelScope,
            employeeId = emp.id,
            onStatusChanged = { status ->
                _uiState.update { it.copy(realtimeStatus = status) }
            },
            onAttendanceChange = { change ->
                handleRealtimeAttendance(change)
            },
            onEmployeesChange = {
                val active = _uiState.value.currentEmployee
                if (active != null && active.isAdmin) {
                    viewModelScope.launch { loadAdminMonitorData(_uiState.value.monitorDate) }
                }
            },
            onCommunityTableChange = { _ ->
                val active = _uiState.value.currentEmployee
                if (active != null) {
                    viewModelScope.launch { community.loadCommunityData(active) }
                }
            }
        )
    }

    private fun stopRealtime() {
        realtimeJob?.cancel()
        realtimeJob = null
    }

    private fun handleRealtimeAttendance(change: RealtimePostgresChange) {
        val activeEmp = _uiState.value.currentEmployee ?: return
        val newRec = change.newRecord
        val oldId = change.oldRecordId
        val oldEmpId = change.oldEmployeeId

        if (newRec?.employeeId == activeEmp.id || oldEmpId == activeEmp.id) {
            viewModelScope.launch { loadSelfData(activeEmp) }
        }

        if (activeEmp.isAdmin) {
            val targetDate = _uiState.value.monitorDate
            _uiState.update { state ->
                val updatedList = when (change.eventType) {
                    "INSERT" -> {
                        if (newRec != null && newRec.attendanceDate == targetDate) {
                            if (state.monitorAttendance.any { it.id == newRec.id }) {
                                state.monitorAttendance.map { if (it.id == newRec.id) newRec else it }
                            } else {
                                listOf(newRec) + state.monitorAttendance
                            }
                        } else {
                            state.monitorAttendance
                        }
                    }
                    "UPDATE" -> {
                        if (newRec != null) {
                            if (newRec.attendanceDate == targetDate) {
                                if (state.monitorAttendance.any { it.id == newRec.id }) {
                                    state.monitorAttendance.map { if (it.id == newRec.id) newRec else it }
                                } else {
                                    listOf(newRec) + state.monitorAttendance
                                }
                            } else {
                                state.monitorAttendance.filterNot { it.id == newRec.id }
                            }
                        } else {
                            state.monitorAttendance
                        }
                    }
                    "DELETE" -> {
                        if (!oldId.isNullOrBlank()) {
                            state.monitorAttendance.filterNot { it.id == oldId }
                        } else {
                            state.monitorAttendance
                        }
                    }
                    else -> state.monitorAttendance
                }

                val empId = newRec?.employeeId ?: oldEmpId
                val matchedEmp = state.allEmployees.firstOrNull { it.id == empId }
                val adminAttrInfo = TimeAndGeo.extractAdminAttributionInfo(newRec)
                val actionLabel = when (change.eventType) {
                    "INSERT" -> when {
                        newRec?.status == "rejected" -> "Rejected"
                        !newRec?.checkInTime.isNullOrBlank() -> "Checked In"
                        else -> "Attendance Added"
                    }
                    "UPDATE" -> when {
                        newRec?.status == "rejected" -> "Rejected"
                        adminAttrInfo?.isApproval == true -> "Approved"
                        !newRec?.checkOutTime.isNullOrBlank() -> "Checked Out"
                        else -> "Record Updated"
                    }
                    else -> "Record Removed"
                }
                val eventItem = RealtimeActivityEvent(
                    id = "${change.commitTimestamp ?: ""}-${newRec?.id ?: oldId ?: UUID.randomUUID()}",
                    eventType = change.eventType,
                    employeeName = matchedEmp?.fullName ?: "Employee",
                    employeeCode = matchedEmp?.employeeCode ?: "STAFF",
                    status = newRec?.status ?: "updated",
                    actionLabel = actionLabel,
                    occurredAt = change.commitTimestamp ?: Instant.now().toString(),
                    adminAttribution = adminAttrInfo?.fullText
                )

                state.copy(
                    monitorAttendance = updatedList,
                    lastSyncedAt = Instant.now().toString(),
                    activityEvents = (listOf(eventItem) + state.activityEvents).take(40)
                )
            }
        }
    }

    override fun onCleared() {
        stopRealtime()
        super.onCleared()
    }
}

fun formatDayCount(v: Double): String {
    return if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
}
