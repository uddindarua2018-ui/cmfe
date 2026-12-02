package com.example.util

import com.example.model.GeofenceResult
import com.example.model.GpsCoords
import com.example.model.WorkLocation
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object TimeAndGeo {
    val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
    private val IST_OFFSET: ZoneOffset = ZoneOffset.ofHoursMinutes(5, 30)

    private val CLOCK_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("hh:mm:ss a", Locale("en", "IN"))
    private val TIME_SHORT_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("hh:mm a", Locale("en", "IN"))
    private val TIME_24_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val DATE_READABLE_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("en", "IN"))

    fun getTodayISO(): String = LocalDate.now(IST_ZONE).toString()

    fun getCurrentMonthIST(): String = getTodayISO().take(7)

    fun getCurrentYearIST(): String = getTodayISO().take(4)

    fun getCurrentClockIST(): String =
        Instant.now().atZone(IST_ZONE).format(CLOCK_FMT).lowercase(Locale.US)

    fun formatTimeIST(isoStr: String?): String {
        if (isoStr.isNullOrBlank()) return "-"
        return runCatching {
            Instant.parse(isoStr).atZone(IST_ZONE).format(TIME_SHORT_FMT).lowercase(Locale.US)
        }.getOrElse {
            runCatching {
                java.time.OffsetDateTime.parse(isoStr)
                    .atZoneSameInstant(IST_ZONE)
                    .format(TIME_SHORT_FMT)
                    .lowercase(Locale.US)
            }.getOrDefault("-")
        }
    }

    fun formatDateReadable(dateStr: String?): String {
        if (dateStr.isNullOrBlank()) return "-"
        return runCatching {
            LocalDate.parse(dateStr).format(DATE_READABLE_FMT)
        }.getOrDefault(dateStr)
    }

    fun toTimeInputValue(isoStr: String?): String {
        if (isoStr.isNullOrBlank()) return ""
        return runCatching {
            Instant.parse(isoStr).atZone(IST_ZONE).format(TIME_24_FMT)
        }.getOrElse {
            runCatching {
                java.time.OffsetDateTime.parse(isoStr)
                    .atZoneSameInstant(IST_ZONE)
                    .format(TIME_24_FMT)
            }.getOrDefault("")
        }
    }

    fun combineDateAndTimeToISO(dateStr: String, timeStr: String): String? {
        if (dateStr.isBlank() || timeStr.isBlank()) return null
        return runCatching {
            val d = LocalDate.parse(dateStr.trim())
            val t = LocalTime.parse(timeStr.trim())
            LocalDateTime.of(d, t).atOffset(IST_OFFSET).toInstant().toString()
        }.getOrNull()
    }

    fun parseEpochMillis(isoStr: String?): Long? {
        if (isoStr.isNullOrBlank()) return null
        return runCatching { Instant.parse(isoStr).toEpochMilli() }.getOrElse {
            runCatching { java.time.OffsetDateTime.parse(isoStr).toInstant().toEpochMilli() }.getOrNull()
        }
    }

    fun formatDurationBetween(startIso: String?, endIso: String?, nowMs: Long = System.currentTimeMillis()): String {
        val start = parseEpochMillis(startIso) ?: return "-"
        val end = if (!endIso.isNullOrBlank()) parseEpochMillis(endIso) ?: return "-" else nowMs
        if (end < start) return "-"
        val totalMins = ((end - start) / 60000L).toInt()
        val hrs = totalMins / 60
        val mins = totalMins % 60
        return String.format(Locale.US, "%02dh %02dm", hrs, mins)
    }

    fun formatDateTimeIST(isoStr: String?): String {
        val ms = parseEpochMillis(isoStr) ?: return "-"
        val zdt = Instant.ofEpochMilli(ms).atZone(IST_ZONE)
        val datePart = zdt.toLocalDate().format(DATE_READABLE_FMT)
        val timePart = zdt.format(TIME_SHORT_FMT).lowercase(Locale.US)
        return "$datePart, $timePart"
    }

    fun formatRemainingExpiry(expiresAtIso: String?, nowMs: Long = System.currentTimeMillis()): String {
        val expMs = parseEpochMillis(expiresAtIso) ?: return ""
        val diffMs = expMs - nowMs
        if (diffMs <= 0L) return "Expired"
        val totalMins = (diffMs / 60000L).toInt()
        val hrs = totalMins / 60
        val mins = totalMins % 60
        return if (hrs > 0) "${hrs}h ${mins}m left" else "${mins}m left"
    }

    fun calcDistanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        return 2.0 * r * asin(sqrt(a))
    }

    fun getDaysInMonth(monthKey: String): Int {
        return runCatching {
            val parts = monthKey.split("-")
            YearMonth.of(parts[0].toInt(), parts[1].toInt()).lengthOfMonth()
        }.getOrDefault(30)
    }

    fun hasValidCoords(coords: GpsCoords?): Boolean {
        if (coords == null) return false
        if (!coords.lat.isFinite() || !coords.lng.isFinite()) return false
        if (kotlin.math.abs(coords.lat) > 90.0 || kotlin.math.abs(coords.lng) > 180.0) return false
        if (coords.lat == 0.0 && coords.lng == 0.0) return false
        return true
    }

    fun getGPSAccuracyWarning(coords: GpsCoords?): String? {
        if (!hasValidCoords(coords) || coords == null) return null
        if (!coords.accuracyM.isFinite() || coords.accuracyM <= 0.0) {
            return "Warning: GPS accuracy value unavailable. Checking against admin configured radius."
        }
        if (coords.accuracyM > 100.0) {
            return "Warning: Low GPS accuracy (±${coords.accuracyM.roundToInt()}m). Checking against admin configured radius."
        }
        return null
    }

    fun validateGPSAccuracy(coords: GpsCoords?, allowException: Boolean = false) {
        if (allowException) return
        if (!hasValidCoords(coords)) {
            throw IllegalStateException(
                "GPS location is required. Please enable location services and capture GPS first."
            )
        }
    }

    fun evaluateGeofence(
        coords: GpsCoords?,
        locations: List<WorkLocation>,
        allowException: Boolean = false
    ): GeofenceResult {
        val activeLocs = locations.filter { it.isActive && it.radiusM > 0 }
        if (activeLocs.isEmpty()) {
            throw IllegalStateException("No active work location is configured. Please contact your admin.")
        }

        validateGPSAccuracy(coords, allowException)

        if (!hasValidCoords(coords) && allowException) {
            val primaryLoc = activeLocs.first()
            return GeofenceResult(
                allowed = true,
                locName = primaryLoc.name,
                distanceM = 0,
                radiusM = primaryLoc.radiusM.roundToInt(),
                warning = "Admin GPS exception applied: location coordinates were unavailable.",
                usedException = true
            )
        }

        val validCoords = coords!!
        val warning = getGPSAccuracyWarning(validCoords)
        var nearest: GeofenceResult? = null

        for (loc in activeLocs) {
            val radius = loc.radiusM.roundToInt()
            val dist = calcDistanceMeters(validCoords.lat, validCoords.lng, loc.lat, loc.lng)
            if (dist <= loc.radiusM) {
                return GeofenceResult(
                    allowed = true,
                    locName = loc.name,
                    distanceM = dist.roundToInt(),
                    radiusM = radius,
                    warning = warning,
                    usedException = false
                )
            }
            val roundedDist = dist.roundToInt()
            if (nearest == null || roundedDist < nearest.distanceM) {
                nearest = GeofenceResult(
                    allowed = false,
                    locName = loc.name,
                    distanceM = roundedDist,
                    radiusM = radius,
                    warning = warning,
                    usedException = false
                )
            }
        }

        return nearest
            ?: throw IllegalStateException("Active work location radius is invalid. Please contact your admin.")
    }

    fun extractCheckoutSelfiePath(remarks: String?): String? {
        if (remarks.isNullOrBlank()) return null
        val regex = Regex("""Checkout Selfie:\s*([^\s|]+)""", RegexOption.IGNORE_CASE)
        return regex.find(remarks)?.groupValues?.getOrNull(1)?.trim()
    }

    private val ADMIN_TAG_REGEX = Regex("""\[AdminAction:\s*([^\]]+)]""")

    fun buildAdminActionLabel(
        adminName: String,
        previousRecord: com.example.model.AttendanceRecord?,
        newStatus: String,
        newCheckInIso: String?,
        newCheckOutIso: String?
    ): String {
        val cleanAdmin = adminName.trim().ifBlank { "Admin" }
        return when {
            newStatus == "rejected" -> "Rejected by admin $cleanAdmin"
            previousRecord?.checkInTime.isNullOrBlank() && !newCheckInIso.isNullOrBlank() && newCheckOutIso.isNullOrBlank() ->
                "Checked in by admin $cleanAdmin"
            previousRecord?.checkOutTime.isNullOrBlank() && !newCheckOutIso.isNullOrBlank() ->
                "Checked out by admin $cleanAdmin"
            newStatus == "present" && previousRecord?.status != "present" ->
                "Approved by admin $cleanAdmin"
            else -> "Updated (${statusLabelText(newStatus)}) by admin $cleanAdmin"
        }
    }

    fun stripAdminAttributionFromRemarks(remarks: String?): String {
        if (remarks.isNullOrBlank()) return ""
        return remarks.replace(ADMIN_TAG_REGEX, "")
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" | ")
    }

    fun mergeRemarksWithAdminAttribution(
        remarks: String?,
        actionLabel: String,
        actionAtIso: String
    ): String {
        val base = stripAdminAttributionFromRemarks(remarks)
        val tag = "[AdminAction: $actionLabel · ${formatDateTimeIST(actionAtIso)}]"
        return if (base.isBlank()) tag else "$base | $tag"
    }

    fun extractAdminAttribution(record: com.example.model.AttendanceRecord?): String? {
        if (record == null) return null
        if (!record.actionLabel.isNullOrBlank()) {
            val timeSuffix = record.actionAt?.let { " · ${formatDateTimeIST(it)}" }.orEmpty()
            return "${record.actionLabel}$timeSuffix"
        }
        if (!record.actionByName.isNullOrBlank()) {
            val timeSuffix = record.actionAt?.let { " · ${formatDateTimeIST(it)}" }.orEmpty()
            return "Updated by admin ${record.actionByName}$timeSuffix"
        }
        val remarksMatch = record.remarks?.let { ADMIN_TAG_REGEX.find(it)?.groupValues?.getOrNull(1)?.trim() }
        if (!remarksMatch.isNullOrBlank()) return remarksMatch
        return null
    }

    fun statusLabelText(status: String?): String = when (status) {
        "present" -> "Present"
        "half_day" -> "Half Day"
        "leave" -> "Leave"
        "absent" -> "Absent"
        "rejected" -> "Rejected"
        else -> "Not Marked"
    }

    fun formatInr(amount: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
        nf.maximumFractionDigits = 2
        return "₹${nf.format(amount)}"
    }
}
