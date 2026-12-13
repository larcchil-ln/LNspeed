package com.example.network

import android.net.TrafficStats
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface TrafficStatsReader {
  fun totalRxBytes(): Long

  fun totalTxBytes(): Long

  fun elapsedRealtimeMs(): Long
}

class AndroidTrafficStatsReader : TrafficStatsReader {
  override fun totalRxBytes(): Long = TrafficStats.getTotalRxBytes()

  override fun totalTxBytes(): Long = TrafficStats.getTotalTxBytes()

  override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
}

data class SpeedSample(
  val timestampMs: Long,
  val downloadBytesPerSec: Double,
  val uploadBytesPerSec: Double,
) {
  val totalBytesPerSec: Double
    get() = downloadBytesPerSec + uploadBytesPerSec
}

data class LiveTrafficState(
  val downloadBytesPerSec: Double = 0.0,
  val uploadBytesPerSec: Double = 0.0,
  val totalBytesPerSec: Double = 0.0,
  val history: List<SpeedSample> = emptyList(),
  val isMonitoringActive: Boolean = false,
  val isTrafficStatsSupported: Boolean = true,
)

class TrafficMonitor(
  private val reader: TrafficStatsReader = AndroidTrafficStatsReader(),
  private val maxHistorySize: Int = 60,
) {
  private val _state = MutableStateFlow(LiveTrafficState())
  val state: StateFlow<LiveTrafficState> = _state.asStateFlow()

  private var lastRxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
  private var lastTxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
  private var lastTimestampMs: Long = 0L

  @Synchronized
  fun resetBaseline() {
    val rx = reader.totalRxBytes()
    val tx = reader.totalTxBytes()
    lastRxBytes = rx
    lastTxBytes = tx
    lastTimestampMs = reader.elapsedRealtimeMs()
  }

  @Synchronized
  fun setMonitoringActive(active: Boolean) {
    if (!active) {
      _state.value =
        _state.value.copy(
          downloadBytesPerSec = 0.0,
          uploadBytesPerSec = 0.0,
          totalBytesPerSec = 0.0,
          isMonitoringActive = false,
        )
      lastTimestampMs = 0L
    } else {
      resetBaseline()
      _state.value = _state.value.copy(isMonitoringActive = true)
    }
  }

  /**
   * Samples TrafficStats and returns the delta (deltaRxBytes, deltaTxBytes) for local usage
   * recording. Guarantees non-negative speeds and handles unsupported counters or network
   * interface resets safely.
   */
  @Synchronized
  fun sample(): Pair<Long, Long> {
    val nowMs = reader.elapsedRealtimeMs()
    val currentRx = reader.totalRxBytes()
    val currentTx = reader.totalTxBytes()

    val supported =
      currentRx != TrafficStats.UNSUPPORTED.toLong() &&
        currentTx != TrafficStats.UNSUPPORTED.toLong()

    if (!supported) {
      _state.value =
        _state.value.copy(
          downloadBytesPerSec = 0.0,
          uploadBytesPerSec = 0.0,
          totalBytesPerSec = 0.0,
          isTrafficStatsSupported = false,
        )
      return 0L to 0L
    }

    if (
      lastTimestampMs <= 0L ||
        lastRxBytes == TrafficStats.UNSUPPORTED.toLong() ||
        lastTxBytes == TrafficStats.UNSUPPORTED.toLong()
    ) {
      lastRxBytes = currentRx
      lastTxBytes = currentTx
      lastTimestampMs = nowMs
      _state.value = _state.value.copy(isMonitoringActive = true, isTrafficStatsSupported = true)
      return 0L to 0L
    }

    val elapsedMs = nowMs - lastTimestampMs
    if (elapsedMs <= 0L) {
      return 0L to 0L
    }

    // Handle interface counter reset (negative delta) gracefully by clamping to 0
    val rawDeltaRx = currentRx - lastRxBytes
    val rawDeltaTx = currentTx - lastTxBytes
    val deltaRx = if (rawDeltaRx >= 0L) rawDeltaRx else 0L
    val deltaTx = if (rawDeltaTx >= 0L) rawDeltaTx else 0L

    lastRxBytes = currentRx
    lastTxBytes = currentTx
    lastTimestampMs = nowMs

    val rxRate = (deltaRx.toDouble() * 1000.0) / elapsedMs.toDouble()
    val txRate = (deltaTx.toDouble() * 1000.0) / elapsedMs.toDouble()
    val totalRate = rxRate + txRate

    val newSample =
      SpeedSample(
        timestampMs = System.currentTimeMillis(),
        downloadBytesPerSec = rxRate,
        uploadBytesPerSec = txRate,
      )
    val updatedHistory = (_state.value.history + newSample).takeLast(maxHistorySize)

    _state.value =
      LiveTrafficState(
        downloadBytesPerSec = rxRate,
        uploadBytesPerSec = txRate,
        totalBytesPerSec = totalRate,
        history = updatedHistory,
        isMonitoringActive = true,
        isTrafficStatsSupported = true,
      )

    return deltaRx to deltaTx
  }
}
