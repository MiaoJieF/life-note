package com.local.lifebook.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 底部导航固定的 5 个一级页面。
 * 纪念日、待办、日程、日记等模块从首页宫格进入，不占用底部 Tab。
 */
enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(HomeRoute, "首页", Icons.Filled.Home, Icons.Outlined.Home),
    LEDGER(
        LedgerRoute,
        "记账",
        Icons.Filled.AccountBalanceWallet,
        Icons.Outlined.AccountBalanceWallet,
    ),
    HABIT(HabitRoute, "习惯", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt),
    FOCUS(FocusRoute, "专注", Icons.Filled.Timer, Icons.Outlined.Timer),
    READING(
        ReadingRoute,
        "读书",
        Icons.Filled.AutoStories,
        Icons.Outlined.AutoStories,
    ),
}
