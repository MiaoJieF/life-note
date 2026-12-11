package com.local.lifebook.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.local.lifebook.core.model.FocusMode
import kotlinx.serialization.Serializable

/**
 * 专注记录。计时开始即写入，结束后回填 endedAt / actualSeconds。
 * startedAt、endedAt 均为 epochMillis。
 */
@Serializable
@Entity(
    tableName = "focus_session",
    indices = [Index("startedAt"), Index("habitId"), Index("taskId")],
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long? = null,
    val plannedMinutes: Int,
    val actualSeconds: Int = 0,
    val mode: FocusMode,
    val taskId: Long? = null,
    val habitId: Long? = null,
    val soundId: String? = null,
    val completed: Boolean = false,
)
