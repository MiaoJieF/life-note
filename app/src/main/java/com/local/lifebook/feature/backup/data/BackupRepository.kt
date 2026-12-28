package com.local.lifebook.feature.backup.data

import android.content.Context
import android.net.Uri
import androidx.glance.appwidget.updateAll
import androidx.room.withTransaction
import com.local.lifebook.core.database.LifeBookDatabase
import com.local.lifebook.core.database.dao.BackupDao
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.backup.domain.BackupAsset
import com.local.lifebook.feature.backup.domain.BackupCodec
import com.local.lifebook.feature.backup.domain.BackupPayload
import com.local.lifebook.feature.backup.domain.BackupSummary
import com.local.lifebook.feature.home.widget.AnniversaryWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * 备份与恢复：把全部业务表、设置和本地图片打包为一个 JSON 文件。
 * 恢复时在单事务内清空并写回，图片只允许写回应用私有目录，避免被恶意文件覆盖任意路径。
 */
@Singleton
class BackupRepository @Inject constructor(
    private val database: LifeBookDatabase,
    private val backupDao: BackupDao,
    private val settingsRepository: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
    @ApplicationContext private val context: Context,
) {

    suspend fun exportTo(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val payload = loadPayload()
        val text = BackupCodec.encode(payload)
        context.contentResolver.openOutputStream(uri)?.use { output ->
            output.write(text.toByteArray(Charsets.UTF_8))
            output.flush()
        } ?: throw IllegalStateException("无法写入所选文件")
        BackupCodec.summary(payload)
    }

    suspend fun importFrom(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        } ?: throw IllegalStateException("无法读取所选文件")

        val payload = BackupCodec.decode(text)
        database.withTransaction {
            clearAll()
            insertAll(payload)
        }
        payload.settings?.let { settings ->
            // v3 之前的备份仍保存旧主题色序号，恢复时回到默认「墨白」
            val restored = if (payload.version >= 3) {
                settings
            } else {
                settings.copy(themePreset = AppSettings.DEFAULT_THEME_PRESET)
            }
            settingsRepository.restore(restored)
        }
        restoreAssets(payload.assets)
        runCatching { reminderCoordinator.rescheduleAll() }
        runCatching { AnniversaryWidget().updateAll(context) }
        BackupCodec.summary(payload)
    }

    private suspend fun loadPayload(): BackupPayload {
        val snapshot = BackupPayload(
            exportedAt = System.currentTimeMillis(),
            ledgers = backupDao.ledgers(),
            accounts = backupDao.accounts(),
            categories = backupDao.categories(),
            transactions = backupDao.transactions(),
            budgets = backupDao.budgets(),
            recurringBills = backupDao.recurringBills(),
            anniversaries = backupDao.anniversaries(),
            habits = backupDao.habits(),
            habitRecords = backupDao.habitRecords(),
            focusSessions = backupDao.focusSessions(),
            books = backupDao.books(),
            excerpts = backupDao.excerpts(),
            todoLists = backupDao.todoLists(),
            todos = backupDao.todos(),
            schedules = backupDao.schedules(),
            diaries = backupDao.diaries(),
            tags = backupDao.tags(),
            weightRecords = backupDao.weightRecords(),
            settings = settingsRepository.settings.first(),
        )
        return snapshot.copy(assets = readAssets(snapshot))
    }

    private fun readAssets(payload: BackupPayload): List<BackupAsset> {
        val paths = buildList {
            payload.diaries.forEach { addAll(it.imagePaths) }
            payload.transactions.forEach { addAll(it.imagePaths) }
            payload.books.mapNotNullTo(this) { it.coverPath }
        }.distinct()

        return paths.mapNotNull { path ->
            if (!isUnderFilesDir(path)) return@mapNotNull null
            val file = File(path)
            if (!file.isFile) return@mapNotNull null
            runCatching {
                BackupAsset(path = path, base64 = Base64.getEncoder().encodeToString(file.readBytes()))
            }.getOrNull()
        }
    }

    private fun restoreAssets(assets: List<BackupAsset>) {
        // 先清掉旧图片，避免恢复后残留不再被引用的文件
        listOf("diary_images", "covers").forEach { name ->
            runCatching { File(context.filesDir, name).deleteRecursively() }
        }
        assets.forEach { asset ->
            if (!isUnderFilesDir(asset.path)) return@forEach
            runCatching {
                val file = File(asset.path)
                file.parentFile?.mkdirs()
                file.writeBytes(Base64.getDecoder().decode(asset.base64))
            }
        }
    }

    private fun isUnderFilesDir(path: String): Boolean {
        val filesDir = runCatching { context.filesDir.canonicalFile }.getOrNull() ?: return false
        val target = runCatching { File(path).canonicalFile }.getOrNull() ?: return false
        return target.path.startsWith(filesDir.path + File.separator)
    }

    private suspend fun clearAll() {
        backupDao.clearTransactions()
        backupDao.clearBudgets()
        backupDao.clearRecurringBills()
        backupDao.clearCategories()
        backupDao.clearAccounts()
        backupDao.clearLedgers()
        backupDao.clearHabitRecords()
        backupDao.clearHabits()
        backupDao.clearFocusSessions()
        backupDao.clearExcerpts()
        backupDao.clearBooks()
        backupDao.clearTodos()
        backupDao.clearTodoLists()
        backupDao.clearSchedules()
        backupDao.clearDiaries()
        backupDao.clearAnniversaries()
        backupDao.clearTags()
        backupDao.clearWeightRecords()
    }

    private suspend fun insertAll(payload: BackupPayload) {
        backupDao.insertLedgers(payload.ledgers)
        backupDao.insertAccounts(payload.accounts)
        backupDao.insertCategories(payload.categories)
        backupDao.insertTransactions(payload.transactions)
        backupDao.insertBudgets(payload.budgets)
        backupDao.insertRecurringBills(payload.recurringBills)
        backupDao.insertAnniversaries(payload.anniversaries)
        backupDao.insertHabits(payload.habits)
        backupDao.insertHabitRecords(payload.habitRecords)
        backupDao.insertFocusSessions(payload.focusSessions)
        backupDao.insertBooks(payload.books)
        backupDao.insertExcerpts(payload.excerpts)
        backupDao.insertTodoLists(payload.todoLists)
        backupDao.insertTodos(payload.todos)
        backupDao.insertSchedules(payload.schedules)
        backupDao.insertDiaries(payload.diaries)
        backupDao.insertTags(payload.tags)
        backupDao.insertWeightRecords(payload.weightRecords)
    }
}
