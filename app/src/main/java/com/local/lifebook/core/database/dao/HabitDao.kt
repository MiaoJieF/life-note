package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import kotlinx.coroutines.flow.Flow

/** 习惯与打卡记录 */
@Dao
interface HabitDao {

    @Query("SELECT * FROM habit WHERE archived = 0 ORDER BY id ASC")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit ORDER BY archived ASC, id ASC")
    fun observeAllHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit WHERE id = :id")
    suspend fun getHabit(id: Long): HabitEntity?

    @Query("SELECT * FROM habit WHERE id = :id")
    fun observeHabit(id: Long): Flow<HabitEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity): Long

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    /** 归档保留历史记录，删除才连带清空该习惯的打卡 */
    @Query("UPDATE habit SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    // ---------- 打卡记录 ----------

    /** (habitId, date) 唯一，同一天重复打卡时替换当天记录 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: HabitRecordEntity): Long

    @Query("SELECT * FROM habit_record WHERE habitId = :habitId AND date = :date")
    suspend fun getRecord(habitId: Long, date: Long): HabitRecordEntity?

    @Query(
        "SELECT * FROM habit_record WHERE habitId = :habitId " +
            "AND date >= :from AND date <= :to ORDER BY date ASC",
    )
    fun observeRecords(habitId: Long, from: Long, to: Long): Flow<List<HabitRecordEntity>>

    @Query(
        "SELECT * FROM habit_record WHERE habitId = :habitId " +
            "AND date >= :from AND date <= :to ORDER BY date ASC",
    )
    suspend fun getRecords(habitId: Long, from: Long, to: Long): List<HabitRecordEntity>

    @Query("SELECT * FROM habit_record WHERE date = :date ORDER BY habitId ASC")
    fun observeRecordsOfDate(date: Long): Flow<List<HabitRecordEntity>>

    /** 跨习惯的区间记录，用于今日列表一次加载最近一年的打卡 */
    @Query(
        "SELECT * FROM habit_record WHERE date >= :from AND date <= :to ORDER BY date ASC",
    )
    fun observeRecordsInRange(from: Long, to: Long): Flow<List<HabitRecordEntity>>

    @Query("SELECT * FROM habit_record WHERE habitId = :habitId ORDER BY date ASC")
    suspend fun getAllRecords(habitId: Long): List<HabitRecordEntity>

    @Query("DELETE FROM habit_record WHERE habitId = :habitId AND date = :date")
    suspend fun deleteRecordOfDate(habitId: Long, date: Long)

    @Delete
    suspend fun deleteRecord(record: HabitRecordEntity)

    @Query("DELETE FROM habit_record WHERE habitId = :habitId")
    suspend fun deleteRecordsOfHabit(habitId: Long)

    /** 区间内累计打卡次数（多次型习惯会大于天数） */
    @Query(
        "SELECT COALESCE(SUM(count), 0) FROM habit_record WHERE habitId = :habitId " +
            "AND date >= :from AND date <= :to",
    )
    suspend fun sumCount(habitId: Long, from: Long, to: Long): Int

    @Query("SELECT COUNT(*) FROM habit_record")
    suspend fun count(): Int
}
