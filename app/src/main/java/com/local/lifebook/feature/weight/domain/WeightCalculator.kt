package com.local.lifebook.feature.weight.domain

import com.local.lifebook.core.database.entity.WeightRecordEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/** 体重展示单位。存储始终是克，仅在输入与展示时换算。 */
enum class WeightUnit(val label: String, val storageValue: String, val gramPerUnit: Double) {
    KG("kg", "kg", 1000.0),
    JIN("斤", "jin", 500.0),
    ;

    companion object {
        fun fromStorage(value: String?): WeightUnit =
            entries.firstOrNull { it.storageValue == value } ?: KG
    }
}

/** 按天聚合后的体重点，供折线图与目标进度使用。 */
data class DailyWeight(
    val date: LocalDate,
    val weightGram: Int,
    val recordedAt: Long,
)

/**
 * 体重相关的纯计算：单位换算、BMI、按天聚合与目标进度。
 * 不依赖 Android 与数据库，便于单元测试。
 */
object WeightCalculator {

    /** 合理输入范围，超出视为误输入 */
    const val MIN_WEIGHT_GRAM = 20_000
    const val MAX_WEIGHT_GRAM = 300_000
    const val MIN_HEIGHT_CM = 80
    const val MAX_HEIGHT_CM = 250

    /** 克转换为所选单位的数值；1 斤 = 500g */
    fun toDisplay(weightGram: Int, unit: WeightUnit): Double = weightGram / unit.gramPerUnit

    /** 所选单位数值转换为克 */
    fun toGram(value: Double, unit: WeightUnit): Int = (value * unit.gramPerUnit).roundToInt()

    /** 保留一位小数，不带单位 */
    fun format(weightGram: Int, unit: WeightUnit): String =
        String.format(Locale.US, "%.1f", toDisplay(weightGram, unit))

    fun formatWithUnit(weightGram: Int, unit: WeightUnit): String =
        "${format(weightGram, unit)} ${unit.label}"

    /**
     * 变化量带正负号，便于直接展示「较上次」。
     * 先按展示精度四舍五入：差值为 0 或不足半个最小显示单位时返回「持平」，
     * 避免出现「-0.0 kg」「+0.0 kg」这类自相矛盾的文案。
     */
    fun formatDelta(deltaGram: Int, unit: WeightUnit): String {
        val display = toDisplay(deltaGram, unit)
        val rounded = String.format(Locale.US, "%.1f", display)
        if (rounded == "0.0" || rounded == "-0.0") return "持平"
        val sign = if (display > 0) "+" else ""
        return "$sign$rounded ${unit.label}"
    }

    /** BMI = 体重(kg) / 身高(m)^2；没有身高时返回 null */
    fun bmi(weightGram: Int, heightCm: Int?): Double? {
        val height = heightCm?.takeIf { it in MIN_HEIGHT_CM..MAX_HEIGHT_CM } ?: return null
        val meters = height / 100.0
        val kg = weightGram / 1000.0
        return kg / (meters * meters)
    }

    /** 中国成人 BMI 分级 */
    fun bmiLabel(bmi: Double): String = when {
        bmi < 18.5 -> "偏瘦"
        bmi < 24.0 -> "正常"
        bmi < 28.0 -> "偏胖"
        else -> "肥胖"
    }

    /**
     * 目标进度：以最早一条记录为起点，当前值落在起点与目标之间即按比例计算，
     * 返回 0f..1f；起点与目标相同时视为已达成。
     */
    fun goalProgress(startGram: Int, currentGram: Int, targetGram: Int): Float {
        val total = (targetGram - startGram).toFloat()
        if (total == 0f) return if (currentGram == targetGram) 1f else 0f
        return ((currentGram - startGram) / total).coerceIn(0f, 1f)
    }

    /** 按自然日聚合：同一天多条记录取最晚的一条，结果按日期升序 */
    fun dailyLatest(
        records: List<WeightRecordEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<DailyWeight> = records
        .groupBy { Instant.ofEpochMilli(it.recordedAt).atZone(zoneId).toLocalDate() }
        .mapNotNull { (date, list) ->
            val latest = list.maxWithOrNull(compareBy({ it.recordedAt }, { it.id }))
                ?: return@mapNotNull null
            DailyWeight(date = date, weightGram = latest.weightGram, recordedAt = latest.recordedAt)
        }
        .sortedBy { it.date }
}
