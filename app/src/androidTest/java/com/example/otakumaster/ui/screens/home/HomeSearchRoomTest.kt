package com.example.otakumaster.ui.screens.home

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.data.repository.HomeSearchRepository
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 仅使用独立内存数据库，验证真实 Room 投影及三个表的观察行为。 */
@RunWith(AndroidJUnit4::class)
class HomeSearchRoomTest {
    private fun database(): OtakuDatabase = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, OtakuDatabase::class.java
    ).build()

    @Test fun projectionPreservesStatusTimeAndSeriesSemantics() = runBlocking {
        val db = database()
        try {
            val anime = db.animeDao()
            val events = db.animeStatusEventDao()
            val series = db.animeSeriesDao()
            val repo = HomeSearchRepository(db)
            series.insert(AnimeSeriesEntity(id = "s", name = "系列"))
            series.insert(AnimeSeriesEntity(id = "gone", name = "已删除", isDeleted = true))
            anime.insert(AnimeEntity(id = "a", title = "夏日重现", currentStatus = "plan", createdAt = 10, seriesId = "s"))
            anime.insert(AnimeEntity(id = "b", title = "Fate", currentStatus = "watching", createdAt = 20, seriesId = "gone"))
            anime.insert(AnimeEntity(id = "c", title = "删除", currentStatus = "plan", createdAt = 30, isDeleted = true))
            anime.insert(AnimeEntity(id = "d", title = "独立", currentStatus = "completed", createdAt = 40))
            events.insert(AnimeStatusEventEntity("e1", "a", "plan", 50))
            events.insert(AnimeStatusEventEntity("e2", "a", "plan", 70))
            events.insert(AnimeStatusEventEntity("e3", "a", "watching", 90))
            events.insert(AnimeStatusEventEntity("e4", "b", "plan", 99))
            assertEquals(listOf(
                HomeSearchRecord("a", "夏日重现", "plan", "s", "系列", 10, 70),
                HomeSearchRecord("b", "Fate", "watching", null, null, 20, 20),
                HomeSearchRecord("d", "独立", "completed", null, null, 40, 40)
            ), repo.getRecords())
        } finally { db.close() }
    }

    @Test fun observesAllThreeTablesAndRestoresSoftDeletedRecords() = runBlocking {
        val db = database()
        try {
            val anime = db.animeDao()
            val series = db.animeSeriesDao()
            val repo = HomeSearchRepository(db)
            val snapshots = Channel<List<HomeSearchRecord>>(Channel.UNLIMITED)
            val job = launch { repo.observeRecords().collect { snapshots.send(it) } }
            try {
                suspend fun expect(vararg records: HomeSearchRecord) {
                    val expected = records.toList()
                    assertEquals(expected, withTimeout(10_000L) { snapshots.receive() })
                    assertEquals(expected, repo.getRecords())
                }
                expect()
                series.insert(AnimeSeriesEntity(id = "s", name = "原系列"))
                val initial = AnimeEntity(id = "a", title = "原标题", currentStatus = "plan", createdAt = 10, seriesId = "s")
                anime.insert(initial)
                var r = HomeSearchRecord("a", "原标题", "plan", "s", "原系列", 10, 10)
                expect(r)
                anime.update(initial.copy(title = "新标题", currentStatus = "watching"))
                r = r.copy(title = "新标题", currentStatus = "watching")
                expect(r)
                db.animeStatusEventDao().insert(AnimeStatusEventEntity("event", "a", "watching", 100))
                r = r.copy(effectiveUpdatedAt = 100)
                expect(r)
                series.update(requireNotNull(series.getActiveById("s")).copy(name = "新系列"))
                r = r.copy(seriesName = "新系列")
                expect(r)
                series.softDelete("s", 200)
                expect(r.copy(seriesId = null, seriesName = null))
                series.restore("s")
                expect(r)
                anime.softDelete("a", 300)
                expect()
                anime.restore("a")
                expect(r)
            } finally {
                job.cancelAndJoin()
                snapshots.close()
            }
        } finally { db.close() }
    }

    @Test fun nonSearchFieldsDoNotChangeProjection() = runBlocking {
        val db = database()
        try {
            val dao = db.animeDao()
            val original = AnimeEntity(id = "a", title = "Fate", currentStatus = "plan", createdAt = 10)
            dao.insert(original)
            val repo = HomeSearchRepository(db)
            val before = repo.getRecords()
            dao.update(original.copy(description = "新的简介", extraJson = "{\"test\":true}"))
            assertEquals(before, repo.getRecords())
        } finally { db.close() }
    }
    // OTK-10：集数与标签已成为投影字段，不再属于上一个测试的非搜索字段。
    @Test fun metadataProjectionPreservesNullableEpisodeAndTagOrder() = runBlocking {
        val db = database()
        try {
            val dao = db.animeDao()
            dao.insert(AnimeEntity(id = "a", title = "零", currentStatus = "plan", createdAt = 1))
            dao.insert(AnimeEntity(id = "b", title = "空", currentStatus = "plan", createdAt = 2,
                episode = null, tags = listOf("奇幻", "含,逗号", "\"引号\"", "日本語")))
            dao.insert(AnimeEntity(id = "c", title = "负值", currentStatus = "watching", createdAt = 3,
                episode = -1, tags = listOf("原始标签")))
            val rows = dao.getHomeSearchRecords()
            assertEquals(listOf(0, null, -1), rows.map { it.episode })
            assertEquals(emptyList<String>(), rows[0].tags)
            assertEquals(listOf("奇幻", "含,逗号", "\"引号\"", "日本語"), rows[1].tags)
            assertEquals(listOf("原始标签"), rows[2].tags)
        } finally { db.close() }
    }

    @Test fun observesEpisodeAndTagsWithoutChangingIdentity() = runBlocking {
        val db = database()
        try {
            val dao = db.animeDao()
            val original = AnimeEntity(id = "a", title = "Fate", currentStatus = "watching", createdAt = 10)
            dao.insert(original)
            val repo = HomeSearchRepository(db)
            val snapshots = Channel<List<HomeSearchRecord>>(Channel.UNLIMITED)
            val job = launch { repo.observeRecords().collect { snapshots.send(it) } }
            try {
                val before = withTimeout(10_000L) { snapshots.receive() }.single()
                dao.update(original.copy(episode = 12))
                val progress = withTimeout(10_000L) { snapshots.receive() }.single()
                assertEquals(before.copy(episode = 12), progress)
                dao.update(original.copy(episode = 12, tags = listOf("战斗", "奇幻")))
                val tagged = withTimeout(10_000L) { snapshots.receive() }.single()
                assertEquals(progress.copy(tags = listOf("战斗", "奇幻")), tagged)
                assertEquals(listOf(tagged), repo.getRecords())
            } finally { job.cancelAndJoin(); snapshots.close() }
        } finally { db.close() }
    }
    @Test fun missingSeriesIsStandaloneWithoutRewritingStoredAssociation() = runBlocking {
        val db = database()
        try {
            val dao = db.animeDao()
            val original = AnimeEntity(id = "orphan", title = "独立显示", currentStatus = "plan",
                createdAt = 1, seriesId = "not-existing")
            dao.insert(original)
            val projected = dao.getHomeSearchRecords().single()
            assertNull(projected.seriesId); assertNull(projected.seriesName)
            // 恢复关联目标后，原始 seriesId 仍在，无须修复番剧实体。
            db.animeSeriesDao().insert(AnimeSeriesEntity(id = "not-existing", name = "恢复系列"))
            assertEquals("not-existing", dao.getHomeSearchRecords().single().seriesId)
            assertEquals("恢复系列", dao.getHomeSearchRecords().single().seriesName)
        } finally { db.close() }
    }
    @Test fun traceTimeObservesEditDeleteAndRestore() = runBlocking {
        val db = database()
        try {
            db.animeDao().insert(AnimeEntity(id = "a", title = "A", currentStatus = "plan", createdAt = 1))
            val repo = HomeSearchRepository(db)
            val trace = db.animeTextEntryDao()
            val updates = Channel<List<HomeSearchRecord>>(Channel.UNLIMITED)
            val job = launch { repo.observeRecords().collect { updates.send(it) } }
            try {
                suspend fun expect(time: Long?) {
                    assertEquals(time, withTimeout(10_000L) { updates.receive() }.single().latestTraceAt)
                    assertEquals(time, repo.getRecords().single().latestTraceAt)
                }
                expect(null)
                val first = AnimeTextEntryEntity("t1", "a", "记录", 10)
                trace.insert(first); expect(10L)
                trace.insert(AnimeTextEntryEntity("t2", "a", "另一条", 20)); expect(20L)
                trace.update(first.copy(timeAt = 30, isEdited = 1)); expect(30L)
                trace.softDelete("t1", 40); expect(20L)
                trace.softDelete("t2", 41); expect(null)
                trace.restore("t1"); expect(30L)
            } finally { job.cancelAndJoin(); updates.close() }
        } finally { db.close() }
    }
}
