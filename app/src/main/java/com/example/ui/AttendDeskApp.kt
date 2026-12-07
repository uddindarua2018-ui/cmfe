package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.AppTab
import com.example.model.RealtimeStatus
import com.example.theme.AmberWarning
import com.example.theme.ChristmasCranberry
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.SlateBackground
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextPrimary
import com.example.theme.SlateTextSecondary
import com.example.ui.components.AppProfileAboutDialog
import com.example.ui.components.FestiveStringLightsBar
import com.example.ui.components.SnowfallCanvas
import com.example.ui.screens.AdminControlsScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.LiveMonitorScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MonthlySummaryScreen
import com.example.ui.screens.PayrollReportScreen
import com.example.ui.screens.PunchClockScreen
import com.example.viewmodel.MainViewModel

private data class NavTabItem(
    val tab: AppTab,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun AttendDeskApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val todayRecord by viewModel.todayRecord.collectAsStateWithLifecycle()
    val communityUnreadCount by viewModel.communityUnreadCount.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var showProfileDialog by remember { mutableStateOf(false) }

    if (!state.authChecked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SlateBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.contai_marine_logo),
                    contentDescription = "Contai Marine Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                CircularProgressIndicator(color = MarineTealPrimary, modifier = Modifier.size(28.dp))
                Text(
                    text = "CMFE Attendance",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Verifying Contai Marine session...",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            }
        }
        return
    }

    val emp = state.currentEmployee
    if (emp == null) {
        LoginScreen(
            rememberedEmail = state.rememberedEmail,
            rememberedPassword = state.rememberedPassword,
            loginLoading = state.loginLoading,
            authError = state.authError,
            supabaseConfig = state.supabaseConfig,
            christmasThemeEnabled = state.christmasThemeEnabled,
            onSignIn = viewModel::signIn,
            onClearSavedPassword = viewModel::clearSavedPassword,
            onSaveSupabaseConfig = viewModel::updateSupabaseConfig,
            onResetSupabaseConfig = viewModel::resetSupabaseConfig
        )
        return
    }

    val isAdmin = emp.isAdmin
    val homeTab = if (isAdmin) AppTab.MONITOR else AppTab.PUNCH
    if (state.activeTab != homeTab) {
        BackHandler {
            viewModel.selectTab(homeTab)
        }
    }

    val navItems = remember(isAdmin, communityUnreadCount) {
        buildList {
            if (isAdmin) add(NavTabItem(AppTab.MONITOR, "Monitor", Icons.Filled.Radio))
            add(NavTabItem(AppTab.PUNCH, "Punch", Icons.Filled.AccessTime))
            add(NavTabItem(AppTab.COMMUNITY, "Chat", Icons.Filled.ChatBubbleOutline, communityUnreadCount))
            add(NavTabItem(AppTab.MY_MONTH, "Summary", Icons.Filled.CalendarMonth))
            if (isAdmin) {
                add(NavTabItem(AppTab.PAYROLL, "Payroll", Icons.Filled.CurrencyRupee))
                add(NavTabItem(AppTab.ADMIN, "Admin", Icons.Filled.Tune))
            }
        }
    }

    val realtimeDotColor = when (state.realtimeStatus) {
        RealtimeStatus.LIVE -> EmeraldSuccess
        RealtimeStatus.CONNECTING -> AmberWarning
        else -> SlateTextMuted
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = SlateBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Surface(
                    color = SlateSurface,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.contai_marine_logo),
                                    contentDescription = "Contai Marine Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "CMFE",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = SlateTextPrimary
                                        )
                                        if (state.christmasThemeEnabled) {
                                            Icon(
                                                imageVector = Icons.Filled.AcUnit,
                                                contentDescription = "Holiday Theme Active",
                                                tint = ChristmasCranberry,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        if (isAdmin) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(realtimeDotColor)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Contai Marine Attendance",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateTextSecondary
                                    )
                                }
                            }

                            val initials = remember(emp.fullName) {
                                emp.fullName.split(" ")
                                    .filter { it.isNotBlank() }
                                    .take(2)
                                    .joinToString("") { it.first().uppercaseChar().toString() }
                                    .ifEmpty { "CM" }
                            }

                            Surface(
                                onClick = { showProfileDialog = true },
                                color = SlateSurfaceAlt,
                                border = BorderStroke(1.dp, SlateBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("open_profile_dialog_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(MarineTealPrimary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = initials,
                                            color = SlateSurface,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(modifier = Modifier.widthIn(max = 120.dp)) {
                                        Text(
                                            text = emp.fullName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = emp.employeeCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = SlateTextMuted,
                                            maxLines = 1
                                        )
                                    }
                                    if (isAdmin) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = "Admin",
                                            tint = MarineTealPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (state.christmasThemeEnabled) {
                            FestiveStringLightsBar()
                        }
                        HorizontalDivider(color = SlateBorder)
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    Surface(color = SlateSurface, shadowElevation = 4.dp) {
                        Column(modifier = Modifier.navigationBarsPadding()) {
                            HorizontalDivider(color = SlateBorder)
                            NavigationBar(
                                containerColor = SlateSurface,
                                tonalElevation = 0.dp
                            ) {
                                navItems.forEach { item ->
                                    val selected = state.activeTab == item.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (item.badgeCount > 0) {
                                                        Badge {
                                                            Text(if (item.badgeCount > 99) "99+" else item.badgeCount.toString())
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.label
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MarineTealPrimary,
                                            selectedTextColor = MarineTealPrimary,
                                            indicatorColor = MarineTealSoft,
                                            unselectedIconColor = SlateTextSecondary,
                                            unselectedTextColor = SlateTextSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}")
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
                if (useRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        Spacer(Modifier.height(8.dp))
                        navItems.forEach { item ->
                            val selected = state.activeTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (item.badgeCount > 0) {
                                                Badge {
                                                    Text(if (item.badgeCount > 99) "99+" else item.badgeCount.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(item.icon, contentDescription = item.label)
                                    }
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MarineTealPrimary,
                                    selectedTextColor = MarineTealPrimary,
                                    indicatorColor = MarineTealSoft,
                                    unselectedIconColor = SlateTextSecondary,
                                    unselectedTextColor = SlateTextSecondary
                                ),
                                modifier = Modifier.testTag("nav_rail_${item.tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (state.christmasThemeEnabled) {
                        SnowfallCanvas(
                            modifier = Modifier.matchParentSize(),
                            lightOnDark = false,
                            flakeCount = 18
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 840.dp)
                        ) {
                        when (state.activeTab) {
                            AppTab.MONITOR -> if (isAdmin) {
                                LiveMonitorScreen(
                                    currentEmployee = emp,
                                    monitorDate = state.monitorDate,
                                    monitorLoading = state.monitorLoading,
                                    realtimeStatus = state.realtimeStatus,
                                    lastSyncedAt = state.lastSyncedAt,
                                    allEmployees = state.allEmployees,
                                    monitorAttendance = state.monitorAttendance,
                                    activityEvents = state.activityEvents,
                                    supabaseClient = viewModel.supabaseClient,
                                    onUpdateMonitorDate = viewModel::updateMonitorDate,
                                    onRefreshAll = viewModel::refreshAll
                                )
                            }

                            AppTab.PUNCH -> PunchClockScreen(
                                currentEmployee = emp,
                                todayRecord = todayRecord,
                                leaveBalance = state.leaveBalance,
                                activeLocations = state.activeLocations,
                                recentHistory = state.recentHistory,
                                supabaseClient = viewModel.supabaseClient,
                                christmasThemeEnabled = state.christmasThemeEnabled,
                                onCheckIn = viewModel::performCheckIn,
                                onCheckOut = viewModel::performCheckOut,
                                onVerifyGeofence = viewModel::verifyServerGeofence,
                                onRefreshAll = viewModel::refreshAll
                            )

                            AppTab.COMMUNITY -> CommunityScreen(
                                currentEmployee = emp,
                                allEmployees = state.allEmployees,
                                communityState = state.community,
                                onClearFeedback = viewModel::clearCommunityFeedback,
                                onDismissAcknowledgePopup = viewModel::dismissAcknowledgePopup,
                                onAcknowledgeAnnouncement = viewModel::acknowledgeAnnouncement,
                                onSendCommunityMessage = viewModel::sendCommunityMessage,
                                onPostAnnouncement = viewModel::postAnnouncement,
                                onToggleAnnouncementPin = viewModel::toggleAnnouncementPin,
                                onDeleteAnnouncement = viewModel::deleteAnnouncement,
                                onToggleMessagePin = viewModel::toggleMessagePin,
                                onDeleteMessage = viewModel::deleteMessage,
                                onBlockUser = viewModel::blockUser,
                                onUnblockUser = viewModel::unblockUser,
                                onSetExpiryHours = viewModel::setExpiryHours,
                                onSendPersonalDm = viewModel::sendPersonalDm,
                                onMarkPersonalDmRead = viewModel::markPersonalMessageRead,
                                onMarkAllUnreadDmsRead = viewModel::markAllUnreadDmsRead,
                                onDeletePersonalDm = viewModel::deletePersonalDm,
                                onRefreshAuditLogs = viewModel::refreshAuditLogs,
                                onGetSignedAttachmentUrl = viewModel.communityController::createSignedAttachmentUrl
                            )

                            AppTab.MY_MONTH -> MonthlySummaryScreen(
                                summary = state.summary,
                                onLoadSummary = viewModel::loadMonthlySummary
                            )

                            AppTab.PAYROLL -> if (isAdmin) {
                                PayrollReportScreen(
                                    payroll = state.payroll,
                                    onLoadPayroll = viewModel::loadPayrollReport
                                )
                            }

                            AppTab.ADMIN -> if (isAdmin) {
                                AdminControlsScreen(
                                    currentEmployee = emp,
                                    allEmployees = state.allEmployees,
                                    allLocations = state.allLocations,
                                    calendarRows = state.calendarRows,
                                    shortfallRows = state.shortfallRows,
                                    shortfallAdjustments = state.shortfallAdjustments,
                                    shortfallLoading = state.shortfallLoading,
                                    salaryProfiles = state.salaryProfiles,
                                    updateState = updateState,
                                    supabaseClient = viewModel.supabaseClient,
                                    onCheckForUpdate = { viewModel.checkForAppUpdate(manual = true) },
                                    onReloadLocations = viewModel::loadCalendarAndLocations,
                                    onRemoveLocationLocally = viewModel::removeWorkLocationLocally,
                                    onUpdateSalaryProfileLocally = viewModel::updateSalaryProfileLocally,
                                    onLoadShortfallReport = viewModel::loadShortfallReport,
                                    onRecordShortfallLocally = viewModel::recordShortfallAdjustmentLocally,
                                    onRefreshAll = viewModel::refreshAll
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showProfileDialog) {
        AppProfileAboutDialog(
            employee = emp,
            supabaseConfig = state.supabaseConfig,
            updateState = updateState,
            christmasThemeEnabled = state.christmasThemeEnabled,
            onToggleChristmasTheme = viewModel::setChristmasThemeEnabled,
            onCheckForUpdate = { viewModel.checkForAppUpdate(manual = true) },
            onSaveSupabaseConfig = viewModel::updateSupabaseConfig,
            onResetSupabaseConfig = viewModel::resetSupabaseConfig,
            onSignOut = viewModel::signOut,
            onDismiss = { showProfileDialog = false }
        )
    }
}
