package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.LedgerEntity
import com.local.lifebook.core.model.TransactionKind
import kotlinx.coroutines.flow.Flow

/** 账本、账户、分类三类配置型数据的读写 */
@Dao
interface LedgerDao {

    // ---------- 账本 ----------

    @Query("SELECT * FROM ledger ORDER BY sortOrder ASC, id ASC")
    fun observeLedgers(): Flow<List<LedgerEntity>>

    @Query("SELECT * FROM ledger ORDER BY sortOrder ASC, id ASC")
    suspend fun getLedgers(): List<LedgerEntity>

    @Query("SELECT * FROM ledger WHERE id = :id")
    suspend fun getLedger(id: Long): LedgerEntity?

    @Query("SELECT * FROM ledger WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultLedger(): LedgerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLedger(ledger: LedgerEntity): Long

    @Delete
    suspend fun deleteLedger(ledger: LedgerEntity)

    /** 同一条语句内保证只有一个默认账本 */
    @Query("UPDATE ledger SET isDefault = CASE WHEN id = :ledgerId THEN 1 ELSE 0 END")
    suspend fun markDefaultLedger(ledgerId: Long)

    // ---------- 账户 ----------

    @Query("SELECT * FROM account WHERE isArchived = 0 ORDER BY id ASC")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM account ORDER BY isArchived ASC, id ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM account WHERE id = :id")
    suspend fun getAccount(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    /** 归档不删除，历史流水仍然引用该账户 */
    @Query("UPDATE account SET isArchived = :archived WHERE id = :id")
    suspend fun setAccountArchived(id: Long, archived: Boolean)

    @Query("SELECT COALESCE(SUM(initialBalance), 0) FROM account WHERE isArchived = 0")
    fun observeInitialBalanceTotal(): Flow<Long>

    // ---------- 分类 ----------

    /**
     * 分类按 sortOrder 排序，但系统兜底分类「其他 / 其他收入」固定排在最后：
     * 用户自定义分类的 sortOrder 为 999，历史数据中「其他」是 9，单靠 sortOrder 会排在自定义分类之前。
     */
    @Query(
        "SELECT * FROM category WHERE kind = :kind " +
            "ORDER BY CASE WHEN parentId IS NULL AND name IN ('其他', '其他收入') THEN 1 ELSE 0 END ASC, " +
            "sortOrder ASC, id ASC",
    )
    fun observeCategories(kind: TransactionKind): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category ORDER BY kind ASC, sortOrder ASC, id ASC")
    suspend fun getCategories(): List<CategoryEntity>

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun getCategory(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    /** 删除分类前把其子分类挂到目标分类，避免级联删除 */
    @Query("UPDATE category SET parentId = :targetId WHERE parentId = :deletedId")
    suspend fun moveChildren(deletedId: Long, targetId: Long?)

    /** 删除分类前把历史流水迁移到「其他」分类，不丢数据 */
    @Query("UPDATE transactions SET categoryId = :targetId WHERE categoryId = :deletedId")
    suspend fun moveTransactions(deletedId: Long, targetId: Long?)
}
