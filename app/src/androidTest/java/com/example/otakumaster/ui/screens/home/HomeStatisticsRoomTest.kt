package com.example.otakumaster.ui.screens.home

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.query.LibraryStatistics
import com.example.otakumaster.data.repository.AnimeRepository
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 在独立内存数据库中验证同一条 Flow 的自动更新；绝不打开用户正式数据库。 */
@RunWith(AndroidJUnit4::class)
class HomeStatisticsRoomTest {
    @Test
    fun observesBothTablesAndSoftDeletion() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, OtakuDatabase::class.java).build()
        try {
            val repo = AnimeRepository(db)
            val anime = db.animeDao()
            val series = db.animeSeriesDao()
            val snapshots = Channel<LibraryStatistics>(Channel.UNLIMITED)
            val collector = launch {
                repo.observeLibraryStatistics().collect { snapshots.send(it) }
            }
            try {
                suspend fun expect(total: Long, watching: Long, groups: Long, plan: Long) {
                    val expected = LibraryStatistics(total, watching, groups, planCount = plan)
                    assertEquals(expected, withTimeout(10_000L) { snapshots.receive() })
                    assertEquals(expected, repo.getLibraryStatistics())
                }
                expect(0, 0, 0, 0)
                anime.insert(AnimeEntity(id = "test-anime", title = "测试番剧", currentStatus = "plan", createdAt = 1L))
                expect(1, 0, 1, 1)
                series.insert(AnimeSeriesEntity(id = "test-series", name = "空系列"))
                // 空系列不改变统计值，distinctUntilChanged 不会重复发送。
                assertEquals(1L, repo.getLibraryStatistics().seriesCount)
                val original = requireNotNull(anime.getActiveById("test-anime"))
                // 只改变想看数、总量和在看数不变，也必须触发 Flow。
                anime.update(original.copy(currentStatus = "completed"))
                expect(1, 0, 1, 0)
                anime.update(original.copy(currentStatus = "plan"))
                expect(1, 0, 1, 1)
                anime.update(original.copy(currentStatus = "watching"))
                expect(1, 1, 1, 0)
                anime.softDelete("test-anime", 2L)
                expect(0, 0, 0, 0)
                anime.restore("test-anime")
                expect(1, 1, 1, 0)
                anime.update(original.copy(seriesId = "test-series", currentStatus = "watching"))
                anime.insert(AnimeEntity(id = "member", title = "同系列", seriesId = "test-series",
                    currentStatus = "plan", createdAt = 2L))
                expect(2, 1, 1, 1)
                anime.insert(AnimeEntity(id = "single", title = "独立番剧", currentStatus = "plan", createdAt = 3L))
                expect(3, 1, 2, 2)
                series.softDelete("test-series", 3L)
                expect(3, 1, 3, 2)
                series.restore("test-series")
                expect(3, 1, 2, 2)
            } finally {
                collector.cancelAndJoin()
                snapshots.close()
            }
        } finally {
            db.close()
        }
    }
}
