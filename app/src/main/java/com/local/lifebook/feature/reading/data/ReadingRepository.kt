package com.local.lifebook.feature.reading.data

import androidx.room.withTransaction
import com.local.lifebook.core.database.LifeBookDatabase
import com.local.lifebook.core.database.dao.ReadingDao
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.feature.reading.domain.ExcerptSearch
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class ReadingRepository @Inject constructor(
    private val database: LifeBookDatabase,
    private val readingDao: ReadingDao,
) {

    val books: Flow<List<BookEntity>> = readingDao.observeBooks()

    /** bookId → 摘录条数，书架一次拿全 */
    val excerptCounts: Flow<Map<Long, Int>> = readingDao.observeExcerptCounts()
        .map { rows -> rows.associate { it.bookId to it.count } }

    /** 全部摘录，首页展示最近摘录、全局搜索做内存匹配 */
    val allExcerpts: Flow<List<ExcerptEntity>> = readingDao.observeAllExcerpts()

    fun booksByStatus(status: BookStatus): Flow<List<BookEntity>> =
        readingDao.observeBooksByStatus(status)

    fun book(id: Long): Flow<BookEntity?> = readingDao.observeBook(id)

    suspend fun bookSnapshot(id: Long): BookEntity? = readingDao.getBook(id)

    suspend fun booksSnapshotList(): List<BookEntity> = readingDao.getAllBooks()

    suspend fun saveBook(book: BookEntity): Long = readingDao.upsertBook(book)

    /** 删除书籍与它的全部摘录，放在同一事务里，避免删一半 */
    suspend fun deleteBookWithExcerpts(book: BookEntity) {
        database.withTransaction {
            readingDao.deleteExcerptsOfBook(book.id)
            readingDao.deleteBook(book)
        }
    }

    /**
     * 把 [sourceId] 的全部摘录合并到 [targetId]，再删除来源本身。
     * 摘录移动与来源删除同一事务，避免中间失败丢数据。
     */
    suspend fun mergeBookInto(sourceId: Long, targetId: Long) {
        if (sourceId == targetId) return
        database.withTransaction {
            val source = readingDao.getBook(sourceId) ?: return@withTransaction
            val moved = readingDao.getExcerptsOfBook(sourceId)
            val now = System.currentTimeMillis()
            moved.forEach { excerpt ->
                readingDao.updateExcerpt(excerpt.copy(bookId = targetId, updatedAt = now))
            }
            readingDao.deleteBook(source)
        }
    }

    /**
     * 只删除来源，不删摘录：摘录转移到已有「未分类」来源；
     * 若没有则新建一个「未分类」来源承接。
     */
    suspend fun deleteBookKeepingExcerpts(book: BookEntity) {
        database.withTransaction {
            val uncategorized = readingDao.getAllBooks()
                .firstOrNull { it.id != book.id && it.title.trim() == UNCATEGORIZED_TITLE }
            val targetId = uncategorized?.id
                ?: readingDao.upsertBook(BookEntity(title = UNCATEGORIZED_TITLE))
            val moved = readingDao.getExcerptsOfBook(book.id)
            val now = System.currentTimeMillis()
            moved.forEach { excerpt ->
                readingDao.updateExcerpt(excerpt.copy(bookId = targetId, updatedAt = now))
            }
            readingDao.deleteBook(book)
        }
    }

    fun excerptCount(bookId: Long): Flow<Int> =
        readingDao.observeExcerptsOfBook(bookId).map { it.size }

    fun excerptsOfBook(bookId: Long): Flow<List<ExcerptEntity>> = readingDao.observeExcerptsOfBook(bookId)

    fun favoriteExcerpts(bookId: Long): Flow<List<ExcerptEntity>> =
        readingDao.observeFavoriteExcerpts(bookId)

    suspend fun saveExcerpt(excerpt: ExcerptEntity): Long =
        if (excerpt.id == 0L) {
            readingDao.insertExcerpt(excerpt)
        } else {
            readingDao.updateExcerpt(excerpt)
            excerpt.id
        }

    suspend fun excerpt(id: Long): ExcerptEntity? = readingDao.getExcerpt(id)

    suspend fun deleteExcerpt(excerpt: ExcerptEntity) = readingDao.deleteExcerpt(excerpt)

    suspend fun excerptsForExport(bookId: Long): List<ExcerptEntity> =
        readingDao.getExcerptsOfBook(bookId)

    /**
     * 全文检索原文与笔记。英文/数字走 FTS 前缀检索；
     * 中文（unicode61 不分词）或 FTS 无结果时回退到 LIKE 子串匹配。
     * [bookId] 为 null 时检索全书架。
     */
    suspend fun search(query: String, bookId: Long? = null): List<ExcerptEntity> {
        val keyword = query.trim()
        if (keyword.isEmpty()) return emptyList()

        val ftsQuery = ExcerptSearch.toFtsQuery(keyword)
        if (ftsQuery != null) {
            val ftsResults = runCatching {
                if (bookId == null) {
                    readingDao.searchExcerpts(ftsQuery)
                } else {
                    readingDao.searchExcerptsInBook(ftsQuery, bookId)
                }
            }.getOrNull()
            if (!ftsResults.isNullOrEmpty()) return ftsResults
        }
        return readingDao.searchExcerptsLike(bookId, ExcerptSearch.likePattern(keyword))
    }

    private companion object {
        const val UNCATEGORIZED_TITLE = "未分类"
    }
}
