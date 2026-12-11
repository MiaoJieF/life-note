package com.local.lifebook.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * 体重记录。重量统一以「克」为整数存储（如 73750 表示 73.75kg），
 * 展示时按用户选择的单位换算。克能同时精确表达 0.1kg 与 0.1 斤，
 * 避免按 0.1kg 存储时斤只能以 0.2 步进的问题。
 */
@Serializable
@Entity(tableName = "weight_record")
data class WeightRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** 记录时间，毫秒时间戳 */
    val recordedAt: Long,
    /** 体重，单位克 */
    val weightGram: Int,
    val note: String = "",
)
