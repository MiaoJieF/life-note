package com.local.lifebook.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** 数据库与全部 DAO 的 Hilt 提供者 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): LifeBookDatabase =
        Room.databaseBuilder(context, LifeBookDatabase::class.java, LifeBookDatabase.DB_NAME)
            .addMigrations(*LifeBookDatabase.MIGRATIONS)
            .addCallback(SeedCallback)
            .build()

    @Provides
    fun provideLedgerDao(db: LifeBookDatabase): LedgerDao = db.ledgerDao()

    @Provides
    fun provideTransactionDao(db: LifeBookDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideBudgetDao(db: LifeBookDatabase): BudgetDao = db.budgetDao()

    @Provides
    fun provideAnniversaryDao(db: LifeBookDatabase): AnniversaryDao = db.anniversaryDao()

    @Provides
    fun provideHabitDao(db: LifeBookDatabase): HabitDao = db.habitDao()

    @Provides
    fun provideFocusDao(db: LifeBookDatabase): FocusDao = db.focusDao()

    @Provides
    fun provideReadingDao(db: LifeBookDatabase): ReadingDao = db.readingDao()

    @Provides
    fun provideTodoDao(db: LifeBookDatabase): TodoDao = db.todoDao()

    @Provides
    fun provideScheduleDao(db: LifeBookDatabase): ScheduleDao = db.scheduleDao()

    @Provides
    fun provideDiaryDao(db: LifeBookDatabase): DiaryDao = db.diaryDao()

    @Provides
    fun provideTagDao(db: LifeBookDatabase): TagDao = db.tagDao()

    @Provides
    fun provideBackupDao(db: LifeBookDatabase): BackupDao = db.backupDao()

    @Provides
    fun provideWeightDao(db: LifeBookDatabase): WeightDao = db.weightDao()
}

/**
 * 首次建库时写入可直接使用的默认数据：一个账本、一个现金账户、常用收支分类。
 * 只用裸 SQL，避免回调里再去拿 Repository 造成的循环依赖。
 */
private object SeedCallback : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        db.execSQL(
            "INSERT INTO ledger(name, icon, isDefault, sortOrder) VALUES(?, ?, ?, ?)",
            arrayOf<Any?>("日常", "", 1, 0),
        )
        db.execSQL(
            "INSERT INTO account(name, type, icon, initialBalance, isArchived) VALUES(?, ?, ?, ?, ?)",
            arrayOf<Any?>("现金", "CASH", "", 0L, 0),
        )

        // 默认分类沿用记账模块的 8 色低饱和色板（陶土/琥珀/苔绿/青瓷/雾蓝/靛青/豆沙/石墨）
        val expense = listOf(
            "餐饮" to 0xFFB96A52.toInt(),
            "交通" to 0xFF5B88B5.toInt(),
            "购物" to 0xFFB26B80.toInt(),
            "居住" to 0xFF7278AE.toInt(),
            "医疗" to 0xFF4F948E.toInt(),
            "娱乐" to 0xFF6C8F62.toInt(),
            "人情" to 0xFFB58A3C.toInt(),
            "通讯" to 0xFF5B88B5.toInt(),
            "美容" to 0xFFB26B80.toInt(),
            "其他" to 0xFF74808C.toInt(),
        )
        val income = listOf(
            "工资" to 0xFF6C8F62.toInt(),
            "理财" to 0xFF4F948E.toInt(),
            "其他收入" to 0xFF74808C.toInt(),
        )

        expense.forEachIndexed { index, (name, color) ->
            insertCategory(db, name, "EXPENSE", color, index)
        }
        income.forEachIndexed { index, (name, color) ->
            insertCategory(db, name, "INCOME", color, index)
        }
    }

    private fun insertCategory(
        db: SupportSQLiteDatabase,
        name: String,
        kind: String,
        color: Int,
        sortOrder: Int,
    ) {
        db.execSQL(
            "INSERT INTO category(name, kind, parentId, icon, color, sortOrder) " +
                "VALUES(?, ?, NULL, '', ?, ?)",
            arrayOf<Any?>(name, kind, color, sortOrder),
        )
    }
}
