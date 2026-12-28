package com.local.lifebook.core.designsystem.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.designsystem.motion.pressScale

/**
 * 玻璃/表面视觉参数。
 * 4.0 起卡片与弹层全部使用不透明表面色，只有底部导航通过 Haze 做真实背景模糊（低版本降级为半透明）。
 */
@Immutable
data class GlassTokens(
    /** 不透明底色，仅用于绘制应用渐变背景。 */
    val base: Color,
    /** 卡片容器色（不透明）。 */
    val container: Color,
    val border: Color,
    /** 底部导航的模糊叠加色，同时作为低版本降级色。 */
    val navContainer: Color,
    val navBorder: Color,
    /** 底部弹层/对话框容器色（不透明）。 */
    val sheetContainer: Color,
    val glowPrimary: Float,
    val glowTertiary: Float,
    val blurRadius: Dp,
)

private val DefaultGlassTokens = GlassTokens(
    base = Color(0xFFF7F5F0),
    container = Color.White,
    border = Color(0xFF232729).copy(alpha = 0.085f),
    navContainer = Color.White.copy(alpha = 0.90f),
    navBorder = Color.White.copy(alpha = 0.75f),
    sheetContainer = Color.White,
    glowPrimary = 0.12f,
    glowTertiary = 0.10f,
    blurRadius = 24.dp,
)

val LocalGlassTokens = staticCompositionLocalOf { DefaultGlassTokens }

/**
 * 应用背景：主题底色 + 两团主题色径向光晕。
 * 使用 drawWithCache 固定渐变计算，滚动时不会重复创建 Brush。
 */
@Composable
fun AppBackground(modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val radius = size.maxDimension * 0.92f
                val primaryGlow = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = tokens.glowPrimary), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.04f),
                    radius = radius,
                )
                val tertiaryGlow = Brush.radialGradient(
                    colors = listOf(tertiary.copy(alpha = tokens.glowTertiary), Color.Transparent),
                    center = Offset(size.width * 0.94f, size.height * 0.72f),
                    radius = radius * 0.9f,
                )
                onDrawBehind {
                    drawRect(color = tokens.base)
                    drawRect(brush = primaryGlow)
                    drawRect(brush = tertiaryGlow)
                }
            },
    )
}

/**
 * 统一卡片：不透明表面色、1dp 细描边、圆角裁剪；
 * 传入 onClick 时自动获得按下缩放与波纹反馈。
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalGlassTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    // 静态卡片不加缩放层，避免列表里堆叠大量无意义的 graphicsLayer
    val pressModifier = if (onClick != null) {
        Modifier.pressScale(interactionSource)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .then(pressModifier)
            .clip(shape)
            .background(tokens.container)
            .border(BorderStroke(1.dp, tokens.border), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = indication,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(contentPadding),
        content = content,
    )
}
