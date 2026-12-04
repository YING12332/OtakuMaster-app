package com.example.otakumaster.ui.screens.detail

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.repository.AddAnimeRepository
import com.example.otakumaster.data.repository.AddAnimeResult
import com.example.otakumaster.data.repository.NewAnimeInput
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** OTK-20 R2：直接关联系列必须只写 seriesId，且不覆盖并发关联。测试使用隔离内存库。 */
@RunWith(AndroidJUnit4::class)
class AnimeDetailSeriesRoomTest {
    private suspend fun fixture(block: suspend (OtakuDatabase, AddAnimeRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            OtakuDatabase::class.java).build()
        try {
            val add = AddAnimeRepository(db)
            assertEquals(AddAnimeResult.Saved, add.save(NewAnimeInput("a", "AIR", "intro", "plan", listOf("音乐"), null, 100)))
            block(db, add)
        } finally { db.close() }
    }

    @Test fun directAttachChangesOnlySeriesId() = runBlocking<Unit> { fixture { db, add ->
        val series = requireNotNull(add.createSeries("series"))
        val dao = db.animeDao()
        val initial = requireNotNull(dao.getActiveById("a"))
        dao.update(initial.copy(episode = 12, extraJson = "{\"x\":1}"))
        val before = requireNotNull(dao.getActiveById("a"))
        val events = db.animeStatusEventDao().getTimelineAsc("a")
        attachDetailSeries(db, "a", null, series.id)
        assertEquals(before.copy(seriesId = series.id), dao.getActiveById("a"))
        assertEquals(events, db.animeStatusEventDao().getTimelineAsc("a"))
    } }

    @Test fun invalidTargetAndChangedAssociationAreRejected() = runBlocking<Unit> { fixture { db, add ->
        val first = requireNotNull(add.createSeries("first"))
        val second = requireNotNull(add.createSeries("second"))
        val dao = db.animeDao()
        try {
            attachDetailSeries(db, "a", null, "missing")
            fail("missing series must be rejected")
        } catch (_: IllegalStateException) { }
        assertNull(dao.getActiveById("a")?.seriesId)
        attachDetailSeries(db, "a", null, first.id)
        try {
            attachDetailSeries(db, "a", null, second.id)
            fail("concurrent association must not be overwritten")
        } catch (_: IllegalStateException) { }
        assertEquals(first.id, dao.getActiveById("a")?.seriesId)
        try {
            attachDetailSeries(db, "a", first.id, second.id)
            fail("direct attach must not transfer active members")
        } catch (_: IllegalStateException) { }
        assertEquals(first.id, dao.getActiveById("a")?.seriesId)
    } }
}
