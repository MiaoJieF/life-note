package com.local.lifebook.feature.ledger.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.BudgetEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.model.BudgetPeriod
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startMillis
import com.local.lifebook.feature.ledger.data.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoryBudgetRow(
    val budget: BudgetEntity,
    val category: CategoryEntity,
    val spent: Long,
)

data class BudgetUiState(
    val month: YearMonth = YearMonth.now(),
    val totalBudget: BudgetEntity? = null,
    val totalSpent: Long = 0L,
    val rows: List<CategoryBudgetRow> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
)

/**
 * 预算页：总预算 + 分类预算的月度执行情况。
 * 分类花费按「一级分类」归并，二级分类的支出计入其父分类预算。
 */
@HiltViewModel
class LedgerBudgetViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())

    private val transactions = month.flatMapLatest { m ->
        repository.allTransactions(m.startMillis(), m.endExclusiveMillis())
    }

    private val data = combine(
        transactions,
        repository.categories(TransactionKind.EXPENSE),
        repository.allBudgets(),
    ) { txs, categories, budgets -> Triple(txs, categories, budgets) }

    val uiState: StateFlow<BudgetUiState> = combine(month, data) { m, d ->
        buildState(m, d.first, d.second, d.third)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BudgetUiState(),
    )

    fun previousMonth() {
        month.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        month.update { it.plusMonths(1) }
    }

    fun saveBudget(categoryId: Long?, amount: Long) {
        viewModelScope.launch { repository.saveMonthlyBudget(categoryId, amount) }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch { repository.deleteBudget(budget) }
    }

    private fun buildState(
        month: YearMonth,
        transactions: List<com.local.lifebook.core.database.entity.TransactionEntity>,
        categories: List<CategoryEntity>,
        budgets: List<BudgetEntity>,
    ): BudgetUiState {
        val categoryById = categories.associateBy { it.id }

        fun topCategoryId(categoryId: Long?): Long? {
            var current = categoryId?.let(categoryById::get)
            var guard = 0
            while (current?.parentId != null && guard < 10) {
                current = categoryById[current.parentId]
                guard++
            }
            return current?.id
        }

        val monthlyBudgets = budgets.filter { it.period == BudgetPeriod.MONTH }
        val totalExpense = transactions
            .filter { it.kind == TransactionKind.EXPENSE }
            .sumOf { it.amount }

        val spentByTopCategory = transactions
            .filter { it.kind == TransactionKind.EXPENSE }
            .groupBy { topCategoryId(it.categoryId) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }

        val rows = monthlyBudgets
            .filter { it.categoryId != null }
            .mapNotNull { budget ->
                val category = budget.categoryId?.let(categoryById::get) ?: return@mapNotNull null
                CategoryBudgetRow(
                    budget = budget,
                    category = category,
                    spent = spentByTopCategory[topCategoryId(budget.categoryId)] ?: 0L,
                )
            }
            .sortedByDescending { it.spent.toFloat() / it.budget.amount.coerceAtLeast(1).toFloat() }

        return BudgetUiState(
            month = month,
            totalBudget = monthlyBudgets.firstOrNull { it.categoryId == null },
            totalSpent = totalExpense,
            rows = rows,
            expenseCategories = categories.filter { it.parentId == null },
        )
    }
}
