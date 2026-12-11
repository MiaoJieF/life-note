package com.local.lifebook.feature.ledger.stats

import androidx.compose.ui.graphics.Color
import com.local.lifebook.feature.ledger.TransactionRow
import java.time.YearMonth

enum class StatsUnit { MONTH, YEAR }

data class BarPoint(val label: String, val expense: Long, val income: Long)

data class CategorySlice(
    val categoryId: Long?,
    val name: String,
    val color: Color,
    val amount: Long,
    val ratio: Float,
)

data class AccountSlice(val name: String, val balance: Long, val ratio: Float)

data class StatsUiState(
    val unit: StatsUnit = StatsUnit.MONTH,
    val anchor: YearMonth = YearMonth.now(),
    val bars: List<BarPoint> = emptyList(),
    val expenseTotal: Long = 0L,
    val incomeTotal: Long = 0L,
    val categories: List<CategorySlice> = emptyList(),
    val accounts: List<AccountSlice> = emptyList(),
    val totalAssets: Long = 0L,
    val drillCategoryId: Long? = null,
    val drillTitle: String = "",
    val drillRows: List<TransactionRow> = emptyList(),
)
