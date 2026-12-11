package com.local.lifebook.feature.diary.domain

import com.local.lifebook.core.database.entity.DiaryEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 心情 1..5 的展示文案与表情 */
object DiaryMood {

    val options = listOf(1 to "😞", 2 to "😕", 3 to "😐", 4 to "🙂", 5 to "😄")

    fun emoji(value: Int?): String = options.firstOrNull { it.first == value }?.second ?: ""

    fun label(value: Int?): String = when (value) {
        1 -> "很差"
        2 -> "较差"
        3 -> "一般"
        4 -> "不错"
        5 -> "很好"
        else -> ""
    }
}

/** 天气为手动选择，不联网 */
object DiaryWeather {

    val options = listOf(
        1 to "晴",
        2 to "多云",
        3 to "阴",
        4 to "雨",
        5 to "雪",
        6 to "风",
    )

    fun label(value: Int?): String = options.firstOrNull { it.first == value }?.second ?: ""
}

/** 日记卡片上的辅助信息，如「🙂 不错 · 晴 · #旅行」 */
object DiaryMeta {

    fun summary(diary: DiaryEntity): String {
        val parts = buildList {
            if (diary.mood != null) {
                add("${DiaryMood.emoji(diary.mood)} ${DiaryMood.label(diary.mood)}")
            }
            DiaryWeather.label(diary.weather).takeIf { it.isNotEmpty() }?.let(::add)
            tags(diary.tags).takeIf { it.isNotEmpty() }?.let(::add)
        }
        return parts.joinToString(" · ")
    }

    fun tags(raw: String): String =
        parseTags(raw).joinToString(" ") { "#$it" }

    fun parseTags(raw: String): List<String> =
        raw.split(',', '，')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun dateText(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay)
            .format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA))
}

/**
 * 按月导出 Markdown。日记按日期升序，同一天多篇按 id 升序，
 * 图片以本地文件路径列出，方便用户自行整理。
 */
object DiaryExporter {

    fun buildMonthly(month: YearMonth, diaries: List<DiaryEntity>): String {
        val builder = StringBuilder()
        builder.append("# 日记 · ${month.year}年${month.monthValue}月\n\n")

        diaries
            .filter { YearMonth.from(LocalDate.ofEpochDay(it.date)) == month }
            .sortedWith(compareBy<DiaryEntity> { it.date }.thenBy { it.id })
            .forEach { diary ->
                val date = LocalDate.ofEpochDay(diary.date)
                builder.append("## ${date.monthValue}月${date.dayOfMonth}日\n\n")
                if (diary.title.isNotBlank()) {
                    builder.append("### ${diary.title.trim()}\n\n")
                }
                if (diary.content.isNotBlank()) {
                    builder.append(diary.content.trimEnd()).append("\n\n")
                }
                val meta = metaLine(diary)
                if (meta.isNotEmpty()) {
                    builder.append(meta).append("\n\n")
                }
                if (diary.imagePaths.isNotEmpty()) {
                    diary.imagePaths.forEach { path ->
                        builder.append("![图片](").append(path).append(")\n")
                    }
                    builder.append('\n')
                }
                builder.append("---\n\n")
            }

        return builder.toString().trimEnd() + "\n"
    }

    fun fileName(month: YearMonth): String =
        "日记_${month.year}-${"%02d".format(month.monthValue)}.md"

    private fun metaLine(diary: DiaryEntity): String {
        val parts = buildList {
            if (diary.mood != null) add("心情：${DiaryMood.label(diary.mood)}")
            DiaryWeather.label(diary.weather).takeIf { it.isNotEmpty() }?.let { add("天气：$it") }
            DiaryMeta.parseTags(diary.tags).takeIf { it.isNotEmpty() }?.let { tags ->
                add("标签：" + tags.joinToString(" ") { "#$it" })
            }
        }
        return parts.joinToString(" ｜ ")
    }
}
