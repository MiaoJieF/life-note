package com.local.lifebook.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.TodoPriority
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "todo_list")
data class TodoListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int = 0,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(
    tableName = "todo",
    indices = [Index("listId"), Index("dueAt"), Index("parentId"), Index("completedAt")],
)
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val title: String,
    val note: String = "",
    /** 截止时间 epochMillis，可为空 */
    val dueAt: Long? = null,
    val remindAt: Long? = null,
    val priority: TodoPriority = TodoPriority.NONE,
    val repeatRule: RepeatRule? = null,
    /** 逗号分隔的标签，与日记保持一致 */
    @ColumnInfo(defaultValue = "''")
    val tags: String = "",
    /** 子任务指向父任务 */
    val parentId: Long? = null,
    val completedAt: Long? = null,
    val sortOrder: Int = 0,
)

@Serializable
@Entity(tableName = "schedule", indices = [Index("startAt"), Index("endAt")])
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startAt: Long,
    val endAt: Long? = null,
    val allDay: Boolean = false,
    val location: String = "",
    val note: String = "",
    val color: Int = 0,
    /** 提前多少分钟提醒，0 表示准时，负数表示不提醒 */
    val remindMinutes: Int = 0,
    val repeatRule: RepeatRule? = null,
)

@Serializable
@Entity(tableName = "diary", indices = [Index("date")])
data class DiaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** epochDay，一天可以写多篇 */
    val date: Long,
    val title: String = "",
    val content: String = "",
    /** 心情 1..5，空表示未选 */
    val mood: Int? = null,
    /** 天气为手动选择，不联网获取 */
    val weather: Int? = null,
    val imagePaths: List<String> = emptyList(),
    val tags: String = "",
)

@Serializable
@Entity(tableName = "tag", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int = 0,
)
