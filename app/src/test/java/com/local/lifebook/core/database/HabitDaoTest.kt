package com.local.lifebook.core.database

import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.core.model.HabitFrequency
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitDaoTest : RoomTestBase() {

    @Test
    fun recordUpsert_replacesSameDayInsteadOfDuplicating() = runTest {
        val dao = db.habitDao()
        val habitId = dao.upsertHabit(
            HabitEntity(name = "喝水", frequency = HabitFrequency.DAILY, targetCount = 8, startDate = 20_000L),
        )

        dao.upsertRecord(HabitRecordEntity(habitId = habitId, date = 20_010L, count = 1))
        dao.upsertRecord(HabitRecordEntity(habitId = habitId, date = 20_010L, count = 3))

        val record = dao.getRecord(habitId, 20_010L)
        assertEquals(1, dao.count())
        assertEquals(3, record?.count)
        assertEquals(3, dao.sumCount(habitId, 20_010L, 20_010L))
    }

    @Test
    fun observeRecords_returnsOnlyRequestedRange() = runTest {
        val dao = db.habitDao()
        val habitId = dao.upsertHabit(HabitEntity(name = "阅读", startDate = 20_000L))
        listOf(20_001L, 20_005L, 20_010L, 20_020L).forEach { day ->
            dao.upsertRecord(HabitRecordEntity(habitId = habitId, date = day))
        }

        val ranged = dao.observeRecords(habitId, 20_005L, 20_010L).first()

        assertEquals(2, ranged.size)
        assertEquals(listOf(20_005L, 20_010L), ranged.map { it.date })
    }

    @Test
    fun deletingHabit_removesItsRecords() = runTest {
        val dao = db.habitDao()
        val habitId = dao.upsertHabit(HabitEntity(name = "冥想", startDate = 20_000L))
        dao.upsertRecord(HabitRecordEntity(habitId = habitId, date = 20_002L))

        dao.deleteRecordsOfHabit(habitId)
        dao.deleteHabit(dao.getHabit(habitId)!!)

        assertEquals(0, dao.count())
        assertEquals(null, dao.getHabit(habitId))
    }
}
