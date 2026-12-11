package com.local.lifebook.feature.schedule.data

import com.local.lifebook.core.database.dao.ScheduleDao
import com.local.lifebook.core.database.entity.ScheduleEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class ScheduleRepository @Inject constructor(
    private val scheduleDao: ScheduleDao,
) {

    /** 全部日程，重复规则在展示层展开 */
    val allSchedules: Flow<List<ScheduleEntity>> = scheduleDao.observeAll()

    suspend fun save(schedule: ScheduleEntity): Long = scheduleDao.upsert(schedule)

    suspend fun delete(schedule: ScheduleEntity) = scheduleDao.delete(schedule)

    suspend fun schedule(id: Long): ScheduleEntity? = scheduleDao.getById(id)

    fun schedulesInRange(from: Long, to: Long): Flow<List<ScheduleEntity>> =
        scheduleDao.observeInRange(from, to)
}
