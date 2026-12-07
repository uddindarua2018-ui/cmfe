package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AppPreferences
import com.example.data.CommunityRepository
import com.example.data.RealtimeHandlers
import com.example.data.RealtimePostgresChange
import com.example.data.SupabaseClient
import com.example.model.Announcement
import com.example.model.AppTab
import com.example.model.AttendanceRecord
import com.example.model.CommunityMessage
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.GeofenceResult
import com.example.model.GpsCoords
import com.example.model.MonthlyReportRow
import com.example.model.PendingAttachment
import com.example.model.PersonalMessage
import com.example.model.RealtimeActivityEvent
import com.example.model.RealtimeStatus
import com.example.model.SalaryProfile
import com.example.model.ShortfallAdjustment
import com.example.update.AppUpdateUiState
import com.example.update.GitHubAppUpdater
import com.example.update.UpdateCheckResult
import com.example.util.TimeAndGeo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    val supabaseClient = SupabaseClient(prefs)
    private val communityRepo = CommunityRepository(supabaseClient)

    private val _uiState = MutableStateFlow(
        AppUiState(
            rememberedEmail = prefs.getRememberedEmail(),
            rememberedPassword = prefs.getRememberedPassword(),
            supabaseConfig = supabaseClient.reloadConfig(),
            christmasThemeEnabled = prefs.isChristmasThemeEnabled()
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    val communityController = CommunityController(communityRepo, prefs, _uiState)

    val todayRecord: StateFlow<AttendanceRecord?> = _uiState
        .map { state ->
            val today = TimeAndGeo.getTodayISO()
            state.recentHistory.firstOrNull { it.attendanceDate == today }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val communityUnreadCount: StateFlow<Int> = _uiState
        .map { state ->
            val emp = state.currentEmployee ?: return@map 0
            state.community.getTotalUnreadCount(emp.id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private var stopRealtimeFn: (() -> Unit)? = null
    private var autoUpdateChecked = false

    init {
        viewModelScope.launch {
            hydrateSession()
        }
    }

    override fun onCleared() {
        stopRealtime()
        super.onCleared()
    }

    // --- Update Check ---

    fun triggerStartupUpdateCheck() {
        if (autoUpdateChecked) return
        autoUpdateChecked = true
        checkForAppUpdate(manual = false)
    }

    fun checkForAppUpdate(manual: Boolean) {
        if (_updateState.value.checking) return
        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    checking = true,
                    statusBanner = if (manual) "Checking GitHub releases..." else it.statusBanner,
                    isStatusError = false
                )
            }
            when (val res = GitHubAppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _updateState.value = AppUpdateUiState(
                        checking = false,
                        lastResult = res,
                        dialogRelease = res.release,
                        statusBanner = "New version ${res.release.tagName} is available!",
                        isStatusError = false
                    )
                }
                is UpdateCheckResult.UpToDate -> {
                    _updateState.value = AppUpdateUiState(
                        checking = false,
                        lastResult = res,
                        dialogRelease = null,
                        statusBanner = if (manual) {
                            "You are already using the latest version (${res.release.tagName})."
                        } else {
                            null
                        },
                        isStatusError = false
                    )
                }
                is UpdateCheckResult.Error -> {
                    _updateState.value = AppUpdateUiState(
                        checking = false,
                        lastResult = res,
                        dialogRelease = null,
                        statusBanner = if (manual) res.message else null,
                        isStatusError = manual
                    )
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _updateState.update { it.copy(dialogRelease = null) }
    }

    fun clearUpdateBanner() {
        _updateState.update { it.copy(statusBanner = null, isStatusError = false) }
    }

    // --- Session & Auth ---

    private fun stopRealtime() {
        stopRealtimeFn?.invoke()
        stopRealtimeFn = null
    }

    private fun startRealtime(emp: Employee) {
        stopRealtime()
        stopRealtimeFn = supabaseClient.startRealtime(viewModelScope, object : RealtimeHandlers {
            override val employeeId: String = emp.id

            override fun onStatusChanged(status: RealtimeStatus) {
                _uiState.update { it.copy(realtimeStatus = status) }
            }

            override fun onAttendanceChange(change: RealtimePostgresChange) {
                handleRealtimeAttendance(change)
            }

            override fun onEmployeesChange() {
                val active = _uiState.value.currentEmployee ?: return
                if (active.isAdmin) {
                    viewModelScope.launch {
                        loadAdminMonitorData(_uiState.value.monitorDate)
                    }
                }
            }

            override fun onCommunityTableChange(table: String) {
                val active = _uiState.value.currentEmployee ?: return
                viewModelScope.launch {
                    communityController.loadCommunityData(active)
                }
            }
        })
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
            _uiState.update { prev ->
                val targetDate = prev.monitorDate
                var updatedList = prev.monitorAttendance

                if (change.eventType == "INSERT" && newRec != null) {
                    if (newRec.attendanceDate == targetDate) {
                        val exists = prev.monitorAttendance.any { it.id == newRec.id }
                        updatedList = if (exists) {
                            prev.monitorAttendance.map { if (it.id == newRec.id) newRec else it }
                        } else {
                            listOf(newRec) + prev.monitorAttendance
                        }
                    }
                } else if (change.eventType == "UPDATE" && newRec != null) {
                    updatedList = if (newRec.attendanceDate == targetDate) {
                        val exists = prev.monitorAttendance.any { it.id == newRec.id }
                        if (exists) {
                            prev.monitorAttendance.map { if (it.id == newRec.id) newRec else it }
                        } else {
                            listOf(newRec) + prev.monitorAttendance
                        }
                    } else {
                        prev.monitorAttendance.filter { it.id != newRec.id }
                    }
                } else if (change.eventType == "DELETE" && !oldId.isNullOrBlank()) {
                    updatedList = prev.monitorAttendance.filter { it.id != oldId }
                }

                val empId = newRec?.employeeId ?: oldEmpId
                val matchedEmp = prev.allEmployees.firstOrNull { it.id == empId }
                val adminAttr = TimeAndGeo.extractAdminAttributionInfo(newRec)

                val actionLabel = when (change.eventType) {
                    "INSERT" -> when {
                        newRec?.status == "rejected" -> "Rejected"
                        !newRec?.checkInTime.isNullOrBlank() -> "Checked In"
                        else -> "Attendance Added"
                    }
                    "UPDATE" -> when {
                        newRec?.status == "rejected" -> "Rejected"
                        adminAttr?.isApproval == true -> "Approved"
                        !newRec?.checkOutTime.isNullOrBlank() -> "Checked Out"
                        else -> "Record Updated"
                    }
                    else -> "Record Removed"
                }

                val eventItem = RealtimeActivityEvent(
                    id = "${change.commitTimestamp.orEmpty()}-${newRec?.id ?: oldId ?: UUID.randomUUID()}",
                    eventType = change.eventType,
                    employeeName = matchedEmp?.fullName ?: "Employee",
                    employeeCode = matchedEmp?.employeeCode ?: "STAFF",
                    status = newRec?.status ?: "updated",
                    actionLabel = actionLabel,
                    occurredAt = change.commitTimestamp ?: TimeAndGeo.nowIso(),
                    adminAttribution = adminAttr?.fullText
                )

                prev.copy(
                    monitorAttendance = updatedList,
                    lastSyncedAt = TimeAndGeo.nowIso(),
                    activityEvents = (listOf(eventItem) + prev.activityEvents).take(40)
                )
            }
        }
    }

    private suspend fun hydrateSession() {
        _uiState.update { it.copy(authError = null) }
        val authUserId = runCatching { supabaseClient.getCurrentAuthUserId() }.getOrNull()
        if (authUserId.isNullOrBlank()) {
            stopRealtime()
            _uiState.update { it.copy(currentEmployee = null, authChecked = true) }
            return
        }

        val empResult = runCatching { supabaseClient.fetchEmployeeByAuthUserId(authUserId) }
        if (empResult.isFailure) {
            stopRealtime()
            _uiState.update {
                it.copy(
                    authError = "Profile fetch error: ${empResult.exceptionOrNull()?.message ?: "Unknown error"}",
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

        val nextTab = if (emp.isAdmin) AppTab.MONITOR else AppTab.PUNCH
        _uiState.update {
            it.copy(
                currentEmployee = emp,
                activeTab = nextTab,
                authChecked = true
            )
        }

        viewModelScope.launch { loadSelfData(emp) }
        viewModelScope.launch { communityController.loadCommunityData(emp) }
        if (emp.isAdmin) {
            viewModelScope.launch { loadAdminMonitorData(_uiState.value.monitorDate) }
            viewModelScope.launch { loadCalendarAndLocations() }
        }
        startRealtime(emp)
    }

    fun signIn(
        email: String,
        password: String,
        rememberEmail: Boolean,
        rememberPassword: Boolean
    ) {
        val trimmed = email.trim()
        val shouldSaveEmail = rememberEmail || rememberPassword
        prefs.setRememberedEmail(if (shouldSaveEmail) trimmed else "")
        if (!rememberPassword) prefs.setRememberedPassword("")

        _uiState.update {
            it.copy(
                loginLoading = true,
                authError = null,
                rememberedEmail = if (shouldSaveEmail) trimmed else "",
                rememberedPassword = if (rememberPassword) it.rememberedPassword else ""
            )
        }
        viewModelScope.launch {
            try {
                supabaseClient.signInWithPassword(trimmed, password)
                if (rememberPassword) {
                    prefs.setRememberedPassword(password)
                    _uiState.update { it.copy(rememberedPassword = password) }
                }
                hydrateSession()
            } catch (err: Throwable) {
                _uiState.update {
                    it.copy(authError = err.message ?: "Login failed. Check your connection.")
                }
            } finally {
                _uiState.update { it.copy(loginLoading = false) }
            }
        }
    }

    fun clearSavedPassword() {
        prefs.setRememberedPassword("")
        _uiState.update { it.copy(rememberedPassword = "") }
    }

    fun signOut() {
        stopRealtime()
        viewModelScope.launch {
            supabaseClient.signOut()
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
                    community = CommunityState()
                )
            }
        }
    }

    fun updateSupabaseConfig(url: String, key: String): String {
        prefs.setSupabaseConfig(url, key)
        val cfg = supabaseClient.reloadConfig()
        _uiState.update { it.copy(supabaseConfig = cfg) }
        return "Supabase project updated. You can sign in now."
    }

    fun resetSupabaseConfig(): String {
        prefs.resetSupabaseConfig()
        val cfg = supabaseClient.reloadConfig()
        _uiState.update { it.copy(supabaseConfig = cfg) }
        return "Restored default project credentials."
    }

    fun setChristmasThemeEnabled(enabled: Boolean) {
        prefs.setChristmasThemeEnabled(enabled)
        _uiState.update { it.copy(christmasThemeEnabled = enabled) }
    }

    fun selectTab(tab: AppTab) {
        val emp = _uiState.value.currentEmployee ?: return
        val isAdminOnly = tab == AppTab.MONITOR || tab == AppTab.PAYROLL || tab == AppTab.ADMIN
        if (isAdminOnly && !emp.isAdmin) return
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.COMMUNITY) {
            communityController.markCommunityFeedSeen(emp)
        }
    }

    fun updateMonitorDate(date: String) {
        val next = date.trim().ifEmpty { TimeAndGeo.getTodayISO() }
        _uiState.update { it.copy(monitorDate = next) }
        if (_uiState.value.currentEmployee?.isAdmin == true) {
            viewModelScope.launch { loadAdminMonitorData(next) }
        }
    }

    suspend fun loadSelfData(emp: Employee) = coroutineScope {
        val balDef = async { runCatching { supabaseClient.getEmployeeLeaveBalance(emp.id) } }
        val histDef = async { runCatching { supabaseClient.fetchAttendanceForEmployee(emp.id, limit = 10) } }
        val locDef = async { runCatching { supabaseClient.fetchActiveWorkLocations() } }
        val bal = balDef.await()
        val hist = histDef.await()
        val locs = locDef.await()
        _uiState.update { prev ->
            prev.copy(
                leaveBalance = bal.getOrElse { prev.leaveBalance },
                recentHistory = hist.getOrElse { prev.recentHistory },
                activeLocations = locs.getOrElse { prev.activeLocations }
            )
        }
    }

    suspend fun loadAdminMonitorData(targetDate: String) {
        _uiState.update { it.copy(monitorLoading = true) }
        try {
            coroutineScope {
                val empDef = async { runCatching { supabaseClient.fetchAllEmployees() } }
                val attDef = async { runCatching { supabaseClient.fetchAttendanceForDate(targetDate) } }
                val empRes = empDef.await()
                val attRes = attDef.await()
                _uiState.update { prev ->
                    prev.copy(
                        allEmployees = empRes.getOrElse { prev.allEmployees },
                        monitorAttendance = attRes.getOrElse { prev.monitorAttendance },
                        lastSyncedAt = TimeAndGeo.nowIso(),
                        monitorLoading = false
                    )
                }
            }
        } catch (_: Throwable) {
            _uiState.update { it.copy(monitorLoading = false) }
        }
    }

    suspend fun loadCalendarAndLocations() = coroutineScope {
        val calDef = async { runCatching { supabaseClient.fetchMonthlyLeaveCalendar() } }
        val locDef = async { runCatching { supabaseClient.fetchAllWorkLocations() } }
        val salDef = async { runCatching { supabaseClient.fetchSalaryProfiles() } }

        val calRes = calDef.await()
        val locRes = locDef.await()
        val salRes = salDef.await()

        _uiState.update { prev ->
            val nextLocs = locRes.getOrElse { prev.allLocations }
            val nextProfiles = if (salRes.isSuccess && salRes.getOrThrow().isNotEmpty()) {
                salRes.getOrThrow().associateBy { it.employeeId }
            } else {
                prev.salaryProfiles
            }
            prev.copy(
                calendarRows = calRes.getOrElse { prev.calendarRows },
                allLocations = nextLocs,
                activeLocations = if (locRes.isSuccess) nextLocs.filter { it.isActive } else prev.activeLocations,
                salaryProfiles = nextProfiles
            )
        }
    }

    suspend fun refreshAll() {
        val emp = _uiState.value.currentEmployee ?: return
        coroutineScope {
            val s = async { loadSelfData(emp) }
            val c = async { communityController.loadCommunityData(emp) }
            if (emp.isAdmin) {
                val m = async { loadAdminMonitorData(_uiState.value.monitorDate) }
                val l = async { loadCalendarAndLocations() }
                m.await()
                l.await()
            }
            s.await()
            c.await()
        }
    }

    fun removeWorkLocationLocally(locationId: String) {
        _uiState.update { prev ->
            prev.copy(
                allLocations = prev.allLocations.filter { it.id != locationId },
                activeLocations = prev.activeLocations.filter { it.id != locationId }
            )
        }
    }

    fun updateSalaryProfileLocally(profile: SalaryProfile) {
        _uiState.update { prev ->
            val nextProfiles = prev.salaryProfiles + (profile.employeeId to profile)
            fun applyProfile(row: MonthlyReportRow): MonthlyReportRow =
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
            prev.copy(
                salaryProfiles = nextProfiles,
                payroll = prev.payroll.copy(rows = prev.payroll.rows.map(::applyProfile)),
                shortfallRows = prev.shortfallRows.map(::applyProfile)
            )
        }
    }

    fun recordShortfallAdjustmentLocally(adjustment: ShortfallAdjustment) {
        _uiState.update { prev ->
            val nextAdjustments = if (prev.shortfallMonthKey == adjustment.monthKey) {
                prev.shortfallAdjustments + (adjustment.employeeId to adjustment)
            } else {
                prev.shortfallAdjustments
            }
            fun applyAdj(row: MonthlyReportRow): MonthlyReportRow =
                if (row.employeeId == adjustment.employeeId) {
                    row.copy(
                        leaveBalance = adjustment.newLeaveBalance,
                        adjustedPayable = adjustment.adjustedPayable,
                        isShortfallAdjusted = true
                    )
                } else {
                    row
                }
            prev.copy(
                shortfallAdjustments = nextAdjustments,
                shortfallRows = prev.shortfallRows.map(::applyAdj),
                payroll = prev.payroll.copy(
                    rows = if (prev.payroll.monthKey == adjustment.monthKey) {
                        prev.payroll.rows.map(::applyAdj)
                    } else {
                        prev.payroll.rows
                    }
                )
            )
        }
    }

    // --- Punch Clock ---

    suspend fun verifyServerGeofence(coords: GpsCoords?): GeofenceResult {
        val locs = supabaseClient.fetchActiveWorkLocations()
        _uiState.update { it.copy(activeLocations = locs) }
        val result = TimeAndGeo.evaluateGeofence(coords, locs)
        if (!result.allowed) {
            throw IllegalStateException(
                "You are ${result.distanceM}m away from allowed location (${result.locName}). Allowed radius is ${result.radiusM}m."
            )
        }
        return result
    }

    suspend fun performCheckIn(coords: GpsCoords?, selfieBytes: ByteArray): GeofenceResult {
        val emp = _uiState.value.currentEmployee
            ?: throw IllegalStateException("Session expired. Please sign in again.")
        val locCheck = verifyServerGeofence(coords)
        val validCoords = coords!!
        val today = TimeAndGeo.getTodayISO()
        val filePath = "${emp.id}/${today}_checkin_${System.currentTimeMillis()}.jpg"
        supabaseClient.uploadSelfie(filePath, selfieBytes)
        supabaseClient.insertAttendanceCheckIn(
            employeeId = emp.id,
            attendanceDate = today,
            checkInTime = TimeAndGeo.nowIso(),
            lat = validCoords.lat,
            lng = validCoords.lng,
            accuracyM = validCoords.accuracyM,
            selfieUrl = filePath
        )
        refreshAll()
        return locCheck
    }

    suspend fun performCheckOut(
        todayRec: AttendanceRecord,
        coords: GpsCoords?,
        selfieBytes: ByteArray
    ): GeofenceResult {
        val emp = _uiState.value.currentEmployee
            ?: throw IllegalStateException("Session expired. Please sign in again.")
        val locCheck = verifyServerGeofence(coords)
        val validCoords = coords!!
        val today = TimeAndGeo.getTodayISO()
        val filePath = "${emp.id}/${today}_checkout_${System.currentTimeMillis()}.jpg"
        supabaseClient.uploadSelfie(filePath, selfieBytes)
        val combinedRemarks = listOfNotNull(
            todayRec.remarks?.trim()?.takeIf { it.isNotEmpty() },
            "Checkout GPS: ${validCoords.lat},${validCoords.lng} (±${validCoords.accuracyM}m)",
            "Checkout Selfie: $filePath"
        ).joinToString(" | ")
        supabaseClient.updateAttendanceCheckOut(
            recordId = todayRec.id,
            attendanceDate = today,
            checkOutTime = TimeAndGeo.nowIso(),
            remarks = combinedRemarks
        )
        refreshAll()
        return locCheck
    }

    private fun resolveEmployeeId(row: MonthlyReportRow): String? =
        row.employeeId?.trim()?.takeIf { it.isNotEmpty() }
            ?: _uiState.value.allEmployees.firstOrNull { it.employeeCode == row.employeeCode }?.id

    private fun mergeReportRow(
        row: MonthlyReportRow,
        profile: SalaryProfile?,
        adjustment: ShortfallAdjustment?
    ): MonthlyReportRow {
        val allowances = profile?.allowances ?: row.allowances
        val pf = profile?.pfDeduction ?: row.pfDeduction
        val gratuity = profile?.gratuityDeduction ?: row.gratuityDeduction
        val otherDed = profile?.otherDeductions ?: row.otherDeductions
        val monthlySal = if (profile != null && profile.monthlySalary > 0.0) {
            profile.monthlySalary
        } else {
            row.monthlySalary
        }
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

    // --- Monthly Summary ---

    fun loadMonthlySummary(monthKey: String) {
        val emp = _uiState.value.currentEmployee ?: return
        val targetMonth = monthKey.trim().ifEmpty { TimeAndGeo.getCurrentMonthIST() }
        viewModelScope.launch {
            _uiState.update { prev ->
                prev.copy(summary = prev.summary.copy(monthKey = targetMonth, loading = true, errorMsg = null))
            }
            try {
                var row = runCatching { supabaseClient.getMyMonthlySummary(targetMonth) }.getOrNull()
                if (row == null) {
                    val repRows = runCatching {
                        supabaseClient.getMonthlyReportAndPayroll(targetMonth, 1, 31)
                    }.getOrDefault(emptyList())
                    row = repRows.firstOrNull {
                        it.employeeId == emp.id || it.employeeCode == emp.employeeCode
                    }
                }

                val profiles = runCatching { supabaseClient.fetchSalaryProfiles() }.getOrDefault(emptyList())
                val adjustments = runCatching { supabaseClient.fetchShortfallAdjustments(targetMonth) }.getOrDefault(emptyList())
                val empProfile = profiles.firstOrNull { it.employeeId == emp.id }
                val empAdj = adjustments.firstOrNull { it.employeeId == emp.id }

                if (row == null) {
                    val bal = runCatching { supabaseClient.getEmployeeLeaveBalance(emp.id) }.getOrDefault(0.0)
                    val lastDay = TimeAndGeo.getDaysInMonth(targetMonth)
                    val startDate = "$targetMonth-01"
                    val endDate = "$targetMonth-${lastDay.toString().padStart(2, '0')}"
                    val attRows = runCatching {
                        supabaseClient.fetchAttendanceForEmployee(
                            employeeId = emp.id,
                            limit = 100,
                            startDate = startDate,
                            endDate = endDate
                        )
                    }.getOrDefault(emptyList())

                    var pDays = 0.0
                    var hDays = 0.0
                    var lDays = 0.0
                    var aDays = 0.0
                    for (item in attRows) {
                        when (item.status.lowercase()) {
                            "present" -> pDays += 1.0
                            "half_day" -> hDays += 0.5
                            "leave" -> lDays += 1.0
                            "absent" -> aDays += 1.0
                        }
                    }
                    _uiState.update { prev ->
                        prev.copy(
                            summary = MonthlySummaryState(
                                monthKey = targetMonth,
                                loading = false,
                                errorMsg = null,
                                attendance = "${TimeAndGeo.formatDayCount(pDays + hDays)}d",
                                leave = "${TimeAndGeo.formatDayCount(lDays)}d",
                                absent = "${TimeAndGeo.formatDayCount(aDays)}d",
                                balance = bal,
                                payout = "Admin Setup Pending",
                                detail = "Estimated payout for $targetMonth will appear once your salary profile is configured by an admin."
                            )
                        )
                    }
                } else {
                    val merged = mergeReportRow(row, empProfile, empAdj)
                    val attTotal = merged.presentDays + merged.halfDays * 0.5
                    val leaveTotal = if (merged.leaveDays > 0) merged.leaveDays else merged.paidLeaveUsed
                    val absentTotal = if (merged.unpaidLeaveDays > 0) merged.unpaidLeaveDays else (merged.absentDays ?: 0.0)
                    val basePayable = merged.effectiveBasePayable
                    val netPayable = merged.netPayable
                    val totalDeds = merged.totalDeductions

                    val detailParts = listOfNotNull(
                        "Month Rule: ${TimeAndGeo.formatDayCount(merged.holidayDays)}d",
                        "Payable: ${TimeAndGeo.formatDayCount(merged.payableDays)}d",
                        merged.monthlySalary.takeIf { it > 0 }?.let { "Monthly Rate: ${TimeAndGeo.formatInr(it)}" },
                        merged.adjustedPayable?.let { "Shortfall Adjusted: ${TimeAndGeo.formatInr(it)}" }
                    )

                    _uiState.update { prev ->
                        prev.copy(
                            summary = MonthlySummaryState(
                                monthKey = targetMonth,
                                loading = false,
                                errorMsg = null,
                                attendance = "${TimeAndGeo.formatDayCount(attTotal)}d",
                                leave = "${TimeAndGeo.formatDayCount(leaveTotal)}d",
                                absent = "${TimeAndGeo.formatDayCount(absentTotal)}d",
                                balance = merged.leaveBalance,
                                payout = if (netPayable > 0 || basePayable > 0) TimeAndGeo.formatInr(netPayable) else "Admin Setup Pending",
                                detail = detailParts.joinToString(" · "),
                                baseSalary = basePayable,
                                allowances = merged.allowances,
                                pfDeduction = merged.pfDeduction,
                                gratuityDeduction = merged.gratuityDeduction,
                                otherDeductions = merged.otherDeductions,
                                totalDeductions = totalDeds,
                                adjustedPayable = merged.adjustedPayable
                            )
                        )
                    }
                }
            } catch (err: Throwable) {
                _uiState.update { prev ->
                    prev.copy(
                        summary = prev.summary.copy(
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
        val targetMonth = monthKey.trim().ifEmpty { TimeAndGeo.getCurrentMonthIST() }
        viewModelScope.launch {
            _uiState.update { prev ->
                prev.copy(
                    payroll = prev.payroll.copy(
                        monthKey = targetMonth,
                        startDay = startDay,
                        endDay = endDay,
                        loading = true,
                        feedback = null
                    )
                )
            }
            try {
                coroutineScope {
                    val rowsDef = async { supabaseClient.getMonthlyReportAndPayroll(targetMonth, startDay, endDay) }
                    val profilesDef = async { runCatching { supabaseClient.fetchSalaryProfiles() }.getOrDefault(emptyList()) }
                    val adjsDef = async { runCatching { supabaseClient.fetchShortfallAdjustments(targetMonth) }.getOrDefault(emptyList()) }

                    val rawRows = rowsDef.await()
                    val profiles = profilesDef.await()
                    val adjustments = adjsDef.await()

                    val profMap = profiles.associateBy { it.employeeId }
                    val adjMap = adjustments.associateBy { it.employeeId }

                    val mergedRows = rawRows.map { row ->
                        val empId = resolveEmployeeId(row)
                        mergeReportRow(
                            row = row,
                            profile = empId?.let { profMap[it] },
                            adjustment = empId?.let { adjMap[it] }
                        )
                    }

                    val totalNet = mergedRows.sumOf { it.netPayable }
                    val fb = if (mergedRows.isEmpty()) {
                        FeedbackMessage("No attendance or payroll rows found for $targetMonth.", isError = false)
                    } else {
                        FeedbackMessage("Loaded ${mergedRows.size} staff payroll rows · Total Net: ${TimeAndGeo.formatInr(totalNet)}", isError = false)
                    }

                    _uiState.update { prev ->
                        prev.copy(
                            payroll = PayrollState(
                                monthKey = targetMonth,
                                startDay = startDay,
                                endDay = endDay,
                                rows = mergedRows,
                                loading = false,
                                feedback = fb
                            ),
                            salaryProfiles = if (profMap.isNotEmpty()) profMap else prev.salaryProfiles
                        )
                    }
                }
            } catch (err: Throwable) {
                _uiState.update { prev ->
                    prev.copy(
                        payroll = prev.payroll.copy(
                            loading = false,
                            feedback = FeedbackMessage(err.message ?: "Failed to load payroll.", isError = true)
                        )
                    )
                }
            }
        }
    }

    // --- Shortfall ---

    suspend fun loadShortfallReport(monthKey: String): String? {
        val targetMonth = monthKey.trim().ifEmpty { TimeAndGeo.getCurrentMonthIST() }
        _uiState.update { it.copy(shortfallLoading = true, shortfallMonthKey = targetMonth) }
        return try {
            coroutineScope {
                val rowsDef = async { supabaseClient.getMonthlyReportAndPayroll(targetMonth, 1, 31) }
                val profilesDef = async { runCatching { supabaseClient.fetchSalaryProfiles() }.getOrDefault(emptyList()) }
                val adjsDef = async { runCatching { supabaseClient.fetchShortfallAdjustments(targetMonth) }.getOrDefault(emptyList()) }

                val rawRows = rowsDef.await()
                val profiles = profilesDef.await()
                val adjustments = adjsDef.await()

                val profMap = profiles.associateBy { it.employeeId }
                val adjMap = adjustments.associateBy { it.employeeId }

                val mergedRows = rawRows.map { row ->
                    val empId = resolveEmployeeId(row)
                    mergeReportRow(
                        row = row,
                        profile = empId?.let { profMap[it] },
                        adjustment = empId?.let { adjMap[it] }
                    )
                }

                _uiState.update { prev ->
                    prev.copy(
                        shortfallRows = mergedRows,
                        shortfallAdjustments = adjMap,
                        salaryProfiles = if (profMap.isNotEmpty()) profMap else prev.salaryProfiles,
                        shortfallLoading = false
                    )
                }
                null
            }
        } catch (err: Throwable) {
            _uiState.update { it.copy(shortfallLoading = false) }
            err.message ?: "Failed to load shortfall data."
        }
    }

    // --- Community Facade Wrappers for Compose Callbacks ---

    fun clearCommunityFeedback() = communityController.clearFeedback()
    fun dismissAcknowledgePopup(id: String) = communityController.dismissAcknowledgePopup(id)

    fun acknowledgeAnnouncement(id: String) {
        viewModelScope.launch { communityController.acknowledgeAnnouncement(id) }
    }

    fun sendCommunityMessage(text: String, attachment: PendingAttachment?, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = communityController.sendCommunityMessage(text, attachment)
            onComplete(ok)
        }
    }

    suspend fun postAnnouncement(
        title: String,
        body: String,
        isPinned: Boolean,
        scheduledAtIso: String?,
        attachment: PendingAttachment?
    ): Boolean = communityController.postAnnouncement(title, body, isPinned, scheduledAtIso, attachment)

    fun toggleAnnouncementPin(announcement: Announcement) {
        viewModelScope.launch { communityController.toggleAnnouncementPin(announcement) }
    }

    fun deleteAnnouncement(announcement: Announcement) {
        viewModelScope.launch { communityController.deleteAnnouncement(announcement) }
    }

    fun toggleMessagePin(message: CommunityMessage) {
        viewModelScope.launch { communityController.toggleMessagePin(message) }
    }

    suspend fun deleteMessage(message: CommunityMessage): Boolean =
        communityController.deleteMessage(message)

    fun blockUser(targetEmployee: Employee, reason: String?) {
        viewModelScope.launch { communityController.blockUser(targetEmployee, reason) }
    }

    fun unblockUser(employeeId: String, employeeName: String) {
        viewModelScope.launch { communityController.unblockUser(employeeId, employeeName) }
    }

    fun setExpiryHours(hours: Int) {
        viewModelScope.launch { communityController.setExpiryHours(hours) }
    }

    suspend fun sendPersonalDm(
        recipient: Employee,
        content: String,
        attachment: PendingAttachment?
    ): Boolean = communityController.sendPersonalDm(recipient, content, attachment)

    fun markPersonalMessageRead(messageId: String) {
        viewModelScope.launch { communityController.markPersonalMessageRead(messageId) }
    }

    fun markAllUnreadDmsRead() {
        viewModelScope.launch { communityController.markAllUnreadDmsRead() }
    }

    suspend fun deletePersonalDm(dm: PersonalMessage): Boolean =
        communityController.deletePersonalDm(dm)

    fun refreshAuditLogs() {
        viewModelScope.launch { communityController.refreshAuditLogs() }
    }
}
