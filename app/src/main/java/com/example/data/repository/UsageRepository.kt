package com.example.data.repository

import com.example.data.database.DailyUsageEntity
import com.example.data.database.SpeedtestDao
import com.example.data.database.SpeedtestResultEntity
import com.example.data.database.UsageDao
import com.example.utils.SpeedFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class UsageSummary(
  val totalRxBytes: Long = 0L,
  val totalTxBytes: Long = 0L,
  val wifiBytes: Long = 0L,
  val mobileBytes: Long = 0L,
) {
  val totalBytes: Long
    get() = totalRxBytes + totalTxBytes
}

class UsageRepository(private val usageDao: UsageDao) {

  fun observeTodayUsage(): Flow<DailyUsageEntity> {
    val today = SpeedFormatter.todayDateKey()
    return usageDao.observeByDateKey(today).map {
      it ?: DailyUsageEntity(today, 0L, 0L, 0L, 0L, 0L, 0L)
    }
  }

  fun observeCurrentMonthSummary(): Flow<UsageSummary> {
    val prefix = SpeedFormatter.monthPrefix()
    return usageDao.observeByMonthPrefix(prefix).map { list -> aggregate(list) }
  }

  fun observeUsageLastDays(days: Int): Flow<List<DailyUsageEntity>> {
    val startKey = SpeedFormatter.dateKeyDaysAgo(days - 1)
    return usageDao.observeUsageSince(startKey)
  }

  fun observeCurrentMonthDailyList(): Flow<List<DailyUsageEntity>> {
    val prefix = SpeedFormatter.monthPrefix()
    return usageDao.observeByMonthPrefix(prefix)
  }

  suspend fun recordTrafficDelta(
    deltaRxBytes: Long,
    deltaTxBytes: Long,
    isWifi: Boolean,
    isMobile: Boolean,
  ) {
    if (deltaRxBytes <= 0L && deltaTxBytes <= 0L) return
    val safeRx = deltaRxBytes.coerceAtLeast(0L)
    val safeTx = deltaTxBytes.coerceAtLeast(0L)
    val today = SpeedFormatter.todayDateKey()
    val existing = usageDao.getByDateKey(today)
    val updated =
      if (existing == null) {
        DailyUsageEntity(
          dateKey = today,
          rxBytes = safeRx,
          txBytes = safeTx,
          wifiRxBytes = if (isWifi) safeRx else 0L,
          wifiTxBytes = if (isWifi) safeTx else 0L,
          mobileRxBytes = if (isMobile) safeRx else 0L,
          mobileTxBytes = if (isMobile) safeTx else 0L,
          updatedAt = System.currentTimeMillis(),
        )
      } else {
        existing.copy(
          rxBytes = existing.rxBytes + safeRx,
          txBytes = existing.txBytes + safeTx,
          wifiRxBytes = existing.wifiRxBytes + if (isWifi) safeRx else 0L,
          wifiTxBytes = existing.wifiTxBytes + if (isWifi) safeTx else 0L,
          mobileRxBytes = existing.mobileRxBytes + if (isMobile) safeRx else 0L,
          mobileTxBytes = existing.mobileTxBytes + if (isMobile) safeTx else 0L,
          updatedAt = System.currentTimeMillis(),
        )
      }
    usageDao.upsert(updated)
  }

  fun aggregate(items: List<DailyUsageEntity>): UsageSummary {
    var rx = 0L
    var tx = 0L
    var wifi = 0L
    var mobile = 0L
    for (item in items) {
      rx += item.rxBytes
      tx += item.txBytes
      wifi += item.wifiRxBytes + item.wifiTxBytes
      mobile += item.mobileRxBytes + item.mobileTxBytes
    }
    return UsageSummary(totalRxBytes = rx, totalTxBytes = tx, wifiBytes = wifi, mobileBytes = mobile)
  }
}

class SpeedtestHistoryRepository(private val speedtestDao: SpeedtestDao) {
  val allResults: Flow<List<SpeedtestResultEntity>> = speedtestDao.observeAllResults()

  fun recentResults(limit: Int = 10): Flow<List<SpeedtestResultEntity>> =
    speedtestDao.observeRecentResults(limit)

  suspend fun saveResult(result: SpeedtestResultEntity): Long = speedtestDao.insert(result)

  suspend fun deleteResult(id: Long) = speedtestDao.deleteById(id)

  suspend fun clearHistory() = speedtestDao.clearAll()
}
