package com.local.lifebook.feature.ledger

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.local.lifebook.feature.ledger.accounts.LedgerAccountsScreen
import com.local.lifebook.feature.ledger.budget.LedgerBudgetScreen
import com.local.lifebook.feature.ledger.categories.LedgerCategoriesScreen
import com.local.lifebook.feature.ledger.home.LedgerHomeScreen
import com.local.lifebook.feature.ledger.recurring.LedgerRecurringScreen
import com.local.lifebook.feature.ledger.stats.LedgerStatsScreen

/**
 * 记账模块入口：顶部二级 Tab + 内部 NavHost。
 * 使用二级 Tab 而不是第二层底部栏，避免与全局底部导航叠加。
 */
@Composable
fun LedgerScreen(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val tabs = listOf(
        "流水" to LedgerHomeRoute,
        "统计" to LedgerStatsRoute,
        "预算" to LedgerBudgetRoute,
        "账户" to LedgerAccountsRoute,
        "分类" to LedgerCategoriesRoute,
    )
    val selectedIndex = tabs.indexOfFirst { tab ->
        destination?.hasRoute(tab.second::class) == true
    }.coerceAtLeast(0)
    val showTabs = destination?.hasRoute(LedgerRecurringRoute::class) != true

    Column(modifier = modifier.fillMaxSize()) {
        if (showTabs) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tabs.forEachIndexed { index, tab ->
                    FilterChip(
                        selected = index == selectedIndex,
                        onClick = { navController.navigateToTab(tab.second) },
                        label = { Text(text = tab.first) },
                    )
                }
            }
        }

        NavHost(
            navController = navController,
            startDestination = LedgerHomeRoute,
            modifier = Modifier.weight(1f),
            // 二级 Tab 切换同样使用短转场，避免默认 700ms 淡入淡出造成的迟滞感。
            enterTransition = { fadeIn(animationSpec = tween(200)) },
            exitTransition = { fadeOut(animationSpec = tween(150)) },
            popEnterTransition = { fadeIn(animationSpec = tween(200)) },
            popExitTransition = { fadeOut(animationSpec = tween(150)) },
        ) {
            composable<LedgerHomeRoute> {
                LedgerHomeScreen(
                    onOpenRecurring = { navController.navigate(LedgerRecurringRoute) },
                )
            }
            composable<LedgerStatsRoute> { LedgerStatsScreen() }
            composable<LedgerBudgetRoute> { LedgerBudgetScreen() }
            composable<LedgerAccountsRoute> { LedgerAccountsScreen() }
            composable<LedgerCategoriesRoute> { LedgerCategoriesScreen() }
            composable<LedgerRecurringRoute> {
                LedgerRecurringScreen(onBack = { navController.navigateUp() })
            }
        }
    }
}

/** 二级 Tab 跳转：回到起始页并保存各自状态，来回切换不丢滚动位置。 */
private fun NavHostController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
