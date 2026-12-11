package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.BudgetEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.core.database.entity.LedgerEntity
import com.local.lifebook.core.database.entity.RecurringBillEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TagEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.database.entity.WeightRecordEntity

/**
 * 备份专用 DAO：全量读取、清空与批量写回。
 * 这些方法只在备份/恢复流程使用，不参与日常页面查询。
 */
@Dao
interface BackupDao {

    // ---------- 读取 ----------

    @Query("SELECT * FROM ledger") suspend fun ledgers(): List<LedgerEntity>
    @Query("SELECT * FROM account") suspend fun accounts(): List<AccountEntity>
    @Query("SELECT * FROM category") suspend fun categories(): List<CategoryEntity>
    @Query("SELECT * FROM transactions") suspend fun transactions(): List<TransactionEntity>
    @Query("SELECT * FROM budget") suspend fun budgets(): List<BudgetEntity>
    @Query("SELECT * FROM recurring_bill") suspend fun recurringBills(): List<RecurringBillEntity>
    @Query("SELECT * FROM anniversary") suspend fun anniversaries(): List<AnniversaryEntity>
    @Query("SELECT * FROM habit") suspend fun habits(): List<HabitEntity>
    @Query("SELECT * FROM habit_record") suspend fun habitRecords(): List<HabitRecordEntity>
    @Query("SELECT * FROM focus_session") suspend fun focusSessions(): List<FocusSessionEntity>
    @Query("SELECT * FROM book") suspend fun books(): List<BookEntity>
    @Query("SELECT * FROM excerpt") suspend fun excerpts(): List<ExcerptEntity>
    @Query("SELECT * FROM todo_list") suspend fun todoLists(): List<TodoListEntity>
    @Query("SELECT * FROM todo") suspend fun todos(): List<TodoEntity>
    @Query("SELECT * FROM schedule") suspend fun schedules(): List<ScheduleEntity>
    @Query("SELECT * FROM diary") suspend fun diaries(): List<DiaryEntity>
    @Query("SELECT * FROM tag") suspend fun tags(): List<TagEntity>
    @Query("SELECT * FROM weight_record") suspend fun weightRecords(): List<WeightRecordEntity>

    // ---------- 清空 ----------

    @Query("DELETE FROM ledger") suspend fun clearLedgers()
    @Query("DELETE FROM account") suspend fun clearAccounts()
    @Query("DELETE FROM category") suspend fun clearCategories()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM budget") suspend fun clearBudgets()
    @Query("DELETE FROM recurring_bill") suspend fun clearRecurringBills()
    @Query("DELETE FROM anniversary") suspend fun clearAnniversaries()
    @Query("DELETE FROM habit_record") suspend fun clearHabitRecords()
    @Query("DELETE FROM habit") suspend fun clearHabits()
    @Query("DELETE FROM focus_session") suspend fun clearFocusSessions()
    @Query("DELETE FROM excerpt") suspend fun clearExcerpts()
    @Query("DELETE FROM book") suspend fun clearBooks()
    @Query("DELETE FROM todo") suspend fun clearTodos()
    @Query("DELETE FROM todo_list") suspend fun clearTodoLists()
    @Query("DELETE FROM schedule") suspend fun clearSchedules()
    @Query("DELETE FROM diary") suspend fun clearDiaries()
    @Query("DELETE FROM tag") suspend fun clearTags()
    @Query("DELETE FROM weight_record") suspend fun clearWeightRecords()

    // ---------- 批量写回 ----------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLedgers(items: List<LedgerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(items: List<AccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgets(items: List<BudgetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringBills(items: List<RecurringBillEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnniversaries(items: List<AnniversaryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabits(items: List<HabitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabitRecords(items: List<HabitRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSessions(items: List<FocusSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(items: List<BookEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExcerpts(items: List<ExcerptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTodoLists(items: List<TodoListEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTodos(items: List<TodoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedules(items: List<ScheduleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiaries(items: List<DiaryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(items: List<TagEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeightRecords(items: List<WeightRecordEntity>)
}
