package com.local.lifebook.core.database

import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.model.BookStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingDaoTest : RoomTestBase() {

    private fun excerpt(bookId: Long, content: String, note: String = "") = ExcerptEntity(
        bookId = bookId,
        content = content,
        note = note,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )

    @Test
    fun ftsSearch_matchesContentAndNote() = runTest {
        val dao = db.readingDao()
        val bookId = dao.upsertBook(BookEntity(title = "Walden", author = "Thoreau", status = BookStatus.READING))
        dao.insertExcerpt(excerpt(bookId, content = "The quiet library at dusk", note = "calm"))
        dao.insertExcerpt(excerpt(bookId, content = "Morning walk by the pond", note = "routine"))

        assertEquals(1, dao.searchExcerpts("library").size)
        assertEquals(1, dao.searchExcerpts("routine").size)
        assertTrue(dao.searchExcerpts("not-exist-at-all").isEmpty())
    }

    @Test
    fun deleteBookWithExcerpts_keepsOtherBooks() = runTest {
        val dao = db.readingDao()
        val first = dao.upsertBook(BookEntity(title = "A"))
        val second = dao.upsertBook(BookEntity(title = "B"))
        dao.insertExcerpt(excerpt(first, content = "alpha"))
        dao.insertExcerpt(excerpt(second, content = "beta"))

        dao.deleteExcerptsOfBook(first)
        dao.deleteBook(dao.getBook(first)!!)

        assertEquals(null, dao.getBook(first))
        assertEquals(1, dao.countExcerpts())
        assertEquals(1, dao.observeBooks().first().size)
    }
}
