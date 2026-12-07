package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.BatteryMonitoringScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.EventHistoryScreen
import com.example.ui.screens.HardwareManagementScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PowerMonitoringScreen
import com.example.ui.screens.RoomDetailScreen
import com.example.ui.screens.RoomsScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.ServerConfigScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SmartHomeProTheme
import com.example.ui.theme.SmartHomeThemeTokens
import com.example.ui.theme.SoftGrayBg
import com.example.ui.viewmodel.SmartHomeViewModel

object Routes {
    const val HOME = "home"
    const val ROOMS = "rooms"
    const val ROOM_DETAIL = "room_detail/{roomId}"
    const val DEVICES = "devices"
    const val SECURITY = "security"
    const val SETTINGS = "settings"
    const val POWER = "power_monitoring"
    const val BATTERY = "battery_monitoring"
    const val AUTOMATION = "automation"
    const val NOTIFICATIONS = "notifications"
    const val HISTORY = "event_history"
    const val HARDWARE = "hardware_management"
    const val SERVER_CONFIG = "server_config"

    fun roomDetail(roomId: String) = "room_detail/$roomId"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryTabs = listOf(
    BottomNavTab(Routes.HOME, "خانه", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavTab(Routes.ROOMS, "اتاق‌ها", Icons.Filled.MeetingRoom, Icons.Outlined.MeetingRoom),
    BottomNavTab(Routes.DEVICES, "دستگاه‌ها", Icons.Filled.Devices, Icons.Outlined.Devices),
    BottomNavTab(Routes.SECURITY, "امنیت", Icons.Filled.Shield, Icons.Outlined.Shield),
    BottomNavTab(Routes.SETTINGS, "تنظیمات", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: SmartHomeViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.config.isDarkTheme) {
                if (state.config.isDarkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(MidnightNavy.toArgb()),
                        navigationBarStyle = SystemBarStyle.dark(MidnightNavy.toArgb())
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(SoftGrayBg.toArgb(), MidnightNavy.toArgb()),
                        navigationBarStyle = SystemBarStyle.light(SoftGrayBg.toArgb(), MidnightNavy.toArgb())
                    )
                }
            }

            SmartHomeProTheme(darkTheme = state.config.isDarkTheme) {
                SmartHomeAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun SmartHomeAppRoot(viewModel: SmartHomeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showPrimaryNav = primaryTabs.any { it.route == currentRoute }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showPrimaryNav && !useNavRail) {
                    NavigationBar(
                        containerColor = SmartHomeThemeTokens.colors.cardSurface,
                        tonalElevation = 0.dp
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("bottom_nav_${tab.route}")
                            )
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
                if (showPrimaryNav && useNavRail) {
                    NavigationRail(containerColor = SmartHomeThemeTokens.colors.cardSurface) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                state = state,
                                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                onOpenSecurity = { navigateTab(Routes.SECURITY) },
                                onOpenPower = { navController.navigate(Routes.POWER) },
                                onOpenBattery = { navController.navigate(Routes.BATTERY) },
                                onOpenServerConfig = { navController.navigate(Routes.SERVER_CONFIG) },
                                onOpenDevices = { navigateTab(Routes.DEVICES) },
                                onOpenAutomation = { navController.navigate(Routes.AUTOMATION) },
                                onOpenProfile = { navigateTab(Routes.SETTINGS) },
                                onToggleRelay = viewModel::toggleRelayDevice,
                                onExecuteScene = viewModel::executeScene,
                                onAcknowledgeAlarm = viewModel::acknowledgeIntrusionAlarm
                            )
                        }
                        composable(Routes.ROOMS) {
                            RoomsScreen(
                                state = state,
                                onOpenRoom = { id -> navController.navigate(Routes.roomDetail(id)) },
                                onCreateRoom = viewModel::createRoom,
                                onToggleRoomAll = viewModel::setRoomDevices
                            )
                        }
                        composable(
                            route = Routes.ROOM_DETAIL,
                            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
                        ) { entry ->
                            val roomId = entry.arguments?.getString("roomId") ?: "living"
                            RoomDetailScreen(
                                roomId = roomId,
                                state = state,
                                onBack = { navController.popBackStack() },
                                onRenameRoom = viewModel::renameRoom,
                                onToggleRelay = viewModel::toggleRelayDevice,
                                onToggleRoomAll = viewModel::setRoomDevices,
                                onAssignDevice = viewModel::assignDeviceToRoom
                            )
                        }
                        composable(Routes.DEVICES) {
                            DevicesScreen(
                                state = state,
                                onToggleRelay = viewModel::toggleRelayDevice,
                                onAllLights = viewModel::setAllLights,
                                onUpdateDevice = viewModel::updateDeviceMeta
                            )
                        }
                        composable(Routes.SECURITY) {
                            SecurityScreen(
                                state = state,
                                onArm = { viewModel.setSecurityArmed(true) },
                                onDisarm = { viewModel.setSecurityArmed(false) },
                                onAcknowledgeAlarm = viewModel::acknowledgeIntrusionAlarm,
                                onOpenEventHistory = { navController.navigate(Routes.HISTORY) }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                state = state,
                                onToggleTheme = viewModel::toggleDarkTheme,
                                onSwitchMode = viewModel::switchConnectionMode,
                                onOpenServerConfig = { navController.navigate(Routes.SERVER_CONFIG) },
                                onOpenHardware = { navController.navigate(Routes.HARDWARE) },
                                onOpenAutomation = { navController.navigate(Routes.AUTOMATION) },
                                onOpenPower = { navController.navigate(Routes.POWER) },
                                onOpenBattery = { navController.navigate(Routes.BATTERY) },
                                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                onLogin = { user, pass ->
                                    viewModel.attachAndConnect(state.config.copy(username = user), pass)
                                },
                                onLogout = viewModel::logout
                            )
                        }
                        composable(Routes.POWER) {
                            PowerMonitoringScreen(
                                state = state,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.BATTERY) {
                            BatteryMonitoringScreen(
                                state = state,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.AUTOMATION) {
                            AutomationScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onExecuteScene = viewModel::executeScene,
                                onCreateScene = viewModel::createCustomScene,
                                onToggleRule = viewModel::toggleAutomationRule
                            )
                        }
                        composable(Routes.NOTIFICATIONS) {
                            NotificationsScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onMarkRead = viewModel::markNotificationRead,
                                onMarkAllRead = viewModel::markAllNotificationsRead
                            )
                        }
                        composable(Routes.HISTORY) {
                            EventHistoryScreen(
                                state = state,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.HARDWARE) {
                            HardwareManagementScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onRefresh = viewModel::refreshStatus,
                                onSimIntrusion = viewModel::simulateMockIntrusion,
                                onSimMotion = viewModel::simulateMockMotion,
                                onSimClimate = viewModel::simulateMockClimate,
                                onSimPowerFail = viewModel::simulateMockPowerFailure,
                                onSimPowerRestore = viewModel::simulateMockPowerRestored,
                                onSimLowBatt = viewModel::simulateMockLowBattery,
                                onSimSensorOffline = viewModel::simulateMockSensorOffline,
                                onSimHardwareWarning = viewModel::simulateMockHardwareWarning
                            )
                        }
                        composable(Routes.SERVER_CONFIG) {
                            ServerConfigScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onSave = viewModel::saveServerConfig,
                                onTestConnection = viewModel::testServerConnection,
                                onConnect = { cfg, pass ->
                                    viewModel.attachAndConnect(cfg, pass)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
