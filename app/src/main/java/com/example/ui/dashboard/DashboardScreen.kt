package com.example.ui.dashboard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.network.ConnectionType
import com.example.ui.components.ActivitySparkline
import com.example.ui.components.LNSpeedLogoMark
import com.example.ui.components.SpeedGauge
import com.example.ui.components.speedBytesToGaugeFraction
import com.example.ui.theme.UploadSlate
import com.example.utils.SpeedFormatter
import kotlin.math.max

@Composable
fun DashboardScreen(
  uiState: DashboardUiState,
  onToggleMonitoring: (Boolean) -> Unit,
  onNavigateToSpeedtest: () -> Unit,
  onResumePermissionsRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var hasNotifPermission by remember {
    mutableStateOf(
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    )
  }
  var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasNotifPermission =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
              PackageManager.PERMISSION_GRANTED
          } else {
            true
          }
        hasOverlayPermission = Settings.canDrawOverlays(context)
        onResumePermissionsRefresh()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifPermission = granted
      if (granted) onResumePermissionsRefresh()
    }

  val accentColor = Color(uiState.prefs.indicatorColorInt)
  val isMonitoring = uiState.prefs.monitoringEnabled
  val totalFormatted =
    SpeedFormatter.formatSpeed(uiState.traffic.totalBytesPerSec, uiState.prefs.speedUnit)
  val downFormatted =
    SpeedFormatter.formatSpeed(uiState.traffic.downloadBytesPerSec, uiState.prefs.speedUnit)
  val upFormatted =
    SpeedFormatter.formatSpeed(uiState.traffic.uploadBytesPerSec, uiState.prefs.speedUnit)
  val peakRate =
    uiState.traffic.history.maxOfOrNull { max(it.downloadBytesPerSec, it.uploadBytesPerSec) } ?: 0.0
  val peakLabel = "Peak ${SpeedFormatter.formatSpeed(peakRate, uiState.prefs.speedUnit).fullText}"

  val networkLabel =
    when (uiState.connectionType) {
      ConnectionType.WIFI -> stringResource(R.string.network_wifi)
      ConnectionType.CELLULAR -> stringResource(R.string.network_cellular)
      ConnectionType.ETHERNET -> stringResource(R.string.network_ethernet)
      ConnectionType.VPN -> stringResource(R.string.network_vpn)
      ConnectionType.OFFLINE -> stringResource(R.string.status_offline)
    }

  val networkIcon =
    when (uiState.connectionType) {
      ConnectionType.CELLULAR -> Icons.Outlined.CellTower
      ConnectionType.OFFLINE -> Icons.Outlined.WifiOff
      else -> Icons.Outlined.Wifi
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier =
        Modifier.widthIn(max = 640.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Top header: Logo + Brand + Monitoring Switch
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LNSpeedLogoMark(accentColor = accentColor)
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(7.dp)
                    .clip(CircleShape)
                    .background(
                      if (isMonitoring) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
              )
              Text(
                text =
                  if (isMonitoring) stringResource(R.string.status_active)
                  else stringResource(R.string.status_paused),
                style = MaterialTheme.typography.labelMedium,
                color =
                  if (isMonitoring) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Switch(
          checked = isMonitoring,
          onCheckedChange = onToggleMonitoring,
          modifier = Modifier.testTag("monitoring_switch"),
          colors =
            SwitchDefaults.colors(
              checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
              checkedTrackColor = accentColor,
            ),
        )
      }

      // Contextual Permission Notice (if Notification or Overlay permission missing)
      if (!hasNotifPermission && uiState.prefs.ongoingNotificationEnabled) {
        PermissionBanner(
          title = stringResource(R.string.perm_notification_title),
          description = stringResource(R.string.perm_notification_desc),
          onGrant = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
          },
          tag = "grant_notification_button",
        )
      } else if (
        !hasOverlayPermission &&
          (uiState.prefs.statusBarIndicatorEnabled || uiState.prefs.floatingOverlayEnabled)
      ) {
        PermissionBanner(
          title = stringResource(R.string.perm_overlay_title),
          description = stringResource(R.string.perm_overlay_desc),
          onGrant = {
            val intent =
              Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
              )
            context.startActivity(intent)
          },
          tag = "grant_overlay_button",
        )
      }

      // Hero Speedometer + Down/Up/Network strip
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          SpeedGauge(
            valueText = totalFormatted.value,
            unitText = totalFormatted.unit,
            subtitleText = stringResource(R.string.total_speed_label),
            fraction = speedBytesToGaugeFraction(uiState.traffic.totalBytesPerSec),
            accentColor = accentColor,
          )

          Spacer(modifier = Modifier.height(6.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
          Spacer(modifier = Modifier.height(14.dp))

          Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            MetricColumn(
              label = stringResource(R.string.download_label),
              value = downFormatted.fullText,
              icon = Icons.Outlined.ArrowDownward,
              tint = accentColor,
              modifier = Modifier.weight(1f),
            )
            VerticalMetricDivider()
            MetricColumn(
              label = stringResource(R.string.upload_label),
              value = upFormatted.fullText,
              icon = Icons.Outlined.ArrowUpward,
              tint = UploadSlate,
              modifier = Modifier.weight(1f),
            )
            VerticalMetricDivider()
            MetricColumn(
              label = "Network",
              value = networkLabel,
              icon = networkIcon,
              tint =
                if (uiState.connectionType.isConnected) MaterialTheme.colorScheme.onBackground
                else MaterialTheme.colorScheme.error,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // Minimalist Realtime Activity Sparkline
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = stringResource(R.string.live_activity),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(10.dp))
          ActivitySparkline(
            samples = uiState.traffic.history,
            peakLabel = peakLabel,
            accentColor = accentColor,
          )
        }
      }

      // Primary Action: Speedtest
      Button(
        onClick = onNavigateToSpeedtest,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("dashboard_speedtest_button"),
        shape = RoundedCornerShape(14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
      ) {
        Icon(
          imageVector = Icons.Outlined.Speed,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.run_speedtest),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
      }

      // Data Usage Today & Month Summary
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        UsageSummaryTile(
          title = stringResource(R.string.usage_today),
          total = SpeedFormatter.formatBytes(uiState.todayUsage.totalBytes),
          detail =
            "↓ ${SpeedFormatter.formatBytes(uiState.todayUsage.rxBytes)} · ↑ ${SpeedFormatter.formatBytes(uiState.todayUsage.txBytes)}",
          modifier = Modifier.weight(1f),
        )
        UsageSummaryTile(
          title = stringResource(R.string.usage_month),
          total = SpeedFormatter.formatBytes(uiState.monthSummary.totalBytes),
          detail =
            "↓ ${SpeedFormatter.formatBytes(uiState.monthSummary.totalRxBytes)} · ↑ ${SpeedFormatter.formatBytes(uiState.monthSummary.totalTxBytes)}",
          modifier = Modifier.weight(1f),
        )
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun PermissionBanner(
  title: String,
  description: String,
  onGrant: () -> Unit,
  tag: String,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.NotificationsActive,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      TextButton(onClick = onGrant, modifier = Modifier.testTag(tag)) {
        Text(
          text = stringResource(R.string.action_grant),
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
private fun MetricColumn(
  label: String,
  value: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun VerticalMetricDivider() {
  Box(
    modifier =
      Modifier.width(1.dp)
        .fillMaxHeight()
        .padding(vertical = 4.dp)
        .background(MaterialTheme.colorScheme.outline)
  )
}

@Composable
private fun UsageSummaryTile(
  title: String,
  total: String,
  detail: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = total,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
      )
      Text(
        text = detail,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
