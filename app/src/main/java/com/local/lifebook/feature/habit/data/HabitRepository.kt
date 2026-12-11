package com.local.lifebook.feature.habit.data

import com.local.lifebook.core.database.dao.HabitDao
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class HabitRepository @Inject constructor(
    private val habitDao: HabitDao,
) {

    val activeHabits: Flow<List<HabitEntity>> = habitDao.observeActiveHabits()
    val allHabits: Flow<List<HabitEntity>> = habitDao.observeAllHabits()

    fun habit(id: Long): Flow<HabitEntity?> = habitDao.observeHabit(id)

    suspend fun habitSnapshot(id: Long): HabitEntity? = habitDao.getHabit(id)

    suspend fun save(habit: HabitEntity): Long = habitDao.upsertHabit(habit)

    suspend fun setArchived(id: Long, archived: Boolean) = habitDao.setArchived(id, archived)

    /** 删除习惯时连带清空其打卡记录，调用方必须先二次确认 */
    suspend fun deleteWithRecords(habit: HabitEntity) {
        habitDao.deleteRecordsOfHabit(habit.id)
        habitDao.deleteHabit(habit)
    }

    /** 打卡：同一天重复点击即更新当天次数，isMakeup 标记补卡 */
    suspend fun checkIn(habitId: Long, date: Long, count: Int, note: String = "", isMakeup: Boolean = false) {
        habitDao.upsertRecord(
            HabitRecordEntity(
                habitId = habitId,
                date = date,
                count = count,
                note = note,
                isMakeup = isMakeup,
            ),
        )
    }

    suspend fun record(habitId: Long, date: Long): HabitRecordEntity? =
        habitDao.getRecord(habitId, date)

    fun records(habitId: Long, from: Long, to: Long): Flow<List<HabitRecordEntity>> =
        habitDao.observeRecords(habitId, from, to)

    suspend fun recordsSnapshot(habitId: Long, from: Long, to: Long): List<HabitRecordEntity> =
        habitDao.getRecords(habitId, from, to)

    fun todayRecords(date: Long): Flow<List<HabitRecordEntity>> = habitDao.observeRecordsOfDate(date)

    fun recordsInRange(from: Long, to: Long): Flow<List<HabitRecordEntity>> =
        habitDao.observeRecordsInRange(from, to)

    suspend fun allRecords(habitId: Long): List<HabitRecordEntity> = habitDao.getAllRecords(habitId)

    suspend fun clearRecord(habitId: Long, date: Long) = habitDao.deleteRecordOfDate(habitId, date)

    suspend fun sumCount(habitId: Long, from: Long, to: Long): Int = habitDao.sumCount(habitId, from, to)

    suspend fun deleteRecord(record: HabitRecordEntity) = habitDao.deleteRecord(record)
}
