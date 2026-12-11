package com.local.lifebook.core.database

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AnniversaryDaoTest : RoomTestBase() {

    @Test
    fun observeAll_pinsFirstThenSortsByTargetDate() = runTest {
        val dao = db.anniversaryDao()
        dao.upsert(
            AnniversaryEntity(
                title = "生日",
                targetDate = 20_000L,
                repeatType = RepeatType.YEARLY,
                direction = AnniversaryDirection.COUNTDOWN,
            ),
        )
        dao.upsert(
            AnniversaryEntity(
                title = "结婚纪念日",
                targetDate = 19_000L,
                repeatType = RepeatType.YEARLY,
                direction = AnniversaryDirection.COUNT_UP,
                pinned = true,
            ),
        )
        dao.upsert(AnniversaryEntity(title = "入职", targetDate = 18_000L))

        val all = dao.observeAll().first()

        assertEquals(3, all.size)
        assertEquals("结婚纪念日", all.first().title)
        assertEquals(listOf(18_000L, 20_000L), all.drop(1).map { it.targetDate }.sorted())
    }

    @Test
    fun pinAndUnpin_isPersisted() = runTest {
        val dao = db.anniversaryDao()
        val id = dao.upsert(AnniversaryEntity(title = "旅行", targetDate = 20_000L))

        dao.setPinned(id, true)
        assertEquals(true, dao.getById(id)?.pinned)

        dao.setPinned(id, false)
        assertEquals(false, dao.getById(id)?.pinned)
    }
}
