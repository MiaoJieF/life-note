package com.local.lifebook.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.DarkModePreference
import com.local.lifebook.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 设置页状态与写入入口，所有修改立即写入 DataStore 并即时生效。 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    fun setThemePreset(preset: Int) {
        viewModelScope.launch { repository.setThemePreset(preset) }
    }

    fun setDarkMode(mode: DarkModePreference) {
        viewModelScope.launch { repository.setDarkMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColor(enabled) }
    }

    fun setButtonSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setButtonSoundEnabled(enabled) }
    }

    fun setButtonHapticEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setButtonHapticEnabled(enabled) }
    }

    /** 通知开关同时控制本地闹钟：关闭即撤销，开启即按最新数据重排 */
    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationsEnabled(enabled)
            runCatching {
                if (enabled) reminderCoordinator.rescheduleAll() else reminderCoordinator.cancelAll()
            }
        }
    }

    fun setDefaultRemindMinutes(minutes: Int) {
        viewModelScope.launch { repository.setDefaultRemindMinutes(minutes) }
    }

    fun setMakeupWindowDays(days: Int) {
        viewModelScope.launch { repository.setMakeupWindowDays(days) }
    }

    fun setFocusDurationMinutes(minutes: Int) {
        viewModelScope.launch { repository.setFocusDurationMinutes(minutes) }
    }

    fun setShortBreakMinutes(minutes: Int) {
        viewModelScope.launch { repository.setShortBreakMinutes(minutes) }
    }

    fun setLongBreakMinutes(minutes: Int) {
        viewModelScope.launch { repository.setLongBreakMinutes(minutes) }
    }

    fun setPomodorosBeforeLongBreak(count: Int) {
        viewModelScope.launch { repository.setPomodorosBeforeLongBreak(count) }
    }

    fun setAutoStartBreak(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoStartBreak(enabled) }
    }

    fun setFocusKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { repository.setFocusKeepScreenOn(enabled) }
    }

    fun setFocusVibrate(enabled: Boolean) {
        viewModelScope.launch { repository.setFocusVibrate(enabled) }
    }

    fun setFocusNoise(value: String) {
        viewModelScope.launch { repository.setFocusNoise(value) }
    }
}
