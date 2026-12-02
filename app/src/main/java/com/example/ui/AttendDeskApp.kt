package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.RealtimeStatus
import com.example.ui.components.AppProfileAboutDialog
import com.example.ui.screens.AdminControlsScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.LiveMonitorScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MonthlySummaryScreen
import com.example.ui.screens.PayrollReportScreen
import com.example.ui.screens.PunchClockScreen
import com.example.ui.theme.Amber500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red600
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal50
import com.example.ui.theme.Teal200
import com.example.ui.theme.Teal700
import com.example.ui.theme.Teal800
import com.example.update.UpdateCheckerHost
import com.example.update.rememberUpdateCheckerController
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.NavTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendDeskApp(
    windowWidthSizeClass: WindowWidthSizeClass,
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateController = rememberUpdateCheckerController()
    var showProfileAboutDialog by remember { mutableStateOf(false) }

    UpdateCheckerHost(controller = updateController)

    if (!uiState.authChecked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Slate50),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = Teal700)
                Text(
                    text = stringResource(R.string.loading_workspace),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate600
                )
            }
        }
        return
    }

    val employee = uiState.currentEmployee
    if (employee == null) {
        LoginScreen(
            rememberedEmail = uiState.rememberedEmail,
            supabaseConfig = uiState.supabaseConfig,
            loading = uiState.loginLoading,
            externalError = uiState.authError,
            onSignIn = viewModel::signIn,
            onApplyConfig = viewModel::updateSupabaseConfig,
            onResetConfig = viewModel::resetSupabaseConfig
        )
        return
    }

    val visibleTabs = NavTab.entries.filter { !it.adminOnly || uiState.isAdmin }
    val homeTab = if (uiState.isAdmin) NavTab.LIVE_MONITOR else NavTab.PUNCH_CLOCK
    val useNavigationRail = windowWidthSizeClass != WindowWidthSizeClass.Compact

    BackHandler(enabled = uiState.activeTab != homeTab) {
        viewModel.selectTab(homeTab)
    }

    Scaffold(
        containerColor = Slate50,
        topBar = {
            Surface(color = Color.White, shadowElevation = 1.dp) {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.White,
                            titleContentColor = Slate900
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        updateController.clearManualStatus()
                                        showProfileAboutDialog = true
                                    }
                                    .padding(vertical = 2.dp, horizontal = 2.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.contai_marine_logo),
                                    contentDescription = "Contai Marine Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate900,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val dotColor = when (uiState.realtimeStatus) {
                                            RealtimeStatus.LIVE -> Emerald600
                                            RealtimeStatus.CONNECTING -> Amber500
                                            RealtimeStatus.OFFLINE, RealtimeStatus.ERROR -> Red600
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                    Text(
                                        text = "${employee.fullName} · ${employee.employeeCode}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    updateController.clearManualStatus()
                                    showProfileAboutDialog = true
                                },
                                modifier = Modifier.testTag("app_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Profile, App Version & Updates",
                                    tint = Slate600
                                )
                            }
                            TextButton(
                                onClick = { viewModel.signOut() },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("logout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = stringResource(R.string.logout),
                                    tint = Slate600,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.logout),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Slate600
                                )
                            }
                        }
                    )
                    HorizontalDivider(color = Slate200)
                    val unreadCommunity = uiState.communityUnreadCount
                    if (unreadCommunity > 0 && uiState.activeTab != NavTab.COMMUNITY) {
                        Surface(
                            color = Teal50,
                            border = BorderStroke(0.dp, Teal200),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectTab(NavTab.COMMUNITY) }
                                .testTag("community_unread_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = Teal700,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$unreadCommunity unread update(s) in Announcements & Community",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Teal800,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Open",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Teal700
                                )
                            }
                        }
                        HorizontalDivider(color = Teal200)
                    }
                }
            }
        },
        bottomBar = {
            if (!useNavigationRail) {
                Surface(color = Color.White, shadowElevation = 4.dp) {
                    Column {
                        HorizontalDivider(color = Slate200)
                        NavigationBar(
                            containerColor = Color.White,
                            tonalElevation = 0.dp
                        ) {
                            val unreadCommunity = uiState.communityUnreadCount
                            visibleTabs.forEach { tab ->
                                val selected = uiState.activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        if (tab == NavTab.COMMUNITY && unreadCommunity > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = Red600, contentColor = Color.White) {
                                                        Text(
                                                            text = if (unreadCommunity > 99) "99+" else unreadCommunity.toString(),
                                                            fontSize = 9.sp
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = navIconFor(tab, selected),
                                                    contentDescription = tab.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = navIconFor(tab, selected),
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Teal700,
                                        selectedTextColor = Teal800,
                                        indicatorColor = Teal50,
                                        unselectedIconColor = Slate500,
                                        unselectedTextColor = Slate500
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = Color.White,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(Modifier.height(8.dp))
                    val unreadCommunity = uiState.communityUnreadCount
                    visibleTabs.forEach { tab ->
                        val selected = uiState.activeTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                if (tab == NavTab.COMMUNITY && unreadCommunity > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = Red600, contentColor = Color.White) {
                                                Text(
                                                    text = if (unreadCommunity > 99) "99+" else unreadCommunity.toString(),
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = navIconFor(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = navIconFor(tab, selected),
                                        contentDescription = tab.label
                                    )
                                }
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = Teal700,
                                selectedTextColor = Teal800,
                                indicatorColor = Teal50,
                                unselectedIconColor = Slate500,
                                unselectedTextColor = Slate500
                            ),
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                        )
                    }
                }
                VerticalDivider(color = Slate200)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 980.dp)
                ) {
                    when (uiState.activeTab) {
                        NavTab.LIVE_MONITOR -> LiveMonitorScreen(
                            employees = uiState.allEmployees,
                            attendanceRows = uiState.monitorAttendance,
                            selectedDate = uiState.monitorDate,
                            onChangeDate = viewModel::updateMonitorDate,
                            realtimeStatus = uiState.realtimeStatus,
                            lastSyncedAt = uiState.lastSyncedAt,
                            activityEvents = uiState.activityEvents,
                            loading = uiState.monitorLoading,
                            currentAdmin = employee,
                            supabase = viewModel.supabase,
                            onRefresh = { viewModel.refreshAll() }
                        )
                        NavTab.PUNCH_CLOCK -> PunchClockScreen(
                            employee = employee,
                            leaveBalance = uiState.leaveBalance,
                            todayRecord = uiState.todayRecord,
                            recentHistory = uiState.recentHistory,
                            activeLocations = uiState.activeLocations,
                            supabase = viewModel.supabase,
                            onCheckIn = { coords, bytes -> viewModel.performCheckIn(coords, bytes) },
                            onCheckOut = { rec, coords, bytes -> viewModel.performCheckOut(rec, coords, bytes) }
                        )
                        NavTab.COMMUNITY -> CommunityScreen(
                            employee = employee,
                            allEmployees = uiState.allEmployees,
                            communityState = uiState.community,
                            repo = viewModel.communityRepo,
                            controller = viewModel.community,
                            onRefreshAll = { viewModel.refreshAll() }
                        )
                        NavTab.MY_SUMMARY -> MonthlySummaryScreen(
                            summary = uiState.summary,
                            updateController = updateController,
                            onLoadSummary = viewModel::loadMonthlySummary
                        )
                        NavTab.PAYROLL -> PayrollReportScreen(
                            payroll = uiState.payroll,
                            supabase = viewModel.supabase,
                            salaryProfiles = uiState.salaryProfiles,
                            onProfileSaved = viewModel::updateSalaryProfileLocally,
                            onLoadReport = viewModel::loadPayrollReport
                        )
                        NavTab.ADMIN_CONTROLS -> AdminControlsScreen(
                            employees = uiState.allEmployees,
                            currentEmployee = employee,
                            allLocations = uiState.allLocations,
                            calendarRows = uiState.calendarRows,
                            shortfallRows = uiState.shortfallRows,
                            shortfallLoading = uiState.shortfallLoading,
                            shortfallAdjustments = uiState.shortfallAdjustments,
                            salaryProfiles = uiState.salaryProfiles,
                            supabase = viewModel.supabase,
                            onLoadShortfall = viewModel::loadShortfallReport,
                            onShortfallAdjusted = viewModel::recordShortfallAdjustmentLocally,
                            onLocationDeletedLocally = viewModel::removeWorkLocationLocally,
                            onSalaryProfileUpdated = viewModel::updateSalaryProfileLocally,
                            onReloadCalendarAndLocations = { viewModel.loadCalendarAndLocations() },
                            onDataChanged = { viewModel.refreshAll() }
                        )
                    }
                }
            }
        }
    }

    if (showProfileAboutDialog) {
        AppProfileAboutDialog(
            employee = employee,
            controller = updateController,
            onDismiss = { showProfileAboutDialog = false }
        )
    }
}

private fun navIconFor(tab: NavTab, selected: Boolean): ImageVector = when (tab) {
    NavTab.LIVE_MONITOR -> if (selected) Icons.Filled.MonitorHeart else Icons.Outlined.MonitorHeart
    NavTab.PUNCH_CLOCK -> if (selected) Icons.Filled.Schedule else Icons.Outlined.Schedule
    NavTab.COMMUNITY -> if (selected) Icons.Filled.Forum else Icons.Outlined.Forum
    NavTab.MY_SUMMARY -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
    NavTab.PAYROLL -> if (selected) Icons.Filled.Description else Icons.Outlined.Description
    NavTab.ADMIN_CONTROLS -> if (selected) Icons.Filled.AdminPanelSettings else Icons.Outlined.AdminPanelSettings
}
