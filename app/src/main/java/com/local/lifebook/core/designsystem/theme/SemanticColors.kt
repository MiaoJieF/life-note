package com.local.lifebook.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 全局语义色：金额方向与警示状态使用固定语义，不随主题色变化。
 * 记账口径按国内习惯统一为「收入红、支出绿」，首页、记账、全局统计共用同一套色值。
 */
@Immutable
data class SemanticColors(
    val expense: Color,
    val income: Color,
    val warning: Color,
    val overBudget: Color,
)

/**
 * 浅色模式：低饱和的墨绿与砖红，比交通灯红绿更克制，在奶白与浅蓝底上都保持 4.5:1 以上对比度。
 */
internal val LightSemanticColors = SemanticColors(
    expense = Color(0xFF2B7A55),
    income = Color(0xFFC0413B),
    warning = Color(0xFFB26A00),
    overBudget = Color(0xFFB3261E),
)

/** 深色模式：提高明度的薄荷绿与珊瑚红，避免深底上的暗色数字发闷。 */
internal val DarkSemanticColors = SemanticColors(
    expense = Color(0xFF8FD3AC),
    income = Color(0xFFFF9E94),
    warning = Color(0xFFFFB870),
    overBudget = Color(0xFFFFB4AB),
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }