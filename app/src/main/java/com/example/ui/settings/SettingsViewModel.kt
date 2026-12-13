package com.example.ui.settings

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LNSpeedApp
import com.example.data.preferences.UserPreferences
import com.example.service.SpeedMonitorService
import com.example.utils.SpeedUnitPreference
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as LNSpeedApp

  val prefs: StateFlow<UserPreferences> =
    app.preferencesRepository.preferences.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = UserPreferences(),
    )

  fun setStatusBarIndicator(enabled: Boolean) {
    viewModelScope.launch { app.preferencesRepository.setStatusBarIndicatorEnabled(enabled) }
  }

  fun setOngoingNotification(enabled: Boolean) {
    viewModelScope.launch {
      app.preferencesRepository.setOngoingNotificationEnabled(enabled)
      if (enabled && prefs.value.monitoringEnabled) {
        SpeedMonitorService.start(app)
      } else if (!enabled) {
        SpeedMonitorService.stop(app)
      }
    }
  }

  fun setFloatingOverlay(enabled: Boolean) {
    viewModelScope.launch { app.preferencesRepository.setFloatingOverlayEnabled(enabled) }
  }

  fun setSpeedUnit(unit: SpeedUnitPreference) {
    viewModelScope.launch { app.preferencesRepository.setSpeedUnit(unit) }
  }

  fun setIndicatorColor(colorInt: Int) {
    viewModelScope.launch { app.preferencesRepository.setIndicatorColor(colorInt) }
  }

  fun setUpdateIntervalMs(intervalMs: Long) {
    viewModelScope.launch { app.preferencesRepository.setUpdateIntervalMs(intervalMs) }
  }

  fun setBatterySaver(enabled: Boolean) {
    viewModelScope.launch { app.preferencesRepository.setBatterySaverEnabled(enabled) }
  }

  fun setAutoStartOnBoot(enabled: Boolean) {
    viewModelScope.launch { app.preferencesRepository.setAutoStartOnBoot(enabled) }
  }

  fun setStatusBarOffsetDp(offsetDp: Int) {
    viewModelScope.launch { app.preferencesRepository.setStatusBarOffsetDp(offsetDp) }
  }

  fun isIgnoringBatteryOptimizations(): Boolean {
    val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(app.packageName)
  }
}
