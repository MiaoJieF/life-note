package com.local.lifebook.feature.focus.data

import com.local.lifebook.core.database.dao.FocusDao
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.model.FocusMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class FocusRepository @Inject constructor(
    private val focusDao: FocusDao,
) {

    suspend fun startSession(session: FocusSessionEntity): Long = focusDao.insert(session)

    suspend fun finishSession(session: FocusSessionEntity) = focusDao.update(session)

    suspend fun unfinishedSession(): FocusSessionEntity? = focusDao.getUnfinishedSession()

    /** 异常退出后把未结束的会话收尾为未完成记录，避免统计数据悬空 */
    suspend fun finalizeUnfinished(nowMillis: Long) {
        focusDao.getUnfinishedSessions().forEach { session ->
            val actual = ((nowMillis - session.startedAt) / 1000L).toInt().coerceAtLeast(0)
            focusDao.update(
                session.copy(
                    endedAt = nowMillis,
                    actualSeconds = actual,
                    completed = false,
                ),
            )
        }
    }

    fun allSessions(): Flow<List<FocusSessionEntity>> = focusDao.observeAll()

    fun sessions(from: Long, to: Long): Flow<List<FocusSessionEntity>> = focusDao.observeInRange(from, to)

    fun completedSeconds(mode: FocusMode, from: Long, to: Long): Flow<Long> =
        focusDao.observeCompletedSeconds(mode, from, to)

    fun completedCount(mode: FocusMode, from: Long, to: Long): Flow<Int> =
        focusDao.observeCompletedCount(mode, from, to)
}
