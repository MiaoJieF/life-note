package com.local.lifebook.feature.reading.domain

import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity

/**
 * 单本书（来源）的 Markdown 导出。4.0 里来源只保留标题，不再输出旧版的作者/状态/评分，
 * 摘录附带我的笔记与标签，便于直接粘贴到任何笔记软件：
 *
 * ```
 * # 书名
 *
 * ## 摘录 1（P.32 · 第三章）
 * > 原文段落……
 *
 * 我的笔记：……
 *
 * 标签：#专注 #阅读
 * ```
 */
object MarkdownExporter {

    fun build(book: BookEntity, excerpts: List<ExcerptEntity>): String {
        val builder = StringBuilder()
        builder.append("# ").append(book.title.trim().ifBlank { "未分类" }).append("\n\n")

        excerpts.forEachIndexed { index, excerpt ->
            val location = listOf(excerpt.page.trim(), excerpt.chapter.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" · ")
            builder.append("## 摘录 ").append(index + 1)
            if (location.isNotEmpty()) {
                builder.append("（").append(location).append("）")
            }
            builder.append('\n')
            excerpt.content.trimEnd().lines().forEach { line ->
                builder.append("> ").append(line).append('\n')
            }
            builder.append('\n')
            if (excerpt.note.isNotBlank()) {
                builder.append("我的笔记：").append(excerpt.note.trim()).append("\n\n")
            }
            val tags = ReadingTags.parse(excerpt.tags)
            if (tags.isNotEmpty()) {
                builder.append("标签：").append(tags.joinToString(" ") { "#$it" }).append("\n\n")
            }
        }
        return builder.toString().trimEnd() + "\n"
    }

    fun stars(rating: Int): String {
        val safe = rating.coerceIn(0, 5)
        if (safe == 0) return "未评分"
        return "★".repeat(safe) + "☆".repeat(5 - safe)
    }
}
