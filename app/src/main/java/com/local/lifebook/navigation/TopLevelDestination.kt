package com.local.lifebook.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.local.lifebook.core.settings.LaunchTab

/**
 * 把设置里的启动页映射为 NavHost 的起始路由：
 * 启动页就是栈底页面，按返回键直接退出应用，不会出现「今日 → 记账」的假返回栈。
 */
fun LaunchTab.toStartRoute(): Any = when (this) {
    LaunchTab.TODAY -> HomeRoute
    LaunchTab.LEDGER -> LedgerRoute
    LaunchTab.HABIT -> HabitRoute
    LaunchTab.READING -> ReadingRoute
    LaunchTab.ME -> MeRoute
}

/**
 * 底部导航固定的 5 个一级页面：今日 / 记账 / 习惯 / 摘录 / 我的。
 * 专注、纪念日、待办、日程、日记等工具收进「我的」或今日页，不占用底部 Tab。
 */
enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(HomeRoute, "今日", Icons.Filled.WbSunny, Icons.Outlined.WbSunny),
    LEDGER(
        LedgerRoute,
        "记账",
        Icons.Filled.AccountBalanceWallet,
        Icons.Outlined.AccountBalanceWallet,
    ),
    HABIT(HabitRoute, "习惯", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt),
    READING(
        ReadingRoute,
        "摘录",
        Icons.Filled.Bookmark,
        Icons.Outlined.Bookmark,
    ),
    ME(MeRoute, "我的", Icons.Filled.Person, Icons.Outlined.Person),
}