package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.SupabaseClient
import com.example.model.Employee
import com.example.model.MonthlyLeaveCalendarRow
import com.example.model.MonthlyReportRow
import com.example.model.SalaryProfile
import com.example.model.ShortfallAdjustment
import com.example.model.WorkLocation
import com.example.theme.MarineTealPrimary
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.ui.components.AppUpdateSettingsCard
import com.example.update.AppUpdateUiState

private enum class AdminSubTab(val label: String, val icon: ImageVector) {
    SHORTFALL("Shortfall", Icons.Filled.Tune),
    LOCATIONS("Sites", Icons.Filled.LocationOn),
    STAFF("Staff", Icons.Filled.People),
    HISTORY("History", Icons.Filled.History),
    LEAVE("Leave", Icons.Filled.Balance),
    SALARY("Salary", Icons.Filled.CurrencyRupee),
    RULES("Quotas", Icons.Filled.CalendarMonth)
}

@Composable
fun AdminControlsScreen(
    currentEmployee: Employee?,
    allEmployees: List<Employee>,
    allLocations: List<WorkLocation>,
    calendarRows: List<MonthlyLeaveCalendarRow>,
    shortfallRows: List<MonthlyReportRow>,
    shortfallAdjustments: Map<String, ShortfallAdjustment>,
    shortfallLoading: Boolean,
    salaryProfiles: Map<String, SalaryProfile>,
    updateState: AppUpdateUiState,
    supabaseClient: SupabaseClient,
    onCheckForUpdate: () -> Unit,
    onReloadLocations: suspend () -> Unit,
    onRemoveLocationLocally: (String) -> Unit,
    onUpdateSalaryProfileLocally: (SalaryProfile) -> Unit,
    onLoadShortfallReport: suspend (String) -> String?,
    onRecordShortfallLocally: (ShortfallAdjustment) -> Unit,
    onRefreshAll: suspend () -> Unit
) {
    var subTab by remember { mutableStateOf(AdminSubTab.SHORTFALL) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, SlateBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AdminSubTab.entries) { tab ->
                    val selected = subTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { subTab = tab },
                        leadingIcon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MarineTealPrimary,
                            selectedLabelColor = SlateSurface,
                            selectedLeadingIconColor = SlateSurface
                        ),
                        modifier = Modifier.testTag("admin_subtab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (subTab) {
            AdminSubTab.LOCATIONS -> AdminLocationTab(
                allLocations = allLocations,
                supabaseClient = supabaseClient,
                onReloadLocations = onReloadLocations,
                onRemoveLocationLocally = onRemoveLocationLocally
            )
            AdminSubTab.STAFF -> AdminEmployeeTab(
                allEmployees = allEmployees,
                supabaseClient = supabaseClient,
                onRefreshAll = onRefreshAll
            )
            AdminSubTab.HISTORY -> AdminHistoryTab(
                currentAdmin = currentEmployee,
                allEmployees = allEmployees,
                supabaseClient = supabaseClient,
                onRefreshAll = onRefreshAll
            )
            AdminSubTab.SHORTFALL -> AdminShortfallTab(
                currentEmployee = currentEmployee,
                allEmployees = allEmployees,
                shortfallRows = shortfallRows,
                shortfallAdjustments = shortfallAdjustments,
                shortfallLoading = shortfallLoading,
                supabaseClient = supabaseClient,
                onLoadShortfallReport = onLoadShortfallReport,
                onRecordShortfallLocally = onRecordShortfallLocally,
                onRefreshAll = onRefreshAll
            )
            AdminSubTab.LEAVE -> AdminLeaveAdjustmentTab(
                allEmployees = allEmployees,
                supabaseClient = supabaseClient,
                onRefreshAll = onRefreshAll
            )
            AdminSubTab.SALARY -> AdminSalaryProfileTab(
                allEmployees = allEmployees,
                salaryProfiles = salaryProfiles,
                supabaseClient = supabaseClient,
                onUpdateSalaryProfileLocally = onUpdateSalaryProfileLocally,
                onReloadLocations = onReloadLocations
            )
            AdminSubTab.RULES -> AdminMonthlyQuotaTab(
                calendarRows = calendarRows,
                supabaseClient = supabaseClient,
                onReloadLocations = onReloadLocations
            )
        }

        AppUpdateSettingsCard(
            updateState = updateState,
            onCheckForUpdate = onCheckForUpdate
        )
    }
}
