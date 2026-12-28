package com.local.lifebook.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** LifeBook 4.0 圆角规范：主卡 28dp，普通卡片 22dp，内嵌块 16dp，胶囊用大圆角。 */
object LifeBookRadius {
    val Hero: Dp = 28.dp
    val Card: Dp = 22.dp
    val Inner: Dp = 16.dp
    val Pill: Dp = 100.dp
}

/** 页面间距规范，统一今日页与我的页的节奏。 */
object LifeBookSpacing {
    val Screen: Dp = 16.dp
    val CardPadding: Dp = 18.dp
    val SectionGap: Dp = 20.dp
    val ItemGap: Dp = 12.dp
    val ItemGapCompact: Dp = 8.dp
}

/**
 * 4.0 新增的语义令牌：
 * - heroSurface：今日进度主卡的墨色块（随主题主色微调，保证与主题协调）；
 * - onHeroSurface / heroMuted / heroTrack：墨色块内的文字、次要文字与进度底轨；
 * - heroAccent：墨色块内的环形进度强调色。
 */
@Immutable
data class LifeBookTokens(
    val heroSurface: Color,
    val onHeroSurface: Color,
    val heroMuted: Color,
    val heroTrack: Color,
    val heroAccent: Color,
)

private val DefaultLifeBookTokens = LifeBookTokens(
    heroSurface = Color(0xFF1C2021),
    onHeroSurface = Color(0xFFF7F5F0),
    heroMuted = Color(0xA6F7F5F0),
    heroTrack = Color(0x29F7F5F0),
    heroAccent = Color(0xFFBFA183),
)

val LocalLifeBookTokens = staticCompositionLocalOf { DefaultLifeBookTokens }

internal fun lifeBookTokensFor(scheme: ColorScheme, dark: Boolean): LifeBookTokens =
    if (dark) {
        LifeBookTokens(
            heroSurface = lerp(scheme.surfaceContainerHighest, scheme.primary, 0.16f),
            onHeroSurface = scheme.onSurface,
            heroMuted = scheme.onSurfaceVariant,
            heroTrack = scheme.onSurface.copy(alpha = 0.16f),
            heroAccent = scheme.tertiary,
        )
    } else {
        LifeBookTokens(
            // 向墨色收拢主色，浅色主题下仍得到一块沉稳的深色主卡
            heroSurface = lerp(scheme.primary, Color(0xFF121516), 0.72f),
            onHeroSurface = Color(0xFFF7F5F0),
            heroMuted = Color(0xFFF7F5F0).copy(alpha = 0.66f),
            heroTrack = Color(0xFFF7F5F0).copy(alpha = 0.16f),
            heroAccent = lerp(scheme.tertiary, Color(0xFFD9BFA4), 0.35f),
        )
    }