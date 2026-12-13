package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.utils.IndicatorColorOption
import com.example.utils.SpeedUnitPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lnspeed_prefs")

data class UserPreferences(
  val monitoringEnabled: Boolean = true,
  val statusBarIndicatorEnabled: Boolean = false,
  val ongoingNotificationEnabled: Boolean = true,
  val floatingOverlayEnabled: Boolean = false,
  val speedUnit: SpeedUnitPreference = SpeedUnitPreference.AUTO,
  val indicatorColorInt: Int = IndicatorColorOption.SYSTEM_AUTO.colorInt,
  val updateIntervalMs: Long = 1000L,
  val batterySaverEnabled: Boolean = false,
  val autoStartOnBoot: Boolean = true,
  val floatingOverlayX: Int = 48,
  val floatingOverlayY: Int = 260,
  val statusBarOffsetDp: Int = 0,
)

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
    val STATUS_BAR_ENABLED = booleanPreferencesKey("status_bar_enabled")
    val ONGOING_NOTIFICATION = booleanPreferencesKey("ongoing_notification")
    val FLOATING_OVERLAY = booleanPreferencesKey("floating_overlay")
    val SPEED_UNIT = stringPreferencesKey("speed_unit")
    val INDICATOR_COLOR = intPreferencesKey("indicator_color")
    val UPDATE_INTERVAL_MS = longPreferencesKey("update_interval_ms")
    val BATTERY_SAVER = booleanPreferencesKey("battery_saver")
    val AUTO_START_BOOT = booleanPreferencesKey("auto_start_boot")
    val FLOATING_X = intPreferencesKey("floating_x")
    val FLOATING_Y = intPreferencesKey("floating_y")
    val STATUS_BAR_OFFSET_DP = intPreferencesKey("status_bar_offset_dp")
  }

  val preferences: Flow<UserPreferences> =
    context.dataStore.data.map { prefs ->
      val unitName = prefs[Keys.SPEED_UNIT] ?: SpeedUnitPreference.AUTO.name
      val unit =
        runCatching { SpeedUnitPreference.valueOf(unitName) }
          .getOrDefault(SpeedUnitPreference.AUTO)
      UserPreferences(
        monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
        statusBarIndicatorEnabled = prefs[Keys.STATUS_BAR_ENABLED] ?: false,
        ongoingNotificationEnabled = prefs[Keys.ONGOING_NOTIFICATION] ?: true,
        floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY] ?: false,
        speedUnit = unit,
        indicatorColorInt = prefs[Keys.INDICATOR_COLOR] ?: IndicatorColorOption.SYSTEM_AUTO.colorInt,
        updateIntervalMs = prefs[Keys.UPDATE_INTERVAL_MS] ?: 1000L,
        batterySaverEnabled = prefs[Keys.BATTERY_SAVER] ?: false,
        autoStartOnBoot = prefs[Keys.AUTO_START_BOOT] ?: true,
        floatingOverlayX = prefs[Keys.FLOATING_X] ?: 48,
        floatingOverlayY = prefs[Keys.FLOATING_Y] ?: 260,
        statusBarOffsetDp = prefs[Keys.STATUS_BAR_OFFSET_DP] ?: 0,
      )
    }

  suspend fun setMonitoringEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
  }

  suspend fun setStatusBarIndicatorEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.STATUS_BAR_ENABLED] = enabled }
  }

  suspend fun setOngoingNotificationEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.ONGOING_NOTIFICATION] = enabled }
  }

  suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.FLOATING_OVERLAY] = enabled }
  }

  suspend fun setSpeedUnit(unit: SpeedUnitPreference) {
    context.dataStore.edit { it[Keys.SPEED_UNIT] = unit.name }
  }

  suspend fun setIndicatorColor(colorInt: Int) {
    context.dataStore.edit { it[Keys.INDICATOR_COLOR] = colorInt }
  }

  suspend fun setUpdateIntervalMs(intervalMs: Long) {
    context.dataStore.edit { it[Keys.UPDATE_INTERVAL_MS] = intervalMs }
  }

  suspend fun setBatterySaverEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.BATTERY_SAVER] = enabled }
  }

  suspend fun setAutoStartOnBoot(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_START_BOOT] = enabled }
  }

  suspend fun setFloatingOverlayPosition(x: Int, y: Int) {
    context.dataStore.edit {
      it[Keys.FLOATING_X] = x
      it[Keys.FLOATING_Y] = y
    }
  }

  suspend fun setStatusBarOffsetDp(offsetDp: Int) {
    context.dataStore.edit { it[Keys.STATUS_BAR_OFFSET_DP] = offsetDp }
  }
}
