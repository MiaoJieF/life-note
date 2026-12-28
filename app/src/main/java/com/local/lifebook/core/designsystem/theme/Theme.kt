package com.local.lifebook.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.DarkModePreference
import kotlin.math.pow

/**
 * 可选主题色。每个预设给出浅色与深色模式下的三组强调色种子，
 * 容器色、表面色与描边全部由种子色推导，保证整套界面跟随主题变化。
 */
enum class ThemePreset(
    val label: String,
    val lightPrimary: Color,
    val lightSecondary: Color,
    val lightTertiary: Color,
    val darkPrimary: Color,
    val darkSecondary: Color,
    val darkTertiary: Color,
    val lightBackground: Color,
    val darkBackground: Color,
) {
    // 默认主题：墨白。新预设只能追加到末尾；旧的青绿/靛蓝/暖橙/玫红/墨紫/经典蓝白已移除。
    INK_WHITE(
        label = "墨白",
        lightPrimary = Color(0xFF2B3032),
        lightSecondary = Color(0xFF6C7473),
        lightTertiary = Color(0xFFAB825B),
        darkPrimary = Color(0xFFD5DBDD),
        darkSecondary = Color(0xFFA9B4B4),
        darkTertiary = Color(0xFFDCB894),
        lightBackground = Color(0xFFF7F5F0),
        darkBackground = Color(0xFF0F1112),
    ),
    SEA_SALT(
        label = "海盐蓝",
        lightPrimary = Color(0xFF3D5C75),
        lightSecondary = Color(0xFF587984),
        lightTertiary = Color(0xFFB4896A),
        darkPrimary = Color(0xFFA9C6DC),
        darkSecondary = Color(0xFFA6C3CC),
        darkTertiary = Color(0xFFE3BC9D),
        lightBackground = Color(0xFFF4F7F9),
        darkBackground = Color(0xFF0D1318),
    ),
    PINE_MIST(
        label = "松烟绿",
        lightPrimary = Color(0xFF315248),
        lightSecondary = Color(0xFF5F756B),
        lightTertiary = Color(0xFFB28A62),
        darkPrimary = Color(0xFFA6C8B8),
        darkSecondary = Color(0xFFAEC3B7),
        darkTertiary = Color(0xFFDEB993),
        lightBackground = Color(0xFFF3F6F4),
        darkBackground = Color(0xFF0C1310),
    ),
    CLAY_SAND(
        label = "陶砂",
        lightPrimary = Color(0xFF9C5F4A),
        lightSecondary = Color(0xFF776B60),
        lightTertiary = Color(0xFF6E7962),
        darkPrimary = Color(0xFFE6B49E),
        darkSecondary = Color(0xFFD0BEB0),
        darkTertiary = Color(0xFFB5C0A4),
        lightBackground = Color(0xFFFAF6F1),
        darkBackground = Color(0xFF15100D),
    ),
    OAT_MILK(
        label = "奶白",
        lightPrimary = Color(0xFF6F5645),
        lightSecondary = Color(0xFF8E6852),
        lightTertiary = Color(0xFF6F775E),
        darkPrimary = Color(0xFFE8CBB2),
        darkSecondary = Color(0xFFD6B09B),
        darkTertiary = Color(0xFFBEC5A8),
        lightBackground = Color(0xFFFBF8F3),
        darkBackground = Color(0xFF151210),
    ),
    ORANGE_SODA(
        label = "蜜橘汽水",
        lightPrimary = Color(0xFFC7521B),
        lightSecondary = Color(0xFF0E7B8A),
        lightTertiary = Color(0xFFE9B33F),
        darkPrimary = Color(0xFFFFB58C),
        darkSecondary = Color(0xFF72D3CE),
        darkTertiary = Color(0xFFF5D27A),
        lightBackground = Color(0xFFFFF8F1),
        darkBackground = Color(0xFF1A0F0A),
    ),
    LIME_SODA(
        label = "青柠苏打",
        lightPrimary = Color(0xFF1F8554),
        lightSecondary = Color(0xFF0E7B8A),
        lightTertiary = Color(0xFFF0B43C),
        darkPrimary = Color(0xFF9BE3B4),
        darkSecondary = Color(0xFF7AD8E3),
        darkTertiary = Color(0xFFFFD475),
        lightBackground = Color(0xFFF5FBF6),
        darkBackground = Color(0xFF0C1711),
    ),
}

/** 越界序号回退到默认主题，避免设置文件异常时崩溃或落到错误配色。 */
fun themePresetOf(index: Int): ThemePreset =
    ThemePreset.entries.getOrElse(index) { ThemePreset.INK_WHITE }

private val Ink = Color(0xFF232729)
private val InkMuted = Color(0xFF6C7371)
private val OutlineLight = Color(0xFF8C938E)
private val Paper = Color(0xFFE2E6E3)
private val PaperMuted = Color(0xFFC0C9C4)
private val OutlineDark = Color(0xFF8A948F)

private fun relativeLuminance(color: Color): Float {
    fun channel(value: Float): Float =
        if (value <= 0.03928f) value / 12.92f else ((value + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * channel(color.red) +
        0.7152f * channel(color.green) +
        0.0722f * channel(color.blue)
}

private fun contrastRatio(a: Color, b: Color): Float {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    val lighter = maxOf(la, lb)
    val darker = minOf(la, lb)
    return (lighter + 0.05f) / (darker + 0.05f)
}

/** 按 4.5:1 对比度在白字与墨色字之间自动选择前景色，亮色点缀色上不再出现看不清的白字。 */
private fun onColorFor(background: Color): Color =
    if (contrastRatio(background, Color.White) >= 4.5f) Color.White else Ink

private fun lightScheme(preset: ThemePreset) = run {
    val primary = preset.lightPrimary
    val secondary = preset.lightSecondary
    val tertiary = preset.lightTertiary
    val background = preset.lightBackground
    lightColorScheme(
        primary = primary,
        onPrimary = onColorFor(primary),
        primaryContainer = lerp(Color.White, primary, 0.22f),
        onPrimaryContainer = lerp(Ink, primary, 0.32f),
        inversePrimary = lerp(Color.White, primary, 0.72f),
        secondary = secondary,
        onSecondary = onColorFor(secondary),
        secondaryContainer = lerp(Color.White, secondary, 0.30f),
        onSecondaryContainer = lerp(Ink, secondary, 0.30f),
        tertiary = tertiary,
        onTertiary = onColorFor(tertiary),
        tertiaryContainer = lerp(Color.White, tertiary, 0.26f),
        onTertiaryContainer = lerp(Ink, tertiary, 0.30f),
        background = background,
        onBackground = Ink,
        surface = lerp(Color.White, primary, 0.012f),
        onSurface = Ink,
        surfaceVariant = lerp(Color.White, primary, 0.13f),
        onSurfaceVariant = InkMuted,
        surfaceTint = primary,
        inverseSurface = Ink,
        inverseOnSurface = background,
        outline = OutlineLight,
        outlineVariant = lerp(Color.White, primary, 0.18f),
        scrim = Color.Black,
        surfaceBright = Color.White,
        surfaceDim = lerp(Color.White, primary, 0.16f),
        surfaceContainerLowest = Color.White,
        // 4.0：卡片、菜单与底部弹层统一使用不透明表面色，只有底部导航保留毛玻璃。
        surfaceContainerLow = lerp(Color.White, primary, 0.028f),
        surfaceContainer = lerp(Color.White, primary, 0.048f),
        surfaceContainerHigh = lerp(Color.White, primary, 0.072f),
        surfaceContainerHighest = lerp(Color.White, primary, 0.098f),
    )
}

private fun darkScheme(preset: ThemePreset) = run {
    val primary = preset.darkPrimary
    val secondary = preset.darkSecondary
    val tertiary = preset.darkTertiary
    val background = preset.darkBackground
    darkColorScheme(
        primary = primary,
        onPrimary = lerp(Color.Black, primary, 0.25f),
        primaryContainer = lerp(background, primary, 0.34f),
        onPrimaryContainer = lerp(Color.White, primary, 0.86f),
        inversePrimary = lerp(Color.Black, primary, 0.55f),
        secondary = secondary,
        onSecondary = lerp(Color.Black, secondary, 0.25f),
        secondaryContainer = lerp(background, secondary, 0.32f),
        onSecondaryContainer = lerp(Color.White, secondary, 0.86f),
        tertiary = tertiary,
        onTertiary = lerp(Color.Black, tertiary, 0.25f),
        tertiaryContainer = lerp(background, tertiary, 0.30f),
        onTertiaryContainer = lerp(Color.White, tertiary, 0.86f),
        background = background,
        onBackground = Paper,
        surface = lerp(background, primary, 0.03f),
        onSurface = Paper,
        surfaceVariant = lerp(background, primary, 0.18f),
        onSurfaceVariant = PaperMuted,
        surfaceTint = primary,
        inverseSurface = Paper,
        inverseOnSurface = background,
        outline = OutlineDark,
        outlineVariant = lerp(background, primary, 0.28f),
        scrim = Color.Black,
        surfaceBright = lerp(background, Color.White, 0.12f),
        surfaceDim = background,
        surfaceContainerLowest = background,
        surfaceContainerLow = lerp(background, primary, 0.06f),
        surfaceContainer = lerp(background, primary, 0.09f),
        surfaceContainerHigh = lerp(background, primary, 0.12f),
        surfaceContainerHighest = lerp(background, primary, 0.15f),
    )
}

/** 由基础配色推导玻璃参数，深浅模式各自一套，动态取色时也跟随主色变化。 */
private fun glassTokensFor(scheme: ColorScheme, dark: Boolean): GlassTokens =
    if (dark) {
        val base = scheme.background
        GlassTokens(
            base = base,
            container = lerp(base, Color.White, 0.07f),
            border = Color.White.copy(alpha = 0.10f),
            navContainer = lerp(base, Color.White, 0.09f).copy(alpha = 0.82f),
            navBorder = Color.White.copy(alpha = 0.14f),
            sheetContainer = lerp(base, Color.White, 0.10f),
            glowPrimary = 0.24f,
            glowTertiary = 0.18f,
            blurRadius = 24.dp,
        )
    } else {
        GlassTokens(
            base = scheme.background,
            container = Color.White,
            border = Color(0xFF232729).copy(alpha = 0.085f),
            navContainer = Color.White.copy(alpha = 0.90f),
            navBorder = Color.White.copy(alpha = 0.75f),
            sheetContainer = Color.White,
            glowPrimary = 0.12f,
            glowTertiary = 0.10f,
            blurRadius = 24.dp,
        )
    }

/**
 * 全局主题：由设置页的 DataStore 驱动主题色、深浅模式与动态取色。
 * 动态取色仅在 Android 12+ 且用户开启时生效，否则使用预设主题色。
 */
@Composable
fun LifeBookTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit,
) {
    val darkTheme = when (settings.darkMode) {
        DarkModePreference.SYSTEM -> isSystemInDarkTheme()
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }
    val context = LocalContext.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val preset = themePresetOf(settings.themePreset)
    // 只有影响配色的设置变化时才重建 ColorScheme；否则每次设置变更都会生成新对象，
    // 让 MaterialTheme 误判为换肤并触发全树重组。
    val baseScheme = remember(
        settings.themePreset,
        settings.darkMode,
        settings.dynamicColor,
        supportsDynamic,
        darkTheme,
        context,
    ) {
        when {
            settings.dynamicColor && supportsDynamic ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

            darkTheme -> darkScheme(preset)

            else -> lightScheme(preset)
        }
    }
    val glassTokens = remember(baseScheme, darkTheme) { glassTokensFor(baseScheme, darkTheme) }
    val lifeTokens = remember(baseScheme, darkTheme) { lifeBookTokensFor(baseScheme, darkTheme) }
    // 各页 Scaffold 默认用 background 铺满整屏；这里把 alpha 归零，改由 AppBackground 画渐变。
    // 颜色值本身保持一致，Scaffold 的 contentColorFor(background) 仍能正确解析出 onBackground。
    val colorScheme = remember(baseScheme) {
        baseScheme.copy(background = baseScheme.background.copy(alpha = 0f))
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LifeBookTypography,
    ) {
        CompositionLocalProvider(
            LocalGlassTokens provides glassTokens,
            LocalLifeBookTokens provides lifeTokens,
            LocalSemanticColors provides if (darkTheme) DarkSemanticColors else LightSemanticColors,
            content = content,
        )
    }
}
