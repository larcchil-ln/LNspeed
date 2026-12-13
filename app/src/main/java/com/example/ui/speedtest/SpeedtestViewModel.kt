package com.example.ui.speedtest

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LNSpeedApp
import com.example.data.database.SpeedtestResultEntity
import com.example.network.SpeedtestState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SpeedtestUiState(
  val testState: SpeedtestState = SpeedtestState(),
  val recentHistory: List<SpeedtestResultEntity> = emptyList(),
)

class SpeedtestViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as LNSpeedApp

  val uiState: StateFlow<SpeedtestUiState> =
    combine(app.speedtestEngine.state, app.speedtestHistoryRepository.recentResults(5)) {
        testState,
        history ->
        SpeedtestUiState(testState = testState, recentHistory = history)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SpeedtestUiState(),
      )

  fun startTest() {
    app.speedtestEngine.startTest()
  }

  fun cancelTest() {
    app.speedtestEngine.cancelTest()
  }
}
