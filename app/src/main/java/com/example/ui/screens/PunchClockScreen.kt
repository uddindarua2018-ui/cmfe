package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.GeofenceResult
import com.example.model.GpsCoords
import com.example.model.WorkLocation
import com.example.ui.components.AdminAttributionBadge
import com.example.ui.components.AttendDeskDatePickerDialog
import com.example.ui.components.CameraSelfieViewport
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.captureCompressedSelfie
import com.example.ui.theme.Amber50
import com.example.ui.theme.Amber700
import com.example.ui.theme.ChristmasGoldBright
import com.example.ui.theme.ChristmasRed
import com.example.ui.theme.ChristmasRedDark
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.LocationHelper
import com.example.util.TimeAndGeo
import com.example.viewmodel.HistoryFilterMode
import com.example.viewmodel.formatDayCount
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PunchClockScreen(
    employee: Employee,
    leaveBalance: Double,
    todayRecord: AttendanceRecord?,
    recentHistory: List<AttendanceRecord>,
    activeLocations: List<WorkLocation>,
    supabase: SupabaseClient,
    onCheckIn: suspend (GpsCoords, ByteArray) -> GeofenceResult,
    onCheckOut: suspend (AttendanceRecord, GpsCoords, ByteArray) -> GeofenceResult
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var clockStr by remember { mutableStateOf(TimeAndGeo.getCurrentClockIST()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var cameraActive by remember { mutableStateOf(false) }
    var selfieBytes by remember { mutableStateOf<ByteArray?>(null) }
    var gpsCoords by remember { mutableStateOf<GpsCoords?>(null) }
    var gpsWarning by remember { mutableStateOf<String?>(null) }
    var geofenceNote by remember { mutableStateOf<String?>(null) }
    var geofenceOutside by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    // History filter state
    var filterMode by remember { mutableStateOf(HistoryFilterMode.LAST_10) }
    var filterMonth by remember { mutableStateOf(TimeAndGeo.getCurrentMonthIST()) }
    var filterYear by remember { mutableStateOf(TimeAndGeo.getCurrentYearIST()) }
    var rangeStart by remember { mutableStateOf("${TimeAndGeo.getCurrentMonthIST()}-01") }
    var rangeEnd by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }
    var filteredHistory by remember { mutableStateOf<List<AttendanceRecord>>(emptyList()) }
    var historyLoading by remember { mutableStateOf(false) }
    var historyError by remember { mutableStateOf<String?>(null) }

    var showMonthDialog by remember { mutableStateOf(false) }
    var showStartDateDialog by remember { mutableStateOf(false) }
    var showEndDateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            clockStr = TimeAndGeo.getCurrentClockIST()
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LaunchedEffect(filterMode, filterMonth, filterYear, rangeStart, rangeEnd, recentHistory) {
        if (filterMode == HistoryFilterMode.LAST_10) {
            filteredHistory = recentHistory
            historyError = null
        } else {
            historyLoading = true
            historyError = null
            runCatching {
                when (filterMode) {
                    HistoryFilterMode.MONTH -> {
                        val lastDay = TimeAndGeo.getDaysInMonth(filterMonth)
                        supabase.fetchAttendanceForEmployee(
                            employeeId = employee.id,
                            limit = 400,
                            startDate = "$filterMonth-01",
                            endDate = "$filterMonth-${lastDay.toString().padStart(2, '0')}"
                        )
                    }
                    HistoryFilterMode.YEAR -> {
                        val yr = filterYear.trim().ifBlank { TimeAndGeo.getCurrentYearIST() }
                        supabase.fetchAttendanceForEmployee(
                            employeeId = employee.id,
                            limit = 400,
                            startDate = "$yr-01-01",
                            endDate = "$yr-12-31"
                        )
                    }
                    HistoryFilterMode.RANGE -> {
                        supabase.fetchAttendanceForEmployee(
                            employeeId = employee.id,
                            limit = 400,
                            startDate = rangeStart,
                            endDate = rangeEnd
                        )
                    }
                    HistoryFilterMode.LAST_10 -> recentHistory
                }
            }.onSuccess { list ->
                filteredHistory = list
            }.onFailure { err ->
                historyError = err.message ?: "Failed to load attendance history."
            }
            historyLoading = false
        }
    }

    val displayedHistory = if (filterMode == HistoryFilterMode.LAST_10) recentHistory else filteredHistory

    val historyTotals = remember(displayedHistory) {
        var present = 0
        var halfDay = 0
        var leave = 0
        var absentRejected = 0
        var totalMins = 0L
        for (r in displayedHistory) {
            when (r.status) {
                "present" -> present++
                "half_day" -> halfDay++
                "leave" -> leave++
                "absent", "rejected" -> absentRejected++
            }
            val start = TimeAndGeo.parseEpochMillis(r.checkInTime)
            val end = TimeAndGeo.parseEpochMillis(r.checkOutTime)
            if (start != null && end != null && end > start) {
                totalMins += (end - start) / 60000L
            }
        }
        val hrs = totalMins / 60
        val mins = totalMins % 60
        listOf(
            "Present" to present.toString(),
            "Half Day" to halfDay.toString(),
            "Leave" to leave.toString(),
            "Absent / Rej" to absentRejected.toString(),
            "Total Hours" to "${hrs}h ${mins.toString().padStart(2, '0')}m"
        )
    }

    fun resetMedia() {
        cameraActive = false
        selfieBytes = null
        gpsCoords = null
        gpsWarning = null
        geofenceNote = null
        geofenceOutside = false
    }

    suspend fun fetchGpsAndCheckGeofence(): GpsCoords {
        val coords = LocationHelper.fetchCurrentGps(context)
        gpsCoords = coords
        if (activeLocations.isNotEmpty()) {
            runCatching { TimeAndGeo.evaluateGeofence(coords, activeLocations) }
                .onSuccess { check ->
                    gpsWarning = check.warning
                    geofenceOutside = !check.allowed
                    geofenceNote = if (check.allowed) {
                        "Inside ${check.locName} (${check.distanceM}m / ${check.radiusM}m)"
                    } else {
                        "Outside ${check.locName} (${check.distanceM}m > ${check.radiusM}m)"
                    }
                }
        }
        return coords
    }

    fun startCameraAndGpsInternal() {
        feedback = null
        resetMedia()
        cameraActive = true
        scope.launch {
            val gpsRes = runCatching { fetchGpsAndCheckGeofence() }
            gpsRes.onFailure { err ->
                gpsWarning = "Warning: Weak or unavailable GPS signal. Checking against admin configured radius."
                feedback = FeedbackMessage(
                    "Warning: Weak GPS signal (${err.message ?: "GPS error"}). You can still capture selfie and Check-In using configured radius.",
                    isError = false
                )
            }.onSuccess { coords ->
                if (coords.accuracyM > 150) {
                    feedback = FeedbackMessage(
                        "Warning: Weak GPS accuracy (±${coords.accuracyM.roundToInt()}m). Proceeding using admin configured radius.",
                        isError = false
                    )
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val camGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val locGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (!camGranted) {
            feedback = FeedbackMessage("Camera permission is required to capture your punch selfie.", isError = true)
        } else {
            startCameraAndGpsInternal()
            if (!locGranted) {
                gpsWarning = "Location permission denied. Using configured location fallback if needed."
            }
        }
    }

    fun requestPermissionsAndStart() {
        val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (camGranted && (fineGranted || coarseGranted)) {
            startCameraAndGpsInternal()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    suspend fun resolveCoordsForPunch(): GpsCoords {
        return runCatching { fetchGpsAndCheckGeofence() }.getOrElse {
            gpsCoords ?: activeLocations.firstOrNull { it.isActive }?.let { loc ->
                GpsCoords(lat = loc.lat, lng = loc.lng, accuracyM = 0.0)
            } ?: throw IllegalStateException("Could not determine location coordinates.")
        }
    }

    val alreadyCheckedIn = !todayRecord?.checkInTime.isNullOrBlank()
    val alreadyCheckedOut = !todayRecord?.checkOutTime.isNullOrBlank()
    val hasMedia = selfieBytes != null
    val canCheckIn = hasMedia && !alreadyCheckedIn && !submitting
    val canCheckOut = hasMedia && alreadyCheckedIn && !alreadyCheckedOut && !submitting

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Live Clock & Shift Status Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text("Current Time (IST)", style = MaterialTheme.typography.labelMedium, color = Slate500)
                                Icon(
                                    imageVector = Icons.Filled.AcUnit,
                                    contentDescription = null,
                                    tint = ChristmasGoldBright,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = clockStr,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = Slate900
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Today", style = MaterialTheme.typography.labelMedium, color = Slate500)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = TimeAndGeo.formatDateReadable(TimeAndGeo.getTodayISO()),
                                style = MaterialTheme.typography.titleSmall,
                                color = Slate800
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = Slate50,
                            border = BorderStroke(1.dp, Slate200),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Today's Status", style = MaterialTheme.typography.bodySmall, color = Slate500)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (alreadyCheckedOut) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Emerald600, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Completed", style = MaterialTheme.typography.titleSmall, color = Slate900)
                                    } else if (alreadyCheckedIn) {
                                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = Teal700, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Checked In", style = MaterialTheme.typography.titleSmall, color = Slate900)
                                    } else {
                                        Text("Not Checked In", style = MaterialTheme.typography.titleSmall, color = Slate600)
                                    }
                                }
                            }
                        }

                        Surface(
                            color = Slate50,
                            border = BorderStroke(1.dp, Slate200),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Leave Balance", style = MaterialTheme.typography.bodySmall, color = Slate500)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatDayCount(leaveBalance),
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = if (leaveBalance < 0) Red700 else Teal700
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = Slate100)
                    Spacer(Modifier.height(10.dp))

                    ShiftDetailRow("Check-In Time", TimeAndGeo.formatTimeIST(todayRecord?.checkInTime))
                    Spacer(Modifier.height(6.dp))
                    ShiftDetailRow("Check-Out Time", TimeAndGeo.formatTimeIST(todayRecord?.checkOutTime))
                    Spacer(Modifier.height(6.dp))
                    ShiftDetailRow(
                        label = "Shift Duration",
                        value = TimeAndGeo.formatDurationBetween(todayRecord?.checkInTime, todayRecord?.checkOutTime, nowMs),
                        valueColor = Teal800
                    )

                    if (TimeAndGeo.extractAdminAttributionInfo(todayRecord) != null) {
                        Spacer(Modifier.height(10.dp))
                        AdminAttributionBadge(record = todayRecord)
                    }

                    if (activeLocations.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = Slate100)
                        Spacer(Modifier.height(10.dp))
                        Text("Allowed Work Locations", style = MaterialTheme.typography.labelMedium, color = Slate600)
                        Spacer(Modifier.height(6.dp))
                        activeLocations.forEach { loc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(loc.name, style = MaterialTheme.typography.bodySmall, color = Slate800)
                                Text(
                                    "Radius ${loc.radiusM.roundToInt()}m",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate500
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Live Selfie & GPS Punch Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Selfie & GPS Punch", style = MaterialTheme.typography.titleMedium, color = Slate900)
                            Text(
                                "Verify your camera and GPS location to mark Check-In or Check-Out.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }
                        if (cameraActive || selfieBytes != null) {
                            OutlinedButton(
                                onClick = { requestPermissionsAndStart() },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("retake_selfie_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retake", fontSize = 12.sp)
                            }
                        }
                    }

                    CameraSelfieViewport(
                        cameraActive = cameraActive,
                        selfieBytes = selfieBytes,
                        imageCapture = imageCapture,
                        onCameraError = { msg ->
                            cameraActive = false
                            feedback = FeedbackMessage(msg, isError = true)
                        }
                    )

                    Surface(
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Teal700, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = gpsCoords?.let { "${it.lat}, ${it.lng} (±${it.accuracyM}m)" }
                                        ?: "GPS: Not captured yet",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate800
                                )
                            }
                            if (!geofenceNote.isNullOrBlank()) {
                                Text(
                                    text = geofenceNote!!,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (geofenceOutside) Red700 else Emerald700
                                )
                            }
                        }
                    }

                    if (!gpsWarning.isNullOrBlank()) {
                        Surface(
                            color = Amber50,
                            border = BorderStroke(1.dp, Amber700.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = gpsWarning!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = Amber700,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!cameraActive && selfieBytes == null && !alreadyCheckedOut) {
                        OutlinedButton(
                            onClick = { requestPermissionsAndStart() },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Teal50,
                                contentColor = Teal800
                            ),
                            border = BorderStroke(1.dp, Teal200),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("start_camera_gps_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (alreadyCheckedIn) "Start Camera & GPS (Check-Out)" else "Start Camera & GPS (Check-In)",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (cameraActive) {
                        Button(
                            onClick = {
                                captureCompressedSelfie(
                                    context = context,
                                    imageCapture = imageCapture,
                                    onCaptured = { bytes ->
                                        selfieBytes = bytes
                                        cameraActive = false
                                        feedback = FeedbackMessage(
                                            "Selfie captured (${(bytes.size / 1024f).roundToInt()} KB).",
                                            isError = false
                                        )
                                    },
                                    onError = { err ->
                                        feedback = FeedbackMessage(err, isError = true)
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("capture_selfie_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Capture Selfie", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (alreadyCheckedIn && !alreadyCheckedOut) {
                        Surface(
                            color = Emerald50,
                            border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checked_in_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Emerald700, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (hasMedia) {
                                        "Checked In at ${TimeAndGeo.formatTimeIST(todayRecord?.checkInTime)}. Selfie ready — tap Check Out below to finish your shift."
                                    } else {
                                        "Checked In at ${TimeAndGeo.formatTimeIST(todayRecord?.checkInTime)}. Capture your check-out selfie above to enable Check Out."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Emerald700
                                )
                            }
                        }
                    } else if (alreadyCheckedOut) {
                        Surface(
                            color = Emerald50,
                            border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checked_out_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Emerald700, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Shift Completed · Checked In ${TimeAndGeo.formatTimeIST(todayRecord?.checkInTime)} · Checked Out ${TimeAndGeo.formatTimeIST(todayRecord?.checkOutTime)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Emerald700
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val checkInLabel = when {
                            submitting && !alreadyCheckedIn -> "Processing..."
                            alreadyCheckedIn -> "Checked In (${TimeAndGeo.formatTimeIST(todayRecord?.checkInTime)})"
                            else -> "Check In"
                        }
                        Button(
                            onClick = {
                                val bytes = selfieBytes ?: return@Button
                                scope.launch {
                                    submitting = true
                                    feedback = null
                                    runCatching {
                                        val coords = resolveCoordsForPunch()
                                        onCheckIn(coords, bytes)
                                    }.onSuccess { locCheck ->
                                        resetMedia()
                                        val warnSuffix = locCheck.warning?.let { " ($it)" } ?: ""
                                        feedback = FeedbackMessage(
                                            "Check-In successful (${locCheck.locName}, ${locCheck.distanceM}m)!$warnSuffix",
                                            isError = false
                                        )
                                    }.onFailure { err ->
                                        feedback = FeedbackMessage(
                                            "Check-In failed: ${err.message ?: "Unknown error"}",
                                            isError = true
                                        )
                                    }
                                    submitting = false
                                }
                            },
                            enabled = canCheckIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (alreadyCheckedIn) Emerald50 else Teal700,
                                contentColor = if (alreadyCheckedIn) Emerald700 else Color.White,
                                disabledContainerColor = if (alreadyCheckedIn) Emerald50 else Slate200,
                                disabledContentColor = if (alreadyCheckedIn) Emerald700 else Slate500
                            ),
                            border = if (alreadyCheckedIn) BorderStroke(1.dp, Emerald600.copy(alpha = 0.4f)) else null,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("check_in_button")
                        ) {
                            if (submitting && !alreadyCheckedIn) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(
                                    imageVector = if (alreadyCheckedIn) Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = checkInLabel,
                                fontSize = if (alreadyCheckedIn) 11.sp else 13.sp,
                                maxLines = 1
                            )
                        }

                        val checkOutLabel = when {
                            submitting && alreadyCheckedIn -> "Processing..."
                            alreadyCheckedOut -> "Checked Out (${TimeAndGeo.formatTimeIST(todayRecord?.checkOutTime)})"
                            else -> "Check Out"
                        }
                        val checkOutPrimaryActive = alreadyCheckedIn && !alreadyCheckedOut
                        Button(
                            onClick = {
                                val bytes = selfieBytes ?: return@Button
                                val rec = todayRecord ?: return@Button
                                scope.launch {
                                    submitting = true
                                    feedback = null
                                    runCatching {
                                        val coords = resolveCoordsForPunch()
                                        onCheckOut(rec, coords, bytes)
                                    }.onSuccess { locCheck ->
                                        resetMedia()
                                        val warnSuffix = locCheck.warning?.let { " ($it)" } ?: ""
                                        feedback = FeedbackMessage(
                                            "Check-Out successful (${locCheck.locName}, ${locCheck.distanceM}m)!$warnSuffix",
                                            isError = false
                                        )
                                    }.onFailure { err ->
                                        feedback = FeedbackMessage(
                                            "Check-Out failed: ${err.message ?: "Unknown error"}",
                                            isError = true
                                        )
                                    }
                                    submitting = false
                                }
                            },
                            enabled = canCheckOut,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when {
                                    alreadyCheckedOut -> Emerald50
                                    checkOutPrimaryActive -> ChristmasRed
                                    else -> Slate800
                                },
                                contentColor = if (alreadyCheckedOut) Emerald700 else Color.White,
                                disabledContainerColor = when {
                                    alreadyCheckedOut -> Emerald50
                                    checkOutPrimaryActive -> ChristmasRed.copy(alpha = 0.55f)
                                    else -> Slate200
                                },
                                disabledContentColor = when {
                                    alreadyCheckedOut -> Emerald700
                                    checkOutPrimaryActive -> Color.White
                                    else -> Slate500
                                }
                            ),
                            border = when {
                                alreadyCheckedOut -> BorderStroke(1.dp, Emerald600.copy(alpha = 0.4f))
                                checkOutPrimaryActive -> BorderStroke(1.dp, ChristmasRedDark)
                                else -> BorderStroke(1.dp, Slate300)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("check_out_button")
                        ) {
                            if (submitting && alreadyCheckedIn) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(
                                    imageVector = if (alreadyCheckedOut) Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = checkOutLabel,
                                fontSize = if (alreadyCheckedOut) 11.sp else 13.sp,
                                maxLines = 1
                            )
                        }
                    }

                    FeedbackBanner(feedback)
                }
            }
        }

        // 3. My Attendance History & Totals
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text("My Attendance History & Totals", style = MaterialTheme.typography.titleMedium, color = Slate900)
                        Text(
                            "Defaults to your last 10 days. Filter by month, year, or custom date range.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .clip(RoundedCornerShape(10.dp))
                            .background(Slate100)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HistoryFilterMode.entries.forEach { mode ->
                            val selected = filterMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .clickable { filterMode = mode }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) Slate900 else Slate600
                                )
                            }
                        }
                    }

                    when (filterMode) {
                        HistoryFilterMode.MONTH -> {
                            OutlinedButton(
                                onClick = { showMonthDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Month: $filterMonth", fontFamily = MonoFontFamily)
                            }
                        }
                        HistoryFilterMode.YEAR -> {
                            OutlinedTextField(
                                value = filterYear,
                                onValueChange = { if (it.length <= 4) filterYear = it.filter(Char::isDigit) },
                                label = { Text("Year") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HistoryFilterMode.RANGE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showStartDateDialog = true },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(rangeStart, fontFamily = MonoFontFamily, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { showEndDateDialog = true },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(rangeEnd, fontFamily = MonoFontFamily, fontSize = 12.sp)
                                }
                            }
                        }
                        HistoryFilterMode.LAST_10 -> Unit
                    }

                    // 5 Totals Summary Tiles
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HistoryTotalTile("Present", historyTotals[0].second, Emerald700, Modifier.weight(1f))
                            HistoryTotalTile("Half Day", historyTotals[1].second, Amber700, Modifier.weight(1f))
                            HistoryTotalTile("Leave", historyTotals[2].second, Slate900, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HistoryTotalTile("Absent / Rej", historyTotals[3].second, Red700, Modifier.weight(1f))
                            HistoryTotalTile("Total Hours", historyTotals[4].second, Teal800, Modifier.weight(1f))
                        }
                    }

                    if (!historyError.isNullOrBlank()) {
                        FeedbackBanner(FeedbackMessage(historyError!!, isError = true))
                    }
                }
            }
        }

        if (historyLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Teal700)
                }
            }
        } else if (displayedHistory.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No attendance records found for this period.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate500,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            items(displayedHistory, key = { it.id }) { record ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = record.attendanceDate,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Slate900
                            )
                            Text(
                                text = "In: ${TimeAndGeo.formatTimeIST(record.checkInTime)} · Out: ${TimeAndGeo.formatTimeIST(record.checkOutTime)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600
                            )
                            Text(
                                text = "Duration: ${TimeAndGeo.formatDurationBetween(record.checkInTime, record.checkOutTime, nowMs)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                            AdminAttributionBadge(
                                record = record,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        StatusBadge(record.status)
                    }
                }
            }
        }
    }

    if (showMonthDialog) {
        MonthYearPickerDialog(
            initialMonthKey = filterMonth,
            onDismiss = { showMonthDialog = false },
            onMonthSelected = { filterMonth = it }
        )
    }
    if (showStartDateDialog) {
        AttendDeskDatePickerDialog(
            initialDateIso = rangeStart,
            onDismiss = { showStartDateDialog = false },
            onDateSelected = { rangeStart = it }
        )
    }
    if (showEndDateDialog) {
        AttendDeskDatePickerDialog(
            initialDateIso = rangeEnd,
            onDismiss = { showEndDateDialog = false },
            onDateSelected = { rangeEnd = it }
        )
    }
}

@Composable
private fun ShiftDetailRow(
    label: String,
    value: String,
    valueColor: Color = Slate900
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Slate500)
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor
        )
    }
}

@Composable
private fun HistoryTotalTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Slate50,
        border = BorderStroke(1.dp, Slate200),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Slate500)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = valueColor
            )
        }
    }
}
