package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SupabaseClient
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.MonthlyReportRow
import com.example.model.ShortfallAdjustment
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red200
import com.example.ui.theme.Red50
import com.example.ui.theme.Red700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.util.TimeAndGeo
import com.example.viewmodel.formatDayCount
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.max
import kotlin.math.roundToInt

private data class ShortfallRow(
    val employeeId: String?,
    val employeeCode: String,
    val fullName: String,
    val presentDays: Double,
    val halfDays: Double,
    val workedDays: Double,
    val leaveTaken: Double,
    val monthlyLeaveQuota: Double,
    val presentPlusLeave: Double,
    val payableDays: Double,
    val shortfallDays: Double,
    val extraRemainingMonthLeave: Double,
    val leaveBalance: Double,
    val monthlySalary: Double,
    val estimatedSalary: Double,
    val adjustedPayable: Double?,
    val isAdjusted: Boolean,
    val adjustedByName: String? = null,
    val lastLeaveDelta: Double? = null,
    val lastReason: String? = null
)

@Composable
fun AdminShortfallTab(
    employees: List<Employee>,
    reportRows: List<MonthlyReportRow>,
    loading: Boolean,
    shortfallAdjustments: Map<String, ShortfallAdjustment> = emptyMap(),
    currentAdmin: Employee? = null,
    supabase: SupabaseClient,
    onLoadShortfall: (monthKey: String, onError: (String) -> Unit) -> Unit,
    onAdjustmentSavedLocally: (ShortfallAdjustment) -> Unit = {},
    onSettled: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var monthKey by remember { mutableStateOf(TimeAndGeo.getCurrentMonthIST()) }
    var targetDaysText by remember { mutableStateOf(TimeAndGeo.getDaysInMonth(monthKey).toString()) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }

    var adjustTarget by remember { mutableStateOf<ShortfallRow?>(null) }
    var adjDelta by remember { mutableStateOf("") }
    var adjSalary by remember { mutableStateOf("") }
    var adjReason by remember { mutableStateOf("") }
    var adjBusy by remember { mutableStateOf(false) }
    var dialogFeedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    fun reload() {
        feedback = null
        onLoadShortfall(monthKey) { err ->
            feedback = FeedbackMessage(err, isError = true)
        }
    }

    LaunchedEffect(monthKey) {
        reload()
    }

    val targetDays = (targetDaysText.toIntOrNull() ?: TimeAndGeo.getDaysInMonth(monthKey)).coerceAtLeast(1)

    val rows = remember(reportRows, employees, targetDays, shortfallAdjustments) {
        reportRows.map { r ->
            val matched = employees.firstOrNull { it.id == r.employeeId || it.employeeCode == r.employeeCode }
            val resolvedId = r.employeeId ?: matched?.id
            val adj = resolvedId?.let { shortfallAdjustments[it] }
            val worked = ((r.presentDays + r.halfDays * 0.5) * 100.0).roundToInt() / 100.0
            val monthlyQuota = r.holidayDays
            val presentPlusLeave = ((worked + monthlyQuota) * 100.0).roundToInt() / 100.0
            val shortfall = (max(0.0, targetDays - presentPlusLeave) * 100.0).roundToInt() / 100.0
            val extraOvertime = max(0.0, presentPlusLeave - targetDays)
            val unusedQuota = max(0.0, monthlyQuota - r.leaveDays)
            val extraRemaining = (max(extraOvertime, unusedQuota) * 100.0).roundToInt() / 100.0
            val basePay = adj?.originalPayable ?: (r.payoutAmount ?: r.estimatedSalary)

            ShortfallRow(
                employeeId = resolvedId,
                employeeCode = r.employeeCode,
                fullName = r.fullName,
                presentDays = r.presentDays,
                halfDays = r.halfDays,
                workedDays = worked,
                leaveTaken = r.leaveDays,
                monthlyLeaveQuota = monthlyQuota,
                presentPlusLeave = presentPlusLeave,
                payableDays = r.payableDays,
                shortfallDays = shortfall,
                extraRemainingMonthLeave = extraRemaining,
                leaveBalance = adj?.newLeaveBalance ?: r.leaveBalance,
                monthlySalary = r.monthlySalary,
                estimatedSalary = basePay,
                adjustedPayable = adj?.adjustedPayable ?: r.adjustedPayable,
                isAdjusted = adj != null || r.isShortfallAdjusted,
                adjustedByName = adj?.adjustedByName,
                lastLeaveDelta = adj?.leaveDelta,
                lastReason = adj?.reason
            )
        }
    }

    val shortfallStaffCount = remember(rows) { rows.count { it.shortfallDays > 0 } }
    val adjustedCount = remember(rows) { rows.count { it.isAdjusted } }
    val totalShortfallDays = remember(rows) {
        (rows.sumOf { it.shortfallDays } * 100.0).roundToInt() / 100.0
    }
    val totalExtraLeaves = remember(rows) {
        (rows.sumOf { it.extraRemainingMonthLeave } * 100.0).roundToInt() / 100.0
    }
    val totalOriginalPayable = remember(rows) {
        (rows.sumOf { it.estimatedSalary } * 100.0).roundToInt() / 100.0
    }
    val totalEffectivePayable = remember(rows) {
        (rows.sumOf { it.adjustedPayable ?: it.estimatedSalary } * 100.0).roundToInt() / 100.0
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(
                            "Shortfall Attendance & Month-End Adjustment",
                            style = MaterialTheme.typography.titleMedium,
                            color = Slate900
                        )
                        Text(
                            "Compare Present + Monthly Leave against 100% target days and settle leave & payable balances.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { showMonthPicker = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(monthKey, fontFamily = MonoFontFamily)
                        }
                        OutlinedTextField(
                            value = targetDaysText,
                            onValueChange = { targetDaysText = it.filter(Char::isDigit).take(2) },
                            label = { Text("100% Target Days") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = { reload() },
                        enabled = !loading,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("shortfall_recalculate_button")
                    ) {
                        if (loading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Recalculate")
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricCard(
                            title = "With Shortfall",
                            value = shortfallStaffCount.toString(),
                            valueColor = Red700,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Shortfall Days",
                            value = "${formatDayCount(totalShortfallDays)}d",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMetricCard(
                            title = "Unused / Extra Leave",
                            value = "${formatDayCount(totalExtraLeaves)}d",
                            valueColor = Teal800,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Adjusted Staff",
                            value = "$adjustedCount/${rows.size}",
                            valueColor = Emerald700,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (rows.isNotEmpty()) {
                        Surface(
                            color = if (adjustedCount > 0) Emerald50 else Slate50,
                            border = BorderStroke(1.dp, if (adjustedCount > 0) Emerald600.copy(alpha = 0.35f) else Slate200),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Original Payable", style = MaterialTheme.typography.bodySmall, color = Slate700)
                                    Text(
                                        text = TimeAndGeo.formatInr(totalOriginalPayable),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate900
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Adjusted Payable", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Emerald700)
                                    Text(
                                        text = TimeAndGeo.formatInr(totalEffectivePayable),
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Emerald700
                                    )
                                }
                            }
                        }
                    }

                    FeedbackBanner(feedback)
                }
            }
        }

        if (loading && rows.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Teal700)
                }
            }
        } else if (rows.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Tune,
                    title = "No settlement data",
                    subtitle = "No settlement data found for $monthKey."
                )
            }
        } else {
            items(rows, key = { it.employeeCode }) { r ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (r.isAdjusted) Emerald600.copy(alpha = 0.4f) else Slate200
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(r.fullName, style = MaterialTheme.typography.titleSmall, color = Slate900)
                                    if (r.isAdjusted) {
                                        Surface(
                                            color = Emerald50,
                                            border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.35f)),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "Adjusted",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Emerald700,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${r.employeeCode} · Orig Payable: ${TimeAndGeo.formatInr(r.estimatedSalary)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate500
                                )
                            }
                            Text(
                                text = if (r.shortfallDays > 0) "-${formatDayCount(r.shortfallDays)}d" else "0d (100%)",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (r.shortfallDays > 0) Red700 else Emerald700
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Worked: ${formatDayCount(r.workedDays)}d (${formatDayCount(r.presentDays)}P+${formatDayCount(r.halfDays)}H)",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate700
                            )
                            Text(
                                text = "P+L: ${formatDayCount(r.presentPlusLeave)}/${targetDays}d",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate900
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Leave: ${formatDayCount(r.leaveTaken)}/${formatDayCount(r.monthlyLeaveQuota)}d · Payable: ${formatDayCount(r.payableDays)}d",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate500
                                )
                                Text(
                                    text = "+${formatDayCount(r.extraRemainingMonthLeave)}d unused · Bal: ${formatDayCount(r.leaveBalance)}d",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (r.leaveBalance < 0) Red700 else Teal800
                                )
                                if (r.adjustedPayable != null) {
                                    Surface(
                                        color = Emerald50,
                                        border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.3f)),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                            Text(
                                                text = "Original: ${TimeAndGeo.formatInr(r.estimatedSalary)} -> Adjusted Payable: ${TimeAndGeo.formatInr(r.adjustedPayable)}",
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Emerald700
                                            )
                                            val metaParts = listOfNotNull(
                                                r.lastLeaveDelta?.let { d -> "Leave ${if (d > 0) "+${formatDayCount(d)}" else formatDayCount(d)}d" },
                                                r.adjustedByName?.let { "by $it" }
                                            )
                                            if (metaParts.isNotEmpty()) {
                                                Text(
                                                    text = metaParts.joinToString(" · "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Emerald700.copy(alpha = 0.85f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.width(8.dp))

                            OutlinedButton(
                                onClick = {
                                    adjustTarget = r
                                    dialogFeedback = null
                                    adjDelta = when {
                                        r.isAdjusted -> ""
                                        r.shortfallDays > 0 -> (-r.shortfallDays).toString()
                                        r.extraRemainingMonthLeave > 0 -> r.extraRemainingMonthLeave.toString()
                                        else -> ""
                                    }
                                    adjSalary = if (r.monthlySalary > 0) r.monthlySalary.toString() else ""
                                    adjReason = r.lastReason?.takeIf { it.isNotBlank() } ?: if (r.shortfallDays > 0) {
                                        "Month-end shortfall settlement ($monthKey)"
                                    } else {
                                        "Month-end leave settlement ($monthKey)"
                                    }
                                    feedback = null
                                },
                                enabled = !r.employeeId.isNullOrBlank(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (r.isAdjusted) Emerald50 else Teal50,
                                    contentColor = if (r.isAdjusted) Emerald700 else Teal800,
                                    disabledContainerColor = Slate100,
                                    disabledContentColor = Slate500
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (r.isAdjusted) Emerald600.copy(alpha = 0.45f) else Teal200
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("shortfall_adjust_${r.employeeCode}")
                            ) {
                                Icon(
                                    imageVector = if (r.isAdjusted) Icons.Filled.CheckCircle else Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (r.isAdjusted) "Adjusted" else "Adjust", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Month-End Settlement Modal
    val target = adjustTarget
    if (target != null) {
        val monthlySalVal = adjSalary.toDoubleOrNull()?.coerceAtLeast(0.0) ?: target.monthlySalary
        val dailyRate = if (monthlySalVal > 0 && targetDays > 0) monthlySalVal / targetDays else 0.0
        val originalPayable = if (target.estimatedSalary > 0) {
            (target.estimatedSalary * 100.0).roundToInt() / 100.0
        } else {
            ((dailyRate * target.payableDays) * 100.0).roundToInt() / 100.0
        }
        val startingPayable = target.adjustedPayable ?: originalPayable
        val parsedDelta = adjDelta.toDoubleOrNull() ?: 0.0
        val previewLeaveBalance = ((target.leaveBalance + parsedDelta) * 100.0).roundToInt() / 100.0
        val previewAdjustedPayable = ((startingPayable + parsedDelta * dailyRate).coerceAtLeast(0.0) * 100.0)
            .roundToInt() / 100.0

        Dialog(
            onDismissRequest = { if (!adjBusy) adjustTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.White
            ) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Month-End Settlement · ${target.fullName}", style = MaterialTheme.typography.titleMedium, color = Slate900)
                            Text("${target.employeeCode} · $monthKey", fontFamily = MonoFontFamily, style = MaterialTheme.typography.bodySmall, color = Slate500)
                        }
                        IconButton(onClick = { if (!adjBusy) adjustTarget = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close modal")
                        }
                    }
                    HorizontalDivider(color = Slate200)

                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (target.isAdjusted && target.adjustedPayable != null) {
                            Surface(
                                color = Emerald50,
                                border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Previously Adjusted · Orig ${TimeAndGeo.formatInr(originalPayable)} -> Current ${TimeAndGeo.formatInr(target.adjustedPayable)}. Enter an additional +/- delta to re-adjust.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald700,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Surface(
                            color = Slate50,
                            border = BorderStroke(1.dp, Slate200),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Present + Leave", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    Text("${formatDayCount(target.presentPlusLeave)}/${targetDays}d", fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold)
                                }
                                Column {
                                    Text("Shortfall", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    Text(
                                        "${formatDayCount(target.shortfallDays)}d",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (target.shortfallDays > 0) Red700 else Emerald700
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Extra / Bal", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    Text(
                                        "+${formatDayCount(target.extraRemainingMonthLeave)}d / ${formatDayCount(target.leaveBalance)}d",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Teal800
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (target.shortfallDays > 0) {
                                OutlinedButton(
                                    onClick = { adjDelta = (-target.shortfallDays).toString() },
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Red50, contentColor = Red700),
                                    border = BorderStroke(1.dp, Red200),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Deduct (-${formatDayCount(target.shortfallDays)}d)", fontSize = 11.sp)
                                }
                            }
                            if (target.extraRemainingMonthLeave > 0) {
                                OutlinedButton(
                                    onClick = { adjDelta = target.extraRemainingMonthLeave.toString() },
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Teal50, contentColor = Teal800),
                                    border = BorderStroke(1.dp, Teal200),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Credit (+${formatDayCount(target.extraRemainingMonthLeave)}d)", fontSize = 11.sp)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = adjDelta,
                                onValueChange = { adjDelta = it },
                                label = { Text("Leave (+/- Days)") },
                                placeholder = { Text("-2 or +1.5") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = adjSalary,
                                onValueChange = { adjSalary = it },
                                label = { Text("Monthly Salary (₹)") },
                                placeholder = { Text("25000") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            color = Emerald50,
                            border = BorderStroke(1.dp, Emerald600.copy(alpha = 0.3f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("Live Settlement Recalculation", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Slate900)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Leave Balance", style = MaterialTheme.typography.bodySmall, color = Slate700)
                                    Text(
                                        text = "${formatDayCount(target.leaveBalance)}d -> ${formatDayCount(previewLeaveBalance)}d",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (previewLeaveBalance < 0) Red700 else Emerald700
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Original Payable", style = MaterialTheme.typography.bodySmall, color = Slate700)
                                    Text(
                                        text = TimeAndGeo.formatInr(originalPayable),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate900
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Adjusted Payable", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Emerald700)
                                    Text(
                                        text = TimeAndGeo.formatInr(previewAdjustedPayable),
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Emerald700
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = adjReason,
                            onValueChange = { adjReason = it },
                            label = { Text("Settlement Reason (required)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        FeedbackBanner(dialogFeedback)

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val empId = target.employeeId ?: return@OutlinedButton
                                    val sal = adjSalary.toDoubleOrNull()
                                    if (sal == null || sal < 0) {
                                        dialogFeedback = FeedbackMessage("Enter a valid monthly salary.", isError = true)
                                        return@OutlinedButton
                                    }
                                    dialogFeedback = null
                                    scope.launch {
                                        adjBusy = true
                                        runCatching {
                                            supabase.adminSetSalaryProfile(
                                                employeeId = empId,
                                                monthlySalary = sal,
                                                reason = adjReason.trim().ifBlank { "Month-end salary update ($monthKey)" }
                                            )
                                            dialogFeedback = FeedbackMessage(
                                                "Updated monthly salary for ${target.fullName} to ${TimeAndGeo.formatInr(sal)}.",
                                                isError = false
                                            )
                                            reload()
                                            onSettled()
                                        }.onFailure { err ->
                                            dialogFeedback = FeedbackMessage("Salary update failed: ${err.message}", isError = true)
                                        }
                                        adjBusy = false
                                    }
                                },
                                enabled = !adjBusy,
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = Slate100, contentColor = Slate700),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Save Salary", fontSize = 12.sp)
                            }

                            Button(
                                onClick = {
                                    val empId = target.employeeId ?: return@Button
                                    val delta = adjDelta.toDoubleOrNull()
                                    if (delta == null || delta == 0.0) {
                                        dialogFeedback = FeedbackMessage("Enter a valid non-zero leave adjustment.", isError = true)
                                        return@Button
                                    }
                                    if (adjReason.trim().isBlank()) {
                                        dialogFeedback = FeedbackMessage("Adjustment reason is required.", isError = true)
                                        return@Button
                                    }
                                    dialogFeedback = null
                                    val adminName = currentAdmin?.fullName?.trim()?.ifBlank { null }
                                        ?: currentAdmin?.employeeCode
                                        ?: "Admin"
                                    val nowIso = Instant.now().toString()
                                    val totalCumulativeDelta = ((target.lastLeaveDelta ?: 0.0) + delta)
                                        .let { (it * 100.0).roundToInt() / 100.0 }
                                    val adjustmentRecord = ShortfallAdjustment(
                                        monthKey = monthKey,
                                        employeeId = empId,
                                        leaveDelta = totalCumulativeDelta,
                                        previousLeaveBalance = target.leaveBalance,
                                        newLeaveBalance = previewLeaveBalance,
                                        originalPayable = originalPayable,
                                        adjustedPayable = previewAdjustedPayable,
                                        reason = adjReason.trim(),
                                        adjustedByName = adminName,
                                        adjustedAt = nowIso
                                    )
                                    scope.launch {
                                        adjBusy = true
                                        runCatching {
                                            supabase.adminAdjustLeave(
                                                employeeId = empId,
                                                deltaDays = delta,
                                                reason = adjReason.trim()
                                            )
                                            val dbSaveResult = runCatching { supabase.saveShortfallAdjustment(adjustmentRecord) }
                                            onAdjustmentSavedLocally(adjustmentRecord)
                                            feedback = if (dbSaveResult.isSuccess) {
                                                FeedbackMessage(
                                                    "Adjusted ${target.fullName}: Leave ${formatDayCount(previewLeaveBalance)}d · Original ${TimeAndGeo.formatInr(originalPayable)} -> Adjusted Payable ${TimeAndGeo.formatInr(previewAdjustedPayable)}.",
                                                    isError = false
                                                )
                                            } else {
                                                FeedbackMessage(
                                                    "Leave balance updated (${formatDayCount(previewLeaveBalance)}d), but settlement table save failed (${dbSaveResult.exceptionOrNull()?.message}). Run supabase_upgrades_schema.sql.",
                                                    isError = true
                                                )
                                            }
                                            adjustTarget = null
                                            reload()
                                            onSettled()
                                        }.onFailure { err ->
                                            dialogFeedback = FeedbackMessage("Adjustment failed: ${err.message}", isError = true)
                                        }
                                        adjBusy = false
                                    }
                                },
                                enabled = !adjBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("apply_settlement_button")
                            ) {
                                Text(
                                    text = when {
                                        adjBusy -> "Applying..."
                                        target.isAdjusted -> "Update Adjustment"
                                        else -> "Apply Settlement"
                                    },
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonthKey = monthKey,
            onDismiss = { showMonthPicker = false },
            onMonthSelected = {
                monthKey = it
                targetDaysText = TimeAndGeo.getDaysInMonth(it).toString()
            }
        )
    }
}
