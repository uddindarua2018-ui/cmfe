package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SupabaseClient
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.MonthlyReportRow
import com.example.model.ShortfallAdjustment
import com.example.theme.EmeraldBorder
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedBorder
import com.example.theme.RedContainer
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MonthYearPickerDialog
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch
import kotlin.math.max

private data class ShortfallViewItem(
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
    val adjustedByName: String?,
    val lastLeaveDelta: Double?,
    val lastReason: String?
)

@Composable
fun AdminShortfallTab(
    currentEmployee: Employee?,
    allEmployees: List<Employee>,
    shortfallRows: List<MonthlyReportRow>,
    shortfallAdjustments: Map<String, ShortfallAdjustment>,
    shortfallLoading: Boolean,
    supabaseClient: SupabaseClient,
    onLoadShortfallReport: suspend (String) -> String?,
    onRecordShortfallLocally: (ShortfallAdjustment) -> Unit,
    onRefreshAll: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var monthKey by remember { mutableStateOf(TimeAndGeo.getCurrentMonthIST()) }
    var targetDaysText by remember {
        mutableStateOf(TimeAndGeo.getDaysInMonth(TimeAndGeo.getCurrentMonthIST()).toString())
    }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var adjustTarget by remember { mutableStateOf<ShortfallViewItem?>(null) }

    suspend fun reload(targetMonth: String = monthKey) {
        feedback = null
        val err = onLoadShortfallReport(targetMonth)
        if (!err.isNullOrBlank()) {
            feedback = FeedbackMessage(err, isError = true)
        }
    }

    LaunchedEffect(monthKey) {
        reload(monthKey)
    }

    val targetDays = max(1, targetDaysText.toIntOrNull() ?: TimeAndGeo.getDaysInMonth(monthKey))

    val rows = remember(shortfallRows, shortfallAdjustments, allEmployees, targetDays) {
        shortfallRows.map { r ->
            val matched = allEmployees.firstOrNull {
                it.id == r.employeeId || it.employeeCode == r.employeeCode
            }
            val resolvedId = r.employeeId?.takeIf { it.isNotBlank() } ?: matched?.id
            val adj = resolvedId?.let { shortfallAdjustments[it] }
            val worked = TimeAndGeo.round2(r.presentDays + r.halfDays * 0.5)
            val monthlyQuota = r.holidayDays
            val presentPlusLeave = TimeAndGeo.round2(worked + monthlyQuota)
            val shortfall = TimeAndGeo.round2(max(0.0, targetDays - presentPlusLeave))
            val extraOvertime = max(0.0, presentPlusLeave - targetDays)
            val unusedQuota = max(0.0, monthlyQuota - r.leaveDays)
            val extraRemaining = TimeAndGeo.round2(max(extraOvertime, unusedQuota))
            val basePay = adj?.originalPayable ?: r.payoutAmount ?: r.estimatedSalary

            ShortfallViewItem(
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
    val totalShortfallDays = remember(rows) { TimeAndGeo.round2(rows.sumOf { it.shortfallDays }) }
    val totalExtraLeaves = remember(rows) { TimeAndGeo.round2(rows.sumOf { it.extraRemainingMonthLeave }) }
    val totalOriginalPayable = remember(rows) { TimeAndGeo.round2(rows.sumOf { it.estimatedSalary }) }
    val totalEffectivePayable = remember(rows) {
        TimeAndGeo.round2(rows.sumOf { it.adjustedPayable ?: it.estimatedSalary })
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                Text(
                    text = "Shortfall Attendance & Month-End Adjustment",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Compare Present + Monthly Leave against 100% target days and settle leave & payable balances.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showMonthPicker = true },
                        modifier = Modifier
                            .weight(1.2f)
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("shortfall_month_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(monthKey, fontFamily = FontFamily.Monospace)
                    }
                    OutlinedTextField(
                        value = targetDaysText,
                        onValueChange = { targetDaysText = it.filter(Char::isDigit).take(2) },
                        label = { Text("100% Days") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = { scope.launch { reload(monthKey) } },
                    enabled = !shortfallLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("shortfall_recalculate_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (shortfallLoading) "Recalculating..." else "Recalculate")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiMetricCard(
                        title = "With Shortfall",
                        value = shortfallStaffCount.toString(),
                        valueColor = RedDanger,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Shortfall Days",
                        value = "${TimeAndGeo.formatDayCount(totalShortfallDays)}d",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiMetricCard(
                        title = "Unused / Extra Leave",
                        value = "${TimeAndGeo.formatDayCount(totalExtraLeaves)}d",
                        valueColor = MarineTealDark,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Adjusted Staff",
                        value = "$adjustedCount/${rows.size}",
                        valueColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (rows.isNotEmpty()) {
                    Surface(
                        color = if (adjustedCount > 0) EmeraldContainer else SlateSurfaceAlt,
                        border = BorderStroke(1.dp, if (adjustedCount > 0) EmeraldBorder else SlateBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Original Payable", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                Text(
                                    text = TimeAndGeo.formatInr(totalOriginalPayable),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Adjusted Payable", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                                Text(
                                    text = TimeAndGeo.formatInr(totalEffectivePayable),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }
                }

                FeedbackBanner(feedback = feedback)
            }
        }

        if (rows.isEmpty()) {
            EmptyStateCard(
                title = "No settlement data",
                subtitle = "No settlement data found for $monthKey.",
                icon = Icons.Filled.Tune
            )
        } else {
            rows.forEach { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, if (item.isAdjusted) EmeraldBorder else SlateBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = item.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (item.isAdjusted) {
                                        Surface(
                                            color = EmeraldContainer,
                                            border = BorderStroke(1.dp, EmeraldBorder),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "Adjusted",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldSuccess,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${item.employeeCode} · Orig Payable: ${TimeAndGeo.formatInr(item.estimatedSalary)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlateTextMuted
                                )
                            }

                            Text(
                                text = if (item.shortfallDays > 0) "-${TimeAndGeo.formatDayCount(item.shortfallDays)}d" else "0d (100%)",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (item.shortfallDays > 0) RedDanger else EmeraldSuccess
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Worked: ${TimeAndGeo.formatDayCount(item.workedDays)}d (${TimeAndGeo.formatDayCount(item.presentDays)}P+${TimeAndGeo.formatDayCount(item.halfDays)}H)",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = SlateTextSecondary
                            )
                            Text(
                                text = "P+L: ${TimeAndGeo.formatDayCount(item.presentPlusLeave)}/${targetDays}d",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Leave: ${TimeAndGeo.formatDayCount(item.leaveTaken)}/${TimeAndGeo.formatDayCount(item.monthlyLeaveQuota)}d · Pay: ${TimeAndGeo.formatDayCount(item.payableDays)}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlateTextMuted
                                )
                                Text(
                                    text = "+${TimeAndGeo.formatDayCount(item.extraRemainingMonthLeave)}d unused · Bal: ${TimeAndGeo.formatDayCount(item.leaveBalance)}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (item.leaveBalance < 0) RedDanger else MarineTealDark
                                )
                            }

                            OutlinedButton(
                                onClick = { adjustTarget = item },
                                enabled = !item.employeeId.isNullOrBlank(),
                                border = BorderStroke(1.dp, if (item.isAdjusted) EmeraldBorder else MarineTealLight),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (item.isAdjusted) EmeraldContainer else MarineTealSoft,
                                    contentColor = if (item.isAdjusted) EmeraldSuccess else MarineTealDark
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("shortfall_adjust_button_${item.employeeCode}")
                            ) {
                                Icon(
                                    imageVector = if (item.isAdjusted) Icons.Filled.CheckCircle else Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (item.isAdjusted) "Adjusted" else "Adjust")
                            }
                        }

                        if (item.adjustedPayable != null) {
                            Surface(
                                color = EmeraldContainer,
                                border = BorderStroke(1.dp, EmeraldBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Original: ${TimeAndGeo.formatInr(item.estimatedSalary)} → Adjusted Payable: ${TimeAndGeo.formatInr(item.adjustedPayable)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSuccess,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    adjustTarget?.let { target ->
        ShortfallSettlementDialog(
            target = target,
            monthKey = monthKey,
            targetDays = targetDays,
            currentAdmin = currentEmployee,
            supabaseClient = supabaseClient,
            onDismiss = { adjustTarget = null },
            onApplied = { msg, adj ->
                if (adj != null) onRecordShortfallLocally(adj)
                feedback = msg
                scope.launch {
                    reload(monthKey)
                    onRefreshAll()
                }
            },
            onSalarySaved = {
                scope.launch {
                    reload(monthKey)
                    onRefreshAll()
                }
            }
        )
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonthKey = monthKey,
            onDismiss = { showMonthPicker = false },
            onSelect = { next ->
                monthKey = next
                targetDaysText = TimeAndGeo.getDaysInMonth(next).toString()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortfallSettlementDialog(
    target: ShortfallViewItem,
    monthKey: String,
    targetDays: Int,
    currentAdmin: Employee?,
    supabaseClient: SupabaseClient,
    onDismiss: () -> Unit,
    onApplied: (FeedbackMessage, ShortfallAdjustment?) -> Unit,
    onSalarySaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var adjDelta by remember(target) {
        mutableStateOf(
            when {
                target.isAdjusted -> ""
                target.shortfallDays > 0 -> "-${TimeAndGeo.formatDayCount(target.shortfallDays)}"
                target.extraRemainingMonthLeave > 0 -> TimeAndGeo.formatDayCount(target.extraRemainingMonthLeave)
                else -> ""
            }
        )
    }
    var adjSalary by remember(target) {
        mutableStateOf(if (target.monthlySalary > 0) TimeAndGeo.formatDayCount(target.monthlySalary) else "")
    }
    var adjReason by remember(target) {
        mutableStateOf(
            target.lastReason?.takeIf { it.isNotBlank() }
                ?: if (target.shortfallDays > 0) {
                    "Month-end shortfall settlement ($monthKey)"
                } else {
                    "Month-end leave settlement ($monthKey)"
                }
        )
    }
    var busy by remember { mutableStateOf(false) }
    var dialogFeedback by remember { mutableStateOf<FeedbackMessage?>(null) }

    val monthlySalVal = max(0.0, adjSalary.trim().toDoubleOrNull() ?: target.monthlySalary)
    val dailyRate = if (monthlySalVal > 0.0 && targetDays > 0) monthlySalVal / targetDays else 0.0
    val originalPayable = if (target.estimatedSalary > 0.0) {
        TimeAndGeo.round2(target.estimatedSalary)
    } else {
        TimeAndGeo.round2(dailyRate * target.payableDays)
    }
    val startingPayable = target.adjustedPayable ?: originalPayable
    val parsedDelta = adjDelta.trim().toDoubleOrNull() ?: 0.0
    val previewLeaveBalance = TimeAndGeo.round2(target.leaveBalance + parsedDelta)
    val previewAdjustedPayable = TimeAndGeo.round2(max(0.0, startingPayable + parsedDelta * dailyRate))

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Column {
                Text(
                    text = "Month-End Settlement · ${target.fullName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${target.employeeCode} · $monthKey",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = SlateTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = SlateSurfaceAlt,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Present+Leave", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                            Text(
                                "${TimeAndGeo.formatDayCount(target.presentPlusLeave)}/${targetDays}d",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            Text("Shortfall", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                            Text(
                                "${TimeAndGeo.formatDayCount(target.shortfallDays)}d",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (target.shortfallDays > 0) RedDanger else EmeraldSuccess
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Extra / Bal", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                            Text(
                                "+${TimeAndGeo.formatDayCount(target.extraRemainingMonthLeave)}d / ${TimeAndGeo.formatDayCount(target.leaveBalance)}d",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MarineTealDark
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (target.shortfallDays > 0) {
                        OutlinedButton(
                            onClick = { adjDelta = "-${TimeAndGeo.formatDayCount(target.shortfallDays)}" },
                            border = BorderStroke(1.dp, RedBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = RedContainer,
                                contentColor = RedDanger
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text("Deduct (-${TimeAndGeo.formatDayCount(target.shortfallDays)}d)")
                        }
                    }
                    if (target.extraRemainingMonthLeave > 0) {
                        OutlinedButton(
                            onClick = { adjDelta = TimeAndGeo.formatDayCount(target.extraRemainingMonthLeave) },
                            border = BorderStroke(1.dp, MarineTealLight),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MarineTealSoft,
                                contentColor = MarineTealDark
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text("Credit (+${TimeAndGeo.formatDayCount(target.extraRemainingMonthLeave)}d)")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = adjDelta,
                        onValueChange = { adjDelta = it },
                        label = { Text("Leave (+/- Days)") },
                        placeholder = { Text("-2 or +1.5") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = adjSalary,
                        onValueChange = { adjSalary = it },
                        label = { Text("Monthly Salary (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    color = EmeraldContainer,
                    border = BorderStroke(1.dp, EmeraldBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Live Settlement Recalculation",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Leave Balance", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${TimeAndGeo.formatDayCount(target.leaveBalance)}d → ${TimeAndGeo.formatDayCount(previewLeaveBalance)}d",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Original Payable", style = MaterialTheme.typography.bodySmall)
                            Text(
                                TimeAndGeo.formatInr(originalPayable),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Adjusted Payable", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                            Text(
                                TimeAndGeo.formatInr(previewAdjustedPayable),
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = EmeraldSuccess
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

                FeedbackBanner(feedback = dialogFeedback)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val empId = target.employeeId ?: return@OutlinedButton
                        val sal = adjSalary.trim().toDoubleOrNull()
                        if (sal == null || sal < 0.0) {
                            dialogFeedback = FeedbackMessage("Enter a valid monthly salary.", isError = true)
                            return@OutlinedButton
                        }
                        scope.launch {
                            busy = true
                            dialogFeedback = null
                            runCatching {
                                supabaseClient.adminSetSalaryProfile(
                                    employeeId = empId,
                                    monthlySalary = sal,
                                    reason = adjReason.trim().ifEmpty { "Month-end salary update ($monthKey)" }
                                )
                                dialogFeedback = FeedbackMessage(
                                    "Updated monthly salary for ${target.fullName} to ${TimeAndGeo.formatInr(sal)}.",
                                    isError = false
                                )
                                onSalarySaved()
                            }.onFailure { err ->
                                dialogFeedback = FeedbackMessage("Salary update failed: ${err.message ?: "Unknown"}", isError = true)
                            }
                            busy = false
                        }
                    },
                    enabled = !busy
                ) {
                    Text("Save Salary")
                }

                Button(
                    onClick = {
                        val empId = target.employeeId ?: return@Button
                        val delta = adjDelta.trim().toDoubleOrNull()
                        if (delta == null || delta == 0.0) {
                            dialogFeedback = FeedbackMessage("Enter a valid non-zero leave adjustment.", isError = true)
                            return@Button
                        }
                        if (adjReason.isBlank()) {
                            dialogFeedback = FeedbackMessage("Adjustment reason is required.", isError = true)
                            return@Button
                        }
                        scope.launch {
                            busy = true
                            dialogFeedback = null
                            val adminName = TimeAndGeo.resolveAdminDisplayName(currentAdmin)
                            val totalCumulativeDelta = TimeAndGeo.round2((target.lastLeaveDelta ?: 0.0) + delta)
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
                                adjustedAt = TimeAndGeo.nowIso()
                            )
                            runCatching {
                                supabaseClient.adminAdjustLeave(
                                    employeeId = empId,
                                    deltaDays = delta,
                                    reason = adjReason.trim()
                                )
                            }.onSuccess {
                                val dbSave = runCatching { supabaseClient.saveShortfallAdjustment(adjustmentRecord) }
                                val msg = if (dbSave.isSuccess) {
                                    FeedbackMessage(
                                        "Adjusted ${target.fullName}: Leave ${TimeAndGeo.formatDayCount(previewLeaveBalance)}d · Adjusted Payable ${TimeAndGeo.formatInr(previewAdjustedPayable)}.",
                                        isError = false
                                    )
                                } else {
                                    FeedbackMessage(
                                        "Leave balance updated (${TimeAndGeo.formatDayCount(previewLeaveBalance)}d), but settlement table save failed (${dbSave.exceptionOrNull()?.message ?: "Unknown"}).",
                                        isError = true
                                    )
                                }
                                onDismiss()
                                onApplied(msg, adjustmentRecord)
                            }.onFailure { err ->
                                dialogFeedback = FeedbackMessage(
                                    "Adjustment failed: ${err.message ?: "Unknown"}",
                                    isError = true
                                )
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                    modifier = Modifier.testTag("shortfall_apply_settlement_button")
                ) {
                    Text(
                        when {
                            busy -> "Applying..."
                            target.isAdjusted -> "Update Adjustment"
                            else -> "Apply Settlement"
                        }
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Cancel")
            }
        }
    )
}
