package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.BudgetEntity
import com.local.lifebook.core.database.entity.RecurringBillEntity
import kotlinx.coroutines.flow.Flow

/** 预算与周期账单 */
@Dao
interface BudgetDao {

    @Query("SELECT * FROM budget WHERE ledgerId = :ledgerId ORDER BY categoryId IS NULL DESC, id ASC")
    fun observeBudgets(ledgerId: Long): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budget ORDER BY categoryId IS NULL DESC, id ASC")
    fun observeAllBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budget WHERE ledgerId = :ledgerId AND categoryId IS :categoryId")
    suspend fun findBudget(ledgerId: Long, categoryId: Long?): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity): Long

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    // ---------- 周期账单 ----------

    @Query("SELECT * FROM recurring_bill ORDER BY nextAt ASC")
    fun observeRecurringBills(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bill WHERE nextAt <= :now ORDER BY nextAt ASC")
    suspend fun getDueBills(now: Long): List<RecurringBillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurringBill(bill: RecurringBillEntity): Long

    @Delete
    suspend fun deleteRecurringBill(bill: RecurringBillEntity)

    @Query("UPDATE recurring_bill SET nextAt = :nextAt WHERE id = :id")
    suspend fun updateNextAt(id: Long, nextAt: Long)
}
