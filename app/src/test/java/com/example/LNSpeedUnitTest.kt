package com.example

import com.example.data.database.DailyUsageEntity
import com.example.data.database.UsageDao
import com.example.data.repository.UsageRepository
import com.example.network.TrafficMonitor
import com.example.network.TrafficStatsReader
import com.example.utils.SpeedFormatter
import com.example.utils.SpeedUnitPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LNSpeedUnitTest {

  @Test
  fun `speed formatter handles auto KB MB and zero cleanly`() {
    assertEquals("0 B/s", SpeedFormatter.formatSpeed(0.0, SpeedUnitPreference.AUTO).fullText)
    assertEquals("512 B/s", SpeedFormatter.formatSpeed(512.0, SpeedUnitPreference.AUTO).fullText)
    assertEquals(
      "480 KB/s",
      SpeedFormatter.formatSpeed(480.0 * 1024.0, SpeedUnitPreference.AUTO).fullText,
    )
    assertEquals(
      "1.42 MB/s",
      SpeedFormatter.formatSpeed(1.42 * 1024.0 * 1024.0, SpeedUnitPreference.AUTO).fullText,
    )
    assertEquals("0 B/s", SpeedFormatter.formatSpeed(-500.0, SpeedUnitPreference.AUTO).fullText)
    assertEquals(
      "0.50 MB/s",
      SpeedFormatter.formatSpeed(512.0 * 1024.0, SpeedUnitPreference.MB_PER_SEC).fullText,
    )
    assertEquals(
      "1024 KB/s",
      SpeedFormatter.formatSpeed(1024.0 * 1024.0, SpeedUnitPreference.KB_PER_SEC).fullText,
    )
  }

  @Test
  fun `traffic monitor combines download and upload and clamps negative deltas`() {
    var rx = 1_000_000L
    var tx = 200_000L
    var timeMs = 1_000L

    val fakeReader =
      object : TrafficStatsReader {
        override fun totalRxBytes(): Long = rx

        override fun totalTxBytes(): Long = tx

        override fun elapsedRealtimeMs(): Long = timeMs
      }

    val monitor = TrafficMonitor(reader = fakeReader)
    assertEquals(0L to 0L, monitor.sample())

    timeMs = 2_000L
    rx += 1_258_291L // ~1.20 MiB
    tx += 230_686L // ~0.22 MiB
    val delta = monitor.sample()
    assertEquals(1_258_291L to 230_686L, delta)

    val state = monitor.state.value
    assertTrue(state.totalBytesPerSec > 1_400_000.0)
    assertEquals(
      "1.42 MB/s",
      SpeedFormatter.formatSpeed(state.totalBytesPerSec, SpeedUnitPreference.AUTO).fullText,
    )

    // Interface reset -> negative delta must clamp to 0
    timeMs = 3_000L
    rx = 500L
    tx = 100L
    assertEquals(0L to 0L, monitor.sample())
    assertEquals(0.0, monitor.state.value.totalBytesPerSec, 0.001)
  }

  @Test
  fun `usage repository records wifi and mobile deltas separately`() = runTest {
    val store = MutableStateFlow<Map<String, DailyUsageEntity>>(emptyMap())
    val fakeDao =
      object : UsageDao {
        override fun observeUsageSince(startDateKey: String): Flow<List<DailyUsageEntity>> =
          store.map { m -> m.values.filter { it.dateKey >= startDateKey }.sortedBy { it.dateKey } }

        override fun observeByDateKey(dateKey: String): Flow<DailyUsageEntity?> =
          store.map { it[dateKey] }

        override fun observeByMonthPrefix(monthPrefix: String): Flow<List<DailyUsageEntity>> =
          store.map { m -> m.values.filter { it.dateKey.startsWith(monthPrefix) } }

        override suspend fun getByDateKey(dateKey: String): DailyUsageEntity? = store.value[dateKey]

        override suspend fun upsert(entity: DailyUsageEntity) {
          store.value = store.value + (entity.dateKey to entity)
        }

        override suspend fun clearAll() {
          store.value = emptyMap()
        }
      }

    val repo = UsageRepository(fakeDao)
    repo.recordTrafficDelta(1000L, 500L, isWifi = true, isMobile = false)
    repo.recordTrafficDelta(2000L, 300L, isWifi = false, isMobile = true)

    val today = repo.observeTodayUsage().first()
    assertEquals(3000L, today.rxBytes)
    assertEquals(800L, today.txBytes)
    assertEquals(1000L, today.wifiRxBytes)
    assertEquals(500L, today.wifiTxBytes)
    assertEquals(2000L, today.mobileRxBytes)
    assertEquals(300L, today.mobileTxBytes)
  }
}
