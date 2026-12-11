package com.local.lifebook.core.designsystem.feedback

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf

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
