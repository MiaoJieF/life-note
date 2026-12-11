package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.ScheduleEntity
import kotlinx.coroutines.flow.Flow

/** 日程读写，与待办分表存储 */
@Dao
interface ScheduleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ScheduleEntity): Long

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Delete
    suspend fun delete(schedule: ScheduleEntity)

    @Query("SELECT * FROM schedule WHERE id = :id")
    suspend fun getById(id: Long): ScheduleEntity?

    /** 与 [from, to) 区间有交集的日程 */
    @Query(
        "SELECT * FROM schedule WHERE startAt < :to AND COALESCE(endAt, startAt) >= :from " +
            "ORDER BY startAt ASC",
    )
    fun observeInRange(from: Long, to: Long): Flow<List<ScheduleEntity>>

    /** 全部日程，用于月视图展开重复规则与重排提醒 */
    @Query("SELECT * FROM schedule ORDER BY startAt ASC, id ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT COUNT(*) FROM schedule")
    suspend fun count(): Int
}
