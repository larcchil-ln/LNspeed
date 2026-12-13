package com.example.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.example.LNSpeedApp
import com.example.data.preferences.UserPreferences
import com.example.network.ConnectionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SpeedMonitorService : Service() {

  companion object {
    const val ACTION_START = "id.lnspeed.action.START_MONITOR"
    const val ACTION_STOP = "id.lnspeed.action.STOP_MONITOR"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start(context: Context) {
      val intent = Intent(context, SpeedMonitorService::class.java).apply { action = ACTION_START }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      val intent = Intent(context, SpeedMonitorService::class.java).apply { action = ACTION_STOP }
      context.startService(intent)
    }
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var appContainer: LNSpeedApp
  private lateinit var notificationHelper: SpeedNotificationHelper
  private lateinit var overlayManager: StatusBarOverlayManager

  private var monitorJob: Job? = null
  private var latestPrefs = UserPreferences()
  private var isScreenInteractive = true
  private var pendingRxAcc = 0L
  private var pendingTxAcc = 0L
  private var lastFlushMs = 0L
  private var lastConnectionType: ConnectionType? = null
  private var foregroundStarted = false

  private val screenReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
          Intent.ACTION_SCREEN_OFF -> {
            isScreenInteractive = false
            if (latestPrefs.batterySaverEnabled) {
              appContainer.trafficMonitor.setMonitoringActive(false)
              overlayManager.removeAll()
            }
          }
          Intent.ACTION_SCREEN_ON -> {
            isScreenInteractive = true
            appContainer.trafficMonitor.resetBaseline()
            appContainer.trafficMonitor.setMonitoringActive(true)
          }
        }
      }
    }

  override fun onCreate() {
    super.onCreate()
    appContainer = application as LNSpeedApp
    notificationHelper = SpeedNotificationHelper(this)
    notificationHelper.ensureChannel()

    overlayManager =
      StatusBarOverlayManager(this) { newX, newY ->
        serviceScope.launch(Dispatchers.IO) {
          appContainer.preferencesRepository.setFloatingOverlayPosition(newX, newY)
        }
      }

    val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
    isScreenInteractive = powerManager.isInteractive

    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_SCREEN_ON)
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
    } else {
      registerReceiver(screenReceiver, filter)
    }

    appContainer.networkInfoProvider.start()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      serviceScope.launch(Dispatchers.IO) {
        appContainer.preferencesRepository.setMonitoringEnabled(false)
      }
      stopMonitoringAndSelf()
      return START_NOT_STICKY
    }

    if (!foregroundStarted) {
      val initialNotif =
        notificationHelper.buildNotification(
          downloadBytesPerSec = 0.0,
          uploadBytesPerSec = 0.0,
          totalBytesPerSec = 0.0,
          connectionType = appContainer.networkInfoProvider.connectionType.value,
          unitPref = latestPrefs.speedUnit,
          indicatorColorInt = latestPrefs.indicatorColorInt,
        )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        ServiceCompat.startForeground(
          this,
          SpeedNotificationHelper.NOTIFICATION_ID,
          initialNotif,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
      } else {
        startForeground(SpeedNotificationHelper.NOTIFICATION_ID, initialNotif)
      }
      foregroundStarted = true
    }

    if (!_isRunning.value) {
      _isRunning.value = true
      appContainer.trafficMonitor.setMonitoringActive(true)
      observePreferencesAndRunLoop()
    }

    return START_STICKY
  }

  private fun observePreferencesAndRunLoop() {
    serviceScope.launch {
      appContainer.preferencesRepository.preferences.collectLatest { prefs ->
        latestPrefs = prefs
        if (!prefs.monitoringEnabled || !prefs.ongoingNotificationEnabled) {
          stopMonitoringAndSelf()
          return@collectLatest
        }
        startOrRestartLoop()
      }
    }
  }

  private fun startOrRestartLoop() {
    monitorJob?.cancel()
    monitorJob =
      serviceScope.launch(Dispatchers.Default) {
        lastFlushMs = System.currentTimeMillis()
        while (isActive) {
          val prefs = latestPrefs
          val conn = appContainer.networkInfoProvider.connectionType.value

          if (lastConnectionType != null && lastConnectionType != conn) {
            appContainer.trafficMonitor.resetBaseline()
          }
          lastConnectionType = conn

          if (prefs.batterySaverEnabled && !isScreenInteractive) {
            delay(3000L)
            continue
          }

          val (deltaRx, deltaTx) = appContainer.trafficMonitor.sample()
          pendingRxAcc += deltaRx
          pendingTxAcc += deltaTx

          val now = System.currentTimeMillis()
          if (now - lastFlushMs >= 5000L || (pendingRxAcc + pendingTxAcc) >= 131_072L) {
            val rxFlush = pendingRxAcc
            val txFlush = pendingTxAcc
            pendingRxAcc = 0L
            pendingTxAcc = 0L
            lastFlushMs = now
            if (rxFlush > 0L || txFlush > 0L) {
              appContainer.usageRepository.recordTrafficDelta(
                deltaRxBytes = rxFlush,
                deltaTxBytes = txFlush,
                isWifi = conn.isWifi,
                isMobile = conn.isMobile,
              )
            }
          }

          val state = appContainer.trafficMonitor.state.value
          if (prefs.ongoingNotificationEnabled) {
            val notif =
              notificationHelper.buildNotification(
                downloadBytesPerSec = state.downloadBytesPerSec,
                uploadBytesPerSec = state.uploadBytesPerSec,
                totalBytesPerSec = state.totalBytesPerSec,
                connectionType = conn,
                unitPref = prefs.speedUnit,
                indicatorColorInt = prefs.indicatorColorInt,
                // Kalau overlay status bar aktif & izin ada, sembunyikan ikon notifikasi di status bar.
                hideStatusBarIcon = prefs.statusBarIndicatorEnabled && overlayManager.canDrawOverlays(),
              )
            notificationHelper.notify(notif)
          }

          launch(Dispatchers.Main.immediate) {
            overlayManager.update(
              totalBytesPerSec = state.totalBytesPerSec,
              downBytesPerSec = state.downloadBytesPerSec,
              upBytesPerSec = state.uploadBytesPerSec,
              prefs = prefs,
              isActive = _isRunning.value,
            )
          }

          val effectiveInterval =
            if (prefs.batterySaverEnabled) {
              (prefs.updateIntervalMs * 2L).coerceAtLeast(2000L)
            } else {
              prefs.updateIntervalMs.coerceIn(1000L, 10_000L)
            }
          delay(effectiveInterval)
        }
      }
  }

  private fun stopMonitoringAndSelf() {
    monitorJob?.cancel()
    _isRunning.value = false
    appContainer.trafficMonitor.setMonitoringActive(false)
    overlayManager.removeAll()
    flushRemainingUsageSync()
    stopForeground(STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun flushRemainingUsageSync() {
    val rx = pendingRxAcc
    val tx = pendingTxAcc
    pendingRxAcc = 0L
    pendingTxAcc = 0L
    if (rx > 0L || tx > 0L) {
      val conn = appContainer.networkInfoProvider.connectionType.value
      kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
        appContainer.usageRepository.recordTrafficDelta(rx, tx, conn.isWifi, conn.isMobile)
      }
    }
  }

  override fun onDestroy() {
    monitorJob?.cancel()
    _isRunning.value = false
    appContainer.trafficMonitor.setMonitoringActive(false)
    overlayManager.removeAll()
    flushRemainingUsageSync()
    try {
      unregisterReceiver(screenReceiver)
    } catch (_: Exception) {}
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}
