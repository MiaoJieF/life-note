package com.local.lifebook.feature.focus.domain

import com.local.lifebook.core.model.FocusMode

enum class FocusStatus { IDLE, RUNNING, PAUSED }

/** 白噪音全部由代码合成，不依赖任何音频素材，规避版权与联网问题。 */
enum class FocusNoise(val label: String) {
    SILENCE("静音"),
    WHITE("白噪声"),
    PINK("粉噪声"),
    BROWN("棕噪声"),
    ;

    companion object {
        fun fromName(name: String?): FocusNoise =
            entries.firstOrNull { it.name == name } ?: SILENCE
    }
}

fun FocusMode.label(): String = when (this) {
    FocusMode.FOCUS -> "专注"
    FocusMode.SHORT_BREAK -> "短休"
    FocusMode.LONG_BREAK -> "长休"
}

/** 计时快照。剩余时间由单调时钟推算，后台休眠后回到前台仍然准确。 */
data class FocusTimerState(
    val status: FocusStatus = FocusStatus.IDLE,
    val mode: FocusMode = FocusMode.FOCUS,
    val plannedSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val noise: FocusNoise = FocusNoise.SILENCE,
    val habitId: Long? = null,
    val habitName: String? = null,
    val incrementHabit: Boolean = false,
    val completedPomodoros: Int = 0,
    val startedAt: Long? = null,
) {
    val isActive: Boolean get() = status == FocusStatus.RUNNING || status == FocusStatus.PAUSED
    val isRunning: Boolean get() = status == FocusStatus.RUNNING
    val isFocus: Boolean get() = mode == FocusMode.FOCUS
    val progress: Float
        get() = if (plannedSeconds <= 0) {
            0f
        } else {
            ((plannedSeconds - remainingSeconds).toFloat() / plannedSeconds).coerceIn(0f, 1f)
        }
}

/** 纯计时计算，便于单元测试。 */
object FocusTimerMath {

    /**
     * 剩余秒数：按秒向上取整，使刚开始计时显示 25:00 而不是 24:59。
     * [runStartedElapsedMillis] 为 null 表示暂停或无运行段。
     */
    fun remainingSeconds(
        plannedSeconds: Int,
        accumulatedMillis: Long,
        runStartedElapsedMillis: Long?,
        nowElapsedMillis: Long,
    ): Int {
        val running = runStartedElapsedMillis
            ?.let { (nowElapsedMillis - it).coerceAtLeast(0L) }
            ?: 0L
        val remainingMillis = plannedSeconds * 1000L - accumulatedMillis - running
        if (remainingMillis <= 0L) return 0
        return ((remainingMillis + 999L) / 1000L).toInt()
    }

    fun formatTime(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        return "%02d:%02d".format(safe / 60, safe % 60)
    }
}
