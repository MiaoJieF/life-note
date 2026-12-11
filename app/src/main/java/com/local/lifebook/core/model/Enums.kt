package com.local.lifebook.core.model

import kotlinx.serialization.Serializable

/** 记账分类/流水的收支方向 */
@Serializable
enum class TransactionKind { EXPENSE, INCOME }

/** 账户类型 */
@Serializable
enum class AccountType { CASH, DEBIT_CARD, CREDIT_CARD, ALIPAY, WECHAT, OTHER }

/** 预算周期 */
@Serializable
enum class BudgetPeriod { MONTH, YEAR }

/** 纪念日重复方式 */
@Serializable
enum class RepeatType { NONE, DAILY, WEEKLY, MONTHLY, YEARLY, EVERY_N_DAYS }

/** 纪念日类型：倒数（还有 X 天）/ 正数（已经 X 天） */
@Serializable
enum class AnniversaryDirection { COUNTDOWN, COUNT_UP }

/** 习惯频率 */
@Serializable
enum class HabitFrequency { DAILY, WEEKLY_TIMES, MONTHLY_TIMES, SPECIFIC_WEEKDAYS }

/** 专注模式 */
@Serializable
enum class FocusMode { FOCUS, SHORT_BREAK, LONG_BREAK }

/** 书籍状态 */
@Serializable
enum class BookStatus { WANT_TO_READ, READING, FINISHED }

/** 待办优先级 */
@Serializable
enum class TodoPriority { NONE, LOW, MEDIUM, HIGH }
