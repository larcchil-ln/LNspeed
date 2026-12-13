package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.service.SpeedMonitorService
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.speedtest.SpeedtestScreen
import com.example.ui.speedtest.SpeedtestViewModel
import com.example.ui.statistics.StatisticsScreen
import com.example.ui.statistics.StatisticsViewModel
import com.example.ui.theme.LNSpeedTheme
import kotlinx.coroutines.flow.first

private sealed class NavDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  data object Dashboard :
    NavDestination("dashboard", R.string.nav_dashboard, Icons.Filled.Home, Icons.Outlined.Home)

  data object Speedtest :
    NavDestination("speedtest", R.string.nav_speedtest, Icons.Filled.Speed, Icons.Outlined.Speed)

  data object Statistics :
    NavDestination(
      "statistics",
      R.string.nav_statistics,
      Icons.Filled.BarChart,
      Icons.Outlined.BarChart,
    )

  data object Settings :
    NavDestination("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

private val NAV_ITEMS =
  listOf(
    NavDestination.Dashboard,
    NavDestination.Speedtest,
    NavDestination.Statistics,
    NavDestination.Settings,
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )

    setContent {
      LNSpeedTheme {
        LNSpeedAppScaffold()
      }
    }
  }
}

@Composable
private fun LNSpeedAppScaffold() {
  val context = LocalContext.current
  val app = context.applicationContext as LNSpeedApp
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: NavDestination.Dashboard.route

  val dashboardVm: DashboardViewModel = viewModel()
  val speedtestVm: SpeedtestViewModel = viewModel()
  val statisticsVm: StatisticsViewModel = viewModel()
  val settingsVm: SettingsViewModel = viewModel()

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        dashboardVm.ensureServiceRunningIfEnabled()
      }
    }

  LaunchedEffect(Unit) {
    val prefs = app.preferencesRepository.preferences.first()
    if (prefs.monitoringEnabled && prefs.ongoingNotificationEnabled) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted =
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
          SpeedMonitorService.start(context)
        } else {
          notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
      } else {
        SpeedMonitorService.start(context)
      }
    }
  }

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
          ) {
            NAV_ITEMS.forEach { dest ->
              val selected = currentRoute == dest.route
              val label = stringResource(dest.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(text = label, maxLines = 1) },
                modifier = Modifier.testTag("nav_${dest.route}"),
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            NAV_ITEMS.forEach { dest ->
              val selected = currentRoute == dest.route
              val label = stringResource(dest.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(text = label, maxLines = 1) },
                modifier = Modifier.testTag("rail_${dest.route}"),
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = NavDestination.Dashboard.route,
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
          composable(NavDestination.Dashboard.route) {
            val state by dashboardVm.uiState.collectAsStateWithLifecycle()
            DashboardScreen(
              uiState = state,
              onToggleMonitoring = dashboardVm::toggleMonitoring,
              onNavigateToSpeedtest = { navigateTo(NavDestination.Speedtest.route) },
              onResumePermissionsRefresh = dashboardVm::ensureServiceRunningIfEnabled,
            )
          }
          composable(NavDestination.Speedtest.route) {
            val state by speedtestVm.uiState.collectAsStateWithLifecycle()
            SpeedtestScreen(
              uiState = state,
              onStartTest = speedtestVm::startTest,
              onCancelTest = speedtestVm::cancelTest,
            )
          }
          composable(NavDestination.Statistics.route) {
            val state by statisticsVm.uiState.collectAsStateWithLifecycle()
            StatisticsScreen(
              uiState = state,
              onSelectPeriod = statisticsVm::setPeriod,
              onClearHistory = statisticsVm::clearSpeedtestHistory,
            )
          }
          composable(NavDestination.Settings.route) {
            val prefs by settingsVm.prefs.collectAsStateWithLifecycle()
            SettingsScreen(
              prefs = prefs,
              isBatteryExempt = settingsVm::isIgnoringBatteryOptimizations,
              onToggleStatusBar = settingsVm::setStatusBarIndicator,
              onToggleOngoingNotification = settingsVm::setOngoingNotification,
              onToggleFloatingOverlay = settingsVm::setFloatingOverlay,
              onSelectUnit = settingsVm::setSpeedUnit,
              onSelectColor = settingsVm::setIndicatorColor,
              onSelectInterval = settingsVm::setUpdateIntervalMs,
              onToggleBatterySaver = settingsVm::setBatterySaver,
              onToggleAutoStart = settingsVm::setAutoStartOnBoot,
              onChangeStatusBarOffset = settingsVm::setStatusBarOffsetDp,
            )
          }
        }
      }
    }
  }
}
