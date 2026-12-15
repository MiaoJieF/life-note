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
    TEAL(
        label = "青绿",
        lightPrimary = Color(0xFF2E6F63),
        lightSecondary = Color(0xFFB4602D),
        lightTertiary = Color(0xFF4A635C),
        darkPrimary = Color(0xFF96D4C6),
        darkSecondary = Color(0xFFFFB68D),
        darkTertiary = Color(0xFFB1CCC3),
        lightBackground = Color(0xFFF6FBF8),
        darkBackground = Color(0xFF0F1513),
    ),
    INDIGO(
        label = "靛蓝",
        lightPrimary = Color(0xFF3F5F9E),
        lightSecondary = Color(0xFF7A5BA6),
        lightTertiary = Color(0xFF3F7C8C),
        darkPrimary = Color(0xFFB3C5FF),
        darkSecondary = Color(0xFFD6BCFF),
        darkTertiary = Color(0xFF8FD3E8),
        lightBackground = Color(0xFFF7F9FF),
        darkBackground = Color(0xFF10131A),
    ),
    ORANGE(
        label = "暖橙",
        lightPrimary = Color(0xFF9A5426),
        lightSecondary = Color(0xFFA34A5E),
        lightTertiary = Color(0xFF6B7A3A),
        darkPrimary = Color(0xFFFFB68D),
        darkSecondary = Color(0xFFFFB1C1),
        darkTertiary = Color(0xFFC8D98A),
        lightBackground = Color(0xFFFFF9F4),
        darkBackground = Color(0xFF17110D),
    ),
    ROSE(
        label = "玫红",
        lightPrimary = Color(0xFF9C3F5F),
        lightSecondary = Color(0xFF8A5A2F),
        lightTertiary = Color(0xFF6B5B9A),
        darkPrimary = Color(0xFFFFB1C5),
        darkSecondary = Color(0xFFFFCC9E),
        darkTertiary = Color(0xFFCFC2FF),
        lightBackground = Color(0xFFFFF7FA),
        darkBackground = Color(0xFF181014),
    ),
    VIOLET(
        label = "墨紫",
        lightPrimary = Color(0xFF67548E),
        lightSecondary = Color(0xFF8A5A80),
        lightTertiary = Color(0xFF3F6B8A),
        darkPrimary = Color(0xFFCFBDFF),
        darkSecondary = Color(0xFFF0B8E5),
        darkTertiary = Color(0xFF9DC8E8),
        lightBackground = Color(0xFFFAF8FF),
        darkBackground = Color(0xFF141118),
    ),
    // 默认主题：经典蓝白。新预设只能追加到末尾，避免已保存的序号指向别的主题。
    BLUE_WHITE(
        label = "经典蓝白",
        lightPrimary = Color(0xFF1F5FA8),
        lightSecondary = Color(0xFF3E6E9E),
        lightTertiary = Color(0xFF5C6B80),
        darkPrimary = Color(0xFFA9C8FF),
        darkSecondary = Color(0xFF93B8D9),
        darkTertiary = Color(0xFFAFC0D6),
        lightBackground = Color(0xFFF7FAFE),
        darkBackground = Color(0xFF0D1117),
    ),
    CREAM(
        label = "奶白",
        lightPrimary = Color(0xFF8A6A4B),
        lightSecondary = Color(0xFFA8737A),
        lightTertiary = Color(0xFF7C7A5A),
        darkPrimary = Color(0xFFE7CDA9),
        darkSecondary = Color(0xFFEBB8BE),
        darkTertiary = Color(0xFFCFC8A2),
        lightBackground = Color(0xFFFFFBF4),
        darkBackground = Color(0xFF16120E),
    ),
}

fun themePresetOf(index: Int): ThemePreset =
    ThemePreset.entries[index.coerceIn(0, ThemePreset.entries.lastIndex)]

private val Ink = Color(0xFF1A1C1B)
private val InkMuted = Color(0xFF5C635F)
private val OutlineLight = Color(0xFF8A938E)
private val Paper = Color(0xFFE2E6E3)
private val PaperMuted = Color(0xFFC0C9C4)
private val OutlineDark = Color(0xFF8A948F)

private fun lightScheme(preset: ThemePreset) = run {
    val primary = preset.lightPrimary
    val secondary = preset.lightSecondary
    val tertiary = preset.lightTertiary
    val background = preset.lightBackground
    lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = lerp(Color.White, primary, 0.22f),
        onPrimaryContainer = lerp(Ink, primary, 0.32f),
        inversePrimary = lerp(Color.White, primary, 0.72f),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = lerp(Color.White, secondary, 0.30f),
        onSecondaryContainer = lerp(Ink, secondary, 0.30f),
        tertiary = tertiary,
        onTertiary = Color.White,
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
        // Low/High 带透明度：卡片、底部弹层与对话框统一呈现玻璃质感，
        // 背景渐变从容器下透出；surfaceContainer 保持不透明，保证菜单可读性。
        surfaceContainerLow = lerp(Color.White, primary, 0.028f).copy(alpha = 0.62f),
        surfaceContainer = lerp(Color.White, primary, 0.048f),
        surfaceContainerHigh = lerp(Color.White, primary, 0.072f).copy(alpha = 0.80f),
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
        surfaceContainerLow = lerp(background, primary, 0.06f).copy(alpha = 0.60f),
        surfaceContainer = lerp(background, primary, 0.09f),
        surfaceContainerHigh = lerp(background, primary, 0.12f).copy(alpha = 0.82f),
        surfaceContainerHighest = lerp(background, primary, 0.15f),
    )
}

/** 由基础配色推导玻璃参数，深浅模式各自一套，动态取色时也跟随主色变化。 */
private fun glassTokensFor(scheme: ColorScheme, dark: Boolean): GlassTokens =
    if (dark) {
        val base = scheme.background
        GlassTokens(
            base = base,
            container = lerp(base, Color.White, 0.07f).copy(alpha = 0.55f),
            border = Color.White.copy(alpha = 0.12f),
            navContainer = lerp(base, Color.White, 0.09f).copy(alpha = 0.78f),
            navBorder = Color.White.copy(alpha = 0.14f),
            sheetContainer = lerp(base, Color.White, 0.10f).copy(alpha = 0.88f),
            glowPrimary = 0.24f,
            glowTertiary = 0.18f,
            blurRadius = 24.dp,
        )
    } else {
        GlassTokens(
            base = scheme.background,
            container = Color.White.copy(alpha = 0.55f),
            border = Color.White.copy(alpha = 0.65f),
            navContainer = Color.White.copy(alpha = 0.78f),
            navBorder = Color.White.copy(alpha = 0.65f),
            sheetContainer = Color.White.copy(alpha = 0.82f),
            glowPrimary = 0.16f,
            glowTertiary = 0.14f,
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
            content = content,
        )
    }
}
