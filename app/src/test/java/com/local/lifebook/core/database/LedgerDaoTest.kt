package com.local.lifebook.core.database

import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.LedgerEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.AccountType
import com.local.lifebook.core.model.TransactionKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerDaoTest : RoomTestBase() {

    @Test
    fun markDefaultLedger_keepsOnlyOneDefault() = runTest {
        val dao = db.ledgerDao()
        dao.upsertLedger(LedgerEntity(name = "日常", isDefault = true))
        val travelId = dao.upsertLedger(LedgerEntity(name = "旅行", isDefault = false))

        dao.markDefaultLedger(travelId)

        val ledgers = dao.getLedgers()
        assertEquals(1, ledgers.count { it.isDefault })
        assertTrue(ledgers.first { it.id == travelId }.isDefault)
    }

    @Test
    fun transactionSums_areGroupedByKind() = runTest {
        val ledgerDao = db.ledgerDao()
        val transactionDao = db.transactionDao()
        val ledgerId = ledgerDao.upsertLedger(LedgerEntity(name = "日常", isDefault = true))
        val accountId = ledgerDao.upsertAccount(
            AccountEntity(name = "现金", type = AccountType.CASH, initialBalance = 100_00L),
        )
        val categoryId = ledgerDao.upsertCategory(
            CategoryEntity(name = "餐饮", kind = TransactionKind.EXPENSE),
        )

        transactionDao.insert(
            TransactionEntity(
                ledgerId = ledgerId,
                accountId = accountId,
                categoryId = categoryId,
                kind = TransactionKind.EXPENSE,
                amount = 12_50L,
                occurredAt = 1_000L,
            ),
        )
        transactionDao.insert(
            TransactionEntity(
                ledgerId = ledgerId,
                accountId = accountId,
                categoryId = categoryId,
                kind = TransactionKind.EXPENSE,
                amount = 7_50L,
                occurredAt = 2_000L,
            ),
        )
        transactionDao.insert(
            TransactionEntity(
                ledgerId = ledgerId,
                accountId = accountId,
                kind = TransactionKind.INCOME,
                amount = 8_000_00L,
                occurredAt = 3_000L,
            ),
        )

        val expense = transactionDao.observeSumByKind(TransactionKind.EXPENSE, 0L, Long.MAX_VALUE).first()
        val income = transactionDao.observeSumByKind(TransactionKind.INCOME, 0L, Long.MAX_VALUE).first()
        val totals = transactionDao.observeKindTotals(0L, Long.MAX_VALUE).first()

        assertEquals(20_00L, expense)
        assertEquals(8_000_00L, income)
        assertEquals(2, totals.size)
        assertEquals(3, transactionDao.count())
        assertEquals(100_00L, ledgerDao.observeInitialBalanceTotal().first())
    }

    @Test
    fun draftTransactions_areExcludedUntilConfirmed() = runTest {
        val ledgerDao = db.ledgerDao()
        val transactionDao = db.transactionDao()
        val ledgerId = ledgerDao.upsertLedger(LedgerEntity(name = "日常", isDefault = true))
        val accountId = ledgerDao.upsertAccount(AccountEntity(name = "现金", type = AccountType.CASH))
        val categoryId = ledgerDao.upsertCategory(
            CategoryEntity(name = "餐饮", kind = TransactionKind.EXPENSE),
        )

        transactionDao.insert(
            TransactionEntity(
                ledgerId = ledgerId,
                accountId = accountId,
                categoryId = categoryId,
                kind = TransactionKind.EXPENSE,
                amount = 10_00L,
                occurredAt = 1_000L,
            ),
        )
        val draftId = transactionDao.insert(
            TransactionEntity(
                ledgerId = ledgerId,
                accountId = accountId,
                categoryId = categoryId,
                kind = TransactionKind.EXPENSE,
                amount = 5_00L,
                occurredAt = 2_000L,
                isDraft = true,
            ),
        )
        transactionDao.insert(
            TransactionEntity(
                ledgerId = ledgerId,
                accountId = accountId,
                kind = TransactionKind.INCOME,
                amount = 20_00L,
                occurredAt = 3_000L,
            ),
        )

        assertEquals(10_00L, transactionDao.observeSumByKind(TransactionKind.EXPENSE, 0L, Long.MAX_VALUE).first())
        assertEquals(2, transactionDao.observeAllInRange(0L, Long.MAX_VALUE).first().size)
        assertEquals(1, transactionDao.observeDrafts().first().size)
        assertEquals(1, transactionDao.observeDraftCount().first())
        assertEquals(10_00L, transactionDao.observeAccountDeltas().first().single().delta)

        transactionDao.confirmDraft(draftId)

        assertEquals(15_00L, transactionDao.observeSumByKind(TransactionKind.EXPENSE, 0L, Long.MAX_VALUE).first())
        assertEquals(0, transactionDao.observeDraftCount().first())
    }

    @Test
    fun categories_sortFallbackCategoryAfterCustomOnes() = runTest {
        val dao = db.ledgerDao()
        val expense = TransactionKind.EXPENSE
        val foodId = dao.upsertCategory(CategoryEntity(name = "餐饮", kind = expense, sortOrder = 0))
        dao.upsertCategory(CategoryEntity(name = "其他", kind = expense, sortOrder = 9))
        dao.upsertCategory(CategoryEntity(name = "恋爱", kind = expense, sortOrder = 999))
        dao.upsertCategory(CategoryEntity(name = "早餐", kind = expense, parentId = foodId, sortOrder = 999))

        assertEquals(
            listOf("餐饮", "恋爱", "早餐", "其他"),
            dao.observeCategories(expense).first().map { it.name },
        )

        val income = TransactionKind.INCOME
        dao.upsertCategory(CategoryEntity(name = "工资", kind = income, sortOrder = 0))
        dao.upsertCategory(CategoryEntity(name = "其他收入", kind = income, sortOrder = 2))
        dao.upsertCategory(CategoryEntity(name = "兼职", kind = income, sortOrder = 999))

        assertEquals(
            listOf("工资", "兼职", "其他收入"),
            dao.observeCategories(income).first().map { it.name },
        )
    }

    @Test
    fun deleteCategory_migratesTransactionsAndChildren() = runTest {
        val dao = db.ledgerDao()
        val kind = TransactionKind.EXPENSE
        val otherId = dao.upsertCategory(CategoryEntity(name = "其他", kind = kind))
        val parentId = dao.upsertCategory(CategoryEntity(name = "餐饮", kind = kind))
        val childId = dao.upsertCategory(CategoryEntity(name = "早餐", kind = kind, parentId = parentId))
        val ledgerId = dao.upsertLedger(LedgerEntity(name = "日常"))
        val accountId = dao.upsertAccount(AccountEntity(name = "现金", type = AccountType.CASH))
        db.transactionDao().insert(
            TransactionEntity(
                ledgerId = ledgerId,
                accountId = accountId,
                categoryId = childId,
                kind = kind,
                amount = 5_00L,
                occurredAt = 100L,
            ),
        )

        dao.moveTransactions(childId, otherId)
        dao.moveChildren(childId, parentId)
        dao.deleteCategory(dao.getCategory(childId)!!)

        val remaining = dao.getCategories()
        assertEquals(2, remaining.size)
        assertEquals(parentId, remaining.first { it.id == parentId }.id)
        assertEquals(null, remaining.first { it.id == parentId }.parentId)
        assertEquals(1, db.transactionDao().count())
    }
}
