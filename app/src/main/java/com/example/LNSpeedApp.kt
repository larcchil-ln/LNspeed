package com.example

import android.app.Application
import com.example.data.database.AppDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.SpeedtestHistoryRepository
import com.example.data.repository.UsageRepository
import com.example.network.NetworkInfoProvider
import com.example.network.SpeedtestEngine
import com.example.network.TrafficMonitor

class LNSpeedApp : Application() {

  val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

  val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }

  val usageRepository: UsageRepository by lazy { UsageRepository(database.usageDao()) }

  val speedtestHistoryRepository: SpeedtestHistoryRepository by lazy {
    SpeedtestHistoryRepository(database.speedtestDao())
  }

  val networkInfoProvider: NetworkInfoProvider by lazy { NetworkInfoProvider(this) }

  val trafficMonitor: TrafficMonitor by lazy { TrafficMonitor() }

  val speedtestEngine: SpeedtestEngine by lazy {
    SpeedtestEngine(
      networkInfoProvider = networkInfoProvider,
      historyRepository = speedtestHistoryRepository,
    )
  }
}
