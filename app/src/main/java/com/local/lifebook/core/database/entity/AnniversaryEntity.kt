package com.local.lifebook.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import kotlinx.serialization.Serializable

/**
 * 纪念日。公历事件用 targetDate（epochDay），农历事件用 lunarMonth/lunarDay 表达，两者互斥。
 * remindDaysBefore 为逗号分隔的提前天数，如 "0,1,3,7"，0 表示当天提醒。
 */
@Serializable
@Entity(tableName = "anniversary")
data class AnniversaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetDate: Long,
    val isLunar: Boolean = false,
    val lunarMonth: Int? = null,
    val lunarDay: Int? = null,
    val isLeapMonth: Boolean = false,
    val repeatType: RepeatType = RepeatType.NONE,
    val direction: AnniversaryDirection = AnniversaryDirection.COUNTDOWN,
    val remindDaysBefore: String = "",
    /** 一天中的提醒时间，取值为 0..1439 分钟 */
    val remindTime: Int? = null,
    val pinned: Boolean = false,
    val color: Int = 0,
    val icon: String = "",
    val note: String = "",
)
