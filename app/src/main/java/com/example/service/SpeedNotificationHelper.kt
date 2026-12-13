package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.network.ConnectionType
import com.example.utils.SpeedFormatter
import com.example.utils.SpeedUnitPreference

class SpeedNotificationHelper(private val context: Context) {

  companion object {
    const val CHANNEL_ID = "lnspeed_monitor_channel"
    // Channel dengan importance MIN: notifikasi tetap ada di shade, tapi TANPA ikon di status bar.
    const val CHANNEL_ID_MIN = "lnspeed_monitor_channel_min"
    const val NOTIFICATION_ID = 1001
  }

  private val notificationManager =
    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

  fun ensureChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      if (notificationManager.getNotificationChannel(CHANNEL_ID) == null) {
        notificationManager.createNotificationChannel(
          NotificationChannel(
              CHANNEL_ID,
              context.getString(R.string.notif_channel_name),
              NotificationManager.IMPORTANCE_LOW,
            )
            .apply {
              description = context.getString(R.string.notif_channel_desc)
              setShowBadge(false)
              enableLights(false)
              enableVibration(false)
              setSound(null, null)
            }
        )
      }
      if (notificationManager.getNotificationChannel(CHANNEL_ID_MIN) == null) {
        notificationManager.createNotificationChannel(
          NotificationChannel(
              CHANNEL_ID_MIN,
              context.getString(R.string.notif_channel_name_min),
              NotificationManager.IMPORTANCE_MIN,
            )
            .apply {
              description = context.getString(R.string.notif_channel_desc_min)
              setShowBadge(false)
              enableLights(false)
              enableVibration(false)
              setSound(null, null)
            }
        )
      }
    }
  }

  fun buildNotification(
    downloadBytesPerSec: Double,
    uploadBytesPerSec: Double,
    totalBytesPerSec: Double,
    connectionType: ConnectionType,
    unitPref: SpeedUnitPreference,
    indicatorColorInt: Int,
    hideStatusBarIcon: Boolean = false,
  ): Notification {
    val totalSpeed = SpeedFormatter.formatSpeed(totalBytesPerSec, unitPref)
    val totalFormatted = totalSpeed.fullText
    val downFormatted = SpeedFormatter.formatSpeed(downloadBytesPerSec, unitPref).fullText
    val upFormatted = SpeedFormatter.formatSpeed(uploadBytesPerSec, unitPref).fullText

    val networkLabel =
      when (connectionType) {
        ConnectionType.WIFI -> context.getString(R.string.network_wifi)
        ConnectionType.CELLULAR -> context.getString(R.string.network_cellular)
        ConnectionType.ETHERNET -> context.getString(R.string.network_ethernet)
        ConnectionType.VPN -> context.getString(R.string.network_vpn)
        ConnectionType.OFFLINE -> context.getString(R.string.status_offline)
      }

    // Dynamic status bar speed icon: automatically tinted by Android SystemUI
    // to match the exact color of the system clock, Wi-Fi, and battery icons.
    val statusBarSpeedIcon = SpeedBitmapIconFactory.createSpeedIcon(totalSpeed)

    // A. Collapsed RemoteViews: single combined speed indicator ("1.42 MB/s   Wi-Fi")
    // System DecoratedCustomViewStyle already renders "[icon] LNSpeed" above it.
    val collapsedViews =
      RemoteViews(context.packageName, R.layout.notification_collapsed).apply {
        setTextViewText(R.id.notif_collapsed_speed, totalFormatted)
        setTextViewText(R.id.notif_collapsed_network, networkLabel)
        if (indicatorColorInt != 0) {
          setTextColor(R.id.notif_collapsed_speed, indicatorColorInt)
        }
      }

    // B. Expanded RemoteViews: total speed + "Down: 1.20 MB/s   Up: 0.22 MB/s"
    val expandedViews =
      RemoteViews(context.packageName, R.layout.notification_expanded).apply {
        setTextViewText(R.id.notif_expanded_speed, totalFormatted)
        setTextViewText(R.id.notif_expanded_network, networkLabel)
        setTextViewText(
          R.id.notif_expanded_down,
          "${context.getString(R.string.download_label)}: $downFormatted",
        )
        setTextViewText(
          R.id.notif_expanded_up,
          "${context.getString(R.string.upload_label)}: $upFormatted",
        )
        if (indicatorColorInt != 0) {
          setTextColor(R.id.notif_expanded_speed, indicatorColorInt)
        }
      }

    val openIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
    val openPendingIntent =
      PendingIntent.getActivity(
        context,
        0,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent =
      Intent(context, SpeedMonitorService::class.java).apply {
        action = SpeedMonitorService.ACTION_STOP
      }
    val stopPendingIntent =
      PendingIntent.getService(
        context,
        1,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(
        context,
        if (hideStatusBarIcon) CHANNEL_ID_MIN else CHANNEL_ID,
      )
      .setPriority(
        if (hideStatusBarIcon) NotificationCompat.PRIORITY_MIN else NotificationCompat.PRIORITY_LOW
      )
      .setSmallIcon(statusBarSpeedIcon)
      .setContentTitle(context.getString(R.string.app_name))
      .setContentText(totalFormatted)
      .setStyle(NotificationCompat.DecoratedCustomViewStyle())
      .setCustomContentView(collapsedViews)
      .setCustomBigContentView(expandedViews)
      .setContentIntent(openPendingIntent)
      .addAction(0, context.getString(R.string.notif_action_open), openPendingIntent)
      .addAction(0, context.getString(R.string.notif_action_stop), stopPendingIntent)
      .setShowWhen(false)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .setCategory(NotificationCompat.CATEGORY_STATUS)
      .build()
  }

  fun notify(notification: Notification) {
    try {
      notificationManager.notify(NOTIFICATION_ID, notification)
    } catch (_: SecurityException) {
      // Missing POST_NOTIFICATIONS on Android 13+
    }
  }
}
