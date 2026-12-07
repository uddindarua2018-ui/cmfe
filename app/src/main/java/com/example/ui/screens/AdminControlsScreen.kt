package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SupabaseClient
import com.example.model.Employee
import com.example.model.MonthlyLeaveCalendarRow
import com.example.model.MonthlyReportRow
import com.example.model.SalaryProfile
import com.example.model.ShortfallAdjustment
import com.example.model.WorkLocation
import com.example.ui.theme.ChristmasGoldBright
import com.example.ui.theme.ChristmasRed
import com.example.ui.theme.ChristmasRedSoft
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900

enum class AdminSubTab(val label: String) {
    HISTORY("Attendance History"),
    SHORTFALL("Shortfall & Adjustment"),
    LOCATIONS("Geofence Locations"),
    EMPLOYEES("Link & Edit Employees"),
    CORRECTION("Manual Correction"),
    LEAVE_SALARY("Leave & Salary"),
    CALENDAR("Leave Calendar")
}

@Composable
fun AdminControlsScreen(
    employees: List<Employee>,
    currentEmployee: Employee,
    allLocations: List<WorkLocation>,
    calendarRows: List<MonthlyLeaveCalendarRow>,
    shortfallRows: List<MonthlyReportRow>,
    shortfallLoading: Boolean,
    shortfallAdjustments: Map<String, ShortfallAdjustment>,
    salaryProfiles: Map<String, SalaryProfile>,
    supabase: SupabaseClient,
    onLoadShortfall: (monthKey: String, onError: (String) -> Unit) -> Unit,
    onShortfallAdjusted: (ShortfallAdjustment) -> Unit,
    onLocationDeletedLocally: (String) -> Unit,
    onSalaryProfileUpdated: (SalaryProfile) -> Unit,
    onReloadCalendarAndLocations: suspend () -> Unit,
    onDataChanged: suspend () -> Unit
) {
    var activeSubTab by remember { mutableStateOf(AdminSubTab.HISTORY) }

    LaunchedEffect(Unit) {
        onReloadCalendarAndLocations()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Admin Control Center",
                    style = MaterialTheme.typography.titleLarge,
                    color = Slate900
                )
                Icon(
                    imageVector = Icons.Filled.AcUnit,
                    contentDescription = null,
                    tint = ChristmasGoldBright,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Inspect history, settle shortfalls, edit geofences, link auth profiles, and manage rules.",
                style = MaterialTheme.typography.bodySmall,
                color = Slate500
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(10.dp))
                    .background(Slate100)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AdminSubTab.entries.forEach { tab ->
                    val selected = activeSubTab == tab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) ChristmasRedSoft else Color.Transparent)
                            .clickable { activeSubTab = tab }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) ChristmasRed else Slate600
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeSubTab) {
                AdminSubTab.HISTORY -> AdminHistoryTab(
                    employees = employees,
                    supabase = supabase
                )
                AdminSubTab.SHORTFALL -> AdminShortfallTab(
                    employees = employees,
                    reportRows = shortfallRows,
                    loading = shortfallLoading,
                    shortfallAdjustments = shortfallAdjustments,
                    currentAdmin = currentEmployee,
                    supabase = supabase,
                    onLoadShortfall = onLoadShortfall,
                    onAdjustmentSavedLocally = onShortfallAdjusted,
                    onSettled = onDataChanged
                )
                AdminSubTab.LOCATIONS -> AdminLocationsTab(
                    locations = allLocations,
                    supabase = supabase,
                    onLocationDeletedLocally = onLocationDeletedLocally,
                    onReload = onReloadCalendarAndLocations
                )
                AdminSubTab.EMPLOYEES -> AdminEmployeesTab(
                    employees = employees,
                    supabase = supabase,
                    onDataChanged = onDataChanged
                )
                AdminSubTab.CORRECTION -> AdminCorrectionTab(
                    employees = employees,
                    currentAdmin = currentEmployee,
                    supabase = supabase,
                    onDataChanged = onDataChanged
                )
                AdminSubTab.LEAVE_SALARY -> AdminLeaveAndSalaryTab(
                    employees = employees,
                    currentEmployeeId = currentEmployee.id,
                    salaryProfiles = salaryProfiles,
                    supabase = supabase,
                    onSalaryProfileUpdated = onSalaryProfileUpdated,
                    onDataChanged = onDataChanged
                )
                AdminSubTab.CALENDAR -> AdminLeaveCalendarTab(
                    calendarRows = calendarRows,
                    supabase = supabase,
                    onReload = onReloadCalendarAndLocations
                )
            }
        }
    }
}
