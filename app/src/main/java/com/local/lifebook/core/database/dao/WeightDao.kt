package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.local.lifebook.core.database.entity.WeightRecordEntity
import kotlinx.coroutines.flow.Flow

/** 体重记录读写：按时间倒序，同一天多条时后录入的排在前面。 */
@Dao
interface WeightDao {

    @Query("SELECT * FROM weight_record ORDER BY recordedAt DESC, id DESC")
    fun observeAll(): Flow<List<WeightRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: WeightRecordEntity): Long

    @Delete
    suspend fun delete(record: WeightRecordEntity)

    @Query("SELECT COUNT(*) FROM weight_record")
    suspend fun count(): Int
}
