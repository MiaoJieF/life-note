package com.local.lifebook.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import kotlinx.coroutines.flow.Flow

/** 待办清单与任务 */
@Dao
interface TodoDao {

    // ---------- 清单 ----------

    @Query("SELECT * FROM todo_list ORDER BY sortOrder ASC, id ASC")
    fun observeLists(): Flow<List<TodoListEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertList(list: TodoListEntity): Long

    @Update
    suspend fun updateList(list: TodoListEntity)

    @Delete
    suspend fun deleteList(list: TodoListEntity)

    @Query("DELETE FROM todo WHERE listId = :listId")
    suspend fun deleteTodosOfList(listId: Long)

    @Query("DELETE FROM todo WHERE parentId = :parentId")
    suspend fun deleteSubtasks(parentId: Long)

    // ---------- 任务 ----------

    @Query(
        "SELECT * FROM todo WHERE listId = :listId AND parentId IS NULL " +
            "ORDER BY completedAt IS NOT NULL, sortOrder ASC, id ASC",
    )
    fun observeTodosOfList(listId: Long): Flow<List<TodoEntity>>

    /** 所有顶层任务（不含子任务），未完成优先，再按截止时间排序 */
    @Query(
        "SELECT * FROM todo WHERE parentId IS NULL " +
            "ORDER BY completedAt IS NOT NULL, CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, " +
            "dueAt ASC, sortOrder ASC, id ASC",
    )
    fun observeAll(): Flow<List<TodoEntity>>

    /** 全部子任务，用于列表页统计每个任务的完成进度 */
    @Query("SELECT * FROM todo WHERE parentId IS NOT NULL ORDER BY sortOrder ASC, id ASC")
    fun observeAllSubtasks(): Flow<List<TodoEntity>>

    /** 未完成且配置了提醒的任务，用于重启后重排闹钟 */
    @Query("SELECT * FROM todo WHERE completedAt IS NULL AND remindAt IS NOT NULL")
    fun observePendingReminders(): Flow<List<TodoEntity>>

    @Query(
        "SELECT * FROM todo WHERE completedAt IS NULL AND dueAt IS NOT NULL " +
            "AND dueAt >= :from AND dueAt < :to ORDER BY dueAt ASC, priority DESC",
    )
    fun observeDueInRange(from: Long, to: Long): Flow<List<TodoEntity>>

    @Query(
        "SELECT * FROM todo WHERE completedAt IS NULL AND dueAt IS NOT NULL " +
            "AND dueAt < :now ORDER BY dueAt ASC",
    )
    fun observeOverdue(now: Long): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todo WHERE parentId = :parentId ORDER BY sortOrder ASC, id ASC")
    fun observeSubtasks(parentId: Long): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todo WHERE id = :id")
    suspend fun getById(id: Long): TodoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(todo: TodoEntity): Long

    @Update
    suspend fun update(todo: TodoEntity)

    @Delete
    suspend fun delete(todo: TodoEntity)

    @Query("UPDATE todo SET completedAt = :completedAt WHERE id = :id")
    suspend fun setCompleted(id: Long, completedAt: Long?)

    @Query("UPDATE todo SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("SELECT COUNT(*) FROM todo")
    suspend fun count(): Int
}
