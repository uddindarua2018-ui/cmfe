package com.example.util

import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.GeofenceResult
import com.example.model.GpsCoords
import com.example.model.WorkLocation
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object TimeAndGeo {
    val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

    private val isoDateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val monthFmt = DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)
    private val clockFmt = DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.US)
    private val time12Fmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
    private val time24Fmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val dateReadableFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val monthReadableFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
    private val dateTimeReadableFmt = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH)

    fun nowIso(): String = Instant.now().toString()

    fun getTodayISO(): String = ZonedDateTime.now(IST_ZONE).format(isoDateFmt)

    fun getCurrentMonthIST(): String = ZonedDateTime.now(IST_ZONE).format(monthFmt)

    fun getCurrentYearIST(): String = ZonedDateTime.now(IST_ZONE).year.toString()

    fun getCurrentClockIST(): String =
        ZonedDateTime.now(IST_ZONE).format(clockFmt).lowercase(Locale.US)

    fun getDaysInMonth(monthKey: String): Int = runCatching {
        YearMonth.parse(monthKey.trim()).lengthOfMonth()
    }.getOrDefault(30)

    fun parseEpochMillis(isoStr: String?): Long? {
        if (isoStr.isNullOrBlank()) return null
        return runCatching { Instant.parse(isoStr.trim()).toEpochMilli() }
            .recoverCatching { ZonedDateTime.parse(isoStr.trim()).toInstant().toEpochMilli() }
            .getOrNull()
    }

    fun formatTimeIST(iso: String?): String {
        val ms = parseEpochMillis(iso) ?: return "-"
        return Instant.ofEpochMilli(ms).atZone(IST_ZONE).format(time12Fmt).lowercase(Locale.US)
    }

    fun formatDateTimeIST(iso: String?): String {
        val ms = parseEpochMillis(iso) ?: return "-"
        val zdt = Instant.ofEpochMilli(ms).atZone(IST_ZONE)
        return "${zdt.format(dateReadableFmt)}, ${zdt.format(time12Fmt).lowercase(Locale.US)}"
    }

    fun formatDateReadable(dateStr: String?): String {
        if (dateStr.isNullOrBlank()) return "-"
        return runCatching {
            LocalDate.parse(dateStr.trim(), isoDateFmt).format(dateReadableFmt)
        }.getOrDefault(dateStr)
    }

    fun formatMonthReadable(monthKey: String): String = runCatching {
        YearMonth.parse(monthKey.trim(), monthFmt).atDay(1).format(monthReadableFmt)
    }.getOrDefault(monthKey)

    fun toTimeInputValue(iso: String?): String {
        val ms = parseEpochMillis(iso) ?: return ""
        return Instant.ofEpochMilli(ms).atZone(IST_ZONE).format(time24Fmt)
    }

    fun combineDateAndTimeToIso(dateStr: String, timeStr: String): String? {
        val cleanDate = dateStr.trim()
        val cleanTime = timeStr.trim()
        if (cleanDate.isEmpty() || cleanTime.isEmpty()) return null
        return runCatching {
            val d = LocalDate.parse(cleanDate, isoDateFmt)
            val t = LocalTime.parse(cleanTime, time24Fmt)
            ZonedDateTime.of(d, t, IST_ZONE).toInstant().toString()
        }.getOrNull()
    }

    fun formatDurationBetween(startIso: String?, endIso: String?, nowMs: Long = System.currentTimeMillis()): String {
        val start = parseEpochMillis(startIso) ?: return "-"
        val end = if (!endIso.isNullOrBlank()) parseEpochMillis(endIso) else nowMs
        if (end == null || end < start) return "-"
        val totalMins = Duration.ofMillis(end - start).toMinutes()
        val hrs = totalMins / 60
        val mins = totalMins % 60
        return String.format(Locale.US, "%02dh %02dm", hrs, mins)
    }

    fun formatRemainingExpiry(expiresAtIso: String?, nowMs: Long = System.currentTimeMillis()): String {
        val expMs = parseEpochMillis(expiresAtIso) ?: return ""
        val diffMs = expMs - nowMs
        if (diffMs <= 0) return "Expired"
        val totalMins = diffMs / 60000L
        val hrs = totalMins / 60L
        val mins = totalMins % 60L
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

    fun hasValidCoords(coords: GpsCoords?): Boolean {
        if (coords == null) return false
        if (!coords.lat.isFinite() || !coords.lng.isFinite()) return false
        if (kotlin.math.abs(coords.lat) > 90.0 || kotlin.math.abs(coords.lng) > 180.0) return false
        if (coords.lat == 0.0 && coords.lng == 0.0) return false
        return true
    }

    fun getGpsAccuracyWarning(coords: GpsCoords?): String? {
        if (!hasValidCoords(coords) || coords == null) return null
        if (!coords.accuracyM.isFinite() || coords.accuracyM <= 0.0) {
            return "Warning: GPS accuracy value unavailable. Checking against admin configured radius."
        }
        if (coords.accuracyM > 100.0) {
            return "Warning: Low GPS accuracy (±${coords.accuracyM.roundToInt()}m). Checking against admin configured radius."
        }
        return null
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
        if (!allowException && !hasValidCoords(coords)) {
            throw IllegalStateException("GPS location is required. Please enable location services and capture GPS first.")
        }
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

        val valid = coords!!
        val warning = getGpsAccuracyWarning(valid)
        var nearest: GeofenceResult? = null

        for (loc in activeLocs) {
            val radius = loc.radiusM.roundToInt()
            val dist = calcDistanceMeters(valid.lat, valid.lng, loc.lat, loc.lng)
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
            val rounded = dist.roundToInt()
            if (nearest == null || rounded < nearest.distanceM) {
                nearest = GeofenceResult(
                    allowed = false,
                    locName = loc.name,
                    distanceM = rounded,
                    radiusM = radius,
                    warning = warning,
                    usedException = false
                )
            }
        }
        return nearest ?: throw IllegalStateException("Active work location radius is invalid.")
    }

    private val checkoutSelfieRegex = Regex("Checkout Selfie:\\s*([^\\s|]+)", RegexOption.IGNORE_CASE)
    private val adminTagRegex = Regex("\\[AdminAction:\\s*([^\\]]+)]")

    fun extractCheckoutSelfiePath(remarks: String?): String? {
        if (remarks.isNullOrBlank()) return null
        return checkoutSelfieRegex.find(remarks)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    data class AdminActionPayload(
        val actionById: String?,
        val actionByName: String,
        val actionByCode: String?,
        val actionByRole: String,
        val actionType: String,
        val actionLabel: String,
        val actionAtIso: String
    )

    data class AdminAttributionInfo(
        val headline: String,
        val metaDetail: String?,
        val isRejection: Boolean,
        val isApproval: Boolean,
        val fullText: String
    )

    fun statusLabelText(status: String?): String = when (status?.lowercase()) {
        "present" -> "Present"
        "half_day" -> "Half Day"
        "leave" -> "Leave"
        "absent" -> "Absent"
        "rejected" -> "Rejected"
        else -> "Not Marked"
    }

    fun resolveAdminDisplayName(admin: Employee?): String =
        admin?.fullName?.trim()?.takeIf { it.isNotEmpty() }
            ?: admin?.employeeCode?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Admin"

    fun formatAdminRolePrefix(role: String?): String =
        if (role?.trim().equals("super_admin", ignoreCase = true)) "super admin" else "admin"

    fun resolveAdminAction(
        admin: Employee?,
        previousRecord: AttendanceRecord?,
        newStatus: String,
        newCheckInIso: String? = null,
        newCheckOutIso: String? = null,
        explicitActionType: String? = null,
        actionAtIso: String = nowIso()
    ): AdminActionPayload {
        val cleanName = resolveAdminDisplayName(admin)
        val cleanCode = admin?.employeeCode?.trim()?.takeIf { it.isNotEmpty() }
        val cleanRole = admin?.role?.trim()?.takeIf { it.isNotEmpty() } ?: "admin"
        val rolePrefix = formatAdminRolePrefix(cleanRole)

        var resolvedType = explicitActionType?.trim().orEmpty()
        if (resolvedType.isEmpty()) {
            resolvedType = when {
                newStatus == "rejected" -> "rejected"
                previousRecord?.checkInTime.isNullOrBlank() && !newCheckInIso.isNullOrBlank() && newCheckOutIso.isNullOrBlank() -> "checked_in"
                !newCheckOutIso.isNullOrBlank() && (previousRecord?.checkOutTime.isNullOrBlank() || previousRecord?.checkOutTime != newCheckOutIso) -> "checked_out"
                newStatus == "present" && previousRecord?.status != "present" -> "approved"
                previousRecord == null && !newCheckInIso.isNullOrBlank() -> "checked_in"
                else -> "updated"
            }
        }

        val label = when (resolvedType) {
            "checked_in" -> "Checked in by $rolePrefix $cleanName"
            "checked_out" -> "Checked out by $rolePrefix $cleanName"
            "approved" -> "Approved by $rolePrefix $cleanName"
            "rejected" -> "Rejected by $rolePrefix $cleanName"
            else -> "Updated (${statusLabelText(newStatus)}) by $rolePrefix $cleanName"
        }

        return AdminActionPayload(
            actionById = admin?.id?.trim()?.takeIf { it.isNotEmpty() },
            actionByName = cleanName,
            actionByCode = cleanCode,
            actionByRole = cleanRole,
            actionType = resolvedType,
            actionLabel = label,
            actionAtIso = actionAtIso
        )
    }

    fun stripAdminAttributionFromRemarks(remarks: String?): String {
        if (remarks.isNullOrBlank()) return ""
        return adminTagRegex.replace(remarks, "")
            .split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" | ")
    }

    fun mergeRemarksWithAdminAttribution(
        remarks: String?,
        actionLabel: String,
        actionAtIso: String,
        adminCode: String?,
        adminRole: String?
    ): String {
        val base = stripAdminAttributionFromRemarks(remarks)
        val idParts = buildList {
            adminCode?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
            adminRole?.trim()?.takeIf { it.isNotEmpty() && !it.equals("employee", ignoreCase = true) }
                ?.let { add(it.uppercase(Locale.US)) }
        }
        val metaPart = if (idParts.isNotEmpty()) " [${idParts.joinToString(" · ")}]" else ""
        val tag = "[AdminAction: $actionLabel$metaPart · ${formatDateTimeIST(actionAtIso)}]"
        return if (base.isNotEmpty()) "$base | $tag" else tag
    }

    fun extractAdminAttributionInfo(record: AttendanceRecord?): AdminAttributionInfo? {
        if (record == null) return null

        var headline = record.actionLabel?.trim()?.takeIf { it.isNotEmpty() }
        if (headline == null && !record.actionByName.isNullOrBlank()) {
            val rolePrefix = formatAdminRolePrefix(record.actionByRole)
            val cleanName = record.actionByName.trim()
            headline = when (record.actionType?.lowercase()) {
                "checked_in" -> "Checked in by $rolePrefix $cleanName"
                "checked_out" -> "Checked out by $rolePrefix $cleanName"
                "approved" -> "Approved by $rolePrefix $cleanName"
                "rejected" -> "Rejected by $rolePrefix $cleanName"
                else -> "Updated by $rolePrefix $cleanName"
            }
        }

        if (headline != null) {
            val parts = buildList {
                val code = record.actionByCode?.trim()
                if (!code.isNullOrEmpty() && !code.equals(record.actionByName?.trim(), ignoreCase = true)) {
                    add(code)
                }
                val roleTag = record.actionByRole?.trim()
                if (!roleTag.isNullOrEmpty() && !roleTag.equals("admin", ignoreCase = true)) {
                    add(roleTag.replace("_", " ").uppercase(Locale.US))
                }
                val formattedTime = formatDateTimeIST(record.actionAt)
                if (formattedTime != "-") add(formattedTime)
            }
            val metaDetail = parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
            val isRejection = record.actionType == "rejected" ||
                headline.lowercase(Locale.US).startsWith("rejected") ||
                record.status == "rejected"
            val isApproval = record.actionType == "approved" ||
                headline.lowercase(Locale.US).startsWith("approved")
            return AdminAttributionInfo(
                headline = headline,
                metaDetail = metaDetail,
                isRejection = isRejection,
                isApproval = isApproval,
                fullText = if (metaDetail != null) "$headline · $metaDetail" else headline
            )
        }

        val remarksMatch = adminTagRegex.find(record.remarks.orEmpty())?.groupValues?.getOrNull(1)?.trim()
        if (!remarksMatch.isNullOrEmpty()) {
            val isRejection = remarksMatch.lowercase(Locale.US).startsWith("rejected") || record.status == "rejected"
            val isApproval = remarksMatch.lowercase(Locale.US).startsWith("approved")
            return AdminAttributionInfo(
                headline = remarksMatch,
                metaDetail = null,
                isRejection = isRejection,
                isApproval = isApproval,
                fullText = remarksMatch
            )
        }
        return null
    }

    fun formatInr(amount: Double): String {
        val safe = if (amount.isFinite()) amount else 0.0
        val symbols = DecimalFormatSymbols(Locale("en", "IN"))
        val fmt = DecimalFormat("#,##,##0.##", symbols)
        return "₹${fmt.format(safe)}"
    }

    fun formatDayCount(value: Double): String {
        val rounded = (value * 100.0).roundToInt() / 100.0
        return if (kotlin.math.abs(rounded - rounded.roundToInt()) < 0.001) {
            rounded.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
