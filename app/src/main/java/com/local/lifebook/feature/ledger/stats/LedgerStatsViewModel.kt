package com.local.lifebook.feature.ledger.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.feature.ledger.TransactionRow
import com.local.lifebook.feature.ledger.component.categoryColorOf
import com.local.lifebook.feature.ledger.component.normalizeCategoryColor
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

/**
 * 统计页：按月按日、按年按月聚合全部在内存中完成。
 * 分类占比按「一级分类」归并，二级分类的花费会汇总到其父分类。
 */
@HiltViewModel
class LedgerStatsViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    private val unit = MutableStateFlow(StatsUnit.MONTH)
    private val anchor = MutableStateFlow(YearMonth.now())
    private val drillCategoryId = MutableStateFlow<Long?>(null)

    private data class Range(val from: Long, val to: Long)

    private data class SourceData(
        val transactions: List<TransactionEntity>,
        val categories: List<CategoryEntity>,
        val accounts: List<AccountEntity>,
        val deltas: Map<Long, Long>,
    )

    private val range = combine(unit, anchor) { currentUnit, month ->
        if (currentUnit == StatsUnit.MONTH) {
            Range(month.startMillis(), month.endExclusiveMillis())
        } else {
            val january = YearMonth.of(month.year, 1)
            Range(january.startMillis(), january.plusMonths(12).startMillis())
        }
    }

    private val transactions = range.flatMapLatest { r ->
        repository.allTransactions(r.from, r.to)
    }

    private val categories = combine(
        repository.categories(TransactionKind.EXPENSE),
        repository.categories(TransactionKind.INCOME),
    ) { expense, income -> expense + income }

    private val accountData = combine(repository.accounts, repository.accountDeltas) { accounts, deltas ->
        accounts to deltas.associate { it.accountId to it.delta }
    }

    private val config = combine(unit, anchor) { u, a -> u to a }

    private val data = combine(transactions, categories, accountData) { txs, cats, account ->
        SourceData(
            transactions = txs,
            categories = cats,
            accounts = account.first,
            deltas = account.second,
        )
    }

    val uiState: StateFlow<StatsUiState> = combine(config, drillCategoryId, data) { config, drill, source ->
        buildState(config.first, config.second, drill, source)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(),
    )

    fun setUnit(value: StatsUnit) {
        if (unit.value == value) return
        unit.value = value
        drillCategoryId.value = null
    }

    fun previous() {
        anchor.update { if (unit.value == StatsUnit.MONTH) it.minusMonths(1) else it.minusYears(1) }
        drillCategoryId.value = null
    }

    fun next() {
        anchor.update { if (unit.value == StatsUnit.MONTH) it.plusMonths(1) else it.plusYears(1) }
        drillCategoryId.value = null
    }

    fun toggleDrill(categoryId: Long?) {
        drillCategoryId.value = if (drillCategoryId.value == categoryId) null else categoryId
    }

    private fun buildState(
        unit: StatsUnit,
        anchor: YearMonth,
        drillId: Long?,
        source: SourceData,
    ): StatsUiState {
        val categoryById = source.categories.associateBy { it.id }

        fun topCategory(category: CategoryEntity?): CategoryEntity? {
            var current = category
            var guard = 0
            while (current?.parentId != null && guard < 10) {
                current = categoryById[current.parentId]
                guard++
            }
            return current
        }

        val expenseTransactions = source.transactions.filter { it.kind == TransactionKind.EXPENSE }
        val incomeTransactions = source.transactions.filter { it.kind == TransactionKind.INCOME }

        val bars = if (unit == StatsUnit.MONTH) {
            val expenseByDay = expenseTransactions.groupBy { it.occurredAt.toLocalDate() }
            val incomeByDay = incomeTransactions.groupBy { it.occurredAt.toLocalDate() }
            (1..anchor.lengthOfMonth()).map { day ->
                val date = anchor.atDay(day)
                BarPoint(
                    label = day.toString(),
                    expense = expenseByDay[date]?.sumOf { it.amount } ?: 0L,
                    income = incomeByDay[date]?.sumOf { it.amount } ?: 0L,
                )
            }
        } else {
            (1..12).map { monthValue ->
                BarPoint(
                    label = "${monthValue}月",
                    expense = expenseTransactions
                        .filter { it.occurredAt.toLocalDate().monthValue == monthValue }
                        .sumOf { it.amount },
                    income = incomeTransactions
                        .filter { it.occurredAt.toLocalDate().monthValue == monthValue }
                        .sumOf { it.amount },
                )
            }
        }

        val expenseTotal = expenseTransactions.sumOf { it.amount }
        val incomeTotal = incomeTransactions.sumOf { it.amount }

        val groupedByTop = expenseTransactions.groupBy { transaction ->
            topCategory(transaction.categoryId?.let(categoryById::get))?.id
        }
        val categorySlices = groupedByTop.map { (topId, txs) ->
            val category = topId?.let(categoryById::get)
            val amount = txs.sumOf { it.amount }
            CategorySlice(
                categoryId = topId,
                name = category?.name ?: "未分类",
                color = categoryColorOf(category, topId ?: 0L),
                amount = amount,
                ratio = if (expenseTotal == 0L) 0f else amount.toFloat() / expenseTotal.toFloat(),
            )
        }.sortedByDescending { it.amount }

        val activeAccounts = source.accounts.filter { !it.isArchived }
        val balances = activeAccounts.map { account ->
            account to account.initialBalance + (source.deltas[account.id] ?: 0L)
        }
        val totalAssets = balances.sumOf { it.second }
        val accountSlices = balances.map { (account, balance) ->
            AccountSlice(
                name = account.name,
                balance = balance,
                ratio = if (totalAssets == 0L) 0f else balance.toFloat() / totalAssets.toFloat(),
            )
        }

        val drillCategory = drillId?.let(categoryById::get)
        val drillRows = if (drillId == null) {
            emptyList()
        } else {
            expenseTransactions
                .filter { transaction ->
                    topCategory(transaction.categoryId?.let(categoryById::get))?.id == drillId
                }
                .sortedByDescending { it.occurredAt }
                .map { transaction ->
                    val category = transaction.categoryId?.let(categoryById::get)
                    TransactionRow(
                        entity = transaction,
                        categoryName = category?.name ?: "未分类",
                        categoryColor = category?.color?.let(::normalizeCategoryColor) ?: 0,
                        accountName = source.accounts.firstOrNull { it.id == transaction.accountId }?.name
                            ?: "已归档账户",
                    )
                }
        }

        return StatsUiState(
            unit = unit,
            anchor = anchor,
            bars = bars,
            expenseTotal = expenseTotal,
            incomeTotal = incomeTotal,
            categories = categorySlices,
            accounts = accountSlices,
            totalAssets = totalAssets,
            drillCategoryId = drillId,
            drillTitle = drillCategory?.name ?: "未分类",
            drillRows = drillRows,
        )
    }
}
