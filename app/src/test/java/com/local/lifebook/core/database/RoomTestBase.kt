package com.local.lifebook.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Room 单元测试基类：使用内存数据库，每个用例开始重建、结束关闭。
 * 通过 Robolectric 在 JVM 上运行，无需真机/模拟器。
 */
@RunWith(RobolectricTestRunner::class)
abstract class RoomTestBase {

    protected lateinit var db: LifeBookDatabase

    @Before
    fun createDatabase() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            LifeBookDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun closeDatabase() {
        db.close()
    }
}
