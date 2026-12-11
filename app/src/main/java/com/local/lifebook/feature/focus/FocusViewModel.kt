package com.local.lifebook.feature.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.focus.data.FocusRepository
import com.local.lifebook.feature.focus.domain.FocusNoise
import com.local.lifebook.feature.focus.domain.FocusStats
import com.local.lifebook.feature.focus.domain.FocusStatsCalculator
import com.local.lifebook.feature.focus.domain.FocusStatus
import com.local.lifebook.feature.focus.domain.FocusTimerState
import com.local.lifebook.feature.focus.timer.FocusTimerController
import com.local.lifebook.feature.habit.data.HabitRepository
import com.local.lifebook.core.model.FocusMode
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val controller: FocusTimerController,
    focusRepository: FocusRepository,
    habitRepository: HabitRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val timer: StateFlow<FocusTimerState> = controller.state

    val habits: StateFlow<List<HabitEntity>> = habitRepository.activeHabits.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    val stats: StateFlow<FocusStats> = focusRepository.allSessions()
        .map { sessions -> FocusStatsCalculator.calculate(sessions, LocalDate.now()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FocusStats(),
        )

    init {
        // 进程被杀后若仍有运行中的计时，重新拉起前台服务，剩余时间会按单调时钟自动校正
        controller.ensureServiceRunning()
    }

    fun toggleTimer() {
        when (controller.state.value.status) {
            FocusStatus.RUNNING -> controller.pause()
            FocusStatus.PAUSED -> controller.resume()
            FocusStatus.IDLE -> controller.start()
        }
    }

    fun abandon() = controller.abandon()

    fun selectMode(mode: FocusMode) = controller.selectMode(mode)

    fun selectMinutes(minutes: Int) = controller.selectFocusMinutes(minutes)

    fun selectNoise(noise: FocusNoise) = controller.selectNoise(noise)

    fun selectHabit(habit: HabitEntity?) {
        controller.selectHabit(
            habitId = habit?.id,
            habitName = habit?.name,
            incrementHabit = habit != null,
        )
    }

    fun setIncrementHabit(enabled: Boolean) = controller.setIncrementHabit(enabled)

    fun saveSettings(
        focusMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        pomodorosBeforeLongBreak: Int,
        autoStartBreak: Boolean,
        keepScreenOn: Boolean,
        vibrate: Boolean,
    ) {
        viewModelScope.launch {
            settingsRepository.setFocusDurationMinutes(focusMinutes)
            settingsRepository.setShortBreakMinutes(shortBreakMinutes)
            settingsRepository.setLongBreakMinutes(longBreakMinutes)
            settingsRepository.setPomodorosBeforeLongBreak(pomodorosBeforeLongBreak)
            settingsRepository.setAutoStartBreak(autoStartBreak)
            settingsRepository.setFocusKeepScreenOn(keepScreenOn)
            settingsRepository.setFocusVibrate(vibrate)
            controller.applySettings(settingsRepository.settings.first())
        }
    }
}
