package com.local.lifebook.feature.ledger

import kotlinx.serialization.Serializable

/** 记账模块内部路由：底部 Tab 之外的周期账单页也在这里。 */
@Serializable
data object LedgerHomeRoute

@Serializable
data object LedgerStatsRoute

@Serializable
data object LedgerBudgetRoute

@Serializable
data object LedgerAccountsRoute

@Serializable
data object LedgerCategoriesRoute

@Serializable
data object LedgerRecurringRoute

/** 独立搜索页：从记账首页标题栏的搜索图标进入，跨月份检索全部流水。 */
@Serializable
data object LedgerSearchRoute
