package com.example.otakumaster.ui.screens.add

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.repository.AddAnimeRepository
import com.example.otakumaster.data.repository.AddAnimeResult
import com.example.otakumaster.data.repository.NewAnimeInput
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 真实 Room 内存库；不读写用户正式数据库。 */
@RunWith(AndroidJUnit4::class)
class AddAnimeRoomTest {
    private fun database() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, OtakuDatabase::class.java).build()
    private fun input(id: String = "id", title: String = "AIR", series: String? = null) =
        NewAnimeInput(id, title, "intro", "completed", listOf("音乐"), series, 100L)

    @Test fun createsExactlyOneEventWithSameTimeAndDefaultEpisode() = runBlocking<Unit> {
        val db = database()
        try {
            val repo = AddAnimeRepository(db)
            val series = requireNotNull(repo.createSeries("系列"))
            assertEquals(AddAnimeResult.Saved, repo.save(input(series = series.id)))
            val a = requireNotNull(db.animeDao().getActiveById("id"))
            assertEquals("AIR", a.title); assertEquals("completed", a.currentStatus)
            assertEquals("intro", a.description); assertEquals(listOf("音乐"), a.tags)
            assertEquals(series.id, a.seriesId); assertEquals(0, a.episode); assertEquals(100L, a.createdAt)
            val events = db.animeStatusEventDao().getTimelineAsc("id")
            assertEquals(1, events.size); assertEquals("completed", events.single().status)
            assertEquals(100L, events.single().changedAt)
        } finally { db.close() }
    }
    @Test fun exactDuplicateExcludesDeletedAndDoesNotMatchCaseOrWildcards() = runBlocking<Unit> {
        val db = database()
        try {
            val repo = AddAnimeRepository(db)
            db.animeDao().insert(AnimeEntity(id = "existing", title = "Fate/Zero", currentStatus = "plan", createdAt = 1))
            db.animeDao().insert(AnimeEntity(id = "deleted", title = "AIR", currentStatus = "plan", createdAt = 1, isDeleted = true))
            assertEquals("existing", repo.findDuplicate(" Fate/Zero "))
            assertNull(repo.findDuplicate("fate/zero")); assertNull(repo.findDuplicate("Fate%")); assertNull(repo.findDuplicate("AIR"))
            assertEquals(AddAnimeResult.Duplicate("existing"), repo.save(input(title = "Fate/Zero")))
            assertNull(db.animeDao().getById("id"))
            assertEquals(AddAnimeResult.Saved, repo.save(input()))
        } finally { db.close() }
    }
    @Test fun concurrentCreatesAllowOneRecordAndOneEvent() = runBlocking<Unit> {
        val db = database()
        try {
            val repo = AddAnimeRepository(db)
            val results = (0..7).map { n -> async { repo.save(input(id = "id$n")) } }.awaitAll()
            assertEquals(1, results.count { it == AddAnimeResult.Saved })
            assertEquals(7, results.count { it is AddAnimeResult.Duplicate })
            val id = requireNotNull(repo.findDuplicate("AIR"))
            assertEquals(1, db.animeStatusEventDao().getTimelineAsc(id).size)
            assertEquals(1, db.animeDao().countByExactTitleActive("AIR"))
        } finally { db.close() }
    }
    @Test fun invalidSeriesRefusesWriteAndSeriesCreationIsIndependent() = runBlocking<Unit> {
        val db = database()
        try {
            val repo = AddAnimeRepository(db)
            val s = requireNotNull(repo.createSeries("  系列  "))
            assertEquals(s.id, repo.createSeries("系列")?.id)
            db.animeSeriesDao().softDelete(s.id, 20L)
            assertEquals(AddAnimeResult.InvalidSeries, repo.save(input(series = s.id)))
            assertNull(db.animeDao().getById("id"))
            val newSeries = requireNotNull(repo.createSeries("新系列"))
            assertNotNull(repo.activeSeries(newSeries.id))
            assertEquals(0, db.animeDao().countByExactTitleActive("AIR"))
        } finally { db.close() }
    }
    @Test fun eventInsertFailureRollsBackAnime() = runBlocking<Unit> {
        val db = database()
        try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_event BEFORE INSERT ON anime_status_event BEGIN SELECT RAISE(ABORT, 'test failure'); END")
            }
            val repo = AddAnimeRepository(db)
            var failed = false
            try { repo.save(input()) } catch (e: android.database.sqlite.SQLiteException) { failed = true }
            assertTrue(failed); assertNull(db.animeDao().getById("id"))
            assertEquals(0, db.animeStatusEventDao().getTimelineAsc("id").size)
        } finally { db.close() }
    }
}
