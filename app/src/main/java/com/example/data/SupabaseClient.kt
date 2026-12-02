package com.example.data

import com.example.model.AttendanceRecord
import com.example.model.AuthSession
import com.example.model.Employee
import com.example.model.MonthlyLeaveCalendarRow
import com.example.model.MonthlyReportRow
import com.example.model.RealtimeStatus
import com.example.model.SalaryProfile
import com.example.model.ShortfallAdjustment
import com.example.model.SupabaseConfigState
import com.example.model.WorkLocation
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class SupabaseException(message: String, val statusCode: Int? = null) : Exception(message)

@Serializable
private data class SupabaseErrorBody(
    val message: String? = null,
    val msg: String? = null,
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    val details: String? = null,
    val hint: String? = null,
    val code: String? = null
)

@Serializable
private data class AuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String = "",
    val user: AuthUserDto
)

@Serializable
private data class AuthUserDto(
    val id: String,
    val email: String? = null
)

data class RealtimePostgresChange(
    val eventType: String,
    val table: String,
    val commitTimestamp: String?,
    val newRecord: AttendanceRecord?,
    val oldRecordId: String?,
    val oldEmployeeId: String?
)

class SupabaseClient(private val prefs: AppPreferences) {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    internal val httpClient = HttpClient(OkHttp) {
        engine {
            config {
                pingInterval(25, TimeUnit.SECONDS)
                connectTimeout(20, TimeUnit.SECONDS)
                readTimeout(30, TimeUnit.SECONDS)
            }
        }
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 20_000
        }
        install(WebSockets)
    }

    private val refreshMutex = Mutex()

    @Volatile
    private var cachedConfig: SupabaseConfigState? = null

    @Volatile
    private var cachedSession: AuthSession? = null

    suspend fun getConfig(): SupabaseConfigState {
        return cachedConfig ?: prefs.getSupabaseConfig().also { cachedConfig = it }
    }

    suspend fun reloadConfig(): SupabaseConfigState {
        return prefs.getSupabaseConfig().also { cachedConfig = it }
    }

    suspend fun getSession(): AuthSession? {
        return cachedSession ?: prefs.getAuthSession().also { cachedSession = it }
    }

    private suspend fun saveSession(session: AuthSession) {
        cachedSession = session
        prefs.saveAuthSession(session)
    }

    suspend fun clearSession() {
        cachedSession = null
        prefs.clearAuthSession()
    }

    internal fun HttpRequestBuilder.applySupabaseHeaders(
        config: SupabaseConfigState,
        accessToken: String?
    ) {
        header("apikey", config.key)
        header(HttpHeaders.Authorization, "Bearer ${accessToken ?: config.key}")
    }

    internal suspend fun parseError(response: HttpResponse): String {
        val text = runCatching { response.bodyAsText() }.getOrDefault("")
        if (text.isBlank()) return "HTTP ${response.status.value} ${response.status.description}"
        val parsed = runCatching { json.decodeFromString<SupabaseErrorBody>(text) }.getOrNull()
        if (parsed != null) {
            val parts = listOfNotNull(
                parsed.message?.takeIf { it.isNotBlank() },
                parsed.msg?.takeIf { it.isNotBlank() },
                parsed.errorDescription?.takeIf { it.isNotBlank() },
                parsed.error?.takeIf { it.isNotBlank() },
                parsed.details?.takeIf { it.isNotBlank() }?.let { "Details: $it" },
                parsed.hint?.takeIf { it.isNotBlank() }?.let { "Hint: $it" },
                parsed.code?.takeIf { it.isNotBlank() }?.let { "Code: $it" }
            ).distinct()
            if (parts.isNotEmpty()) return parts.joinToString(" | ")
        }
        return text
    }

    internal suspend fun executeWithAuthRetry(block: suspend (SupabaseConfigState, String?) -> HttpResponse): HttpResponse {
        val config = getConfig()
        val session = getSession()
        val response = block(config, session?.accessToken)
        if (response.status == HttpStatusCode.Unauthorized && session?.refreshToken?.isNotBlank() == true) {
            val refreshed = refreshSession(config, session.refreshToken)
            if (refreshed != null) {
                return block(config, refreshed.accessToken)
            }
        }
        return response
    }

    private suspend fun refreshSession(config: SupabaseConfigState, refreshToken: String): AuthSession? {
        return refreshMutex.withLock {
            val latest = cachedSession
            if (latest != null && latest.refreshToken != refreshToken) {
                return@withLock latest
            }
            val resp = runCatching {
                httpClient.post("${config.url}/auth/v1/token?grant_type=refresh_token") {
                    header("apikey", config.key)
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject { put("refresh_token", refreshToken) })
                }
            }.getOrNull() ?: return@withLock null

            if (!resp.status.isSuccess()) {
                clearSession()
                return@withLock null
            }
            val bodyText = resp.bodyAsText()
            val dto = runCatching { json.decodeFromString<AuthTokenResponse>(bodyText) }.getOrNull()
                ?: return@withLock null
            val newSession = AuthSession(
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken.ifBlank { refreshToken },
                userId = dto.user.id,
                email = dto.user.email
            )
            saveSession(newSession)
            newSession
        }
    }

    // --- Auth ---

    suspend fun signInWithPassword(email: String, password: String): AuthSession {
        val config = getConfig()
        val resp = httpClient.post("${config.url}/auth/v1/token?grant_type=password") {
            header("apikey", config.key)
            contentType(ContentType.Application.Json)
            setBody(
                buildJsonObject {
                    put("email", email.trim())
                    put("password", password)
                }
            )
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        val dto = json.decodeFromString<AuthTokenResponse>(resp.bodyAsText())
        val session = AuthSession(
            accessToken = dto.accessToken,
            refreshToken = dto.refreshToken,
            userId = dto.user.id,
            email = dto.user.email
        )
        saveSession(session)
        return session
    }

    suspend fun getCurrentAuthUserId(): String? {
        val session = getSession() ?: return null
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/auth/v1/user") {
                applySupabaseHeaders(config, token)
            }
        }
        if (!resp.status.isSuccess()) {
            if (resp.status == HttpStatusCode.Unauthorized) clearSession()
            return null
        }
        val user = runCatching { json.decodeFromString<AuthUserDto>(resp.bodyAsText()) }.getOrNull()
        return user?.id ?: session.userId
    }

    suspend fun signOut() {
        val config = getConfig()
        val token = getSession()?.accessToken
        if (!token.isNullOrBlank()) {
            runCatching {
                httpClient.post("${config.url}/auth/v1/logout") {
                    applySupabaseHeaders(config, token)
                }
            }
        }
        clearSession()
    }

    // --- Employees ---

    suspend fun fetchEmployeeByAuthUserId(authUserId: String): Employee? {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/employees") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
                parameter("auth_user_id", "eq.$authUserId")
                parameter("limit", "1")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        val list = json.decodeFromString<List<Employee>>(resp.bodyAsText())
        return list.firstOrNull()
    }

    suspend fun fetchAllEmployees(): List<Employee> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/employees") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
                parameter("order", "employee_code.asc")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        return json.decodeFromString(resp.bodyAsText())
    }

    // --- Attendance ---

    suspend fun fetchAttendanceForEmployee(
        employeeId: String,
        limit: Int = 10,
        startDate: String? = null,
        endDate: String? = null,
        statusFilter: String? = null
    ): List<AttendanceRecord> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/attendance") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
                parameter("employee_id", "eq.$employeeId")
                if (!statusFilter.isNullOrBlank() && statusFilter != "all") {
                    parameter("status", "eq.$statusFilter")
                }
                if (!startDate.isNullOrBlank()) {
                    parameter("attendance_date", "gte.$startDate")
                }
                if (!endDate.isNullOrBlank()) {
                    parameter("attendance_date", "lte.$endDate")
                }
                parameter("order", "attendance_date.desc")
                parameter("limit", limit.toString())
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        return json.decodeFromString(resp.bodyAsText())
    }

    suspend fun fetchAttendanceForDate(targetDate: String): List<AttendanceRecord> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/attendance") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
                parameter("attendance_date", "eq.$targetDate")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        return json.decodeFromString(resp.bodyAsText())
    }

    suspend fun insertAttendanceCheckIn(
        employeeId: String,
        attendanceDate: String,
        checkInTime: String,
        lat: Double,
        lng: Double,
        accuracyM: Double,
        selfieUrl: String
    ) {
        val payload = buildJsonObject {
            put("employee_id", employeeId)
            put("attendance_date", attendanceDate)
            put("check_in_time", checkInTime)
            put("lat", lat)
            put("lng", lng)
            put("accuracy_m", accuracyM)
            put("selfie_url", selfieUrl)
            put("status", "present")
            put("marked_via", "self")
        }
        val resp = executeWithAuthRetry { config, token ->
            httpClient.post("${config.url}/rest/v1/attendance") {
                applySupabaseHeaders(config, token)
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
    }

    suspend fun updateAttendanceCheckOut(
        recordId: String,
        attendanceDate: String,
        checkOutTime: String,
        remarks: String
    ) {
        val payload = buildJsonObject {
            put("check_out_time", checkOutTime)
            put("remarks", remarks)
        }
        val resp = executeWithAuthRetry { config, token ->
            httpClient.patch("${config.url}/rest/v1/attendance") {
                applySupabaseHeaders(config, token)
                contentType(ContentType.Application.Json)
                header("Prefer", "return=minimal")
                parameter("id", "eq.$recordId")
                parameter("attendance_date", "eq.$attendanceDate")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
    }

    // --- Work Locations ---

    suspend fun fetchActiveWorkLocations(): List<WorkLocation> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/work_locations") {
                applySupabaseHeaders(config, token)
                parameter("select", "id,name,lat,lng,radius_m,is_active")
                parameter("is_active", "eq.true")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        return json.decodeFromString(resp.bodyAsText())
    }

    suspend fun fetchAllWorkLocations(): List<WorkLocation> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/work_locations") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
                parameter("order", "name.asc")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        return json.decodeFromString(resp.bodyAsText())
    }

    suspend fun saveWorkLocation(
        editId: String?,
        name: String,
        lat: Double,
        lng: Double,
        radiusM: Int,
        isActive: Boolean
    ) {
        val payload = buildJsonObject {
            put("name", name)
            put("lat", lat)
            put("lng", lng)
            put("radius_m", radiusM)
            put("is_active", isActive)
        }
        val resp = executeWithAuthRetry { config, token ->
            if (!editId.isNullOrBlank()) {
                httpClient.patch("${config.url}/rest/v1/work_locations") {
                    applySupabaseHeaders(config, token)
                    contentType(ContentType.Application.Json)
                    header("Prefer", "return=minimal")
                    parameter("id", "eq.$editId")
                    setBody(payload)
                }
            } else {
                httpClient.post("${config.url}/rest/v1/work_locations") {
                    applySupabaseHeaders(config, token)
                    contentType(ContentType.Application.Json)
                    header("Prefer", "return=minimal")
                    setBody(payload)
                }
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
    }

    suspend fun deleteWorkLocation(id: String) {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.delete("${config.url}/rest/v1/work_locations") {
                applySupabaseHeaders(config, token)
                parameter("id", "eq.$id")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
    }

    // --- Monthly Leave Calendar ---

    suspend fun fetchMonthlyLeaveCalendar(): List<MonthlyLeaveCalendarRow> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/monthly_leave_calendar") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
                parameter("order", "month_key.desc")
                parameter("limit", "12")
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        return json.decodeFromString(resp.bodyAsText())
    }

    // --- RPC Helpers ---

    private suspend fun callRpcRaw(fnName: String, body: JsonObject): JsonElement {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.post("${config.url}/rest/v1/rpc/$fnName") {
                applySupabaseHeaders(config, token)
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
        val text = resp.bodyAsText().trim()
        if (text.isBlank()) return JsonNull
        return json.parseToJsonElement(text)
    }

    suspend fun getEmployeeLeaveBalance(employeeId: String): Double {
        val el = callRpcRaw(
            "get_employee_leave_balance",
            buildJsonObject { put("p_employee_id", employeeId) }
        )
        return (el as? JsonPrimitive)?.doubleOrNull ?: 0.0
    }

    suspend fun getMyMonthlySummary(monthKey: String): MonthlyReportRow? {
        val el = callRpcRaw(
            "get_my_monthly_summary",
            buildJsonObject { put("p_month", monthKey) }
        )
        return when (el) {
            is JsonArray -> el.firstOrNull()?.let { json.decodeFromJsonElement<MonthlyReportRow>(it) }
            is JsonObject -> json.decodeFromJsonElement<MonthlyReportRow>(el)
            else -> null
        }
    }

    suspend fun getMonthlyReportAndPayroll(
        monthKey: String,
        windowStartDay: Int = 1,
        windowEndDay: Int = 31
    ): List<MonthlyReportRow> {
        val el = callRpcRaw(
            "get_monthly_report_and_payroll",
            buildJsonObject {
                put("p_month", monthKey)
                put("p_window_start_day", windowStartDay)
                put("p_window_end_day", windowEndDay)
            }
        )
        return when (el) {
            is JsonArray -> json.decodeFromJsonElement(el)
            else -> emptyList()
        }
    }

    suspend fun adminUpsertEmployee(
        id: String?,
        employeeCode: String,
        fullName: String,
        role: String,
        joiningDate: String?,
        authUserId: String?,
        isActive: Boolean,
        reason: String
    ) {
        callRpcRaw(
            "admin_upsert_employee",
            buildJsonObject {
                if (id.isNullOrBlank()) put("p_id", JsonNull) else put("p_id", id)
                put("p_employee_code", employeeCode)
                put("p_full_name", fullName)
                put("p_role", role)
                if (joiningDate.isNullOrBlank()) put("p_joining_date", JsonNull) else put("p_joining_date", joiningDate)
                if (authUserId.isNullOrBlank()) put("p_auth_user_id", JsonNull) else put("p_auth_user_id", authUserId)
                put("p_is_active", isActive)
                put("p_reason", reason)
            }
        )
    }

    suspend fun adminDeleteEmployee(id: String, reason: String) {
        callRpcRaw(
            "admin_delete_employee",
            buildJsonObject {
                put("p_id", id)
                put("p_reason", reason)
            }
        )
    }

    suspend fun adminUpsertAttendance(
        id: String?,
        employeeId: String,
        attendanceDate: String,
        checkInTime: String?,
        checkOutTime: String?,
        status: String,
        remarks: String?,
        reason: String,
        actionById: String? = null,
        actionByName: String? = null,
        actionByCode: String? = null,
        actionByRole: String? = null,
        actionType: String? = null,
        actionLabel: String? = null,
        actionAt: String? = null
    ) {
        callRpcRaw(
            "admin_upsert_attendance",
            buildJsonObject {
                if (id.isNullOrBlank()) put("p_id", JsonNull) else put("p_id", id)
                put("p_employee_id", employeeId)
                put("p_attendance_date", attendanceDate)
                if (checkInTime.isNullOrBlank()) put("p_check_in_time", JsonNull) else put("p_check_in_time", checkInTime)
                if (checkOutTime.isNullOrBlank()) put("p_check_out_time", JsonNull) else put("p_check_out_time", checkOutTime)
                put("p_status", status)
                if (remarks.isNullOrBlank()) put("p_remarks", JsonNull) else put("p_remarks", remarks)
                put("p_reason", reason)
            }
        )
        if (!actionLabel.isNullOrBlank() || !actionByName.isNullOrBlank() || !actionById.isNullOrBlank()) {
            runCatching {
                val payload = buildJsonObject {
                    if (!actionById.isNullOrBlank()) put("action_by_id", actionById)
                    if (!actionByName.isNullOrBlank()) put("action_by_name", actionByName)
                    if (!actionByCode.isNullOrBlank()) put("action_by_code", actionByCode)
                    if (!actionByRole.isNullOrBlank()) put("action_by_role", actionByRole)
                    if (!actionType.isNullOrBlank()) put("action_type", actionType)
                    if (!actionLabel.isNullOrBlank()) put("action_label", actionLabel)
                    if (!actionAt.isNullOrBlank()) put("action_at", actionAt)
                }
                executeWithAuthRetry { config, token ->
                    httpClient.patch("${config.url}/rest/v1/attendance") {
                        applySupabaseHeaders(config, token)
                        contentType(ContentType.Application.Json)
                        header("Prefer", "return=minimal")
                        if (!id.isNullOrBlank()) {
                            parameter("id", "eq.$id")
                        } else {
                            parameter("employee_id", "eq.$employeeId")
                            parameter("attendance_date", "eq.$attendanceDate")
                        }
                        setBody(payload)
                    }
                }
            }
        }
    }

    suspend fun adminAdjustLeave(
        employeeId: String,
        deltaDays: Double,
        reason: String,
        entryType: String = "manual_adjustment"
    ) {
        callRpcRaw(
            "admin_adjust_leave",
            buildJsonObject {
                put("p_employee_id", employeeId)
                put("p_delta_days", deltaDays)
                put("p_reason", reason)
                put("p_entry_type", entryType)
            }
        )
    }

    suspend fun adminSetSalaryProfile(
        employeeId: String,
        monthlySalary: Double,
        monthlyLeaveQuota: Double = 1.5,
        reason: String,
        allowances: Double = 0.0,
        pfDeduction: Double = 0.0,
        gratuityDeduction: Double = 0.0,
        otherDeductions: Double = 0.0
    ) {
        callRpcRaw(
            "admin_set_salary_profile",
            buildJsonObject {
                put("p_employee_id", employeeId)
                put("p_monthly_salary", monthlySalary)
                put("p_monthly_leave_quota", monthlyLeaveQuota)
                put("p_reason", reason)
            }
        )
        val netSalary = (monthlySalary + allowances - pfDeduction - gratuityDeduction - otherDeductions)
            .coerceAtLeast(0.0)
        runCatching {
            executeWithAuthRetry { config, token ->
                httpClient.patch("${config.url}/rest/v1/salary_profiles") {
                    applySupabaseHeaders(config, token)
                    contentType(ContentType.Application.Json)
                    header("Prefer", "return=minimal")
                    parameter("employee_id", "eq.$employeeId")
                    setBody(
                        buildJsonObject {
                            put("allowances", allowances)
                            put("pf_deduction", pfDeduction)
                            put("gratuity_deduction", gratuityDeduction)
                            put("other_deductions", otherDeductions)
                            put("net_salary", netSalary)
                        }
                    )
                }
            }
        }
    }

    suspend fun fetchSalaryProfiles(): List<SalaryProfile> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/salary_profiles") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
            }
        }
        if (!resp.status.isSuccess()) return emptyList()
        return runCatching { json.decodeFromString<List<SalaryProfile>>(resp.bodyAsText()) }.getOrDefault(emptyList())
    }

    suspend fun fetchShortfallAdjustments(monthKey: String): List<ShortfallAdjustment> {
        val resp = executeWithAuthRetry { config, token ->
            httpClient.get("${config.url}/rest/v1/monthly_shortfall_adjustments") {
                applySupabaseHeaders(config, token)
                parameter("select", "*")
                parameter("month_key", "eq.$monthKey")
            }
        }
        if (!resp.status.isSuccess()) return emptyList()
        return runCatching { json.decodeFromString<List<ShortfallAdjustment>>(resp.bodyAsText()) }.getOrDefault(emptyList())
    }

    suspend fun saveShortfallAdjustment(adjustment: ShortfallAdjustment) {
        val payload = buildJsonObject {
            put("month_key", adjustment.monthKey)
            put("employee_id", adjustment.employeeId)
            put("leave_delta", adjustment.leaveDelta)
            put("previous_leave_balance", adjustment.previousLeaveBalance)
            put("new_leave_balance", adjustment.newLeaveBalance)
            put("original_payable", adjustment.originalPayable)
            put("adjusted_payable", adjustment.adjustedPayable)
            if (adjustment.reason.isNullOrBlank()) put("reason", JsonNull) else put("reason", adjustment.reason)
            if (adjustment.adjustedByName.isNullOrBlank()) put("adjusted_by_name", JsonNull) else put("adjusted_by_name", adjustment.adjustedByName)
            put("adjusted_at", adjustment.adjustedAt.ifBlank { java.time.Instant.now().toString() })
        }
        val resp = executeWithAuthRetry { config, token ->
            httpClient.post("${config.url}/rest/v1/monthly_shortfall_adjustments") {
                applySupabaseHeaders(config, token)
                contentType(ContentType.Application.Json)
                header("Prefer", "resolution=merge-duplicates,return=minimal")
                parameter("on_conflict", "month_key,employee_id")
                setBody(payload)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException(parseError(resp), resp.status.value)
        }
    }

    suspend fun adminSetMonthLeaveQuota(
        monthKey: String,
        allowedLeaves: Double,
        notes: String?
    ) {
        callRpcRaw(
            "admin_set_month_leave_quota",
            buildJsonObject {
                put("p_month", monthKey)
                put("p_allowed_leaves", allowedLeaves)
                if (notes.isNullOrBlank()) put("p_notes", JsonNull) else put("p_notes", notes)
            }
        )
    }

    // --- Storage ---

    suspend fun uploadSelfie(filePath: String, jpegBytes: ByteArray): String {
        val resp = executeWithAuthRetry { config, token ->
            val encodedPath = filePath.split("/").joinToString("/") {
                URLEncoder.encode(it, "UTF-8").replace("+", "%20")
            }
            httpClient.post("${config.url}/storage/v1/object/selfies/$encodedPath") {
                applySupabaseHeaders(config, token)
                contentType(ContentType.Image.JPEG)
                header("x-upsert", "false")
                setBody(jpegBytes)
            }
        }
        if (!resp.status.isSuccess()) {
            throw SupabaseException("Selfie upload failed: ${parseError(resp)}", resp.status.value)
        }
        return filePath
    }

    suspend fun createSignedSelfieUrl(filePath: String, expiresInSeconds: Int = 180): String? {
        val config = getConfig()
        val encodedPath = filePath.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val resp = executeWithAuthRetry { cfg, token ->
            httpClient.post("${cfg.url}/storage/v1/object/sign/selfies/$encodedPath") {
                applySupabaseHeaders(cfg, token)
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject { put("expiresIn", expiresInSeconds) })
            }
        }
        if (!resp.status.isSuccess()) return null
        val obj = runCatching { json.parseToJsonElement(resp.bodyAsText()).jsonObject }.getOrNull() ?: return null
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

    // --- Supabase Realtime WebSocket (Phoenix Channels v1) ---

    fun startRealtime(
        scope: CoroutineScope,
        employeeId: String,
        onStatusChanged: (RealtimeStatus) -> Unit,
        onAttendanceChange: (RealtimePostgresChange) -> Unit,
        onEmployeesChange: () -> Unit,
        onCommunityTableChange: (String) -> Unit = {}
    ): Job {
        val refCounter = AtomicInteger(1)
        return scope.launch {
            var backoffMs = 2000L
            while (isActive) {
                val config = getConfig()
                val session = getSession()
                if (session == null) {
                    onStatusChanged(RealtimeStatus.OFFLINE)
                    return@launch
                }

                onStatusChanged(RealtimeStatus.CONNECTING)
                val wsBase = config.url
                    .replaceFirst("https://", "wss://")
                    .replaceFirst("http://", "ws://")
                val wsUrl = "$wsBase/realtime/v1/websocket?apikey=${URLEncoder.encode(config.key, "UTF-8")}&vsn=1.0.0"
                val topic = "realtime:attenddesk-realtime-$employeeId"

                try {
                    httpClient.webSocket(urlString = wsUrl) {
                        val joinRef = refCounter.getAndIncrement().toString()
                        val joinPayload = buildJsonObject {
                            put("topic", topic)
                            put("event", "phx_join")
                            put("ref", joinRef)
                            put(
                                "payload",
                                buildJsonObject {
                                    put("access_token", session.accessToken)
                                    put(
                                        "config",
                                        buildJsonObject {
                                            put(
                                                "broadcast",
                                                buildJsonObject {
                                                    put("ack", false)
                                                    put("self", false)
                                                }
                                            )
                                            put("presence", buildJsonObject { put("key", "") })
                                            put(
                                                "postgres_changes",
                                                JsonArray(
                                                    listOf(
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "attendance")
                                                        },
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "employees")
                                                        },
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "announcements")
                                                        },
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "announcement_reads")
                                                        },
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "community_messages")
                                                        },
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "personal_messages")
                                                        },
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "blocked_users")
                                                        },
                                                        buildJsonObject {
                                                            put("event", "*")
                                                            put("schema", "public")
                                                            put("table", "chat_settings")
                                                        }
                                                    )
                                                )
                                            )
                                        }
                                    )
                                }
                            )
                        }
                        send(Frame.Text(joinPayload.toString()))

                        val heartbeatJob = launch {
                            while (isActive) {
                                delay(25_000)
                                val hb = buildJsonObject {
                                    put("topic", "phoenix")
                                    put("event", "heartbeat")
                                    put("payload", buildJsonObject {})
                                    put("ref", refCounter.getAndIncrement().toString())
                                }
                                send(Frame.Text(hb.toString()))
                            }
                        }

                        try {
                            for (frame in incoming) {
                                if (frame is Frame.Text) {
                                    val msgObj = runCatching {
                                        json.parseToJsonElement(frame.readText()).jsonObject
                                    }.getOrNull() ?: continue

                                    val event = msgObj["event"]?.jsonPrimitive?.content ?: continue
                                    val msgRef = msgObj["ref"]?.jsonPrimitive?.content
                                    val payloadObj = msgObj["payload"] as? JsonObject

                                    if (event == "phx_reply" && msgRef == joinRef) {
                                        val status = payloadObj?.get("status")?.jsonPrimitive?.content
                                        if (status == "ok") {
                                            backoffMs = 2000L
                                            onStatusChanged(RealtimeStatus.LIVE)
                                        } else {
                                            onStatusChanged(RealtimeStatus.ERROR)
                                        }
                                    } else if (event == "postgres_changes" && payloadObj != null) {
                                        val dataObj = payloadObj["data"] as? JsonObject ?: continue
                                        val table = dataObj["table"]?.jsonPrimitive?.content ?: continue
                                        val changeType = dataObj["type"]?.jsonPrimitive?.content ?: continue
                                        val commitTs = dataObj["commit_timestamp"]?.jsonPrimitive?.content

                                        if (table == "employees") {
                                            onEmployeesChange()
                                        } else if (table == "attendance") {
                                            val newRec = (dataObj["record"] as? JsonObject)?.let {
                                                runCatching { json.decodeFromJsonElement<AttendanceRecord>(it) }.getOrNull()
                                            }
                                            val oldObj = dataObj["old_record"] as? JsonObject
                                            val oldId = oldObj?.get("id")?.jsonPrimitive?.content
                                            val oldEmpId = oldObj?.get("employee_id")?.jsonPrimitive?.content
                                            onAttendanceChange(
                                                RealtimePostgresChange(
                                                    eventType = changeType,
                                                    table = table,
                                                    commitTimestamp = commitTs,
                                                    newRecord = newRec,
                                                    oldRecordId = oldId,
                                                    oldEmployeeId = oldEmpId
                                                )
                                            )
                                        } else if (table in setOf(
                                                "announcements",
                                                "announcement_reads",
                                                "community_messages",
                                                "personal_messages",
                                                "blocked_users",
                                                "chat_settings"
                                            )
                                        ) {
                                            onCommunityTableChange(table)
                                        }
                                    }
                                }
                            }
                        } finally {
                            heartbeatJob.cancel()
                        }
                    }
                    onStatusChanged(RealtimeStatus.OFFLINE)
                } catch (ce: CancellationException) {
                    onStatusChanged(RealtimeStatus.OFFLINE)
                    throw ce
                } catch (_: Throwable) {
                    onStatusChanged(RealtimeStatus.ERROR)
                }

                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
        }
    }
}
