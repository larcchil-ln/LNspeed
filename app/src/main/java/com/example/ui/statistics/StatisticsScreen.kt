package com.example.ui.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.database.DailyUsageEntity
import com.example.ui.speedtest.SpeedtestHistoryRow
import com.example.ui.theme.UploadSlate
import com.example.utils.SpeedFormatter
import kotlin.math.max

@Composable
fun StatisticsScreen(
  uiState: StatisticsUiState,
  onSelectPeriod: (StatsPeriod) -> Unit,
  onClearHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier =
        Modifier.widthIn(max = 640.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = stringResource(R.string.stats_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )

      // Period Segmented Selector
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        val items =
          listOf(
            StatsPeriod.DAILY to stringResource(R.string.stats_daily),
            StatsPeriod.WEEKLY to stringResource(R.string.stats_weekly),
            StatsPeriod.MONTHLY to stringResource(R.string.stats_monthly),
          )
        items.forEachIndexed { index, (period, label) ->
          SegmentedButton(
            selected = uiState.period == period,
            onClick = { onSelectPeriod(period) },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = items.size),
            modifier = Modifier.testTag("stats_period_${period.name.lowercase()}"),
            colors =
              SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                activeContentColor = MaterialTheme.colorScheme.primary,
                inactiveContainerColor = MaterialTheme.colorScheme.surface,
                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
              ),
          ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
          }
        }
      }

      // Total Usage Summary Card
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.stats_total_usage),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = SpeedFormatter.formatBytes(uiState.summary.totalBytes),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            UsageStatPill(
              label = stringResource(R.string.speedtest_download),
              value = SpeedFormatter.formatBytes(uiState.summary.totalRxBytes),
              dotColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
            UsageStatPill(
              label = stringResource(R.string.speedtest_upload),
              value = SpeedFormatter.formatBytes(uiState.summary.totalTxBytes),
              dotColor = UploadSlate,
              modifier = Modifier.weight(1f),
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text =
                "${stringResource(R.string.network_wifi)}: ${SpeedFormatter.formatBytes(uiState.summary.wifiBytes)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text =
                "${stringResource(R.string.network_cellular)}: ${SpeedFormatter.formatBytes(uiState.summary.mobileBytes)}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Activity Bar Chart
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = stringResource(R.string.stats_activity_chart),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(12.dp))
          if (uiState.entries.isEmpty()) {
            EmptyChartState(message = stringResource(R.string.stats_empty_usage))
          } else {
            UsageBarChart(entries = uiState.entries.takeLast(12))
          }
        }
      }

      // Speedtest History
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.stats_speedtest_history),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (uiState.speedtests.isNotEmpty()) {
          TextButton(
            onClick = onClearHistory,
            modifier = Modifier.testTag("clear_speedtest_history"),
          ) {
            Text(
              text = stringResource(R.string.stats_clear_history),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (uiState.speedtests.isEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Speed,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = stringResource(R.string.stats_empty_tests),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          Column {
            uiState.speedtests.forEachIndexed { index, item ->
              SpeedtestHistoryRow(item = item)
              if (index < uiState.speedtests.lastIndex) {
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
private fun UsageStatPill(
  label: String,
  value: String,
  dotColor: Color,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(modifier = Modifier.size(8.dp).background(dotColor, RoundedCornerShape(4.dp)))
    Column {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground,
      )
    }
  }
}

@Composable
private fun UsageBarChart(entries: List<DailyUsageEntity>) {
  val downColor = MaterialTheme.colorScheme.primary
  val upColor = UploadSlate
  val maxBytes = entries.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1024L) ?: 1024L

  Column {
    Canvas(modifier = Modifier.fillMaxWidth().height(128.dp)) {
      val count = entries.size.coerceAtLeast(1)
      val slotWidth = size.width / count.toFloat()
      val barWidth = (slotWidth * 0.42f).coerceIn(8.dp.toPx(), 26.dp.toPx())
      val chartHeight = size.height - 6.dp.toPx()

      entries.forEachIndexed { idx, entry ->
        val centerX = idx * slotWidth + slotWidth / 2f
        val leftX = centerX - barWidth / 2f
        val rxFrac = (entry.rxBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)
        val txFrac = (entry.txBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)
        val rxHeight = rxFrac * chartHeight
        val txHeight = txFrac * chartHeight

        val totalHeight = max(rxHeight + txHeight, 3.dp.toPx())
        // Draw upload segment on top, download on bottom
        if (rxHeight > 0f) {
          drawRoundRect(
            color = downColor,
            topLeft = Offset(leftX, size.height - rxHeight),
            size = Size(barWidth, rxHeight),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
          )
        }
        if (txHeight > 0f) {
          drawRoundRect(
            color = upColor,
            topLeft = Offset(leftX, (size.height - totalHeight).coerceAtLeast(0f)),
            size = Size(barWidth, txHeight),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val firstLabel = SpeedFormatter.formatShortDateLabel(entries.first().dateKey)
      val lastLabel = SpeedFormatter.formatShortDateLabel(entries.last().dateKey)
      Text(
        text = firstLabel,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (entries.size > 1) {
        Text(
          text = lastLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun EmptyChartState(message: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector = Icons.Outlined.BarChart,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
