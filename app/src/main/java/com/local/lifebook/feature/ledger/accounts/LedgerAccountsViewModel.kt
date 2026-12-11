package com.local.lifebook.feature.ledger.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.feature.ledger.data.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountRow(val account: AccountEntity, val balance: Long)

data class AccountsUiState(
    val rows: List<AccountRow> = emptyList(),
    val totalAssets: Long = 0L,
)

/** 账户页：余额 = 初始余额 + 已确认流水的净变动（草稿不计入）。 */
@HiltViewModel
class LedgerAccountsViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    val uiState: StateFlow<AccountsUiState> = combine(
        repository.accounts,
        repository.accountDeltas,
    ) { accounts, deltas ->
        val deltaMap = deltas.associate { it.accountId to it.delta }
        val rows = accounts
            .sortedWith(compareBy({ it.isArchived }, { it.id }))
            .map { account ->
                AccountRow(
                    account = account,
                    balance = account.initialBalance + (deltaMap[account.id] ?: 0L),
                )
            }
        AccountsUiState(
            rows = rows,
            totalAssets = rows.filter { !it.account.isArchived }.sumOf { it.balance },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountsUiState(),
    )

    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch { repository.saveAccount(account) }
    }

    fun toggleArchive(account: AccountEntity) {
        viewModelScope.launch { repository.archiveAccount(account.id, !account.isArchived) }
    }
}
