package com.example.ui.speedtest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.database.SpeedtestResultEntity
import com.example.network.SpeedtestPhase
import com.example.ui.components.SpeedGauge
import com.example.ui.components.mbpsToGaugeFraction
import com.example.ui.theme.UploadSlate
import com.example.utils.SpeedFormatter
import java.util.Locale

@Composable
fun SpeedtestScreen(
  uiState: SpeedtestUiState,
  onStartTest: () -> Unit,
  onCancelTest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val test = uiState.testState
  val isRunning =
    test.phase == SpeedtestPhase.CONNECTING ||
      test.phase == SpeedtestPhase.LATENCY ||
      test.phase == SpeedtestPhase.DOWNLOAD ||
      test.phase == SpeedtestPhase.UPLOAD

  val phaseTitle =
    when (test.phase) {
      SpeedtestPhase.IDLE -> stringResource(R.string.speedtest_phase_idle)
      SpeedtestPhase.CONNECTING -> stringResource(R.string.speedtest_phase_connecting)
      SpeedtestPhase.LATENCY -> stringResource(R.string.speedtest_phase_latency)
      SpeedtestPhase.DOWNLOAD -> stringResource(R.string.speedtest_phase_download)
      SpeedtestPhase.UPLOAD -> stringResource(R.string.speedtest_phase_upload)
      SpeedtestPhase.COMPLETED -> stringResource(R.string.speedtest_phase_done)
      SpeedtestPhase.ERROR -> stringResource(R.string.speedtest_phase_error)
    }

  val gaugeAccent =
    if (test.phase == SpeedtestPhase.UPLOAD) UploadSlate else MaterialTheme.colorScheme.primary
  val gaugeSubtitle =
    when (test.phase) {
      SpeedtestPhase.UPLOAD -> stringResource(R.string.speedtest_upload)
      else -> stringResource(R.string.speedtest_download)
    }

  val gaugeValue =
    when (test.phase) {
      SpeedtestPhase.IDLE,
      SpeedtestPhase.CONNECTING,
      SpeedtestPhase.LATENCY -> "0.00"
      SpeedtestPhase.ERROR -> "—"
      else -> SpeedFormatter.formatMbps(test.currentMbps)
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
      // Title & Server host
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = stringResource(R.string.speedtest_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = phaseTitle,
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (test.phase == SpeedtestPhase.ERROR) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (test.serverHost.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = test.serverHost,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
      }

      if (isRunning) {
        LinearProgressIndicator(
          progress = { test.progress.coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth().height(4.dp),
          color = gaugeAccent,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
      }

      // Main Gauge Card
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
            valueText = gaugeValue,
            unitText = "Mbps",
            subtitleText = gaugeSubtitle,
            fraction = mbpsToGaugeFraction(test.currentMbps),
            accentColor = gaugeAccent,
          )

          if (test.phase == SpeedtestPhase.ERROR && !test.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = test.errorMessage,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Spacer(modifier = Modifier.height(10.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
          Spacer(modifier = Modifier.height(14.dp))

          // 2x2 Metrics Grid
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpeedResultMetric(
              label = stringResource(R.string.speedtest_ping),
              value = test.pingMs?.let { "${String.format(Locale.US, "%.0f", it)} ms" } ?: "—",
              modifier = Modifier.weight(1f),
            )
            SpeedResultMetric(
              label = stringResource(R.string.speedtest_jitter),
              value = test.jitterMs?.let { "${String.format(Locale.US, "%.1f", it)} ms" } ?: "—",
              modifier = Modifier.weight(1f),
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpeedResultMetric(
              label = stringResource(R.string.speedtest_download),
              value =
                test.downloadMbps?.let { "${SpeedFormatter.formatMbps(it)} Mbps" } ?: "—",
              valueColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
            SpeedResultMetric(
              label = stringResource(R.string.speedtest_upload),
              value = test.uploadMbps?.let { "${SpeedFormatter.formatMbps(it)} Mbps" } ?: "—",
              valueColor = UploadSlate,
              modifier = Modifier.weight(1f),
            )
          }

          if (test.dataUsedBytes > 0L) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text =
                "${stringResource(R.string.speedtest_quota)}: ${SpeedFormatter.formatBytes(test.dataUsedBytes)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Action Button: Start / Cancel / Retry
      if (isRunning) {
        OutlinedButton(
          onClick = onCancelTest,
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("speedtest_cancel_button"),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
          Text(
            text = stringResource(R.string.speedtest_cancel),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          )
        }
      } else {
        val labelRes =
          if (test.phase == SpeedtestPhase.COMPLETED || test.phase == SpeedtestPhase.ERROR) {
            R.string.speedtest_retry
          } else {
            R.string.speedtest_start
          }
        Button(
          onClick = onStartTest,
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("speedtest_start_button"),
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          )
        }
      }

      // Recent Tests Section
      if (uiState.recentHistory.isNotEmpty()) {
        Text(
          text = stringResource(R.string.speedtest_history),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column {
            uiState.recentHistory.forEachIndexed { index, item ->
              SpeedtestHistoryRow(item = item)
              if (index < uiState.recentHistory.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun SpeedResultMetric(
  label: String,
  value: String,
  valueColor: Color = MaterialTheme.colorScheme.onBackground,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge,
      color = valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun SpeedtestHistoryRow(item: SpeedtestResultEntity, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = "${item.networkType} · ${SpeedFormatter.formatTimestamp(item.timestamp)}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "Ping ${String.format(Locale.US, "%.0f", item.pingMs)} ms · ${item.serverHost}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = "↓ ${SpeedFormatter.formatMbps(item.downloadMbps)} Mbps",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = "↑ ${SpeedFormatter.formatMbps(item.uploadMbps)} Mbps",
        style = MaterialTheme.typography.labelMedium,
        color = UploadSlate,
      )
    }
  }
}
