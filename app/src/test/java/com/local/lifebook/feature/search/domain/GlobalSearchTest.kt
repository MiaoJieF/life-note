package com.local.lifebook.feature.search.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TodoEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 全局搜索：空关键词、多字段匹配、分组顺序、结果上限与跳转目标。 */
class GlobalSearchTest {

    private fun todo(id: Long, title: String, note: String = "", tags: String = "") = TodoEntity(
        id = id,
        listId = 1L,
        title = title,
        note = note,
        tags = tags,
    )

    private fun schedule(id: Long, title: String, location: String = "") = ScheduleEntity(
        id = id,
        title = title,
        startAt = 1_750_000_000_000L,
        location = location,
    )

    private fun diary(id: Long, title: String, content: String) = DiaryEntity(
        id = id,
        date = 20_600L,
        title = title,
        content = content,
    )

    private fun anniversary(id: Long, title: String, note: String = "") = AnniversaryEntity(
        id = id,
        title = title,
        targetDate = 20_600L,
        note = note,
    )

    private fun book(id: Long, title: String, author: String = "") = BookEntity(
        id = id,
        title = title,
        author = author,
    )

    private fun excerpt(id: Long, bookId: Long, content: String, note: String = "") = ExcerptEntity(
        id = id,
        bookId = bookId,
        content = content,
        note = note,
        createdAt = 100L,
        updatedAt = 100L,
    )

    @Test
    fun blankQueryReturnsNoGroups() {
        val input = SearchInput(todos = listOf(todo(1, "买牛奶")))
        assertTrue(GlobalSearch.search("   ", input).isEmpty())
        assertTrue(GlobalSearch.search("", input).isEmpty())
    }

    @Test
    fun matchesTodoTitleNoteAndTagsIgnoringCase() {
        val input = SearchInput(
            todos = listOf(
                todo(1, "Buy Milk"),
                todo(2, "写周报", note = "记得提到 MILK 项目"),
                todo(3, "无关任务"),
            ),
        )

        val hits = GlobalSearch.search("milk", input).single().hits

        assertEquals(listOf(1L, 2L), hits.map { (it.target as SearchTarget.Todo).id })
    }

    @Test
    fun groupsFollowFixedCategoryOrder() {
        val input = SearchInput(
            todos = listOf(todo(1, "生日礼物")),
            schedules = listOf(schedule(2, "生日聚餐")),
            diaries = listOf(diary(3, "今天", "参加了生日聚会")),
            anniversaries = listOf(anniversary(4, "妈妈生日")),
            books = listOf(book(5, "生日故事")),
            excerpts = listOf(excerpt(6, 5, "生日那天很热闹")),
        )

        val groups = GlobalSearch.search("生日", input)

        assertEquals(
            listOf(
                SearchCategory.TODO,
                SearchCategory.SCHEDULE,
                SearchCategory.DIARY,
                SearchCategory.ANNIVERSARY,
                SearchCategory.BOOK,
                SearchCategory.EXCERPT,
            ),
            groups.map { it.category },
        )
    }

    @Test
    fun excerptHitCarriesBookTitleAndTarget() {
        val input = SearchInput(
            books = listOf(book(7, "活着")),
            excerpts = listOf(excerpt(8, 7, "人是为了活着本身而活着")),
        )

        val hit = GlobalSearch.search("活着", input)
            .first { it.category == SearchCategory.EXCERPT }
            .hits
            .first()

        assertTrue(hit.subtitle.contains("活着"))
        assertEquals(SearchTarget.Excerpt(bookId = 7, excerptId = 8), hit.target)
    }

    @Test
    fun diaryContentIsSearchable() {
        val input = SearchInput(
            diaries = listOf(diary(9, "周末", "去公园看了樱花")),
        )

        val hit = GlobalSearch.search("樱花", input).single().hits.single()

        assertEquals(SearchCategory.DIARY, hit.category)
        assertEquals(SearchTarget.Diary(9), hit.target)
        assertTrue(hit.subtitle.contains("樱花"))
    }

    @Test
    fun resultCountIsLimitedPerCategory() {
        val todos = (1L..25L).map { todo(it, "任务$it") }

        val hits = GlobalSearch.search("任务", SearchInput(todos = todos)).single().hits

        assertEquals(20, hits.size)
    }
}
