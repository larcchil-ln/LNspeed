package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageDao {
  @Query("SELECT * FROM daily_usage WHERE dateKey >= :startDateKey ORDER BY dateKey ASC")
  fun observeUsageSince(startDateKey: String): Flow<List<DailyUsageEntity>>

  @Query("SELECT * FROM daily_usage WHERE dateKey = :dateKey LIMIT 1")
  fun observeByDateKey(dateKey: String): Flow<DailyUsageEntity?>

  @Query("SELECT * FROM daily_usage WHERE dateKey LIKE :monthPrefix || '%' ORDER BY dateKey ASC")
  fun observeByMonthPrefix(monthPrefix: String): Flow<List<DailyUsageEntity>>

  @Query("SELECT * FROM daily_usage WHERE dateKey = :dateKey LIMIT 1")
  suspend fun getByDateKey(dateKey: String): DailyUsageEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: DailyUsageEntity)

  @Query("DELETE FROM daily_usage")
  suspend fun clearAll()
}

@Dao
interface SpeedtestDao {
  @Query("SELECT * FROM speedtest_results ORDER BY timestamp DESC")
  fun observeAllResults(): Flow<List<SpeedtestResultEntity>>

  @Query("SELECT * FROM speedtest_results ORDER BY timestamp DESC LIMIT :limit")
  fun observeRecentResults(limit: Int): Flow<List<SpeedtestResultEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(result: SpeedtestResultEntity): Long

  @Query("DELETE FROM speedtest_results WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM speedtest_results")
  suspend fun clearAll()
}
