package com.local.lifebook

import com.local.lifebook.core.database.RoomTestBase
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.feature.reading.ExcerptFeedItem
import com.local.lifebook.feature.reading.buildFeaturedDeck
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.reading.domain.ExcerptSharing
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** P2 摘录增强：重温一句权重轮换、分享文本与来源合并/删除策略。 */
class LifeBookP2Test {

    private fun item(id: Long, favorite: Boolean, createdAt: Long = id) = ExcerptFeedItem(
        excerpt = ExcerptEntity(
            id = id,
            bookId = 1L,
            content = "句子$id",
            isFavorite = favorite,
            createdAt = createdAt,
            updatedAt = createdAt,
        ),
        bookTitle = "书",
    )

    @Test
    fun featuredDeck_weightsFavoritesTwiceAndAvoidsAdjacentRepeat() {
        val favorites = listOf(item(1, true, createdAt = 100), item(2, true, createdAt = 90))
        val others = listOf(item(3, false, createdAt = 95), item(4, false, createdAt = 80))
        val deck = buildFeaturedDeck(favorites + others)

        assertEquals(listOf(1L, 2L), favorites.map { it.excerpt.id })
        // 收藏各 2 次、普通各 1 次
        assertEquals(6, deck.size)
        assertEquals(2, deck.count { it.excerpt.id == 1L })
        assertEquals(2, deck.count { it.excerpt.id == 2L })
        assertEquals(1, deck.count { it.excerpt.id == 3L })
        assertEquals(1, deck.count { it.excerpt.id == 4L })
        // 相邻不重复、首尾不相同，翻到下一句不会连续看到同一句
        deck.zipWithNext().forEach { (a, b) -> assertNotEquals(a.excerpt.id, b.excerpt.id) }
        assertNotEquals(deck.first().excerpt.id, deck.last().excerpt.id)
    }

    @Test
    fun featuredDeck_withoutFavorites_keepsAllOnceInNewestOrder() {
        val deck = buildFeaturedDeck(
            listOf(item(1, false, createdAt = 10), item(2, false, createdAt = 30), item(3, false, createdAt = 20)),
        )
        assertEquals(listOf(2L, 3L, 1L), deck.map { it.excerpt.id })
        assertTrue(buildFeaturedDeck(emptyList()).isEmpty())
    }

    @Test
    fun featuredDeck_singleFavoriteOrSingleItem_neverRepeatsAdjacent() {
        val single = listOf(item(1, true))
        assertEquals(listOf(1L), buildFeaturedDeck(single).map { it.excerpt.id })

        val favoritesOnly = buildFeaturedDeck(listOf(item(1, true), item(2, true)))
        assertEquals(listOf(2L, 1L, 2L, 1L), favoritesOnly.map { it.excerpt.id })
        favoritesOnly.zipWithNext().forEach { (a, b) -> assertNotEquals(a.excerpt.id, b.excerpt.id) }
    }

    @Test
    fun buildShareText_includesQuoteSourceNoteAndTags() {
        val excerpt = ExcerptEntity(
            bookId = 1L,
            content = "  注意力是一种被低估的财富。 ",
            note = " 用在专注页。 ",
            page = "P.42",
            chapter = "第三章",
            tags = "专注, 阅读，专注",
            createdAt = 1L,
            updatedAt = 1L,
        )
        val text = ExcerptSharing.buildShareText(excerpt, "深度工作")

        assertEquals(
            "“注意力是一种被低估的财富。”\n" +
                "—— 《深度工作》 · P.42 · 第三章\n\n" +
                "我的笔记：用在专注页。\n\n" +
                "#专注 #阅读",
            text,
        )
    }

    @Test
    fun buildShareText_minimalExcerptFallsBackToUncategorized() {
        val excerpt = ExcerptEntity(bookId = 1L, content = "一句话", createdAt = 1L, updatedAt = 1L)
        val text = ExcerptSharing.buildShareText(excerpt, "  ")
        assertEquals("“一句话”\n—— 《未分类》", text)
        assertFalse(text.contains("我的笔记"))
        assertFalse(text.contains("#"))
    }
}

/** 来源合并与“保留摘录删除来源”的事务行为。 */
class ReadingRepositoryP2Test : RoomTestBase() {

    private fun excerpt(bookId: Long, content: String) = ExcerptEntity(
        bookId = bookId,
        content = content,
        createdAt = 1_000L,
        updatedAt = 1_000L,
    )

    @Test
    fun mergeBookInto_movesExcerptsAndDeletesSource() = runTest {
        val dao = db.readingDao()
        val repository = ReadingRepository(db, dao)
        val source = dao.upsertBook(BookEntity(title = "来源"))
        val target = dao.upsertBook(BookEntity(title = "目标"))
        dao.insertExcerpt(excerpt(source, "a"))
        dao.insertExcerpt(excerpt(source, "b"))
        dao.insertExcerpt(excerpt(target, "c"))

        repository.mergeBookInto(source, target)

        assertNull(dao.getBook(source))
        assertEquals(listOf("a", "b", "c"), dao.getExcerptsOfBook(target).map { it.content }.sorted())
        assertEquals(3, dao.countExcerpts())
    }

    @Test
    fun mergeBookIntoSelf_isNoOp() = runTest {
        val dao = db.readingDao()
        val repository = ReadingRepository(db, dao)
        val source = dao.upsertBook(BookEntity(title = "来源"))
        dao.insertExcerpt(excerpt(source, "a"))

        repository.mergeBookInto(source, source)

        assertEquals("来源", dao.getBook(source)?.title)
        assertEquals(1, dao.countExcerpts())
    }

    @Test
    fun deleteBookKeepingExcerpts_createsUncategorizedAndReusesIt() = runTest {
        val dao = db.readingDao()
        val repository = ReadingRepository(db, dao)
        val first = dao.upsertBook(BookEntity(title = "书一"))
        val second = dao.upsertBook(BookEntity(title = "书二"))
        dao.insertExcerpt(excerpt(first, "a"))
        dao.insertExcerpt(excerpt(second, "b"))

        repository.deleteBookKeepingExcerpts(dao.getBook(first)!!)

        assertNull(dao.getBook(first))
        assertEquals(2, dao.countExcerpts())
        val uncategorized = dao.getAllBooks().firstOrNull { it.title == "未分类" }
        assertTrue(uncategorized != null)
        assertEquals(listOf("a"), dao.getExcerptsOfBook(uncategorized!!.id).map { it.content })

        repository.deleteBookKeepingExcerpts(dao.getBook(second)!!)

        assertNull(dao.getBook(second))
        assertEquals(1, dao.getAllBooks().count { it.title == "未分类" })
        val targetId = dao.getAllBooks().first { it.title == "未分类" }.id
        assertEquals(listOf("a", "b"), dao.getExcerptsOfBook(targetId).map { it.content }.sorted())
        assertEquals(2, dao.countExcerpts())
    }
}