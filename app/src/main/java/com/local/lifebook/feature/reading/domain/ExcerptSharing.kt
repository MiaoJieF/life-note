package com.local.lifebook.feature.reading.domain

import android.content.Context
import android.content.Intent
import com.local.lifebook.core.database.entity.ExcerptEntity

/** 单条摘录的分享文本与调用系统分享面板。 */
object ExcerptSharing {

    fun buildShareText(excerpt: ExcerptEntity, bookTitle: String): String {
        val location = listOf(excerpt.page.trim(), excerpt.chapter.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" · ")
        return buildString {
            append("“").append(excerpt.content.trim()).append("”\n")
            append("—— 《").append(bookTitle.trim().ifBlank { "未分类" }).append("》")
            if (location.isNotEmpty()) append(" · ").append(location)
            if (excerpt.note.isNotBlank()) {
                append("\n\n我的笔记：").append(excerpt.note.trim())
            }
            val tags = ReadingTags.parse(excerpt.tags)
            if (tags.isNotEmpty()) {
                append("\n\n").append(tags.joinToString(" ") { "#$it" })
            }
        }
    }

    fun shareText(context: Context, text: String, chooserTitle: String = "分享摘录") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}