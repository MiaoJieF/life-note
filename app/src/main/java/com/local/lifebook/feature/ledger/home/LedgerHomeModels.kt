package com.local.lifebook.feature.ledger.home

import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.feature.ledger.TransactionRow
import java.time.LocalDate
import java.time.YearMonth

/** 首页按日分组：日期头展示当日支出与收入小计。 */
data class DayGroup(
    val date: LocalDate,
    val expense: Long,
    val income: Long,
    val rows: List<TransactionRow>,
)

/** 首页筛选条件。金额区间保留原始输入，解析失败时视为不筛选。 */
data class HomeFilter(
    val keyword: String = "",
    val kind: TransactionKind? = null,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val minAmount: String = "",
    val maxAmount: String = "",
    val expanded: Boolean = false,
    /** false：最新/大额在前；true：最早/小额在前 */
    val sortAscending: Boolean = false,
) {
    val hasAmountFilter: Boolean get() = minAmount.isNotBlank() || maxAmount.isNotBlank()
}

data class LedgerHomeUiState(
    val month: YearMonth = YearMonth.now(),
    val expenseTotal: Long = 0L,
    val incomeTotal: Long = 0L,
    /** 上月支出合计，用于摘要卡「较上月」对比；上月无数据时不显示 */
    val previousExpenseTotal: Long = 0L,
    val groups: List<DayGroup> = emptyList(),
    val drafts: List<TransactionRow> = emptyList(),
    val expenses: List<CategoryEntity> = emptyList(),
    val incomes: List<CategoryEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val filter: HomeFilter = HomeFilter(),
)
