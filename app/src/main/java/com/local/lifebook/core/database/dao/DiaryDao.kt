package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.DiaryEntity
import kotlinx.coroutines.flow.Flow

/** 日记读写。date 为 epochDay，一天可多篇。 */
@Dao
interface DiaryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(diary: DiaryEntity): Long

    @Update
    suspend fun update(diary: DiaryEntity)

    @Delete
    suspend fun delete(diary: DiaryEntity)

    @Query("SELECT * FROM diary WHERE id = :id")
    suspend fun getById(id: Long): DiaryEntity?

    @Query("SELECT * FROM diary WHERE date >= :from AND date < :to ORDER BY date DESC, id DESC")
    fun observeInRange(from: Long, to: Long): Flow<List<DiaryEntity>>

    @Query(
        "SELECT * FROM diary WHERE date >= :from AND date < :to " +
            "AND (title LIKE '%' || :keyword || '%' OR content LIKE '%' || :keyword || '%') " +
            "ORDER BY date DESC",
    )
    fun search(keyword: String, from: Long, to: Long): Flow<List<DiaryEntity>>

    /** 全部日记，用于跨月全文搜索与日历打点 */
    @Query("SELECT * FROM diary ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<DiaryEntity>>

    @Query("SELECT COUNT(*) FROM diary")
    suspend fun count(): Int
}
