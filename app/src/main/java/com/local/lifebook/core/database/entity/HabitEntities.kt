package com.local.lifebook.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.local.lifebook.core.model.HabitFrequency
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "habit")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String = "",
    val color: Int = 0,
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    /** 每次打卡的目标次数（如喝水 8 杯） */
    val targetCount: Int = 1,
    /** 指定周几时使用，位 0 为周一，位 6 为周日 */
    val weekdaysMask: Int = 0,
    val startDate: Long,
    /** 提醒时间，0..1439 分钟；为空表示不提醒 */
    val remindTime: Int? = null,
    val note: String = "",
    val archived: Boolean = false,
)

/**
 * 打卡记录。(habitId, date) 唯一，补写同一天视为更新当天次数。
 * date 为 epochDay（LocalDate），补卡记录 isMakeup = true，不计入「完美连续」。
 */
@Serializable
@Entity(
    tableName = "habit_record",
    indices = [
        Index(value = ["habitId", "date"], unique = true),
        Index("date"),
    ],
)
data class HabitRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val date: Long,
    val count: Int = 1,
    val note: String = "",
    val isMakeup: Boolean = false,
)
