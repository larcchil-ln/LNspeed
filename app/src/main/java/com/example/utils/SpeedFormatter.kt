package com.example.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class SpeedUnitPreference(val label: String) {
  AUTO("Auto (B/s, KB/s, MB/s)"),
  KB_PER_SEC("KB/s"),
  MB_PER_SEC("MB/s"),
}

enum class IndicatorColorOption(val label: String, val colorInt: Int) {
  EMERALD("Emerald Green", 0xFF10B981.toInt()),
  CRISP_WHITE("Crisp White", 0xFFF3F5F7.toInt()),
  CYAN("Cyan", 0xFF06B6D4.toInt()),
  AMBER("Amber", 0xFFF59E0B.toInt()),
}

data class FormattedSpeed(val value: String, val unit: String) {
  val fullText: String
    get() = "$value $unit"
}

object SpeedFormatter {

  fun formatSpeed(
    bytesPerSecond: Double,
    preference: SpeedUnitPreference = SpeedUnitPreference.AUTO,
  ): FormattedSpeed {
    val safeRate = max(0.0, bytesPerSecond)
    return when (preference) {
      SpeedUnitPreference.KB_PER_SEC -> {
        val kb = safeRate / 1024.0
        val valueStr =
          when {
            kb < 0.05 -> "0"
            kb < 10.0 -> String.format(Locale.US, "%.1f", kb)
            else -> String.format(Locale.US, "%.0f", kb)
          }
        FormattedSpeed(valueStr, "KB/s")
      }
      SpeedUnitPreference.MB_PER_SEC -> {
        val mb = safeRate / (1024.0 * 1024.0)
        val valueStr =
          when {
            mb < 0.005 -> "0.00"
            mb < 10.0 -> String.format(Locale.US, "%.2f", mb)
            mb < 100.0 -> String.format(Locale.US, "%.1f", mb)
            else -> String.format(Locale.US, "%.0f", mb)
          }
        FormattedSpeed(valueStr, "MB/s")
      }
      SpeedUnitPreference.AUTO -> {
        when {
          safeRate < 1024.0 -> {
            FormattedSpeed(String.format(Locale.US, "%.0f", safeRate), "B/s")
          }
          safeRate < 1024.0 * 1024.0 -> {
            val kb = safeRate / 1024.0
            val valueStr =
              if (kb < 10.0) String.format(Locale.US, "%.1f", kb)
              else String.format(Locale.US, "%.0f", kb)
            FormattedSpeed(valueStr, "KB/s")
          }
          else -> {
            val mb = safeRate / (1024.0 * 1024.0)
            val valueStr =
              when {
                mb < 10.0 -> String.format(Locale.US, "%.2f", mb)
                mb < 100.0 -> String.format(Locale.US, "%.1f", mb)
                else -> String.format(Locale.US, "%.0f", mb)
              }
            FormattedSpeed(valueStr, "MB/s")
          }
        }
      }
    }
  }

  fun formatBytes(bytes: Long): String {
    val safe = max(0L, bytes)
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
      safe < 1024L -> "$safe B"
      safe < mb -> String.format(Locale.US, "%.1f KB", safe / kb)
      safe < gb -> String.format(Locale.US, "%.1f MB", safe / mb)
      else -> String.format(Locale.US, "%.2f GB", safe / gb)
    }
  }

  fun formatMbps(mbps: Double): String {
    val safe = max(0.0, mbps)
    return when {
      safe < 10.0 -> String.format(Locale.US, "%.2f", safe)
      safe < 100.0 -> String.format(Locale.US, "%.1f", safe)
      else -> String.format(Locale.US, "%.0f", safe)
    }
  }

  fun todayDateKey(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
  }

  fun monthPrefix(): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    return sdf.format(Date())
  }

  fun dateKeyDaysAgo(daysAgo: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(cal.time)
  }

  fun formatShortDateLabel(dateKey: String): String {
    return try {
      val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val out = SimpleDateFormat("d MMM", Locale.getDefault())
      val parsed = parser.parse(dateKey)
      if (parsed != null) out.format(parsed) else dateKey
    } catch (_: Exception) {
      dateKey
    }
  }

  fun formatTimestamp(timestampMs: Long): String {
    val sdf = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
    return sdf.format(Date(timestampMs))
  }
}
