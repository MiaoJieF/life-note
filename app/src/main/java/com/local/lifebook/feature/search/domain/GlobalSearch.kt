package com.local.lifebook.feature.search.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.feature.reading.domain.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 全局搜索的六个分区，顺序即界面展示顺序。 */
enum class SearchCategory(val label: String) {
    TODO("待办"),
    SCHEDULE("日程"),
    DIARY("日记"),
    ANNIVERSARY("纪念日"),
    BOOK("书籍"),
    EXCERPT("摘录"),
}

/** 点击搜索结果后要跳转的目标。 */
sealed interface SearchTarget {
    data class Todo(val id: Long) : SearchTarget
    data class Schedule(val id: Long) : SearchTarget
    data class Diary(val id: Long) : SearchTarget
    data class Anniversary(val id: Long) : SearchTarget
    data class Book(val id: Long) : SearchTarget
    data class Excerpt(val bookId: Long, val excerptId: Long) : SearchTarget
}

data class SearchHit(
    val key: String,
    val category: SearchCategory,
    val title: String,
    val subtitle: String,
    val target: SearchTarget,
)

data class SearchGroup(
    val category: SearchCategory,
    val hits: List<SearchHit>,
)

/** 一次搜索可用的全部本地数据，由 ViewModel 从各 Repository 汇总。 */
data class SearchInput(
    val todos: List<TodoEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val diaries: List<DiaryEntity> = emptyList(),
    val anniversaries: List<AnniversaryEntity> = emptyList(),
    val books: List<BookEntity> = emptyList(),
    val excerpts: List<ExcerptEntity> = emptyList(),
)

/**
 * 全局搜索：全部在内存中完成，不依赖 FTS 或网络。
 * 中文分词不可靠，这里统一使用不区分大小写的子串匹配，保证「输入任意片段都能命中」。
 */
object GlobalSearch {

    private const val LIMIT_PER_CATEGORY = 20
    private const val SNIPPET_LENGTH = 48

    private val dateFormatter = DateTimeFormatter.ofPattern("M月d日")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val fullDateFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")

    fun search(query: String, input: SearchInput): List<SearchGroup> {
        val keyword = query.trim()
        if (keyword.isEmpty()) return emptyList()

        fun String.hit(): Boolean = contains(keyword, ignoreCase = true)

        val bookTitles = input.books.associate { it.id to it.title }

        val todoHits = input.todos
            .filter { it.title.hit() || it.note.hit() || it.tags.hit() }
            .take(LIMIT_PER_CATEGORY)
            .map { todo ->
                SearchHit(
                    key = "todo-${todo.id}",
                    category = SearchCategory.TODO,
                    title = todo.title,
                    subtitle = buildSubtitle(
                        if (todo.completedAt != null) "已完成" else "未完成",
                        todo.note,
                        tagsText(todo.tags),
                    ),
                    target = SearchTarget.Todo(todo.id),
                )
            }

        val scheduleHits = input.schedules
            .filter { it.title.hit() || it.location.hit() || it.note.hit() }
            .take(LIMIT_PER_CATEGORY)
            .map { schedule ->
                SearchHit(
                    key = "schedule-${schedule.id}",
                    category = SearchCategory.SCHEDULE,
                    title = schedule.title,
                    subtitle = buildSubtitle(
                        scheduleTimeText(schedule),
                        schedule.location,
                        schedule.note,
                    ),
                    target = SearchTarget.Schedule(schedule.id),
                )
            }

        val diaryHits = input.diaries
            .filter { it.title.hit() || it.content.hit() || it.tags.hit() }
            .take(LIMIT_PER_CATEGORY)
            .map { diary ->
                SearchHit(
                    key = "diary-${diary.id}",
                    category = SearchCategory.DIARY,
                    title = diary.title.ifBlank { "无标题日记" },
                    subtitle = buildSubtitle(
                        LocalDate.ofEpochDay(diary.date).format(fullDateFormatter),
                        diary.content.snippet(),
                        tagsText(diary.tags),
                    ),
                    target = SearchTarget.Diary(diary.id),
                )
            }

        val anniversaryHits = input.anniversaries
            .filter { it.title.hit() || it.note.hit() }
            .take(LIMIT_PER_CATEGORY)
            .map { anniversary ->
                SearchHit(
                    key = "anniversary-${anniversary.id}",
                    category = SearchCategory.ANNIVERSARY,
                    title = anniversary.title,
                    subtitle = buildSubtitle(
                        LocalDate.ofEpochDay(anniversary.targetDate).format(fullDateFormatter),
                        anniversary.note,
                    ),
                    target = SearchTarget.Anniversary(anniversary.id),
                )
            }

        val bookHits = input.books
            .filter { it.title.hit() || it.author.hit() || it.summary.hit() || it.tags.hit() }
            .take(LIMIT_PER_CATEGORY)
            .map { book ->
                SearchHit(
                    key = "book-${book.id}",
                    category = SearchCategory.BOOK,
                    title = book.title,
                    subtitle = buildSubtitle(
                        book.status.label(),
                        book.author,
                        book.summary.snippet(),
                    ),
                    target = SearchTarget.Book(book.id),
                )
            }

        val excerptHits = input.excerpts
            .filter {
                it.content.hit() || it.note.hit() || it.page.hit() ||
                    it.chapter.hit() || it.tags.hit()
            }
            .take(LIMIT_PER_CATEGORY)
            .map { excerpt ->
                SearchHit(
                    key = "excerpt-${excerpt.id}",
                    category = SearchCategory.EXCERPT,
                    title = excerpt.content.snippet(32),
                    subtitle = buildSubtitle(
                        bookTitles[excerpt.bookId] ?: "未知书籍",
                        excerpt.page.takeIf { page -> page.isNotBlank() }?.let { "第 $it 页" },
                        excerpt.note.snippet(),
                    ),
                    target = SearchTarget.Excerpt(excerpt.bookId, excerpt.id),
                )
            }

        return listOf(
            SearchGroup(SearchCategory.TODO, todoHits),
            SearchGroup(SearchCategory.SCHEDULE, scheduleHits),
            SearchGroup(SearchCategory.DIARY, diaryHits),
            SearchGroup(SearchCategory.ANNIVERSARY, anniversaryHits),
            SearchGroup(SearchCategory.BOOK, bookHits),
            SearchGroup(SearchCategory.EXCERPT, excerptHits),
        ).filter { it.hits.isNotEmpty() }
    }

    private fun scheduleTimeText(schedule: ScheduleEntity): String {
        val date = Instant.ofEpochMilli(schedule.startAt).atZone(ZoneId.systemDefault())
        val day = date.format(dateFormatter)
        return if (schedule.allDay) {
            "$day 全天"
        } else {
            "$day ${date.format(timeFormatter)}"
        }
    }

    private fun buildSubtitle(vararg parts: String?): String = parts
        .mapNotNull { it?.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" · ")

    private fun tagsText(raw: String): String =
        raw.split(',', '，')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ") { "#$it" }

    private fun String.snippet(maxLength: Int = SNIPPET_LENGTH): String {
        val singleLine = replace('\n', ' ').replace('\r', ' ').trim()
        return if (singleLine.length <= maxLength) singleLine else singleLine.take(maxLength) + "…"
    }
}
