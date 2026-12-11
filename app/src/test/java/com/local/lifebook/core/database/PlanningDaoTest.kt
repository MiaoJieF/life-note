package com.local.lifebook.core.database

import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanningDaoTest : RoomTestBase() {

    @Test
    fun todo_completeRemovesFromDueList() = runTest {
        val todoDao = db.todoDao()
        val listId = todoDao.upsertList(TodoListEntity(name = "工作"))
        val id = todoDao.upsert(
            TodoEntity(
                listId = listId,
                title = "写周报",
                dueAt = 10_000L,
            ),
        )

        assertEquals(1, todoDao.observeDueInRange(0L, 20_000L).first().size)

        todoDao.setCompleted(id, completedAt = 9_000L)

        assertTrue(todoDao.observeDueInRange(0L, 20_000L).first().isEmpty())
        assertEquals(9_000L, todoDao.getById(id)?.completedAt)
    }

    @Test
    fun schedule_overlapQueryExcludesNonOverlapping() = runTest {
        val dao = db.scheduleDao()
        dao.upsert(ScheduleEntity(title = "早会", startAt = 1_000L, endAt = 2_000L))
        dao.upsert(ScheduleEntity(title = "午餐", startAt = 5_000L, endAt = 6_000L))

        val inMorning = dao.observeInRange(1_500L, 3_000L).first()

        assertEquals(1, inMorning.size)
        assertEquals("早会", inMorning.first().title)
    }

    @Test
    fun diary_searchMatchesTitleOrContent() = runTest {
        val dao = db.diaryDao()
        dao.upsert(DiaryEntity(date = 20_000L, title = "雨天", content = "在家读书"))
        dao.upsert(DiaryEntity(date = 20_001L, title = "晴天", content = "出门散步"))

        assertEquals(1, dao.search("读书", 0L, 1_000_000L).first().size)
        assertEquals(1, dao.search("晴天", 0L, 1_000_000L).first().size)
        assertEquals(2, dao.observeInRange(20_000L, 20_100L).first().size)
    }
}
