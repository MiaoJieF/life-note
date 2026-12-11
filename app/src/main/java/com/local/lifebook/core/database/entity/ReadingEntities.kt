package com.local.lifebook.core.database.entity

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.local.lifebook.core.model.BookStatus
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "book",
    indices = [Index("status"), Index("title")],
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String = "",
    /** 本地封面文件路径（filesDir 下），为空时用书名首字色块占位 */
    val coverPath: String? = null,
    val status: BookStatus = BookStatus.WANT_TO_READ,
    /** 0..5 星 */
    val rating: Int = 0,
    val startDate: Long? = null,
    val finishDate: Long? = null,
    val tags: String = "",
    val summary: String = "",
)

/**
 * 摘录：一条记录 = 一段原文 + 一段我的笔记（1:1）。
 * 原文必填，笔记可为空。
 */
@Serializable
@Entity(
    tableName = "excerpt",
    indices = [Index("bookId"), Index("createdAt"), Index("isFavorite")],
)
data class ExcerptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val content: String,
    val note: String = "",
    val page: String = "",
    val chapter: String = "",
    val tags: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

/**
 * 摘录全文索引。Room 通过 contentEntity 自动同步 excerpt 表的 content / note 两列。
 * 注意：FTS4 的 unicode61 分词不切分中文，中文检索方案在 Stage 6 统一处理。
 */
@Entity(tableName = "excerpt_fts")
@Fts4(contentEntity = ExcerptEntity::class)
data class ExcerptFtsEntity(
    val content: String,
    val note: String,
)

/** 书架查询投影：每本书的摘录条数，避免逐本查询 */
data class BookExcerptCount(
    val bookId: Long,
    val count: Int,
)
