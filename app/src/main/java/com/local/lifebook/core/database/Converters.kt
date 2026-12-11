package com.local.lifebook.core.database

import androidx.room.TypeConverter
import com.local.lifebook.core.model.AccountType
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.core.model.BudgetPeriod
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.model.HabitFrequency
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.model.TodoPriority
import com.local.lifebook.core.model.TransactionKind
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Room 类型转换：枚举按名称存储，列表与重复规则用 kotlinx.serialization 存 JSON。
 * 全部为纯函数，不做任何业务判断。
 */
class Converters {

    @TypeConverter
    fun fromStringList(value: List<String>): String = json.encodeToString(value)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else json.decodeFromString<List<String>>(value)

    @TypeConverter
    fun fromRepeatRule(value: RepeatRule?): String? = value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toRepeatRule(value: String?): RepeatRule? =
        value?.takeIf { it.isNotBlank() }?.let { json.decodeFromString<RepeatRule>(it) }

    @TypeConverter
    fun fromTransactionKind(value: TransactionKind): String = value.name

    @TypeConverter
    fun toTransactionKind(value: String): TransactionKind = TransactionKind.valueOf(value)

    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType = AccountType.valueOf(value)

    @TypeConverter
    fun fromBudgetPeriod(value: BudgetPeriod): String = value.name

    @TypeConverter
    fun toBudgetPeriod(value: String): BudgetPeriod = BudgetPeriod.valueOf(value)

    @TypeConverter
    fun fromRepeatType(value: RepeatType): String = value.name

    @TypeConverter
    fun toRepeatType(value: String): RepeatType = RepeatType.valueOf(value)

    @TypeConverter
    fun fromAnniversaryDirection(value: AnniversaryDirection): String = value.name

    @TypeConverter
    fun toAnniversaryDirection(value: String): AnniversaryDirection = AnniversaryDirection.valueOf(value)

    @TypeConverter
    fun fromHabitFrequency(value: HabitFrequency): String = value.name

    @TypeConverter
    fun toHabitFrequency(value: String): HabitFrequency = HabitFrequency.valueOf(value)

    @TypeConverter
    fun fromFocusMode(value: FocusMode): String = value.name

    @TypeConverter
    fun toFocusMode(value: String): FocusMode = FocusMode.valueOf(value)

    @TypeConverter
    fun fromBookStatus(value: BookStatus): String = value.name

    @TypeConverter
    fun toBookStatus(value: String): BookStatus = BookStatus.valueOf(value)

    @TypeConverter
    fun fromTodoPriority(value: TodoPriority): String = value.name

    @TypeConverter
    fun toTodoPriority(value: String): TodoPriority = TodoPriority.valueOf(value)

    private companion object {
        // 忽略未知字段，便于后续备份文件向前兼容
        val json = Json { ignoreUnknownKeys = true }
    }
}
