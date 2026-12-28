package com.local.lifebook.feature.ledger.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.feature.ledger.TransactionRow
import com.local.lifebook.feature.ledger.component.normalizeCategoryColor
import com.local.lifebook.feature.ledger.data.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LedgerSearchUiState(
    val query: String = "",
    val results: List<TransactionRow> = emptyList(),
    val expenses: List<CategoryEntity> = emptyList(),
    val incomes: List<CategoryEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
)

/** 记账独立搜索页：跨月份检索全部已入账流水，匹配备注、分类名与账户名。 */
@HiltViewModel
class LedgerSearchViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    private val categories = combine(
        repository.categories(TransactionKind.EXPENSE),
        repository.categories(TransactionKind.INCOME),
    ) { expense, income -> expense to income }

    val uiState: StateFlow<LedgerSearchUiState> = combine(
        query,
        repository.allTransactions,
        categories,
        repository.accounts,
    ) { keyword, transactions, (expenses, incomes), accounts ->
        val categoryById = (expenses + incomes).associateBy { it.id }
        val accountById = accounts.associateBy { it.id }
        val trimmed = keyword.trim()

        fun toRow(entity: TransactionEntity): TransactionRow {
            val category = entity.categoryId?.let(categoryById::get)
            return TransactionRow(
                entity = entity,
                categoryName = category?.name ?: "未分类",
                categoryColor = category?.color?.let(::normalizeCategoryColor) ?: 0,
                accountName = accountById[entity.accountId]?.name ?: "已归档账户",
            )
        }

        val results = if (trimmed.isEmpty()) {
            emptyList()
        } else {
            transactions.map(::toRow).filter { row ->
                row.entity.note.contains(trimmed, ignoreCase = true) ||
                    row.categoryName.contains(trimmed, ignoreCase = true) ||
                    row.accountName.contains(trimmed, ignoreCase = true)
            }
        }

        LedgerSearchUiState(
            query = keyword,
            results = results,
            expenses = expenses,
            incomes = incomes,
            accounts = accounts,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerSearchUiState(),
    )

    fun setQuery(value: String) {
        query.value = value
    }

    fun updateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch { repository.updateTransaction(transaction) }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch { repository.deleteTransaction(transaction) }
    }
}