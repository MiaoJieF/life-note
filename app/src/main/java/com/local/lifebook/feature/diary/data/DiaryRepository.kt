package com.local.lifebook.feature.diary.data

import com.local.lifebook.core.database.dao.DiaryDao
import com.local.lifebook.core.database.entity.DiaryEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class DiaryRepository @Inject constructor(
    private val diaryDao: DiaryDao,
) {

    /** 全部日记，跨月搜索与日历打点使用 */
    val allDiaries: Flow<List<DiaryEntity>> = diaryDao.observeAll()

    fun diariesInRange(from: Long, to: Long): Flow<List<DiaryEntity>> = diaryDao.observeInRange(from, to)

    suspend fun diary(id: Long): DiaryEntity? = diaryDao.getById(id)

    suspend fun save(diary: DiaryEntity): Long = diaryDao.upsert(diary)

    suspend fun delete(diary: DiaryEntity) = diaryDao.delete(diary)

    fun search(keyword: String, from: Long, to: Long): Flow<List<DiaryEntity>> =
        diaryDao.search(keyword, from, to)
}
