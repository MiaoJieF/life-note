package com.local.lifebook.feature.ledger.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.startMillis
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.nowMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.NewTransaction
import com.local.lifebook.feature.ledger.TransactionRow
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
import kotlinx.coroutines.launch

/**
 * 记账首页：按月取流水，筛选在内存中完成（单月数据量小，交互更即时），
 * 汇总金额始终基于未筛选的当月流水，避免搜索时总额跳变。
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class LedgerHomeViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())
    private val filter = MutableStateFlow(HomeFilter())
    private var defaultLedgerId: Long = 0L

    private val transactions = month.flatMapLatest { m ->
        repository.allTransactions(m.startMillis(), m.endExclusiveMillis())
    }

    private val previousTransactions = month.flatMapLatest { m ->
        val previous = m.minusMonths(1)
        repository.allTransactions(previous.startMillis(), previous.endExclusiveMillis())
    }

    private val categories = combine(
        repository.categories(TransactionKind.EXPENSE),
        repository.categories(TransactionKind.INCOME),
    ) { expense, income -> expense to income }

    private val data = combine(month, transactions, repository.drafts) { m, txs, drafts ->
        Triple(m, txs, drafts)
    }

    val uiState: StateFlow<LedgerHomeUiState> = combine(
        data,
        previousTransactions,
        filter,
        categories,
        repository.accounts,
    ) { data, previous, filter, categories, accounts ->
        buildState(data, previous, filter, categories, accounts)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerHomeUiState(),
    )

    init {
        viewModelScope.launch {
            defaultLedgerId = repository.ensureDefaultLedgerId()
            // 进入记账页时顺手补生成到期周期账单，草稿会在首页顶部提示确认
            repository.generateDueDrafts(nowMillis())
        }
    }

    fun previousMonth() {
        month.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        month.update { it.plusMonths(1) }
    }

    fun setKeyword(value: String) = filter.update { it.copy(keyword = value) }

    fun setKind(value: TransactionKind?) = filter.update { it.copy(kind = value) }

    fun setCategory(id: Long?) = filter.update { it.copy(categoryId = id) }

    fun setAccount(id: Long?) = filter.update { it.copy(accountId = id) }

    fun setMinAmount(value: String) = filter.update { it.copy(minAmount = value) }

    fun setMaxAmount(value: String) = filter.update { it.copy(maxAmount = value) }

    fun toggleFilters() = filter.update { it.copy(expanded = !it.expanded) }

    fun toggleSort() = filter.update { it.copy(sortAscending = !it.sortAscending) }

    fun clearFilters() = filter.update {
        HomeFilter(expanded = it.expanded, sortAscending = it.sortAscending)
    }

    /** 快捷记账面板内新建自定义一级分类，创建成功后回调新分类 id 以便自动选中。 */
    fun addCategory(
        name: String,
        color: Int,
        kind: TransactionKind,
        onCreated: (Long) -> Unit,
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = repository.saveCategory(
                CategoryEntity(
                    name = trimmed,
                    kind = kind,
                    parentId = null,
                    icon = "",
                    color = color,
                    sortOrder = 999,
                ),
            )
            onCreated(id)
        }
    }

    fun addTransaction(input: NewTransaction) {        viewModelScope.launch {
            repository.addTransaction(
                TransactionEntity(
                    ledgerId = currentLedgerId(),
                    accountId = input.accountId,
                    categoryId = input.categoryId,
                    kind = input.kind,
                    amount = input.amount,
                    occurredAt = input.occurredAt,
                    note = input.note.trim(),
                ),
            )
        }
    }

    fun updateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch { repository.updateTransaction(transaction) }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch { repository.deleteTransaction(transaction) }
    }

    fun confirmDraft(id: Long) {
        viewModelScope.launch { repository.confirmDraft(id) }
    }

    fun discardDraft(id: Long) {
        viewModelScope.launch { repository.discardDraft(id) }
    }

    private suspend fun currentLedgerId(): Long {
        if (defaultLedgerId == 0L) defaultLedgerId = repository.ensureDefaultLedgerId()
        return defaultLedgerId
    }

    private fun buildState(
        data: Triple<YearMonth, List<TransactionEntity>, List<TransactionEntity>>,
        previousMonthTransactions: List<TransactionEntity>,
        filter: HomeFilter,
        categories: Pair<List<CategoryEntity>, List<CategoryEntity>>,
        accounts: List<AccountEntity>,
    ): LedgerHomeUiState {
        val (month, all, drafts) = data
        val categoryById = (categories.first + categories.second).associateBy { it.id }
        val accountById = accounts.associateBy { it.id }

        fun toRow(entity: TransactionEntity): TransactionRow {
            val category = entity.categoryId?.let(categoryById::get)
            return TransactionRow(
                entity = entity,
                categoryName = category?.name ?: "未分类",
                categoryColor = category?.color?.let(::normalizeCategoryColor) ?: 0,
                accountName = accountById[entity.accountId]?.name ?: "已归档账户",
            )
        }

        val expenseTotal = all.filter { it.kind == TransactionKind.EXPENSE }.sumOf { it.amount }
        val incomeTotal = all.filter { it.kind == TransactionKind.INCOME }.sumOf { it.amount }

        val minCents = MoneyFormatter.parseToCents(filter.minAmount)
        val maxCents = MoneyFormatter.parseToCents(filter.maxAmount)
        val keyword = filter.keyword.trim()

        val filtered = all.filter { entity ->
            val category = entity.categoryId?.let(categoryById::get)
            val keywordHit = keyword.isEmpty() ||
                entity.note.contains(keyword, ignoreCase = true) ||
                category?.name?.contains(keyword, ignoreCase = true) == true
            val kindHit = filter.kind == null || entity.kind == filter.kind
            val categoryHit = filter.categoryId == null ||
                entity.categoryId == filter.categoryId ||
                category?.parentId == filter.categoryId
            val accountHit = filter.accountId == null || entity.accountId == filter.accountId
            val minHit = minCents == null || entity.amount >= minCents
            val maxHit = maxCents == null || entity.amount <= maxCents
            keywordHit && kindHit && categoryHit && accountHit && minHit && maxHit
        }

        val groups = filtered
            .groupBy { it.occurredAt.toLocalDate() }
            .let { byDate ->
                if (filter.sortAscending) {
                    byDate.toSortedMap(compareBy { it })
                } else {
                    byDate.toSortedMap(compareByDescending { it })
                }
            }
            .map { (date, dayTransactions) ->
                DayGroup(
                    date = date,
                    expense = dayTransactions.filter { it.kind == TransactionKind.EXPENSE }.sumOf { it.amount },
                    income = dayTransactions.filter { it.kind == TransactionKind.INCOME }.sumOf { it.amount },
                    rows = dayTransactions
                        .let { list ->
                            if (filter.sortAscending) list.sortedBy { it.occurredAt }
                            else list.sortedByDescending { it.occurredAt }
                        }
                        .map(::toRow),
                )
            }

        return LedgerHomeUiState(
            month = month,
            expenseTotal = expenseTotal,
            incomeTotal = incomeTotal,
            previousExpenseTotal = previousMonthTransactions
                .filter { it.kind == TransactionKind.EXPENSE }
                .sumOf { it.amount },
            groups = groups,
            drafts = drafts.map(::toRow),
            expenses = categories.first,
            incomes = categories.second,
            accounts = accounts,
            filter = filter,
        )
    }
}
