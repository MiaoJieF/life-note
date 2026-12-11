package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.AnniversaryEntity
import kotlinx.coroutines.flow.Flow

/** 纪念日读写。置顶优先，其次按目标日期升序。 */
@Dao
interface AnniversaryDao {

    @Query("SELECT * FROM anniversary ORDER BY pinned DESC, targetDate ASC, id ASC")
    fun observeAll(): Flow<List<AnniversaryEntity>>

    @Query("SELECT * FROM anniversary WHERE id = :id")
    suspend fun getById(id: Long): AnniversaryEntity?

    @Query("SELECT * FROM anniversary WHERE id = :id")
    fun observeById(id: Long): Flow<AnniversaryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(anniversary: AnniversaryEntity): Long

    @Update
    suspend fun update(anniversary: AnniversaryEntity)

    @Delete
    suspend fun delete(anniversary: AnniversaryEntity)

    @Query("UPDATE anniversary SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("SELECT COUNT(*) FROM anniversary")
    suspend fun count(): Int
}
