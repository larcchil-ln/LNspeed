package com.example.ui.statistics

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LNSpeedApp
import com.example.data.database.DailyUsageEntity
import com.example.data.database.SpeedtestResultEntity
import com.example.data.repository.UsageSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StatsPeriod {
  DAILY,
  WEEKLY,
  MONTHLY,
}

data class StatisticsUiState(
  val period: StatsPeriod = StatsPeriod.WEEKLY,
  val entries: List<DailyUsageEntity> = emptyList(),
  val summary: UsageSummary = UsageSummary(),
  val speedtests: List<SpeedtestResultEntity> = emptyList(),
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StatisticsViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as LNSpeedApp

  private val selectedPeriod = MutableStateFlow(StatsPeriod.WEEKLY)

  private val usageEntriesFlow =
    selectedPeriod.flatMapLatest { period ->
      when (period) {
        StatsPeriod.DAILY -> app.usageRepository.observeUsageLastDays(1)
        StatsPeriod.WEEKLY -> app.usageRepository.observeUsageLastDays(7)
        StatsPeriod.MONTHLY -> app.usageRepository.observeCurrentMonthDailyList()
      }
    }

  val uiState: StateFlow<StatisticsUiState> =
    combine(selectedPeriod, usageEntriesFlow, app.speedtestHistoryRepository.allResults) {
        period,
        entries,
        tests ->
        StatisticsUiState(
          period = period,
          entries = entries,
          summary = app.usageRepository.aggregate(entries),
          speedtests = tests,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StatisticsUiState(),
      )

  fun setPeriod(period: StatsPeriod) {
    selectedPeriod.value = period
  }

  fun clearSpeedtestHistory() {
    viewModelScope.launch { app.speedtestHistoryRepository.clearHistory() }
  }
}
