package com.local.lifebook.feature.reading.domain

import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.model.BookStatus

fun BookStatus.label(): String = when (this) {
    BookStatus.WANT_TO_READ -> "想读"
    BookStatus.READING -> "在读"
    BookStatus.FINISHED -> "已读"
}

/** 书架条目：书籍 + 摘录条数 */
data class ReadingBookItem(
    val book: BookEntity,
    val excerptCount: Int,
)

/** 标签以逗号分隔存放在字符串字段里，这里统一解析与序列化 */
object ReadingTags {

    private val separators = charArrayOf(',', '，', ';', '；')

    fun parse(raw: String): List<String> = raw
        .split(*separators)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    fun join(tags: List<String>): String = tags
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(",")
}

/** 分享摘录时的纯文本：原文 + 我的笔记 */
fun ExcerptEntity.toShareText(): String = buildString {
    append(content)
    if (note.isNotBlank()) {
        append("\n\n我的笔记：")
        append(note)
    }
}
