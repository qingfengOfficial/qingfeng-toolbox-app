package com.toolbox.allinone.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.toolbox.allinone.domain.StatisticsGateway
import com.toolbox.chart.ChartDataset
import com.toolbox.chart.ChartPeriod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

class StatisticsViewModel(private val repository: StatisticsGateway) : ViewModel() {
    private val _state = MutableStateFlow(StatisticsState())
    val state: StateFlow<StatisticsState> = _state.asStateFlow()
    private var loadJob: Job? = null

    fun load(period: ChartPeriod = _state.value.period) {
        // 快速切换周期时，旧请求晚返回会用旧周期覆盖新周期；取消旧任务并按周期二次校验。
        loadJob?.cancel()
        _state.value = _state.value.copy(period = period, loading = true, error = null)
        loadJob = viewModelScope.launch {
            runCatching { repository.load(period) }
                .onSuccess { snapshot ->
                    if (_state.value.period != period) return@onSuccess
                    _state.value = StatisticsState(
                        period = snapshot.period,
                        loading = false,
                        steps = snapshot.steps,
                        toolUsage = snapshot.toolUsage,
                        activity = snapshot.activity,
                        notes = snapshot.notes,
                        growth = snapshot.growth,
                        mood = snapshot.mood,
                        mediaPlayback = snapshot.mediaPlayback,
                        readerReading = snapshot.readerReading
                    )
                }
                .onFailure { error ->
                    if (_state.value.period != period) return@onFailure
                    _state.value = _state.value.copy(
                        loading = false,
                        error = error.message ?: "统计读取失败"
                    )
                }
        }
    }

    class Factory(private val repository: StatisticsGateway) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(StatisticsViewModel::class.java)) {
                return StatisticsViewModel(repository) as T
            }
            throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
        }
    }
}

data class StatisticsState(
    val period: ChartPeriod = ChartPeriod.MONTH,
    val loading: Boolean = true,
    val steps: ChartDataset? = null,
    val toolUsage: ChartDataset? = null,
    val activity: ChartDataset? = null,
    val notes: ChartDataset? = null,
    val growth: ChartDataset? = null,
    val mood: ChartDataset? = null,
    val mediaPlayback: ChartDataset? = null,
    val readerReading: ChartDataset? = null,
    val error: String? = null
)
