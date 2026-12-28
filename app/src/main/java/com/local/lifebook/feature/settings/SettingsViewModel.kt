package com.local.lifebook.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.reminder.NextReminder
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.reminder.ReminderSelfCheckManager
import com.local.lifebook.core.reminder.ReminderSelfCheckState
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.DarkModePreference
import com.local.lifebook.core.settings.LaunchTab
import com.local.lifebook.core.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 设置页状态与写入入口，所有修改立即写入 DataStore 并即时生效。 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
    private val selfCheckManager: ReminderSelfCheckManager,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    val selfCheck: StateFlow<ReminderSelfCheckState> = selfCheckManager.state

    private val refreshTick = MutableStateFlow(0)

    /** 最近一条待触发的提醒；切回设置页或提醒数据变化后刷新 */
    val nextReminder: StateFlow<NextReminder?> = refreshTick
        .flatMapLatest {
            flow {
                emit(runCatching { reminderCoordinator.nextReminder() }.getOrNull())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    /** 页面回到前台时调用：检查自检是否超时，并刷新下一条提醒 */
    fun refreshReminderStatus() {
        selfCheckManager.evaluate()
        refreshTick.update { it + 1 }
    }

    /** 自检进行中由页面每秒调用，超过等待窗口后自动判定未送达 */
    fun evaluateSelfCheck() {
        selfCheckManager.evaluate()
    }

    fun setThemePreset(preset: Int) {
        viewModelScope.launch { repository.setThemePreset(preset) }
    }

    fun setDarkMode(mode: DarkModePreference) {
        viewModelScope.launch { repository.setDarkMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColor(enabled) }
    }

    fun setLaunchTab(tab: LaunchTab) {
        viewModelScope.launch { repository.setLaunchTab(tab) }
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
            if (!enabled) selfCheckManager.cancel()
            runCatching {
                if (enabled) reminderCoordinator.rescheduleAll() else reminderCoordinator.cancelAll()
            }
            refreshTick.update { it + 1 }
        }
    }

    /** 系统通知权限恢复后，按最新数据重新安排提醒 */
    fun rescheduleReminders() {
        viewModelScope.launch {
            runCatching { reminderCoordinator.rescheduleAll() }
            refreshTick.update { it + 1 }
        }
    }

    fun startSelfCheck() {
        selfCheckManager.start()
    }

    fun cancelSelfCheck() {
        selfCheckManager.cancel()
    }

    fun acknowledgeSelfCheck() {
        selfCheckManager.acknowledgeResult()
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
