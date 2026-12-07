package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.SupabaseClient
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.GeofenceResult
import com.example.model.GpsCoords
import com.example.model.WorkLocation
import com.example.theme.AmberWarning
import com.example.theme.ChristmasPineDeep
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealDeep
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.ui.components.AdminAttributionBadge
import com.example.ui.components.CameraSelfieBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.FestiveHolidayBadge
import com.example.ui.components.FestiveHollyCornerAccent
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.components.SnowfallCanvas
import com.example.ui.components.StatusBadge
import com.example.util.LocationHelper
import com.example.util.TimeAndGeo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class HistoryFilterMode(val label: String) {
    LAST_10("Last 10"),
    MONTH("Month"),
    YEAR("Year"),
    RANGE("Range")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PunchClockScreen(
    currentEmployee: Employee,
    todayRecord: AttendanceRecord?,
    leaveBalance: Double,
    activeLocations: List<WorkLocation>,
    recentHistory: List<AttendanceRecord>,
    supabaseClient: SupabaseClient,
    christmasThemeEnabled: Boolean = true,
    onCheckIn: suspend (GpsCoords?, ByteArray) -> GeofenceResult,
    onCheckOut: suspend (AttendanceRecord, GpsCoords?, ByteArray) -> GeofenceResult,
    onVerifyGeofence: suspend (GpsCoords?) -> GeofenceResult,
    onRefreshAll: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var istClock by remember { mutableStateOf(TimeAndGeo.getCurrentClockIST()) }
    var gpsCoords by remember { mutableStateOf<GpsCoords?>(null) }
    var gpsBusy by remember { mutableStateOf(false) }
    var gpsWarning by remember { mutableStateOf<String?>(null) }

    var selfieBytes by remember { mutableStateOf<ByteArray?>(null) }
    var punchBusy by remember { mutableStateOf(false) }
    var punchFeedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    var historyMode by remember { mutableStateOf(HistoryFilterMode.LAST_10) }
    var historyStatus by remember { mutableStateOf("all") }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var filterMonthKey by remember { mutableStateOf(TimeAndGeo.getCurrentMonthIST()) }
    var filterYear by remember { mutableStateOf(TimeAndGeo.getCurrentYearIST()) }
    var rangeStart by remember { mutableStateOf("${TimeAndGeo.getCurrentMonthIST()}-01") }
    var rangeEnd by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var filteredHistory by remember { mutableStateOf(recentHistory) }
    var historyLoading by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            istClock = TimeAndGeo.getCurrentClockIST()
            delay(1000L)
        }
    }

    suspend fun captureGpsNow(): GpsCoords? {
        gpsBusy = true
        gpsWarning = null
        val coords = LocationHelper.captureCurrentLocation(context)
        return if (coords != null) {
            gpsCoords = coords
            gpsWarning = TimeAndGeo.getGpsAccuracyWarning(coords)
            gpsBusy = false
            coords
        } else {
            gpsWarning = "Unable to acquire device GPS fix. Ensure Location Services are enabled and tap Refresh GPS."
            gpsBusy = false
            null
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch { captureGpsNow() }
        } else {
            gpsWarning = "Location permission is required for geofence attendance verification."
        }
    }

    fun requestAndCaptureGps() {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            scope.launch { captureGpsNow() }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            captureGpsNow()
        } else {
            gpsWarning = "Tap Refresh GPS to grant location access and check nearest work site."
        }
    }

    LaunchedEffect(historyMode, historyStatus, filterMonthKey, filterYear, rangeStart, rangeEnd, recentHistory) {
        if (historyMode == HistoryFilterMode.LAST_10 && historyStatus == "all") {
            filteredHistory = recentHistory
            return@LaunchedEffect
        }
        historyLoading = true
        var startDate: String? = null
        var endDate: String? = null
        var limit = 60
        when (historyMode) {
            HistoryFilterMode.LAST_10 -> limit = 10
            HistoryFilterMode.MONTH -> {
                val lastDay = TimeAndGeo.getDaysInMonth(filterMonthKey)
                startDate = "$filterMonthKey-01"
                endDate = "$filterMonthKey-${lastDay.toString().padStart(2, '0')}"
                limit = 40
            }
            HistoryFilterMode.YEAR -> {
                val yr = filterYear.trim().ifEmpty { TimeAndGeo.getCurrentYearIST() }
                startDate = "$yr-01-01"
                endDate = "$yr-12-31"
                limit = 370
            }
            HistoryFilterMode.RANGE -> {
                startDate = rangeStart
                endDate = rangeEnd
                limit = 200
            }
        }
        filteredHistory = runCatching {
            supabaseClient.fetchAttendanceForEmployee(
                employeeId = currentEmployee.id,
                limit = limit,
                startDate = startDate,
                endDate = endDate,
                statusFilter = historyStatus
            )
        }.getOrDefault(recentHistory)
        historyLoading = false
    }

    val localGeoPreview = remember(gpsCoords, activeLocations) {
        if (gpsCoords == null || activeLocations.isEmpty()) null
        else runCatching { TimeAndGeo.evaluateGeofence(gpsCoords, activeLocations) }.getOrNull()
    }

    val hasCheckedIn = !todayRecord?.checkInTime.isNullOrBlank()
    val hasCheckedOut = !todayRecord?.checkOutTime.isNullOrBlank()

    fun triggerPunch(isCheckIn: Boolean) {
        punchFeedback = null
        val bytes = selfieBytes
        if (bytes == null) {
            punchFeedback = FeedbackMessage("Please capture your live selfie before punching.", isError = true)
            return
        }
        scope.launch {
            punchBusy = true
            runCatching {
                val coords = gpsCoords ?: captureGpsNow()
                if (isCheckIn) {
                    val res = onCheckIn(coords, bytes)
                    punchFeedback = FeedbackMessage(
                        "Checked in at ${res.locName} (${res.distanceM}m from center).",
                        isError = false
                    )
                } else if (todayRecord != null) {
                    val res = onCheckOut(todayRecord, coords, bytes)
                    punchFeedback = FeedbackMessage(
                        "Checked out at ${res.locName} (${res.distanceM}m from center).",
                        isError = false
                    )
                }
                selfieBytes = null
            }.onFailure { err ->
                punchFeedback = FeedbackMessage(err.message ?: "Punch operation failed.", isError = true)
            }
            punchBusy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero IST Clock & Today's Status
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        if (christmasThemeEnabled) {
                            listOf(ChristmasPineDeep, MarineTealPrimary)
                        } else {
                            listOf(MarineTealDeep, MarineTealPrimary)
                        }
                    )
                )
        ) {
            if (christmasThemeEnabled) {
                SnowfallCanvas(
                    modifier = Modifier.matchParentSize(),
                    lightOnDark = true,
                    flakeCount = 16
                )
                FestiveHollyCornerAccent(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Column {
                    if (christmasThemeEnabled) {
                        FestiveHolidayBadge(
                            label = "Season's Greetings · Holiday Shift",
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Text(
                        text = "INDIA STANDARD TIME · ${TimeAndGeo.formatDateReadable(TimeAndGeo.getTodayISO())}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MarineTealLight
                    )
                    Text(
                        text = istClock,
                        style = MaterialTheme.typography.headlineLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = SlateSurface
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Leave Bal: ${TimeAndGeo.formatDayCount(leaveBalance)}d",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MarineTealLight
                        )
                        Text("·", color = MarineTealLight)
                        Text(
                            text = "Active Sites: ${activeLocations.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MarineTealLight
                        )
                    }
                }

                Surface(
                    color = SlateSurface.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SlateSurface.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Today's Status",
                                style = MaterialTheme.typography.labelMedium,
                                color = MarineTealLight,
                                fontWeight = FontWeight.SemiBold
                            )
                            StatusBadge(status = todayRecord?.status)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Check-In", style = MaterialTheme.typography.labelSmall, color = MarineTealLight)
                                Text(
                                    text = TimeAndGeo.formatTimeIST(todayRecord?.checkInTime),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateSurface
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Check-Out", style = MaterialTheme.typography.labelSmall, color = MarineTealLight)
                                Text(
                                    text = TimeAndGeo.formatTimeIST(todayRecord?.checkOutTime),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateSurface
                                )
                            }
                        }
                        if (!todayRecord?.checkInTime.isNullOrBlank()) {
                            HorizontalDivider(color = SlateSurface.copy(alpha = 0.2f))
                            Text(
                                text = "Shift Duration: ${TimeAndGeo.formatDurationBetween(todayRecord?.checkInTime, todayRecord?.checkOutTime)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MarineTealLight
                            )
                        }
                    }
                }
            }
        }

        // Camera Selfie Card
        CameraSelfieBox(
            capturedBytes = selfieBytes,
            onCaptured = { selfieBytes = it }
        )

        // GPS Geofence & Check-In / Check-Out Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, SlateBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "GPS Geofence Verification",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { requestAndCaptureGps() },
                        enabled = !gpsBusy,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("refresh_gps_button")
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (gpsBusy) "Locating..." else "Refresh GPS")
                    }
                }

                Surface(
                    color = SlateSurfaceAlt,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (gpsCoords != null) {
                            Text(
                                text = "Coords: ${String.format(java.util.Locale.US, "%.5f", gpsCoords!!.lat)}, ${String.format(java.util.Locale.US, "%.5f", gpsCoords!!.lng)} (±${gpsCoords!!.accuracyM.roundToInt()}m)",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = SlateTextSecondary
                            )
                        } else {
                            Text(
                                text = "Waiting for GPS coordinates...",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextMuted
                            )
                        }

                        if (localGeoPreview != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (localGeoPreview.allowed) EmeraldSuccess else RedDanger,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (localGeoPreview.allowed) {
                                        "Inside ${localGeoPreview.locName} (${localGeoPreview.distanceM}m / ${localGeoPreview.radiusM}m)"
                                    } else {
                                        "Outside ${localGeoPreview.locName} (${localGeoPreview.distanceM}m > ${localGeoPreview.radiusM}m)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (localGeoPreview.allowed) EmeraldSuccess else RedDanger
                                )
                            }
                        }

                        if (!gpsWarning.isNullOrBlank()) {
                            Text(
                                text = gpsWarning!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning
                            )
                        }
                    }
                }

                FeedbackBanner(feedback = punchFeedback, onDismiss = { punchFeedback = null })

                // Clear Checked In -> Check Out transition state
                when {
                    !hasCheckedIn -> {
                        Button(
                            onClick = { triggerPunch(isCheckIn = true) },
                            enabled = !punchBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("check_in_now_button")
                        ) {
                            if (punchBusy) {
                                CircularProgressIndicator(color = SlateSurface, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Verifying & Punching In...")
                            } else {
                                Text("Check In Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    hasCheckedIn && !hasCheckedOut -> {
                        Surface(
                            color = EmeraldContainer,
                            border = BorderStroke(1.dp, EmeraldBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Checked In (${TimeAndGeo.formatTimeIST(todayRecord?.checkInTime)})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSuccess
                                )
                            }
                        }

                        Button(
                            onClick = { triggerPunch(isCheckIn = false) },
                            enabled = !punchBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("check_out_now_button")
                        ) {
                            if (punchBusy) {
                                CircularProgressIndicator(color = SlateSurface, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Verifying & Checking Out...")
                            } else {
                                Text("Check Out Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    else -> {
                        Surface(
                            color = EmeraldContainer,
                            border = BorderStroke(1.dp, EmeraldBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Attendance completed for today (${TimeAndGeo.formatDateReadable(TimeAndGeo.getTodayISO())}). Checked in at ${TimeAndGeo.formatTimeIST(todayRecord?.checkInTime)} · out at ${TimeAndGeo.formatTimeIST(todayRecord?.checkOutTime)}.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldSuccess,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                punchBusy = true
                                punchFeedback = null
                                runCatching {
                                    val coords = gpsCoords ?: captureGpsNow()
                                    val res = onVerifyGeofence(coords)
                                    punchFeedback = FeedbackMessage(
                                        "Verified inside ${res.locName} (${res.distanceM}m / ${res.radiusM}m allowed).",
                                        isError = false
                                    )
                                }.onFailure { err ->
                                    punchFeedback = FeedbackMessage(err.message ?: "Geofence check failed.", isError = true)
                                }
                                punchBusy = false
                            }
                        },
                        enabled = !punchBusy,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("verify_geofence_button")
                    ) {
                        Text("Verify Geofence", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { scope.launch { onRefreshAll() } },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("sync_records_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync Records", maxLines = 1)
                    }
                }
            }
        }

        // My Attendance History
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, SlateBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "My Attendance History",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HistoryFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = historyMode == mode,
                            onClick = { historyMode = mode },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MarineTealPrimary,
                                selectedLabelColor = SlateSurface
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        OutlinedButton(
                            onClick = { statusMenuExpanded = true },
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text(
                                text = if (historyStatus == "all") "All Statuses" else AttendanceStatus.fromApi(historyStatus).label
                            )
                        }
                        DropdownMenu(
                            expanded = statusMenuExpanded,
                            onDismissRequest = { statusMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Statuses") },
                                onClick = {
                                    historyStatus = "all"
                                    statusMenuExpanded = false
                                }
                            )
                            AttendanceStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.label) },
                                    onClick = {
                                        historyStatus = st.apiValue
                                        statusMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    when (historyMode) {
                        HistoryFilterMode.MONTH -> {
                            OutlinedButton(
                                onClick = { showMonthPicker = true },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                            ) {
                                Text(filterMonthKey, fontFamily = FontFamily.Monospace)
                            }
                        }
                        HistoryFilterMode.YEAR -> {
                            OutlinedTextField(
                                value = filterYear,
                                onValueChange = { filterYear = it.filter(Char::isDigit).take(4) },
                                label = { Text("Year") },
                                singleLine = true,
                                modifier = Modifier.width(100.dp)
                            )
                        }
                        else -> Unit
                    }
                }

                if (historyMode == HistoryFilterMode.RANGE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rangeStart,
                            onValueChange = { rangeStart = it },
                            label = { Text("From") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rangeEnd,
                            onValueChange = { rangeEnd = it },
                            label = { Text("To") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                when {
                    historyLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MarineTealPrimary, modifier = Modifier.size(26.dp))
                        }
                    }
                    filteredHistory.isEmpty() -> {
                        EmptyStateCard(
                            title = "No attendance records",
                            subtitle = "No logs match the selected timeframe or status filter."
                        )
                    }
                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filteredHistory.forEach { rec ->
                                val adminInfo = TimeAndGeo.extractAdminAttributionInfo(rec)
                                Surface(
                                    color = SlateSurfaceAlt,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = TimeAndGeo.formatDateReadable(rec.attendanceDate),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            )
                                            StatusBadge(status = rec.status)
                                        }
                                        Text(
                                            text = "In: ${TimeAndGeo.formatTimeIST(rec.checkInTime)} · Out: ${TimeAndGeo.formatTimeIST(rec.checkOutTime)} · Dur: ${TimeAndGeo.formatDurationBetween(rec.checkInTime, rec.checkOutTime)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = SlateTextSecondary
                                        )
                                        if (adminInfo != null) {
                                            AdminAttributionBadge(info = adminInfo)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonthKey = filterMonthKey,
            onDismiss = { showMonthPicker = false },
            onSelect = { filterMonthKey = it }
        )
    }
}
