package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.local.lifebook.core.database.entity.TagEntity
import kotlinx.coroutines.flow.Flow

/** 全局标签（摘录、日记共用） */
@Dao
interface TagDao {

    @Query("SELECT * FROM tag ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tag ORDER BY name ASC")
    suspend fun getAll(): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(tag: TagEntity): Long

    @Delete
    suspend fun delete(tag: TagEntity)
}
