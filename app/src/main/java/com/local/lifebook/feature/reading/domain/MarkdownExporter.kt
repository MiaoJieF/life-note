package com.local.lifebook.feature.reading.domain

import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity

/**
 * 单本书的 Markdown 导出。格式固定，便于用户直接粘贴到任何笔记软件：
 *
 * ```
 * # 书名
 * 作者：XXX ｜ 状态：在读 ｜ 评分：★★★★☆
 *
 * ## 摘录 1（P.32 · 第三章）
 * > 原文段落……
 *
 * 我的笔记：……
 * ```
 */
object MarkdownExporter {

    fun build(book: BookEntity, excerpts: List<ExcerptEntity>): String {
        val builder = StringBuilder()
        builder.append("# ").append(book.title.trim()).append('\n')
        builder.append("作者：").append(book.author.trim().ifBlank { "未填写" })
            .append(" ｜ 状态：").append(book.status.label())
            .append(" ｜ 评分：").append(stars(book.rating))
            .append("\n\n")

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
        }
        return builder.toString().trimEnd() + "\n"
    }

    fun stars(rating: Int): String {
        val safe = rating.coerceIn(0, 5)
        if (safe == 0) return "未评分"
        return "★".repeat(safe) + "☆".repeat(5 - safe)
    }
}
