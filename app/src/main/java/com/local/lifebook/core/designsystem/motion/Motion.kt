package com.local.lifebook.core.designsystem.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 全局动效参数：时长偏短、幅度偏小，只做点击与切换反馈，不做装饰性循环动画。
 */
object MotionTokens {
    const val FastMillis = 150
    const val BaseMillis = 220

    /** 可点击卡片的按下缩放，0.97 足够被感知又不会显得跳动。 */
    const val PressScale = 0.97f

    /** 底部导航选中图标的放大倍数。 */
    const val NavIconScale = 1.08f

    val PressSpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 700f,
    )
}

/**
 * 按下轻微收缩、松手回弹。只给可点击容器使用，静态卡片不要加，避免整页都在动。
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) MotionTokens.PressScale else 1f,
        animationSpec = MotionTokens.PressSpring,
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
