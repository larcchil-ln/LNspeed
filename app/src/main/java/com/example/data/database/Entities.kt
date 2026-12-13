package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_usage")
data class DailyUsageEntity(
  @PrimaryKey val dateKey: String, // yyyy-MM-dd
  val rxBytes: Long,
  val txBytes: Long,
  val wifiRxBytes: Long,
  val wifiTxBytes: Long,
  val mobileRxBytes: Long,
  val mobileTxBytes: Long,
  val updatedAt: Long = System.currentTimeMillis(),
) {
  val totalBytes: Long
    get() = rxBytes + txBytes
}

@Entity(tableName = "speedtest_results")
data class SpeedtestResultEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val timestamp: Long,
  val networkType: String,
  val pingMs: Double,
  val jitterMs: Double,
  val downloadMbps: Double,
  val uploadMbps: Double,
  val dataUsedBytes: Long,
  val serverHost: String,
)
