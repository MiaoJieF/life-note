package com.local.lifebook.feature.weight.data

import com.local.lifebook.core.database.dao.WeightDao
import com.local.lifebook.core.database.entity.WeightRecordEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class WeightRepository @Inject constructor(
    private val weightDao: WeightDao,
) {

    val records: Flow<List<WeightRecordEntity>> = weightDao.observeAll()

    suspend fun save(record: WeightRecordEntity): Long = weightDao.upsert(record)

    suspend fun delete(record: WeightRecordEntity) = weightDao.delete(record)
}
