package com.local.lifebook.feature.ledger

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.local.lifebook.core.designsystem.component.SegmentedTabs
import com.local.lifebook.feature.ledger.accounts.LedgerAccountsScreen
import com.local.lifebook.feature.ledger.budget.LedgerBudgetScreen
import com.local.lifebook.feature.ledger.categories.LedgerCategoriesScreen
import com.local.lifebook.feature.ledger.home.LedgerHomeScreen
import com.local.lifebook.feature.ledger.recurring.LedgerRecurringScreen
import com.local.lifebook.feature.ledger.search.LedgerSearchScreen
import com.local.lifebook.feature.ledger.stats.LedgerStatsScreen

/**
 * 记账模块入口：顶部分段导航 + 内部 NavHost。
 * 流水/统计/预算/账户/分类是页面级导航，统一用「灰底槽 + 实心滑块」分段控件；
 * 周期账单与独立搜索页是推入的二级页，隐藏分段导航，避免叠两层导航。
 */
@Composable
fun LedgerScreen(
    modifier: Modifier = Modifier,
    quickAddRequest: Int = 0,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    var handledQuickAdd by remember { mutableIntStateOf(0) }
    LaunchedEffect(quickAddRequest) {
        if (quickAddRequest > handledQuickAdd) {
            handledQuickAdd = quickAddRequest
            if (destination?.hasRoute(LedgerHomeRoute::class) != true) {
                navController.navigateToTab(LedgerHomeRoute)
            }
        }
    }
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
    val isSecondaryPage = destination?.hasRoute(LedgerRecurringRoute::class) == true ||
        destination?.hasRoute(LedgerSearchRoute::class) == true

    Column(modifier = modifier.fillMaxSize()) {
        if (!isSecondaryPage) {
            SegmentedTabs(
                options = tabs.map { it.first },
                selectedIndex = selectedIndex,
                onSelect = { navController.navigateToTab(tabs[it].second) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(38.dp),
            )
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
                    onOpenSearch = { navController.navigate(LedgerSearchRoute) },
                    quickAddRequest = quickAddRequest,
                    onOpenStats = { navController.navigateToTab(LedgerStatsRoute) },
                )
            }
            composable<LedgerStatsRoute> { LedgerStatsScreen() }
            composable<LedgerBudgetRoute> { LedgerBudgetScreen() }
            composable<LedgerAccountsRoute> { LedgerAccountsScreen() }
            composable<LedgerCategoriesRoute> { LedgerCategoriesScreen() }
            composable<LedgerRecurringRoute> {
                LedgerRecurringScreen(onBack = { navController.navigateUp() })
            }
            composable<LedgerSearchRoute> {
                LedgerSearchScreen(onBack = { navController.navigateUp() })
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