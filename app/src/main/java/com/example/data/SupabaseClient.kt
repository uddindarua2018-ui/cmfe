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
import com.example.util.TimeAndGeo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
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
private data class AuthTokenUserDto(
    val id: String = "",
    val email: String? = null
)

@Serializable
private data class AuthTokenResponseDto(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String? = null,
    val user: AuthTokenUserDto = AuthTokenUserDto()
)

@Serializable
private data class SignedUrlDto(
    val signedURL: String? = null,
    val signedUrl: String? = null
)

data class RealtimePostgresChange(
    val eventType: String,
    val table: String,
    val commitTimestamp: String? = null,
    val newRecord: AttendanceRecord? = null,
    val oldRecordId: String? = null,
    val oldEmployeeId: String? = null
)

interface RealtimeHandlers {
    val employeeId: String
    fun onStatusChanged(status: RealtimeStatus)
    fun onAttendanceChange(change: RealtimePostgresChange)
    fun onEmployeesChange()
    fun onCommunityTableChange(table: String)
}

class SupabaseClient(private val prefs: AppPreferences) {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val refreshMutex = Mutex()
    @Volatile private var cachedConfig: SupabaseConfigState? = null
    @Volatile private var cachedSession: AuthSession? = null

    fun getConfig(): SupabaseConfigState {
        return cachedConfig ?: prefs.getSupabaseConfig().also { cachedConfig = it }
    }

    fun reloadConfig(): SupabaseConfigState {
        return prefs.getSupabaseConfig().also { cachedConfig = it }
    }

    fun getSession(): AuthSession? {
        return cachedSession ?: prefs.getAuthSession().also { cachedSession = it }
    }

    private fun saveSession(session: AuthSession) {
        cachedSession = session
        prefs.setAuthSession(session)
    }

    fun clearSession() {
        cachedSession = null
        prefs.setAuthSession(null)
    }

    fun applyAuthHeaders(
        builder: Request.Builder,
        config: SupabaseConfigState,
        accessToken: String?,
        extraHeaders: Map<String, String> = emptyMap()
    ): Request.Builder {
        builder.header("apikey", config.key)
        builder.header("Authorization", "Bearer ${accessToken ?: config.key}")
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        return builder
    }

    fun parseError(statusCode: Int, statusMessage: String, bodyText: String): String {
        if (bodyText.isBlank()) {
            return "HTTP $statusCode $statusMessage".trim()
        }
        return runCatching {
            val parsed = json.decodeFromString<SupabaseErrorBody>(bodyText)
            val parts = listOfNotNull(
                parsed.message?.trim()?.takeIf { it.isNotEmpty() },
                parsed.msg?.trim()?.takeIf { it.isNotEmpty() },
                parsed.errorDescription?.trim()?.takeIf { it.isNotEmpty() },
                parsed.error?.trim()?.takeIf { it.isNotEmpty() },
                parsed.details?.trim()?.takeIf { it.isNotEmpty() }?.let { "Details: $it" },
                parsed.hint?.trim()?.takeIf { it.isNotEmpty() }?.let { "Hint: $it" },
                parsed.code?.trim()?.takeIf { it.isNotEmpty() }?.let { "Code: $it" }
            ).distinct()
            if (parts.isNotEmpty()) parts.joinToString(" | ") else bodyText
        }.getOrDefault(bodyText)
    }

    suspend fun executeWithAuthRetry(
        buildRequest: (config: SupabaseConfigState, accessToken: String?) -> Request
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val config = getConfig()
        val session = getSession()
        val req1 = buildRequest(config, session?.accessToken)
        var resp = httpClient.newCall(req1).execute()
        var code = resp.code
        var msg = resp.message
        var body = resp.body?.string().orEmpty()
        resp.close()

        if (code == 401 && !session?.refreshToken.isNullOrBlank()) {
            val refreshed = refreshSession(config, session!!.refreshToken)
            if (refreshed != null) {
                val req2 = buildRequest(config, refreshed.accessToken)
                resp = httpClient.newCall(req2).execute()
                code = resp.code
                msg = resp.message
                body = resp.body?.string().orEmpty()
                resp.close()
            }
        }
        if (code !in 200..299) {
            throw SupabaseException(parseError(code, msg, body), code)
        }
        code to body
    }

    private suspend fun refreshSession(config: SupabaseConfigState, refreshToken: String): AuthSession? {
        return refreshMutex.withLock {
            val latest = cachedSession
            if (latest != null && latest.refreshToken != refreshToken) {
                return@withLock latest
            }
            val payload = buildJsonObject {
                put("refresh_token", refreshToken)
            }.toString()
            val req = Request.Builder()
                .url("${config.url}/auth/v1/token?grant_type=refresh_token")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .header("apikey", config.key)
                .header("Content-Type", "application/json")
                .build()
            runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        clearSession()
                        return@withLock null
                    }
                    val dto = json.decodeFromString<AuthTokenResponseDto>(resp.body?.string().orEmpty())
                    val newSession = AuthSession(
                        accessToken = dto.accessToken,
                        refreshToken = dto.refreshToken?.takeIf { it.isNotBlank() } ?: refreshToken,
                        userId = dto.user.id,
                        email = dto.user.email
                    )
                    saveSession(newSession)
                    newSession
                }
            }.getOrNull()
        }
    }

    // --- Auth ---

    suspend fun signInWithPassword(email: String, password: String): AuthSession = withContext(Dispatchers.IO) {
        val config = getConfig()
        val payload = buildJsonObject {
            put("email", email.trim())
            put("password", password)
        }.toString()
        val req = Request.Builder()
            .url("${config.url}/auth/v1/token?grant_type=password")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .header("apikey", config.key)
            .header("Content-Type", "application/json")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw SupabaseException(parseError(resp.code, resp.message, body), resp.code)
            }
            val dto = json.decodeFromString<AuthTokenResponseDto>(body)
            val session = AuthSession(
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken.orEmpty(),
                userId = dto.user.id,
                email = dto.user.email
            )
            saveSession(session)
            session
        }
    }

    suspend fun getCurrentAuthUserId(): String? = withContext(Dispatchers.IO) {
        val session = getSession() ?: return@withContext null
        runCatching {
            val (_, body) = executeWithAuthRetry { config, token ->
                applyAuthHeaders(
                    Request.Builder().url("${config.url}/auth/v1/user").get(),
                    config,
                    token
                ).build()
            }
            val obj = json.parseToJsonElement(body).jsonObject
            obj["id"]?.jsonPrimitive?.content ?: session.userId
        }.onFailure { err ->
            if (err is SupabaseException && err.statusCode == 401) {
                clearSession()
            }
        }.getOrNull()
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val config = getConfig()
        val token = getSession()?.accessToken
        if (!token.isNullOrBlank()) {
            runCatching {
                val req = applyAuthHeaders(
                    Request.Builder().url("${config.url}/auth/v1/logout")
                        .post(ByteArray(0).toRequestBody(null)),
                    config,
                    token
                ).build()
                httpClient.newCall(req).execute().close()
            }
        }
        clearSession()
    }

    // --- Employees ---

    suspend fun fetchEmployeeByAuthUserId(authUserId: String): Employee? {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/employees".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("auth_user_id", "eq.$authUserId")
                .addQueryParameter("limit", "1")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return json.decodeFromString<List<Employee>>(body).firstOrNull()
    }

    suspend fun fetchAllEmployees(): List<Employee> {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/employees".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("order", "employee_code.asc")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return json.decodeFromString<List<Employee>>(body)
    }

    // --- Attendance ---

    suspend fun fetchAttendanceForEmployee(
        employeeId: String,
        limit: Int = 10,
        startDate: String? = null,
        endDate: String? = null,
        statusFilter: String? = null
    ): List<AttendanceRecord> {
        val (_, body) = executeWithAuthRetry { config, token ->
            val urlBuilder = "${config.url}/rest/v1/attendance".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("employee_id", "eq.$employeeId")
            if (!statusFilter.isNullOrBlank() && statusFilter != "all") {
                urlBuilder.addQueryParameter("status", "eq.$statusFilter")
            }
            if (!startDate.isNullOrBlank()) {
                urlBuilder.addQueryParameter("attendance_date", "gte.$startDate")
            }
            if (!endDate.isNullOrBlank()) {
                urlBuilder.addQueryParameter("attendance_date", "lte.$endDate")
            }
            urlBuilder.addQueryParameter("order", "attendance_date.desc")
            urlBuilder.addQueryParameter("limit", limit.toString())
            applyAuthHeaders(Request.Builder().url(urlBuilder.build()).get(), config, token).build()
        }
        return json.decodeFromString<List<AttendanceRecord>>(body)
    }

    suspend fun fetchAttendanceForDate(targetDate: String): List<AttendanceRecord> {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/attendance".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("attendance_date", "eq.$targetDate")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return json.decodeFromString<List<AttendanceRecord>>(body)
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
        }.toString()
        executeWithAuthRetry { config, token ->
            applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/rest/v1/attendance")
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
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
        }.toString()
        executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/attendance".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.$recordId")
                .addQueryParameter("attendance_date", "eq.$attendanceDate")
                .build()
            applyAuthHeaders(
                Request.Builder()
                    .url(url)
                    .patch(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
            ).build()
        }
    }

    // --- Work Locations ---

    suspend fun fetchActiveWorkLocations(): List<WorkLocation> {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/work_locations".toHttpUrl().newBuilder()
                .addQueryParameter("select", "id,name,lat,lng,radius_m,is_active")
                .addQueryParameter("is_active", "eq.true")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return json.decodeFromString<List<WorkLocation>>(body)
    }

    suspend fun fetchAllWorkLocations(): List<WorkLocation> {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/work_locations".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("order", "name.asc")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return json.decodeFromString<List<WorkLocation>>(body)
    }

    suspend fun saveWorkLocation(
        editId: String?,
        name: String,
        lat: Double,
        lng: Double,
        radiusM: Double,
        isActive: Boolean
    ) {
        val payload = buildJsonObject {
            put("name", name)
            put("lat", lat)
            put("lng", lng)
            put("radius_m", radiusM)
            put("is_active", isActive)
        }.toString()
        executeWithAuthRetry { config, token ->
            if (!editId.isNullOrBlank()) {
                val url = "${config.url}/rest/v1/work_locations".toHttpUrl().newBuilder()
                    .addQueryParameter("id", "eq.$editId")
                    .build()
                applyAuthHeaders(
                    Request.Builder().url(url)
                        .patch(payload.toRequestBody("application/json".toMediaType())),
                    config,
                    token,
                    mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
                ).build()
            } else {
                applyAuthHeaders(
                    Request.Builder().url("${config.url}/rest/v1/work_locations")
                        .post(payload.toRequestBody("application/json".toMediaType())),
                    config,
                    token,
                    mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
                ).build()
            }
        }
    }

    suspend fun deleteWorkLocation(id: String) {
        executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/work_locations".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.$id")
                .build()
            applyAuthHeaders(Request.Builder().url(url).delete(), config, token).build()
        }
    }

    // --- Monthly Leave Calendar ---

    suspend fun fetchMonthlyLeaveCalendar(): List<MonthlyLeaveCalendarRow> {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/monthly_leave_calendar".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("order", "month_key.desc")
                .addQueryParameter("limit", "12")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        return json.decodeFromString<List<MonthlyLeaveCalendarRow>>(body)
    }

    // --- RPC Calls ---

    private suspend fun callRpcRaw(fnName: String, bodyObj: JsonObject): String {
        val (_, respBody) = executeWithAuthRetry { config, token ->
            applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/rest/v1/rpc/$fnName")
                    .post(bodyObj.toString().toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json")
            ).build()
        }
        return respBody.trim()
    }

    suspend fun getEmployeeLeaveBalance(employeeId: String): Double {
        val text = callRpcRaw("get_employee_leave_balance", buildJsonObject {
            put("p_employee_id", employeeId)
        })
        if (text.isEmpty() || text == "null") return 0.0
        return text.toDoubleOrNull() ?: 0.0
    }

    suspend fun getMyMonthlySummary(monthKey: String): MonthlyReportRow? {
        val text = callRpcRaw("get_my_monthly_summary", buildJsonObject {
            put("p_month", monthKey)
        })
        if (text.isEmpty() || text == "null") return null
        val elem = json.parseToJsonElement(text)
        return when {
            elem is JsonObject -> json.decodeFromJsonElement<MonthlyReportRow>(elem)
            else -> runCatching { json.decodeFromJsonElement<List<MonthlyReportRow>>(elem).firstOrNull() }.getOrNull()
        }
    }

    suspend fun getMonthlyReportAndPayroll(
        monthKey: String,
        windowStartDay: Int = 1,
        windowEndDay: Int = 31
    ): List<MonthlyReportRow> {
        val text = callRpcRaw("get_monthly_report_and_payroll", buildJsonObject {
            put("p_month", monthKey)
            put("p_window_start_day", windowStartDay)
            put("p_window_end_day", windowEndDay)
        })
        if (text.isEmpty() || text == "null") return emptyList()
        return json.decodeFromString<List<MonthlyReportRow>>(text)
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
        callRpcRaw("admin_upsert_employee", buildJsonObject {
            put("p_id", id?.trim()?.takeIf { it.isNotEmpty() })
            put("p_employee_code", employeeCode)
            put("p_full_name", fullName)
            put("p_role", role)
            put("p_joining_date", joiningDate?.trim()?.takeIf { it.isNotEmpty() })
            put("p_auth_user_id", authUserId?.trim()?.takeIf { it.isNotEmpty() })
            put("p_is_active", isActive)
            put("p_reason", reason)
        })
    }

    suspend fun adminDeleteEmployee(id: String, reason: String) {
        callRpcRaw("admin_delete_employee", buildJsonObject {
            put("p_id", id)
            put("p_reason", reason)
        })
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
        callRpcRaw("admin_upsert_attendance", buildJsonObject {
            put("p_id", id?.trim()?.takeIf { it.isNotEmpty() })
            put("p_employee_id", employeeId)
            put("p_attendance_date", attendanceDate)
            put("p_check_in_time", checkInTime?.trim()?.takeIf { it.isNotEmpty() })
            put("p_check_out_time", checkOutTime?.trim()?.takeIf { it.isNotEmpty() })
            put("p_status", status)
            put("p_remarks", remarks?.trim()?.takeIf { it.isNotEmpty() })
            put("p_reason", reason)
        })

        if (!actionLabel.isNullOrBlank() || !actionByName.isNullOrBlank() || !actionById.isNullOrBlank()) {
            val attr = buildJsonObject {
                actionById?.let { put("action_by_id", it) }
                actionByName?.let { put("action_by_name", it) }
                actionByCode?.let { put("action_by_code", it) }
                actionByRole?.let { put("action_by_role", it) }
                actionType?.let { put("action_type", it) }
                actionLabel?.let { put("action_label", it) }
                actionAt?.let { put("action_at", it) }
            }.toString()

            runCatching {
                executeWithAuthRetry { config, token ->
                    val urlBuilder = "${config.url}/rest/v1/attendance".toHttpUrl().newBuilder()
                    if (!id.isNullOrBlank()) {
                        urlBuilder.addQueryParameter("id", "eq.${id.trim()}")
                    } else {
                        urlBuilder.addQueryParameter("employee_id", "eq.$employeeId")
                        urlBuilder.addQueryParameter("attendance_date", "eq.$attendanceDate")
                    }
                    applyAuthHeaders(
                        Request.Builder().url(urlBuilder.build())
                            .patch(attr.toRequestBody("application/json".toMediaType())),
                        config,
                        token,
                        mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
                    ).build()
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
        callRpcRaw("admin_adjust_leave", buildJsonObject {
            put("p_employee_id", employeeId)
            put("p_delta_days", deltaDays)
            put("p_reason", reason)
            put("p_entry_type", entryType)
        })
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
        callRpcRaw("admin_set_salary_profile", buildJsonObject {
            put("p_employee_id", employeeId)
            put("p_monthly_salary", monthlySalary)
            put("p_monthly_leave_quota", monthlyLeaveQuota)
            put("p_reason", reason)
        })

        val netSalary = kotlin.math.max(0.0, monthlySalary + allowances - pfDeduction - gratuityDeduction - otherDeductions)
        runCatching {
            val payload = buildJsonObject {
                put("allowances", allowances)
                put("pf_deduction", pfDeduction)
                put("gratuity_deduction", gratuityDeduction)
                put("other_deductions", otherDeductions)
                put("net_salary", netSalary)
            }.toString()
            executeWithAuthRetry { config, token ->
                val url = "${config.url}/rest/v1/salary_profiles".toHttpUrl().newBuilder()
                    .addQueryParameter("employee_id", "eq.$employeeId")
                    .build()
                applyAuthHeaders(
                    Request.Builder().url(url)
                        .patch(payload.toRequestBody("application/json".toMediaType())),
                    config,
                    token,
                    mapOf("Content-Type" to "application/json", "Prefer" to "return=minimal")
                ).build()
            }
        }
    }

    suspend fun fetchSalaryProfiles(): List<SalaryProfile> = runCatching {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/salary_profiles".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        json.decodeFromString<List<SalaryProfile>>(body)
    }.getOrDefault(emptyList())

    suspend fun fetchShortfallAdjustments(monthKey: String): List<ShortfallAdjustment> = runCatching {
        val (_, body) = executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/monthly_shortfall_adjustments".toHttpUrl().newBuilder()
                .addQueryParameter("select", "*")
                .addQueryParameter("month_key", "eq.$monthKey")
                .build()
            applyAuthHeaders(Request.Builder().url(url).get(), config, token).build()
        }
        json.decodeFromString<List<ShortfallAdjustment>>(body)
    }.getOrDefault(emptyList())

    suspend fun saveShortfallAdjustment(adjustment: ShortfallAdjustment) {
        val payload = buildJsonObject {
            put("month_key", adjustment.monthKey)
            put("employee_id", adjustment.employeeId)
            put("leave_delta", adjustment.leaveDelta)
            put("previous_leave_balance", adjustment.previousLeaveBalance)
            put("new_leave_balance", adjustment.newLeaveBalance)
            put("original_payable", adjustment.originalPayable)
            put("adjusted_payable", adjustment.adjustedPayable)
            put("reason", adjustment.reason?.trim()?.takeIf { it.isNotEmpty() })
            put("adjusted_by_name", adjustment.adjustedByName?.trim()?.takeIf { it.isNotEmpty() })
            put("adjusted_at", adjustment.adjustedAt.ifBlank { TimeAndGeo.nowIso() })
        }.toString()
        executeWithAuthRetry { config, token ->
            val url = "${config.url}/rest/v1/monthly_shortfall_adjustments".toHttpUrl().newBuilder()
                .addQueryParameter("on_conflict", "month_key,employee_id")
                .build()
            applyAuthHeaders(
                Request.Builder().url(url)
                    .post(payload.toRequestBody("application/json".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "application/json", "Prefer" to "resolution=merge-duplicates,return=minimal")
            ).build()
        }
    }

    suspend fun adminSetMonthLeaveQuota(monthKey: String, allowedLeaves: Double, notes: String?) {
        callRpcRaw("admin_set_month_leave_quota", buildJsonObject {
            put("p_month", monthKey)
            put("p_allowed_leaves", allowedLeaves)
            put("p_notes", notes?.trim()?.takeIf { it.isNotEmpty() })
        })
    }

    // --- Storage (selfies) ---

    fun encodeStoragePath(filePath: String): String =
        filePath.split("/").joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }

    suspend fun uploadSelfie(filePath: String, jpegBytes: ByteArray): String {
        val encoded = encodeStoragePath(filePath)
        executeWithAuthRetry { config, token ->
            applyAuthHeaders(
                Request.Builder()
                    .url("${config.url}/storage/v1/object/selfies/$encoded")
                    .post(jpegBytes.toRequestBody("image/jpeg".toMediaType())),
                config,
                token,
                mapOf("Content-Type" to "image/jpeg", "x-upsert" to "false")
            ).build()
        }
        return filePath
    }

    suspend fun createSignedSelfieUrl(filePath: String, expiresInSeconds: Int = 180): String? {
        val config = getConfig()
        val encoded = encodeStoragePath(filePath)
        val bodyText = runCatching {
            val payload = buildJsonObject { put("expiresIn", expiresInSeconds) }.toString()
            executeWithAuthRetry { cfg, token ->
                applyAuthHeaders(
                    Request.Builder()
                        .url("${cfg.url}/storage/v1/object/sign/selfies/$encoded")
                        .post(payload.toRequestBody("application/json".toMediaType())),
                    cfg,
                    token,
                    mapOf("Content-Type" to "application/json")
                ).build()
            }.second
        }.getOrNull() ?: return null

        return runCatching {
            val dto = json.decodeFromString<SignedUrlDto>(bodyText)
            val signedPath = dto.signedURL ?: dto.signedUrl ?: return@runCatching null
            if (signedPath.startsWith("http")) return@runCatching signedPath
            val normalized = if (signedPath.startsWith("/")) signedPath else "/$signedPath"
            if (normalized.startsWith("/storage/v1")) "${config.url}$normalized"
            else "${config.url}/storage/v1$normalized"
        }.getOrNull()
    }

    // --- Supabase Realtime WebSocket (Phoenix Channels v1) ---

    fun startRealtime(scope: CoroutineScope, handlers: RealtimeHandlers): () -> Unit {
        var stopped = false
        var backoffMs = 2000L
        val refCounter = AtomicInteger(1)
        var activeWs: WebSocket? = null
        var heartbeatJob: Job? = null
        var reconnectJob: Job? = null

        fun connect() {
            if (stopped) return
            val config = getConfig()
            val session = getSession()
            if (session == null) {
                handlers.onStatusChanged(RealtimeStatus.OFFLINE)
                return
            }

            handlers.onStatusChanged(RealtimeStatus.CONNECTING)
            val wsBase = config.url
                .replaceFirst(Regex("^https://", RegexOption.IGNORE_CASE), "wss://")
                .replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "ws://")
            val wsUrl = "$wsBase/realtime/v1/websocket?apikey=${URLEncoder.encode(config.key, "UTF-8")}&vsn=1.0.0"
            val topic = "realtime:attenddesk-realtime-${handlers.employeeId}"
            val joinRef = refCounter.getAndIncrement().toString()

            val request = Request.Builder().url(wsUrl).build()
            activeWs = httpClient.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (stopped) {
                        webSocket.close(1000, "Stopped")
                        return
                    }
                    val joinPayload = buildJsonObject {
                        put("topic", topic)
                        put("event", "phx_join")
                        put("ref", joinRef)
                        putJsonObject("payload") {
                            put("access_token", session.accessToken)
                            putJsonObject("config") {
                                putJsonObject("broadcast") {
                                    put("ack", false)
                                    put("self", false)
                                }
                                putJsonObject("presence") {
                                    put("key", "")
                                }
                                putJsonArray("postgres_changes") {
                                    listOf(
                                        "attendance",
                                        "employees",
                                        "announcements",
                                        "announcement_reads",
                                        "community_messages",
                                        "personal_messages",
                                        "blocked_users",
                                        "chat_settings"
                                    ).forEach { tbl ->
                                        add(buildJsonObject {
                                            put("event", "*")
                                            put("schema", "public")
                                            put("table", tbl)
                                        })
                                    }
                                }
                            }
                        }
                    }.toString()
                    webSocket.send(joinPayload)

                    heartbeatJob?.cancel()
                    heartbeatJob = scope.launch(Dispatchers.IO) {
                        while (isActive && !stopped) {
                            delay(25_000L)
                            val hb = buildJsonObject {
                                put("topic", "phoenix")
                                put("event", "heartbeat")
                                putJsonObject("payload") {}
                                put("ref", refCounter.getAndIncrement().toString())
                            }.toString()
                            webSocket.send(hb)
                        }
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (stopped) return
                    runCatching {
                        val root = json.parseToJsonElement(text).jsonObject
                        val event = root["event"]?.jsonPrimitive?.content ?: return
                        val ref = root["ref"]?.jsonPrimitive?.content
                        val payload = root["payload"]?.jsonObject ?: return

                        if (event == "phx_reply" && ref == joinRef) {
                            val status = payload["status"]?.jsonPrimitive?.content
                            if (status == "ok") {
                                backoffMs = 2000L
                                handlers.onStatusChanged(RealtimeStatus.LIVE)
                            } else {
                                handlers.onStatusChanged(RealtimeStatus.ERROR)
                            }
                        } else if (event == "postgres_changes") {
                            val data = payload["data"]?.jsonObject ?: return
                            val table = data["table"]?.jsonPrimitive?.content ?: return
                            val type = data["type"]?.jsonPrimitive?.content ?: return
                            val commitTs = data["commit_timestamp"]?.jsonPrimitive?.content
                            val recElem = data["record"]
                            val oldElem = data["old_record"]?.jsonObject

                            when (table) {
                                "employees" -> handlers.onEmployeesChange()
                                "attendance" -> {
                                    val newRec = recElem?.takeIf { it is JsonObject }?.let {
                                        runCatching { json.decodeFromJsonElement<AttendanceRecord>(it) }.getOrNull()
                                    }
                                    handlers.onAttendanceChange(
                                        RealtimePostgresChange(
                                            eventType = type,
                                            table = table,
                                            commitTimestamp = commitTs,
                                            newRecord = newRec,
                                            oldRecordId = (oldElem?.get("id") as? JsonPrimitive)?.content,
                                            oldEmployeeId = (oldElem?.get("employee_id") as? JsonPrimitive)?.content
                                        )
                                    )
                                }
                                "announcements",
                                "announcement_reads",
                                "community_messages",
                                "personal_messages",
                                "blocked_users",
                                "chat_settings" -> handlers.onCommunityTableChange(table)
                            }
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    heartbeatJob?.cancel()
                    if (stopped) return
                    handlers.onStatusChanged(RealtimeStatus.ERROR)
                    reconnectJob?.cancel()
                    reconnectJob = scope.launch(Dispatchers.IO) {
                        delay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                        connect()
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    heartbeatJob?.cancel()
                    if (stopped) {
                        handlers.onStatusChanged(RealtimeStatus.OFFLINE)
                        return
                    }
                    handlers.onStatusChanged(RealtimeStatus.ERROR)
                    reconnectJob?.cancel()
                    reconnectJob = scope.launch(Dispatchers.IO) {
                        delay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                        connect()
                    }
                }
            })
        }

        connect()

        return {
            stopped = true
            heartbeatJob?.cancel()
            reconnectJob?.cancel()
            runCatching { activeWs?.close(1000, "Cleanup") }
            activeWs = null
            handlers.onStatusChanged(RealtimeStatus.OFFLINE)
        }
    }
}
