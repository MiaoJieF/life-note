package com.local.lifebook.core.designsystem.feedback

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 按键反馈：静音时也能听见的点击音 + 不依赖系统触感开关的轻震。
 * 声音走 AudioManager 音效、震动走 Vibrator，避免 View 级开关/窗口焦点导致的失效。
 */
class PressFeedback(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager: AudioManager? = appContext.getSystemService(AudioManager::class.java)
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Vibrator::class.java)
    }

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticEnabled: Boolean = true

    fun tap() {
        if (hapticEnabled) vibrate()
        if (soundEnabled) audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK)
    }

    private fun vibrate() {
        val vibrator = vibrator ?: return
        if (!vibrator.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(10L, 140))
            }
        }
    }
}

val LocalPressFeedback = staticCompositionLocalOf<PressFeedback?> { null }

/**
 * 只在点击真正落在可点击元素上时才触发反馈。
 *
 * 原理：clickable / selectable / toggleable / combinedClickable 在识别到点击后会消费抬手事件，
 * 而空白区域不会消费。挂在页面或弹窗根节点上，仅当「短按 + 未滑动 + 抬手被消费」时震动/出声，
 * 因此点到空白、标题、卡片间隙都不会再响应。
 */
fun Modifier.tapFeedback(feedback: PressFeedback?): Modifier = if (feedback == null) {
    this
} else {
    pointerInput(feedback) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var isTap = true
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.changes.any { it.pressed && it.id != down.id }) isTap = false
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        isTap = false
                    }
                    if (!change.pressed) {
                        val withinTimeout = change.uptimeMillis - down.uptimeMillis <=
                            viewConfiguration.longPressTimeoutMillis
                        if (isTap && withinTimeout && change.isConsumed) feedback.tap()
                        break
                    }
                }
            }
        }
    }
}

/**
 * 弹窗、底部弹层、下拉菜单等独立窗口无法被页面根节点覆盖，
 * 把该 Modifier 传给它们的 modifier 参数即可让内部所有点击也具备反馈。
 */
@Composable
fun Modifier.tapFeedback(): Modifier = tapFeedback(LocalPressFeedback.current)

