package com.local.lifebook.feature.anniversary.data

import com.local.lifebook.core.database.dao.AnniversaryDao
import com.local.lifebook.core.database.entity.AnniversaryEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class AnniversaryRepository @Inject constructor(
    private val anniversaryDao: AnniversaryDao,
) {

    val anniversaries: Flow<List<AnniversaryEntity>> = anniversaryDao.observeAll()

    fun anniversary(id: Long): Flow<AnniversaryEntity?> = anniversaryDao.observeById(id)

    suspend fun save(anniversary: AnniversaryEntity): Long = anniversaryDao.upsert(anniversary)

    suspend fun delete(anniversary: AnniversaryEntity) = anniversaryDao.delete(anniversary)

    suspend fun setPinned(id: Long, pinned: Boolean) = anniversaryDao.setPinned(id, pinned)
}
