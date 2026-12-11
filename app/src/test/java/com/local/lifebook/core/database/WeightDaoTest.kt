package com.local.lifebook.core.database

import com.local.lifebook.core.database.entity.WeightRecordEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WeightDaoTest : RoomTestBase() {

    @Test
    fun observeAll_returnsNewestFirst() = runTest {
        val dao = db.weightDao()
        dao.upsert(WeightRecordEntity(recordedAt = 1_000L, weightGram = 63_000))
        dao.upsert(WeightRecordEntity(recordedAt = 3_000L, weightGram = 62_000))
        dao.upsert(WeightRecordEntity(recordedAt = 2_000L, weightGram = 62_500))

        val records = dao.observeAll().first()

        assertEquals(listOf(62_000, 62_500, 63_000), records.map { it.weightGram })
        assertEquals(3, dao.count())
    }

    @Test
    fun deletingRecord_removesOnlyThatRow() = runTest {
        val dao = db.weightDao()
        dao.upsert(WeightRecordEntity(recordedAt = 1_000L, weightGram = 63_000, note = "晨起"))
        dao.upsert(WeightRecordEntity(recordedAt = 2_000L, weightGram = 62_800))

        val target = dao.observeAll().first().first { it.note == "晨起" }
        dao.delete(target)

        assertEquals(1, dao.count())
        assertEquals(62_800, dao.observeAll().first().single().weightGram)
    }
}
