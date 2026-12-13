package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.network.SpeedSample
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.UploadSlate
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

@Composable
fun LNSpeedLogoMark(modifier: Modifier = Modifier, accentColor: Color = MaterialTheme.colorScheme.primary) {
  val trackColor = MaterialTheme.colorScheme.onSurface
  Canvas(modifier = modifier.size(26.dp)) {
    val stroke = size.minDimension * 0.14f
    val inset = stroke / 2f
    val arcSize = Size(size.width - stroke, size.height - stroke)
    drawArc(
      color = trackColor.copy(alpha = 0.9f),
      startAngle = 140f,
      sweepAngle = 260f,
      useCenter = false,
      topLeft = Offset(inset, inset),
      size = arcSize,
      style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
    val center = Offset(size.width / 2f, size.height / 2f)
    val rad = Math.toRadians(-45.0)
    val end =
      Offset(
        x = center.x + (size.minDimension * 0.34f * cos(rad)).toFloat(),
        y = center.y + (size.minDimension * 0.34f * sin(rad)).toFloat(),
      )
    drawLine(
      color = accentColor,
      start = center,
      end = end,
      strokeWidth = stroke * 0.95f,
      cap = StrokeCap.Round,
    )
    drawCircle(color = accentColor, radius = stroke * 0.65f, center = center)
  }
}

/**
 * Clean, minimalist arc speedometer with logarithmic scale mapping for Bytes/s or Mbps.
 */
@Composable
fun SpeedGauge(
  valueText: String,
  unitText: String,
  subtitleText: String,
  fraction: Float,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  gaugeSize: Dp = 212.dp,
  modifier: Modifier = Modifier,
) {
  val animatedFraction by
    animateFloatAsState(
      targetValue = fraction.coerceIn(0f, 1f),
      animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
      label = "speed_gauge_fraction",
    )
  val trackColor = CharcoalSurfaceVariant

  Box(modifier = modifier.size(gaugeSize), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
      val strokeWidth = 11.dp.toPx()
      val inset = strokeWidth / 2f
      val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
      val startAngle = 145f
      val maxSweep = 250f

      // Subtle background track
      drawArc(
        color = trackColor,
        startAngle = startAngle,
        sweepAngle = maxSweep,
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )

      // Active arc
      if (animatedFraction > 0.005f) {
        drawArc(
          color = accentColor,
          startAngle = startAngle,
          sweepAngle = maxSweep * animatedFraction,
          useCenter = false,
          topLeft = Offset(inset, inset),
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = subtitleText,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = valueText,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
      )
      Text(
        text = unitText,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = accentColor,
      )
    }
  }
}

fun speedBytesToGaugeFraction(bytesPerSec: Double): Float {
  if (bytesPerSec <= 0.0) return 0f
  // Log scale from 1 KB/s up to ~100 MB/s
  val minLog = ln(1024.0)
  val maxLog = ln(100.0 * 1024.0 * 1024.0)
  val current = ln(max(bytesPerSec, 1024.0))
  return ((current - minLog) / (maxLog - minLog)).toFloat().coerceIn(0.03f, 1f)
}

fun mbpsToGaugeFraction(mbps: Double): Float {
  if (mbps <= 0.0) return 0f
  // Log scale from 0.5 Mbps up to 1000 Mbps
  val minLog = ln(0.5)
  val maxLog = ln(1000.0)
  val current = ln(max(mbps, 0.5))
  return ((current - minLog) / (maxLog - minLog)).toFloat().coerceIn(0.04f, 1f)
}

@Composable
fun ActivitySparkline(
  samples: List<SpeedSample>,
  peakLabel: String,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LegendLabel(label = "Down", color = accentColor)
        LegendLabel(label = "Up", color = UploadSlate)
      }
      Text(
        text = peakLabel,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(modifier = Modifier.height(10.dp))
    Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
      val w = size.width
      val h = size.height

      // Baseline + mid reference rule
      drawLine(
        color = gridColor,
        start = Offset(0f, h - 1f),
        end = Offset(w, h - 1f),
        strokeWidth = 1.dp.toPx(),
      )
      drawLine(
        color = gridColor.copy(alpha = 0.28f),
        start = Offset(0f, h * 0.5f),
        end = Offset(w, h * 0.5f),
        strokeWidth = 1.dp.toPx(),
      )

      if (samples.size < 2) return@Canvas

      val maxRate =
        samples
          .maxOfOrNull { max(it.downloadBytesPerSec, it.uploadBytesPerSec) }
          ?.coerceAtLeast(1024.0) ?: 1024.0

      val slots = 60
      val stepX = w / (slots - 1).toFloat()
      val offsetSlots = (slots - samples.size).coerceAtLeast(0)

      val downPath = Path()
      val downFill = Path()
      val upPath = Path()

      samples.forEachIndexed { idx, sample ->
        val x = (offsetSlots + idx) * stepX
        val downY = h - ((sample.downloadBytesPerSec / maxRate).toFloat().coerceIn(0f, 1f) * (h - 6f)) - 3f
        val upY = h - ((sample.uploadBytesPerSec / maxRate).toFloat().coerceIn(0f, 1f) * (h - 6f)) - 3f

        if (idx == 0) {
          downPath.moveTo(x, downY)
          downFill.moveTo(x, h)
          downFill.lineTo(x, downY)
          upPath.moveTo(x, upY)
        } else {
          downPath.lineTo(x, downY)
          downFill.lineTo(x, downY)
          upPath.lineTo(x, upY)
        }
        if (idx == samples.lastIndex) {
          downFill.lineTo(x, h)
          downFill.close()
        }
      }

      drawPath(
        path = downFill,
        brush =
          Brush.verticalGradient(
            colors = listOf(accentColor.copy(alpha = 0.18f), accentColor.copy(alpha = 0.0f)),
            startY = 0f,
            endY = h,
          ),
      )
      drawPath(
        path = upPath,
        color = UploadSlate.copy(alpha = 0.75f),
        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
      )
      drawPath(
        path = downPath,
        color = accentColor,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
      )
    }
  }
}

@Composable
private fun LegendLabel(label: String, color: Color) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Canvas(modifier = Modifier.size(7.dp)) { drawCircle(color = color) }
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextMuted)
  }
}
