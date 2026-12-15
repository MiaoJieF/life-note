package com.local.lifebook.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.local.lifebook.core.database.dao.AnniversaryDao
import com.local.lifebook.core.database.dao.BackupDao
import com.local.lifebook.core.database.dao.BudgetDao
import com.local.lifebook.core.database.dao.DiaryDao
import com.local.lifebook.core.database.dao.FocusDao
import com.local.lifebook.core.database.dao.HabitDao
import com.local.lifebook.core.database.dao.LedgerDao
import com.local.lifebook.core.database.dao.ReadingDao
import com.local.lifebook.core.database.dao.ScheduleDao
import com.local.lifebook.core.database.dao.TagDao
import com.local.lifebook.core.database.dao.TodoDao
import com.local.lifebook.core.database.dao.TransactionDao
import com.local.lifebook.core.database.dao.WeightDao
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.BudgetEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.ExcerptFtsEntity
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

/**
 * 主数据库。
 *
 * 数据安全约定：
 * 1. schema 每次变更必须先写 Migration 并注册到 [MIGRATIONS]，再升 version；
 * 2. 永不使用 fallbackToDestructiveMigration（它会静默清库）；
 * 3. 所有多表写操作由上层使用 withTransaction 包裹，保证原子性。
 */
@Database(
    entities = [
        LedgerEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        RecurringBillEntity::class,
        AnniversaryEntity::class,
        HabitEntity::class,
        HabitRecordEntity::class,
        FocusSessionEntity::class,
        BookEntity::class,
        ExcerptEntity::class,
        ExcerptFtsEntity::class,
        TodoListEntity::class,
        TodoEntity::class,
        ScheduleEntity::class,
        DiaryEntity::class,
        TagEntity::class,
        WeightRecordEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class LifeBookDatabase : RoomDatabase() {

    abstract fun ledgerDao(): LedgerDao

    abstract fun transactionDao(): TransactionDao

    abstract fun budgetDao(): BudgetDao

    abstract fun anniversaryDao(): AnniversaryDao

    abstract fun habitDao(): HabitDao

    abstract fun focusDao(): FocusDao

    abstract fun readingDao(): ReadingDao

    abstract fun todoDao(): TodoDao

    abstract fun scheduleDao(): ScheduleDao

    abstract fun diaryDao(): DiaryDao

    abstract fun tagDao(): TagDao

    abstract fun backupDao(): BackupDao

    abstract fun weightDao(): WeightDao

    companion object {
        const val DB_NAME = "lifebook.db"

        /** v1 → v2：习惯新增备注字段，默认空字符串，不影响历史数据 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habit ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v2 → v3：待办新增标签字段，默认空字符串 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE todo ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v3 → v4：新增体重记录表，历史数据不受影响 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `weight_record` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`recordedAt` INTEGER NOT NULL, " +
                        "`weightDeciKg` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL)",
                )
            }
        }

        /**
         * v4 → v5：体重精度从 0.1kg 提升为克，原有记录乘以 100。
         * SQLite 重建表以兼容 Android 8（不支持 RENAME COLUMN）。
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `weight_record_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`recordedAt` INTEGER NOT NULL, " +
                        "`weightGram` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL)",
                )
                db.execSQL(
                    "INSERT INTO `weight_record_new` (`id`, `recordedAt`, `weightGram`, `note`) " +
                        "SELECT `id`, `recordedAt`, `weightDeciKg` * 100, `note` FROM `weight_record`",
                )
                db.execSQL("DROP TABLE `weight_record`")
                db.execSQL("ALTER TABLE `weight_record_new` RENAME TO `weight_record`")
            }
        }

        /**
         * v5 → v6：预置支出分类补充「通讯」「美容」，已有同名一级分类的用户不重复插入。
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                insertExpenseCategoryIfAbsent(db, "通讯", 0xFF1565C0.toInt(), 8)
                insertExpenseCategoryIfAbsent(db, "美容", 0xFFAD1457.toInt(), 9)
            }
        }

        private fun insertExpenseCategoryIfAbsent(
            db: androidx.sqlite.db.SupportSQLiteDatabase,
            name: String,
            color: Int,
            sortOrder: Int,
        ) {
            db.execSQL(
                "INSERT INTO category(name, kind, parentId, icon, color, sortOrder) " +
                    "SELECT ?, 'EXPENSE', NULL, '', ?, ? " +
                    "WHERE NOT EXISTS (SELECT 1 FROM category WHERE name = ? AND kind = 'EXPENSE' AND parentId IS NULL)",
                arrayOf<Any?>(name, color, sortOrder, name),
            )
        }

        /**
         * v6 → v7：修正预置分类排序，「通讯」「美容」排在「其他」之前；
         * 用户自定义分类的 sortOrder 为 999，自然排在「其他」之后。
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                resetPresetExpenseOrder(db, "通讯", 7)
                resetPresetExpenseOrder(db, "美容", 8)
                resetPresetExpenseOrder(db, "其他", 9)
            }
        }

        private fun resetPresetExpenseOrder(
            db: androidx.sqlite.db.SupportSQLiteDatabase,
            name: String,
            sortOrder: Int,
        ) {
            db.execSQL(
                "UPDATE category SET sortOrder = ? " +
                    "WHERE name = ? AND kind = 'EXPENSE' AND parentId IS NULL",
                arrayOf<Any?>(sortOrder, name),
            )
        }

        /** v1 为首个版本，后续版本在此追加 Migration */
        val MIGRATIONS: Array<Migration> =
            arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
    }
}
