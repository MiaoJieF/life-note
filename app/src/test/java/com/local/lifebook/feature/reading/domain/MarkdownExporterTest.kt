package com.local.lifebook.feature.reading.domain

import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.model.BookStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/** Markdown 导出格式固定，保证可预期、可直接粘贴。 */
class MarkdownExporterTest {

    @Test
    fun build_matchesFixedFormat() {
        val book = BookEntity(
            id = 1L,
            title = "深度工作",
            author = "卡尔·纽波特",
            status = BookStatus.READING,
            rating = 4,
        )
        val excerpts = listOf(
            excerpt(
                id = 1L,
                content = "专注是一种稀缺能力\n需要刻意练习",
                note = "很有启发",
                page = "P.32",
                chapter = "第三章",
                tags = "专注,阅读",
            ),
            excerpt(id = 2L, content = "第二段原文"),
        )

        val expected = """
            # 深度工作

            ## 摘录 1（P.32 · 第三章）
            > 专注是一种稀缺能力
            > 需要刻意练习

            我的笔记：很有启发

            标签：#专注 #阅读

            ## 摘录 2
            > 第二段原文
        """.trimIndent() + "\n"

        assertEquals(expected, MarkdownExporter.build(book, excerpts))
    }

    @Test
    fun build_withoutExcerpts_endsAfterHeader() {
        val book = BookEntity(title = "空书", author = "", status = BookStatus.FINISHED, rating = 0)
        val expected = "# 空书\n"
        assertEquals(expected, MarkdownExporter.build(book, emptyList()))
        assertEquals("# 未分类\n", MarkdownExporter.build(BookEntity(title = "  "), emptyList()))
    }

    @Test
    fun stars_formatsRatingRange() {
        assertEquals("未评分", MarkdownExporter.stars(0))
        assertEquals("★★★☆☆", MarkdownExporter.stars(3))
        assertEquals("★★★★★", MarkdownExporter.stars(9))
        assertEquals("未评分", MarkdownExporter.stars(-2))
    }

    private fun excerpt(
        id: Long,
        content: String,
        note: String = "",
        page: String = "",
        chapter: String = "",
        tags: String = "",
    ) = ExcerptEntity(
        id = id,
        bookId = 1L,
        content = content,
        note = note,
        page = page,
        chapter = chapter,
        tags = tags,
        createdAt = 0L,
        updatedAt = 0L,
    )
}
