package com.local.lifebook.feature.ledger.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.RecurringBillEntity
import com.local.lifebook.core.model.RecurringTemplate
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.nowMillis
import com.local.lifebook.core.time.toEpochMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.feature.ledger.data.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecurringRow(
    val bill: RecurringBillEntity,
    val template: RecurringTemplate?,
    val categoryName: String,
    val accountName: String,
    val ruleText: String,
    val nextAtText: String,
)

data class RecurringUiState(
    val rows: List<RecurringRow> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val incomeCategories: List<CategoryEntity> = emptyList(),
)

/**
 * 周期账单：到期后自动生成 isDraft 流水并推进下次时间，
 * 用户回到记账首页确认后才会真正计入余额与统计。
 */
@HiltViewModel
class LedgerRecurringViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    private val categories = combine(
        repository.categories(TransactionKind.EXPENSE),
        repository.categories(TransactionKind.INCOME),
    ) { expense, income -> expense to income }

    val uiState: StateFlow<RecurringUiState> = combine(
        repository.recurringBills(),
        categories,
        repository.accounts,
    ) { bills, cats, accounts ->
        val categoryById = (cats.first + cats.second).associateBy { it.id }
        val accountById = accounts.associateBy { it.id }
        RecurringUiState(
            rows = bills.map { bill ->
                val template = repository.templateFromJson(bill.templateJson)
                RecurringRow(
                    bill = bill,
                    template = template,
                    categoryName = template?.categoryId?.let(categoryById::get)?.name ?: "未分类",
                    accountName = template?.accountId?.let(accountById::get)?.name ?: "已归档账户",
                    ruleText = ruleText(bill.rule),
                    nextAtText = bill.nextAt.toLocalDate().let { "${it.year}年${it.monthValue}月${it.dayOfMonth}日" },
                )
            },
            accounts = accounts.filter { !it.isArchived },
            expenseCategories = cats.first,
            incomeCategories = cats.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecurringUiState(),
    )

    init {
        viewModelScope.launch { repository.generateDueDrafts(nowMillis()) }
    }

    fun generateNow() {
        viewModelScope.launch { repository.generateDueDrafts(nowMillis()) }
    }

    fun addBill(
        kind: TransactionKind,
        amount: Long,
        categoryId: Long?,
        accountId: Long,
        note: String,
        ruleType: RepeatType,
        dayOfMonth: Int,
    ) {
        viewModelScope.launch {
            val ledgerId = repository.ensureDefaultLedgerId()
            val rule = buildRule(ruleType, dayOfMonth)
            val nextAt = firstOccurrence(rule, dayOfMonth)
            val template = RecurringTemplate(
                ledgerId = ledgerId,
                accountId = accountId,
                categoryId = categoryId,
                kind = kind,
                amount = amount,
                note = note.trim(),
            )
            repository.saveRecurringBill(
                RecurringBillEntity(
                    templateJson = repository.templateToJson(template),
                    nextAt = nextAt,
                    rule = rule,
                ),
            )
        }
    }

    fun deleteBill(bill: RecurringBillEntity) {
        viewModelScope.launch { repository.deleteRecurringBill(bill) }
    }

    private fun buildRule(ruleType: RepeatType, dayOfMonth: Int): RepeatRule {
        val today = LocalDate.now()
        return when (ruleType) {
            RepeatType.DAILY -> RepeatRule(type = RepeatType.DAILY)
            RepeatType.WEEKLY -> RepeatRule(
                type = RepeatType.WEEKLY,
                weekdaysMask = 1 shl (today.dayOfWeek.value - 1),
            )

            RepeatType.MONTHLY -> RepeatRule(type = RepeatType.MONTHLY, dayOfMonth = dayOfMonth)
            RepeatType.YEARLY -> RepeatRule(
                type = RepeatType.YEARLY,
                month = today.monthValue,
                day = today.dayOfMonth,
            )

            else -> RepeatRule.NONE
        }
    }

    private fun firstOccurrence(rule: RepeatRule, dayOfMonth: Int): Long {
        val today = LocalDate.now()
        return if (rule.type == RepeatType.MONTHLY) {
            val thisMonth = YearMonth.from(today)
            val day = dayOfMonth.coerceIn(1, thisMonth.lengthOfMonth())
            if (day >= today.dayOfMonth) {
                thisMonth.atDay(day).toEpochMillis()
            } else {
                val nextMonth = thisMonth.plusMonths(1)
                nextMonth.atDay(dayOfMonth.coerceIn(1, nextMonth.lengthOfMonth())).toEpochMillis()
            }
        } else {
            today.toEpochMillis()
        }
    }

    private fun ruleText(rule: RepeatRule): String = when (rule.type) {
        RepeatType.DAILY -> "每天"
        RepeatType.WEEKLY -> {
            val names = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
            val days = names.filterIndexed { index, _ -> (rule.weekdaysMask shr index) and 1 == 1 }
            if (days.isEmpty()) "每周" else "每" + days.joinToString("、")
        }

        RepeatType.MONTHLY -> "每月 ${rule.dayOfMonth} 日"
        RepeatType.YEARLY -> "每年 ${rule.month} 月 ${rule.day} 日"
        RepeatType.EVERY_N_DAYS -> "每 ${rule.everyNDays} 天"
        RepeatType.NONE -> "仅一次"
    }
}
