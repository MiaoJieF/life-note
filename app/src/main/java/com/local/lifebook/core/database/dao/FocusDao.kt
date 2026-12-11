package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.model.FocusMode
import kotlinx.coroutines.flow.Flow

/** 专注记录读写 */
@Dao
interface FocusDao {

    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Update
    suspend fun update(session: FocusSessionEntity)

    @Delete
    suspend fun delete(session: FocusSessionEntity)

    @Query("SELECT * FROM focus_session WHERE id = :id")
    suspend fun getById(id: Long): FocusSessionEntity?

    /** 进行中的会话（endedAt 为空），用于崩溃后恢复计时 */
    @Query("SELECT * FROM focus_session WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getUnfinishedSession(): FocusSessionEntity?

    @Query("SELECT * FROM focus_session WHERE endedAt IS NULL")
    suspend fun getUnfinishedSessions(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_session ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query(
        "SELECT * FROM focus_session WHERE startedAt >= :from AND startedAt < :to " +
            "ORDER BY startedAt DESC",
    )
    fun observeInRange(from: Long, to: Long): Flow<List<FocusSessionEntity>>

    @Query(
        "SELECT COALESCE(SUM(actualSeconds), 0) FROM focus_session " +
            "WHERE mode = :mode AND completed = 1 AND startedAt >= :from AND startedAt < :to",
    )
    fun observeCompletedSeconds(mode: FocusMode, from: Long, to: Long): Flow<Long>

    @Query(
        "SELECT COUNT(*) FROM focus_session " +
            "WHERE mode = :mode AND completed = 1 AND startedAt >= :from AND startedAt < :to",
    )
    fun observeCompletedCount(mode: FocusMode, from: Long, to: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM focus_session")
    suspend fun count(): Int
}
