package com.local.lifebook.feature.backup.domain

import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.BudgetEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.core.database.entity.LedgerEntity
import com.local.lifebook.core.database.entity.RecurringBillEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TagEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.database.entity.WeightRecordEntity
import com.local.lifebook.core.settings.AppSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 本地图片随备份文件一起保存，用 Base64 内嵌，避免恢复后图片丢失。 */
@Serializable
data class BackupAsset(
    val path: String,
    val base64: String,
)

/**
 * 备份文件结构。所有表、设置与图片资源都在同一个 JSON 中，
 * 恢复时先整体清空再写回，保证不会出现新旧数据混杂。
 */
@Serializable
data class BackupPayload(
    val format: String = BackupCodec.FORMAT,
    val version: Int = BackupCodec.VERSION,
    val exportedAt: Long = 0L,
    val ledgers: List<LedgerEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val recurringBills: List<RecurringBillEntity> = emptyList(),
    val anniversaries: List<AnniversaryEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val habitRecords: List<HabitRecordEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val books: List<BookEntity> = emptyList(),
    val excerpts: List<ExcerptEntity> = emptyList(),
    val todoLists: List<TodoListEntity> = emptyList(),
    val todos: List<TodoEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val diaries: List<DiaryEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    /**
     * 旧版本备份文件没有该字段，缺省为空列表，恢复时按空处理。
     * v1 中体重按 0.1kg 记录，该格式仅存在于同日测试版；v2 起按克记录。
     * v3 起主题预设改为墨白等全新方案，旧版备份的主题序号在恢复时回到默认「墨白」。
     */
    val weightRecords: List<WeightRecordEntity> = emptyList(),
    val settings: AppSettings? = null,
    val assets: List<BackupAsset> = emptyList(),
)

/** 备份文件摘要，界面用来提示导出了多少内容。 */
data class BackupSummary(
    val recordCount: Int,
    val imageCount: Int,
    val hasSettings: Boolean,
) {
    fun description(): String = buildString {
        append("$recordCount 条记录")
        if (imageCount > 0) append("、$imageCount 张图片")
        if (hasSettings) append("、应用设置")
    }
}

/** JSON 编解码与文件校验，全部为纯函数，便于单元测试。 */
object BackupCodec {

    const val FORMAT = "lifebook-backup"
    const val VERSION = 3

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val fileNameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

    fun encode(payload: BackupPayload): String = json.encodeToString(payload)

    /** 解析并校验格式；不支持的版本直接拒绝，避免写坏当前数据。 */
    fun decode(text: String): BackupPayload {
        val payload = runCatching { json.decodeFromString<BackupPayload>(text) }
            .getOrElse { throw IllegalArgumentException("备份文件格式不正确") }
        require(payload.format == FORMAT) { "不是生活簿备份文件" }
        require(payload.version in 1..VERSION) { "备份文件版本不受支持" }
        require(payload.exportedAt > 0L) { "备份文件缺少导出时间" }
        return payload
    }

    fun summary(payload: BackupPayload): BackupSummary = BackupSummary(
        recordCount = payload.ledgers.size + payload.accounts.size + payload.categories.size +
            payload.transactions.size + payload.budgets.size + payload.recurringBills.size +
            payload.anniversaries.size + payload.habits.size + payload.habitRecords.size +
            payload.focusSessions.size + payload.books.size + payload.excerpts.size +
            payload.todoLists.size + payload.todos.size + payload.schedules.size +
            payload.diaries.size + payload.tags.size + payload.weightRecords.size,
        imageCount = payload.assets.size,
        hasSettings = payload.settings != null,
    )

    fun fileName(now: Long = System.currentTimeMillis()): String {
        val stamp = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).format(fileNameFormatter)
        return "lifebook-backup-$stamp.json"
    }
}
