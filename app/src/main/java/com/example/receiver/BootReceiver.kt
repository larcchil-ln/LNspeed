package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.LNSpeedApp
import com.example.service.SpeedMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
      return
    }

    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val app = context.applicationContext as? LNSpeedApp
        val prefs = app?.preferencesRepository?.preferences?.first()
        if (prefs != null && prefs.autoStartOnBoot && prefs.monitoringEnabled) {
          SpeedMonitorService.start(context.applicationContext)
        }
      } catch (_: Exception) {
        // Android 12+ OEM background FGS restrictions may prevent start on some devices
      } finally {
        pendingResult.finish()
      }
    }
  }
}
