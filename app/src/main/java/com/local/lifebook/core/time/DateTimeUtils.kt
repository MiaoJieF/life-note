package com.local.lifebook.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 日期与时间换算。全应用统一用「epochMillis + 系统时区」表示时刻，
 * 用 java.time 的 LocalDate / YearMonth 做日历计算，避免月末越界与时区偏移。
 */
private val zone: ZoneId get() = ZoneId.systemDefault()

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private val weekdayNames = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun nowMillis(): Long = System.currentTimeMillis()

// ---------- 毫秒 ↔ 日期 ----------

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

fun Long.toLocalTimeText(): String =
    Instant.ofEpochMilli(this).atZone(zone).toLocalTime().format(timeFormatter)

fun LocalDate.toEpochMillis(time: LocalTime = LocalTime.now()): Long =
    atTime(time).atZone(zone).toInstant().toEpochMilli()

fun LocalDate.startOfDayMillis(): Long = atStartOfDay(zone).toInstant().toEpochMilli()

fun LocalDate.endExclusiveMillis(): Long = plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

// ---------- 月份区间 ----------

fun YearMonth.startMillis(): Long = atDay(1).startOfDayMillis()

fun YearMonth.endExclusiveMillis(): Long = plusMonths(1).atDay(1).startOfDayMillis()

fun YearMonth.toDayList(): List<LocalDate> = (1..lengthOfMonth()).map { atDay(it) }

// ---------- 中文展示 ----------

fun YearMonth.titleText(): String = "${year}年${monthValue}月"

fun LocalDate.dayTitleText(): String = "${monthValue}月${dayOfMonth}日 ${weekdayNames[dayOfWeek.value - 1]}"

fun LocalDate.shortText(): String = "${monthValue}月${dayOfMonth}日"

fun LocalDate.isToday(): Boolean = this == LocalDate.now()

fun LocalDate.weekdayName(): String = weekdayNames[dayOfWeek.value - 1]
