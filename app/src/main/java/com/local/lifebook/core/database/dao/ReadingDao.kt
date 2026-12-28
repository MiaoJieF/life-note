package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.BookExcerptCount
import com.local.lifebook.core.database.entity.ExcerptEntity
import kotlinx.coroutines.flow.Flow

/** 书籍与摘录读写，含 FTS 全文检索 */
@Dao
interface ReadingDao {

    // ---------- 书籍 ----------

    @Query("SELECT * FROM book ORDER BY status ASC, id DESC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM book WHERE status = :status ORDER BY id DESC")
    fun observeBooksByStatus(status: com.local.lifebook.core.model.BookStatus): Flow<List<BookEntity>>

    @Query("SELECT * FROM book WHERE id = :id")
    suspend fun getBook(id: Long): BookEntity?

    @Query("SELECT * FROM book ORDER BY id DESC")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT * FROM book WHERE id = :id")
    fun observeBook(id: Long): Flow<BookEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Query("DELETE FROM excerpt WHERE bookId = :bookId")
    suspend fun deleteExcerptsOfBook(bookId: Long)

    @Query("SELECT COUNT(*) FROM excerpt WHERE bookId = :bookId")
    suspend fun countExcerpts(bookId: Long): Int

    /** 书架一次性拿全部书的摘录条数 */
    @Query("SELECT bookId AS bookId, COUNT(*) AS count FROM excerpt GROUP BY bookId")
    fun observeExcerptCounts(): Flow<List<BookExcerptCount>>

    /** 导出 Markdown 时按时间正序取全部摘录 */
    @Query("SELECT * FROM excerpt WHERE bookId = :bookId ORDER BY createdAt ASC, id ASC")
    suspend fun getExcerptsOfBook(bookId: Long): List<ExcerptEntity>

    // ---------- 摘录 ----------

    @Insert
    suspend fun insertExcerpt(excerpt: ExcerptEntity): Long

    @Update
    suspend fun updateExcerpt(excerpt: ExcerptEntity)

    @Delete
    suspend fun deleteExcerpt(excerpt: ExcerptEntity)

    @Query("SELECT * FROM excerpt WHERE id = :id")
    suspend fun getExcerpt(id: Long): ExcerptEntity?

    @Query("SELECT * FROM excerpt WHERE bookId = :bookId ORDER BY createdAt DESC, id DESC")
    fun observeExcerptsOfBook(bookId: Long): Flow<List<ExcerptEntity>>

    @Query("SELECT * FROM excerpt WHERE bookId = :bookId AND isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavoriteExcerpts(bookId: Long): Flow<List<ExcerptEntity>>

    /** 全部摘录，首页「在读的书」与全局搜索一次取回后在内存中筛选 */
    @Query("SELECT * FROM excerpt ORDER BY createdAt DESC, id DESC")
    fun observeAllExcerpts(): Flow<List<ExcerptEntity>>

    /**
     * 全文检索原文与笔记。query 使用 FTS4 语法（如 "雨声" 或 "雨声*"）。
     * 结果按摘录创建时间倒序，可在界面层再做书籍过滤。
     */
    @Query(
        "SELECT e.* FROM excerpt e JOIN excerpt_fts ON e.id = excerpt_fts.rowid " +
            "WHERE excerpt_fts MATCH :query ORDER BY e.createdAt DESC LIMIT :limit",
    )
    suspend fun searchExcerpts(query: String, limit: Int = 100): List<ExcerptEntity>

    /** 限定书籍的 FTS 检索（书籍详情页搜索框） */
    @Query(
        "SELECT e.* FROM excerpt e JOIN excerpt_fts ON e.id = excerpt_fts.rowid " +
            "WHERE e.bookId = :bookId AND excerpt_fts MATCH :query " +
            "ORDER BY e.createdAt DESC LIMIT :limit",
    )
    suspend fun searchExcerptsInBook(
        query: String,
        bookId: Long,
        limit: Int = 100,
    ): List<ExcerptEntity>

    /**
     * 子串检索，作为中文与 FTS 未命中时的兜底。
     * [pattern] 由上层转义 %、_ 与反斜杠，bookId 为 null 表示全书架。
     */
    @Query(
        "SELECT * FROM excerpt WHERE (:bookId IS NULL OR bookId = :bookId) AND " +
            "(content LIKE '%' || :pattern || '%' ESCAPE '\\' " +
            "OR note LIKE '%' || :pattern || '%' ESCAPE '\\') " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit",
    )
    suspend fun searchExcerptsLike(
        bookId: Long?,
        pattern: String,
        limit: Int = 100,
    ): List<ExcerptEntity>

    @Query("SELECT COUNT(*) FROM excerpt")
    suspend fun countExcerpts(): Int
}
