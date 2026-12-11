package com.local.lifebook.feature.focus.timer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.focus.audio.NoisePlayer
import com.local.lifebook.feature.focus.data.FocusRepository
import com.local.lifebook.feature.focus.domain.FocusNoise
import com.local.lifebook.feature.focus.domain.FocusStatus
import com.local.lifebook.feature.focus.domain.FocusTimerMath
import com.local.lifebook.feature.focus.domain.FocusTimerState
import com.local.lifebook.feature.focus.notification.FocusNotifications
import com.local.lifebook.feature.focus.service.FocusTimerService
import com.local.lifebook.feature.habit.data.HabitRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 番茄钟状态机。剩余时间基于 [SystemClock.elapsedRealtime] 推算，
 * 即使界面与服务被短暂挂起，回到前台后仍能得到准确剩余时间。
 */
@Singleton
class FocusTimerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusRepository: FocusRepository,
    private val habitRepository: HabitRepository,
    private val settingsRepository: SettingsRepository,
    private val noisePlayer: NoisePlayer,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    @Volatile
    private var settings: AppSettings = AppSettings()

    private var accumulatedMillis: Long = 0L
    private var runStartedElapsed: Long? = null
    private var activeSession: ActiveSession? = null

    init {
        scope.launch {
            runCatching { focusRepository.finalizeUnfinished(System.currentTimeMillis()) }
        }
        scope.launch {
            val initial = settingsRepository.settings.first()
            settings = initial
            if (_state.value.status == FocusStatus.IDLE) {
                val planned = plannedSecondsFor(_state.value.mode, initial)
                _state.value = _state.value.copy(
                    plannedSeconds = planned,
                    remainingSeconds = planned,
                    noise = FocusNoise.fromName(initial.focusNoise),
                )
            }
        }
        scope.launch {
            settingsRepository.settings.collect { settings = it }
        }
    }

    // ---------- 配置（仅空闲时允许） ----------

    fun selectMode(mode: FocusMode) {
        if (_state.value.status != FocusStatus.IDLE) return
        val planned = plannedSecondsFor(mode, settings)
        _state.value = _state.value.copy(
            mode = mode,
            plannedSeconds = planned,
            remainingSeconds = planned,
        )
    }

    fun selectFocusMinutes(minutes: Int) {
        val current = _state.value
        if (current.status != FocusStatus.IDLE || current.mode != FocusMode.FOCUS) return
        val planned = minutes.coerceIn(5, 120) * 60
        _state.value = current.copy(plannedSeconds = planned, remainingSeconds = planned)
    }

    fun selectNoise(noise: FocusNoise) {
        _state.value = _state.value.copy(noise = noise)
        if (_state.value.status == FocusStatus.RUNNING) {
            noisePlayer.play(noise)
        } else {
            noisePlayer.stop()
        }
    }

    fun selectHabit(habitId: Long?, habitName: String?, incrementHabit: Boolean) {
        _state.value = _state.value.copy(
            habitId = habitId,
            habitName = habitName,
            incrementHabit = incrementHabit && habitId != null,
        )
    }

    fun setIncrementHabit(enabled: Boolean) {
        _state.value = _state.value.copy(incrementHabit = enabled && _state.value.habitId != null)
    }

    /** 设置页保存后调用，让空闲状态的时长跟随新的默认值 */
    fun refreshIdleDuration() {
        val current = _state.value
        if (current.status != FocusStatus.IDLE) return
        val planned = plannedSecondsFor(current.mode, settings)
        _state.value = current.copy(plannedSeconds = planned, remainingSeconds = planned)
    }

    /** 使用刚写入的设置立即刷新空闲时长，避免等待 DataStore 回流 */
    fun applySettings(newSettings: AppSettings) {
        settings = newSettings
        val current = _state.value
        if (current.status == FocusStatus.IDLE) {
            val planned = plannedSecondsFor(current.mode, newSettings)
            _state.value = current.copy(plannedSeconds = planned, remainingSeconds = planned)
        }
    }

    // ---------- 计时控制 ----------

    fun start() {
        val current = _state.value
        if (current.status != FocusStatus.IDLE || current.plannedSeconds <= 0) return
        accumulatedMillis = 0L
        runStartedElapsed = SystemClock.elapsedRealtime()
        _state.value = current.copy(
            status = FocusStatus.RUNNING,
            remainingSeconds = current.plannedSeconds,
            startedAt = System.currentTimeMillis(),
        )
        beginSession(current.mode, current.plannedSeconds)
        if (current.noise != FocusNoise.SILENCE) noisePlayer.play(current.noise)
        startService()
    }

    fun pause() {
        val current = _state.value
        if (current.status != FocusStatus.RUNNING) return
        val now = SystemClock.elapsedRealtime()
        accumulatedMillis += (now - (runStartedElapsed ?: now)).coerceAtLeast(0L)
        runStartedElapsed = null
        val remaining = FocusTimerMath.remainingSeconds(
            plannedSeconds = current.plannedSeconds,
            accumulatedMillis = accumulatedMillis,
            runStartedElapsedMillis = null,
            nowElapsedMillis = now,
        )
        _state.value = current.copy(status = FocusStatus.PAUSED, remainingSeconds = remaining)
        noisePlayer.pause()
    }

    fun resume() {
        val current = _state.value
        if (current.status != FocusStatus.PAUSED) return
        runStartedElapsed = SystemClock.elapsedRealtime()
        _state.value = current.copy(status = FocusStatus.RUNNING)
        if (current.noise != FocusNoise.SILENCE) noisePlayer.play(current.noise)
        startService()
    }

    fun abandon() {
        val current = _state.value
        if (!current.isActive) return
        val actualSeconds = (elapsedMillis() / 1000L).toInt().coerceAtLeast(0)
        finishSession(completed = false, actualSeconds = actualSeconds)
        resetToIdle(current.mode, plannedSecondsFor(current.mode, settings))
        noisePlayer.stop()
        stopService()
    }

    /** 由前台服务每秒调用；到点自动完成。 */
    fun tick() {
        val current = _state.value
        if (current.status != FocusStatus.RUNNING) return
        val remaining = FocusTimerMath.remainingSeconds(
            plannedSeconds = current.plannedSeconds,
            accumulatedMillis = accumulatedMillis,
            runStartedElapsedMillis = runStartedElapsed,
            nowElapsedMillis = SystemClock.elapsedRealtime(),
        )
        if (remaining <= 0) {
            complete()
        } else if (remaining != current.remainingSeconds) {
            _state.value = current.copy(remainingSeconds = remaining)
        }
    }

    fun ensureServiceRunning() {
        if (_state.value.isActive) startService()
    }

    fun onServiceDestroyed() {
        noisePlayer.stop()
    }

    private fun complete() {
        val current = _state.value
        if (current.status != FocusStatus.RUNNING) return

        finishSession(completed = true, actualSeconds = current.plannedSeconds)
        val isFocus = current.mode == FocusMode.FOCUS
        val nextCycle = if (isFocus) current.completedPomodoros + 1 else current.completedPomodoros
        if (isFocus && current.incrementHabit) {
            incrementHabit(current.habitId)
        }
        notifyCompletion(current.mode)

        val nextMode = if (isFocus) {
            val threshold = settings.pomodorosBeforeLongBreak.coerceAtLeast(2)
            if (nextCycle % threshold == 0) FocusMode.LONG_BREAK else FocusMode.SHORT_BREAK
        } else {
            FocusMode.FOCUS
        }
        val nextPlanned = plannedSecondsFor(nextMode, settings)

        if (isFocus && settings.autoStartBreak) {
            accumulatedMillis = 0L
            runStartedElapsed = SystemClock.elapsedRealtime()
            _state.value = current.copy(
                status = FocusStatus.RUNNING,
                mode = nextMode,
                plannedSeconds = nextPlanned,
                remainingSeconds = nextPlanned,
                completedPomodoros = nextCycle,
                startedAt = System.currentTimeMillis(),
            )
            beginSession(nextMode, nextPlanned)
            if (current.noise != FocusNoise.SILENCE) noisePlayer.play(current.noise)
            startService()
        } else {
            resetToIdle(nextMode, nextPlanned, cycle = nextCycle)
            noisePlayer.stop()
            stopService()
        }
    }

    private fun resetToIdle(
        mode: FocusMode,
        plannedSeconds: Int,
        cycle: Int = _state.value.completedPomodoros,
    ) {
        accumulatedMillis = 0L
        runStartedElapsed = null
        _state.value = _state.value.copy(
            status = FocusStatus.IDLE,
            mode = mode,
            plannedSeconds = plannedSeconds,
            remainingSeconds = plannedSeconds,
            completedPomodoros = cycle,
            startedAt = null,
        )
    }

    private fun plannedSecondsFor(mode: FocusMode, settings: AppSettings): Int =
        when (mode) {
            FocusMode.FOCUS -> settings.focusDurationMinutes.coerceIn(5, 120)
            FocusMode.SHORT_BREAK -> settings.shortBreakMinutes.coerceIn(1, 30)
            FocusMode.LONG_BREAK -> settings.longBreakMinutes.coerceIn(5, 60)
        } * 60

    private fun elapsedMillis(): Long {
        val running = runStartedElapsed
            ?.let { (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L) }
            ?: 0L
        return accumulatedMillis + running
    }

    private fun beginSession(mode: FocusMode, plannedSeconds: Int) {
        val current = _state.value
        val entity = FocusSessionEntity(
            startedAt = System.currentTimeMillis(),
            plannedMinutes = (plannedSeconds / 60).coerceAtLeast(1),
            mode = mode,
            habitId = if (mode == FocusMode.FOCUS) current.habitId else null,
            soundId = current.noise.name.takeIf { current.noise != FocusNoise.SILENCE },
        )
        activeSession = ActiveSession(
            entity = entity,
            deferred = scope.async { focusRepository.startSession(entity) },
        )
    }

    private fun finishSession(completed: Boolean, actualSeconds: Int) {
        val session = activeSession ?: return
        activeSession = null
        scope.launch {
            val id = runCatching { session.deferred.await() }.getOrNull() ?: return@launch
            runCatching {
                focusRepository.finishSession(
                    session.entity.copy(
                        id = id,
                        endedAt = System.currentTimeMillis(),
                        actualSeconds = actualSeconds.coerceAtLeast(0),
                        completed = completed,
                    ),
                )
            }
        }
    }

    private fun incrementHabit(habitId: Long?) {
        if (habitId == null) return
        scope.launch {
            runCatching {
                val habit = habitRepository.habitSnapshot(habitId) ?: return@launch
                if (habit.archived) return@launch
                val today = LocalDate.now().toEpochDay()
                val existing = habitRepository.record(habitId, today)
                habitRepository.checkIn(
                    habitId = habitId,
                    date = today,
                    count = (existing?.count ?: 0) + 1,
                    isMakeup = existing?.isMakeup ?: false,
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun notifyCompletion(completedMode: FocusMode) {
        runCatching {
            FocusNotifications.ensureChannels(context)
            NotificationManagerCompat.from(context).notify(
                FocusNotifications.FINISHED_ID,
                FocusNotifications.buildFinished(context, completedMode),
            )
        }
        if (settings.focusVibrate) {
            runCatching {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Vibrator::class.java)
                }
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0L, 300L, 200L, 300L), -1),
                )
            }
        }
    }

    private fun startService() {
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusTimerService::class.java),
            )
        }
    }

    private fun stopService() {
        runCatching { context.stopService(Intent(context, FocusTimerService::class.java)) }
    }

    private data class ActiveSession(
        val entity: FocusSessionEntity,
        val deferred: Deferred<Long>,
    )
}
