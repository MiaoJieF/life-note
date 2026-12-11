package com.local.lifebook.feature.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** 计时数学：启动、运行 10 分钟、暂停与到点归零。 */
class FocusTimerMathTest {

    @Test
    fun start_showsFullPlannedTime() {
        assertEquals(
            1500,
            FocusTimerMath.remainingSeconds(
                plannedSeconds = 1500,
                accumulatedMillis = 0L,
                runStartedElapsedMillis = 100_000L,
                nowElapsedMillis = 100_000L,
            ),
        )
    }

    @Test
    fun runningTenMinutes_remainsFifteen() {
        assertEquals(
            900,
            FocusTimerMath.remainingSeconds(
                plannedSeconds = 1500,
                accumulatedMillis = 0L,
                runStartedElapsedMillis = 1_000L,
                nowElapsedMillis = 1_000L + 10 * 60 * 1000L,
            ),
        )
    }

    @Test
    fun paused_usesAccumulatedOnly() {
        assertEquals(
            900,
            FocusTimerMath.remainingSeconds(
                plannedSeconds = 1500,
                accumulatedMillis = 10 * 60 * 1000L,
                runStartedElapsedMillis = null,
                nowElapsedMillis = 999_999L,
            ),
        )
    }

    @Test
    fun beyondEnd_returnsZero() {
        assertEquals(
            0,
            FocusTimerMath.remainingSeconds(
                plannedSeconds = 1500,
                accumulatedMillis = 0L,
                runStartedElapsedMillis = 0L,
                nowElapsedMillis = 2_000_000L,
            ),
        )
    }

    @Test
    fun formatTime_padsMinutesAndSeconds() {
        assertEquals("25:00", FocusTimerMath.formatTime(1500))
        assertEquals("01:05", FocusTimerMath.formatTime(65))
        assertEquals("00:00", FocusTimerMath.formatTime(-3))
    }
}
