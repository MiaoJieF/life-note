package com.local.lifebook.feature.ledger.data

import androidx.room.withTransaction
import com.local.lifebook.core.database.LifeBookDatabase
import com.local.lifebook.core.database.dao.AccountDelta
import com.local.lifebook.core.database.dao.BudgetDao
import com.local.lifebook.core.database.dao.CategoryTotal
import com.local.lifebook.core.database.dao.KindTotal
import com.local.lifebook.core.database.dao.LedgerDao
import com.local.lifebook.core.database.dao.TransactionDao
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.BudgetEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.LedgerEntity
import com.local.lifebook.core.database.entity.RecurringBillEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.RecurringTemplate
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.model.BudgetPeriod
import com.local.lifebook.core.time.RepeatRuleCalculator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 记账模块数据入口。上层 ViewModel 只依赖本类，不直接接触 DAO。
 * 多表写入统一包在 withTransaction 中，避免中途失败留下半截数据。
 */
@Singleton
class LedgerRepository @Inject constructor(
    private val ledgerDao: LedgerDao,
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val database: LifeBookDatabase,
) {

    private val json = Json { ignoreUnknownKeys = true }

    val ledgers: Flow<List<LedgerEntity>> = ledgerDao.observeLedgers()
    val accounts: Flow<List<AccountEntity>> = ledgerDao.observeAccounts()
    val activeAccounts: Flow<List<AccountEntity>> = ledgerDao.observeActiveAccounts()
    val accountDeltas: Flow<List<AccountDelta>> = transactionDao.observeAccountDeltas()
    val drafts: Flow<List<TransactionEntity>> = transactionDao.observeDrafts()
    val draftCount: Flow<Int> = transactionDao.observeDraftCount()
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()

    fun categories(kind: TransactionKind): Flow<List<CategoryEntity>> =
        ledgerDao.observeCategories(kind)

    /** 取默认账本；极端情况下账本为空时自动补一个「日常」 */
    suspend fun ensureDefaultLedgerId(): Long {
        ledgerDao.getDefaultLedger()?.let { return it.id }
        val existing = ledgerDao.getLedgers().firstOrNull()
        if (existing != null) {
            ledgerDao.markDefaultLedger(existing.id)
            return existing.id
        }
        return ledgerDao.upsertLedger(LedgerEntity(name = "日常", isDefault = true))
    }

    suspend fun saveLedger(ledger: LedgerEntity): Long = ledgerDao.upsertLedger(ledger)

    suspend fun setDefaultLedger(id: Long) = ledgerDao.markDefaultLedger(id)

    suspend fun saveAccount(account: AccountEntity): Long = ledgerDao.upsertAccount(account)

    suspend fun archiveAccount(id: Long, archived: Boolean) = ledgerDao.setAccountArchived(id, archived)

    suspend fun saveCategory(category: CategoryEntity): Long = ledgerDao.upsertCategory(category)

    /** 删除分类：先迁移子分类与历史流水，再删除自身，保证流水不丢 */
    suspend fun deleteCategory(category: CategoryEntity, fallbackCategoryId: Long?) =
        database.withTransaction {
            ledgerDao.moveTransactions(category.id, fallbackCategoryId)
            ledgerDao.moveChildren(category.id, category.parentId)
            ledgerDao.deleteCategory(category)
        }

    fun transactions(ledgerId: Long, from: Long, to: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeInRange(ledgerId, from, to)

    fun allTransactions(from: Long, to: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeAllInRange(from, to)

    suspend fun addTransaction(transaction: TransactionEntity): Long =
        transactionDao.insert(transaction)

    suspend fun updateTransaction(transaction: TransactionEntity) =
        transactionDao.update(transaction)

    suspend fun deleteTransaction(transaction: TransactionEntity) =
        transactionDao.delete(transaction)

    suspend fun confirmDraft(id: Long) = transactionDao.confirmDraft(id)

    suspend fun discardDraft(id: Long) = transactionDao.discardDraft(id)

    fun sumByKind(kind: TransactionKind, from: Long, to: Long): Flow<Long> =
        transactionDao.observeSumByKind(kind, from, to)

    fun kindTotals(from: Long, to: Long): Flow<List<KindTotal>> =
        transactionDao.observeKindTotals(from, to)

    fun categoryTotals(kind: TransactionKind, from: Long, to: Long): Flow<List<CategoryTotal>> =
        transactionDao.observeCategoryTotals(kind, from, to)

    // ---------- 预算 ----------

    fun allBudgets(): Flow<List<BudgetEntity>> = budgetDao.observeAllBudgets()

    suspend fun saveBudget(budget: BudgetEntity): Long = budgetDao.upsertBudget(budget)

    suspend fun deleteBudget(budget: BudgetEntity) = budgetDao.deleteBudget(budget)

    /**
     * 按「账本 + 分类」唯一保存月度预算：已存在则更新金额，避免重复插入同一分类的预算。
     * categoryId 为 null 表示总预算。
     */
    suspend fun saveMonthlyBudget(categoryId: Long?, amount: Long) = database.withTransaction {
        val ledgerId = ensureDefaultLedgerId()
        val existing = budgetDao.findBudget(ledgerId, categoryId)
        budgetDao.upsertBudget(
            BudgetEntity(
                id = existing?.id ?: 0L,
                ledgerId = ledgerId,
                categoryId = categoryId,
                period = BudgetPeriod.MONTH,
                amount = amount,
                alertThreshold = existing?.alertThreshold ?: 80,
            ),
        )
        Unit
    }

    // ---------- 周期账单 ----------

    fun recurringBills(): Flow<List<RecurringBillEntity>> = budgetDao.observeRecurringBills()

    suspend fun saveRecurringBill(bill: RecurringBillEntity): Long =
        budgetDao.upsertRecurringBill(bill)

    suspend fun deleteRecurringBill(bill: RecurringBillEntity) =
        budgetDao.deleteRecurringBill(bill)

    fun templateToJson(template: RecurringTemplate): String = json.encodeToString(template)

    fun templateFromJson(text: String): RecurringTemplate? =
        runCatching { json.decodeFromString<RecurringTemplate>(text) }.getOrNull()

    /**
     * 生成所有到期账单的草稿流水，并把 nextAt 推进到未来。
     * 同一时刻批量补生成（例如离线多日）时循环推进，单条账单最多补 120 次，防止异常规则死循环。
     */
    suspend fun generateDueDrafts(now: Long): Int = database.withTransaction {
        val dueBills = budgetDao.getDueBills(now)
        var created = 0
        dueBills.forEach { bill ->
            val template = templateFromJson(bill.templateJson)
            if (template == null) {
                budgetDao.deleteRecurringBill(bill)
                return@forEach
            }

            var nextAt = bill.nextAt
            var guard = 0
            while (nextAt <= now && guard < MAX_CATCH_UP) {
                transactionDao.insert(
                    TransactionEntity(
                        ledgerId = template.ledgerId,
                        accountId = template.accountId,
                        categoryId = template.categoryId,
                        kind = template.kind,
                        amount = template.amount,
                        occurredAt = nextAt,
                        note = template.note,
                        isDraft = true,
                    ),
                )
                created++
                guard++
                val following = RepeatRuleCalculator.nextOccurrence(nextAt, bill.rule)
                if (following == null) {
                    nextAt = Long.MAX_VALUE
                    break
                }
                nextAt = following
            }

            if (nextAt == Long.MAX_VALUE || bill.rule.type == RepeatType.NONE) {
                budgetDao.deleteRecurringBill(bill)
            } else {
                budgetDao.updateNextAt(bill.id, nextAt)
            }
        }
        created
    }

    private companion object {
        const val MAX_CATCH_UP = 120
    }
}
