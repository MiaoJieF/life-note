package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.TransactionKind
import kotlinx.coroutines.flow.Flow

/**
 * 流水读写。金额均为分，时间均为 epochMillis。
 * 除草稿专用查询外，其余查询一律排除 isDraft = 1 的流水，避免未确认账单污染统计与余额。
 */
@Dao
interface TransactionDao {

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query(
        "SELECT * FROM transactions WHERE ledgerId = :ledgerId AND isDraft = 0 " +
            "AND occurredAt >= :from AND occurredAt < :to ORDER BY occurredAt DESC, id DESC",
    )
    fun observeInRange(ledgerId: Long, from: Long, to: Long): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE isDraft = 0 " +
            "AND occurredAt >= :from AND occurredAt < :to ORDER BY occurredAt DESC, id DESC",
    )
    fun observeAllInRange(from: Long, to: Long): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE categoryId = :categoryId AND isDraft = 0 " +
            "ORDER BY occurredAt DESC",
    )
    fun observeByCategory(categoryId: Long): Flow<List<TransactionEntity>>

    /** 全量已入账流水，按时间倒序，用于独立搜索页跨月份检索。 */
    @Query("SELECT * FROM transactions WHERE isDraft = 0 ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE isDraft = 0 " +
            "AND occurredAt >= :from AND occurredAt < :to " +
            "AND note LIKE '%' || :keyword || '%' ORDER BY occurredAt DESC",
    )
    fun searchByNote(keyword: String, from: Long, to: Long): Flow<List<TransactionEntity>>

    /** 区间内某方向的合计金额（分） */
    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
            "WHERE kind = :kind AND isDraft = 0 AND occurredAt >= :from AND occurredAt < :to",
    )
    fun observeSumByKind(kind: TransactionKind, from: Long, to: Long): Flow<Long>

    /** 按方向分组的合计，用于统计页一次取回支出与收入 */
    @Query(
        "SELECT kind AS kind, COALESCE(SUM(amount), 0) AS total FROM transactions " +
            "WHERE isDraft = 0 AND occurredAt >= :from AND occurredAt < :to GROUP BY kind",
    )
    fun observeKindTotals(from: Long, to: Long): Flow<List<KindTotal>>

    /** 按分类分组的合计，用于分类占比环形图 */
    @Query(
        "SELECT categoryId AS categoryId, COALESCE(SUM(amount), 0) AS total FROM transactions " +
            "WHERE kind = :kind AND isDraft = 0 AND occurredAt >= :from AND occurredAt < :to " +
            "GROUP BY categoryId",
    )
    fun observeCategoryTotals(kind: TransactionKind, from: Long, to: Long): Flow<List<CategoryTotal>>

    /** 各账户的净变动：收入为正、支出为负，用于账户余额 */
    @Query(
        "SELECT accountId AS accountId, " +
            "COALESCE(SUM(CASE WHEN kind = 'INCOME' THEN amount ELSE -amount END), 0) AS delta " +
            "FROM transactions WHERE isDraft = 0 GROUP BY accountId",
    )
    fun observeAccountDeltas(): Flow<List<AccountDelta>>

    // ---------- 周期账单生成的草稿 ----------

    @Query("SELECT * FROM transactions WHERE isDraft = 1 ORDER BY occurredAt DESC, id DESC")
    fun observeDrafts(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE isDraft = 1")
    fun observeDraftCount(): Flow<Int>

    @Query("UPDATE transactions SET isDraft = 0 WHERE id = :id")
    suspend fun confirmDraft(id: Long)

    /** 只允许删除草稿，避免误删已入账流水 */
    @Query("DELETE FROM transactions WHERE id = :id AND isDraft = 1")
    suspend fun discardDraft(id: Long)

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int
}

data class KindTotal(val kind: TransactionKind, val total: Long)

data class CategoryTotal(val categoryId: Long?, val total: Long)

data class AccountDelta(val accountId: Long, val delta: Long)
