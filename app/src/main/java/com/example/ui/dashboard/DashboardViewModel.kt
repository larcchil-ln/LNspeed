package com.example.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LNSpeedApp
import com.example.data.database.DailyUsageEntity
import com.example.data.preferences.UserPreferences
import com.example.data.repository.UsageSummary
import com.example.network.ConnectionType
import com.example.network.LiveTrafficState
import com.example.service.SpeedMonitorService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DashboardUiState(
  val traffic: LiveTrafficState = LiveTrafficState(),
  val connectionType: ConnectionType = ConnectionType.OFFLINE,
  val prefs: UserPreferences = UserPreferences(),
  val isServiceRunning: Boolean = false,
  val todayUsage: DailyUsageEntity = DailyUsageEntity("", 0L, 0L, 0L, 0L, 0L, 0L),
  val monthSummary: UsageSummary = UsageSummary(),
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as LNSpeedApp

  private val baseFlow =
    combine(
      app.trafficMonitor.state,
      app.networkInfoProvider.connectionType,
      app.preferencesRepository.preferences,
      SpeedMonitorService.isRunning,
    ) { traffic, conn, prefs, serviceRunning ->
      QuadState(traffic, conn, prefs, serviceRunning)
    }

  val uiState: StateFlow<DashboardUiState> =
    combine(
        baseFlow,
        app.usageRepository.observeTodayUsage(),
        app.usageRepository.observeCurrentMonthSummary(),
      ) { quad, today, month ->
        DashboardUiState(
          traffic = quad.traffic,
          connectionType = quad.conn,
          prefs = quad.prefs,
          isServiceRunning = quad.serviceRunning,
          todayUsage = today,
          monthSummary = month,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(),
      )

  private var fallbackJob: Job? = null

  init {
    app.networkInfoProvider.start()
    observeForegroundFallback()
  }

  private fun observeForegroundFallback() {
    viewModelScope.launch {
      combine(app.preferencesRepository.preferences, SpeedMonitorService.isRunning) { prefs, running
          ->
          prefs to running
        }
        .collect { (prefs, running) ->
          if (prefs.monitoringEnabled && !running) {
            startForegroundFallback(prefs.updateIntervalMs)
          } else {
            stopForegroundFallback()
          }
        }
    }
  }

  private fun startForegroundFallback(intervalMs: Long) {
    if (fallbackJob?.isActive == true) return
    app.trafficMonitor.setMonitoringActive(true)
    fallbackJob =
      viewModelScope.launch(Dispatchers.Default) {
        var accRx = 0L
        var accTx = 0L
        var lastFlush = System.currentTimeMillis()
        while (isActive) {
          val (rx, tx) = app.trafficMonitor.sample()
          accRx += rx
          accTx += tx
          val now = System.currentTimeMillis()
          if (now - lastFlush >= 5000L && (accRx > 0L || accTx > 0L)) {
            val conn = app.networkInfoProvider.connectionType.value
            app.usageRepository.recordTrafficDelta(accRx, accTx, conn.isWifi, conn.isMobile)
            accRx = 0L
            accTx = 0L
            lastFlush = now
          }
          delay(intervalMs.coerceIn(1000L, 5000L))
        }
      }
  }

  private fun stopForegroundFallback() {
    fallbackJob?.cancel()
    fallbackJob = null
  }

  fun toggleMonitoring(enabled: Boolean) {
    viewModelScope.launch {
      app.preferencesRepository.setMonitoringEnabled(enabled)
      val prefs = uiState.value.prefs
      if (enabled && prefs.ongoingNotificationEnabled) {
        SpeedMonitorService.start(app)
      } else if (!enabled) {
        SpeedMonitorService.stop(app)
      }
    }
  }

  fun ensureServiceRunningIfEnabled() {
    val prefs = uiState.value.prefs
    if (prefs.monitoringEnabled && prefs.ongoingNotificationEnabled && !uiState.value.isServiceRunning) {
      try {
        SpeedMonitorService.start(app)
      } catch (_: Exception) {}
    }
  }

  override fun onCleared() {
    stopForegroundFallback()
    super.onCleared()
  }

  private data class QuadState(
    val traffic: LiveTrafficState,
    val conn: ConnectionType,
    val prefs: UserPreferences,
    val serviceRunning: Boolean,
  )
}
