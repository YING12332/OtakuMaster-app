package com.example.otakumaster.ui.screens.detail

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.repository.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditAnimeRoomTest {
    private suspend fun fixture(block: suspend (OtakuDatabase, EditAnimeRepository, EditAnimeRecord) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, OtakuDatabase::class.java).build()
        try {
            val add = AddAnimeRepository(db)
            assertEquals(AddAnimeResult.Saved, add.save(NewAnimeInput("a", "AIR", "intro", "plan", listOf("音乐"), null, 100)))
            val repo = EditAnimeRepository(db)
            block(db, repo, requireNotNull(repo.load("a")))
        } finally { db.close() }
    }
    @Test fun onlyChangedFieldsWriteAndHistoryRemains() = runBlocking<Unit> { fixture { db, repo, r ->
        val before = requireNotNull(db.animeDao().getActiveById("a"))
        db.animeDao().update(before.copy(episode = 13, currentStatus = "watching", extraJson = "{\"x\":1}"))
        val events = db.animeStatusEventDao().getTimelineAsc("a")
        assertEquals(EditAnimeResult.Saved, repo.save(EditAnimeInput("a", r.fields, r.fields.copy(description = "new", tags = listOf("奇幻", "音乐")))))
        val after = requireNotNull(db.animeDao().getActiveById("a"))
        assertEquals(before.copy(episode = 13, currentStatus = "watching", extraJson = "{\"x\":1}", description = "new", tags = listOf("奇幻", "音乐")), after)
        assertEquals(events, db.animeStatusEventDao().getTimelineAsc("a"))
    } }
    @Test fun duplicateExcludesSelfAndDeletedButRejectsExactOther() = runBlocking<Unit> { fixture { db, repo, r ->
        val add = AddAnimeRepository(db)
        assertNull(repo.findDuplicate("AIR", "a"))
        add.save(NewAnimeInput("b", "Other", "", "plan", emptyList(), null, 100))
        assertNull(repo.findDuplicate("other", "a")); assertNull(repo.findDuplicate("Oth%", "a"))
        assertEquals(EditAnimeResult.Duplicate("b"), repo.save(EditAnimeInput("a", r.fields, r.fields.copy(title = "Other"))))
        repo.delete("b", 200)
        assertEquals(EditAnimeResult.Saved, repo.save(EditAnimeInput("a", r.fields, r.fields.copy(title = "Other"))))
        assertEquals("Other", repo.load("a")?.fields?.title)
    } }
    @Test fun concurrentDifferentFieldsMergeAndSameFieldConflicts() = runBlocking<Unit> { fixture { _, repo, r ->
        assertEquals(EditAnimeResult.Saved, repo.save(EditAnimeInput("a", r.fields, r.fields.copy(title = "new"))))
        assertEquals(EditAnimeResult.Saved, repo.save(EditAnimeInput("a", r.fields, r.fields.copy(description = "new intro"))))
        assertEquals(EditAnimeResult.Conflict(listOf("番剧名称")), repo.save(EditAnimeInput("a", r.fields, r.fields.copy(title = "third"))))
        assertEquals(r.fields.copy(title = "new", description = "new intro"), repo.load("a")?.fields)
    } }
    @Test fun invalidSeriesAndSoftDeleteAreProtected() = runBlocking<Unit> { fixture { db, repo, r ->
        assertEquals(EditAnimeResult.InvalidSeries, repo.save(EditAnimeInput("a", r.fields, r.fields.copy(seriesId = "missing"))))
        val s = requireNotNull(AddAnimeRepository(db).createSeries("series"))
        assertEquals(EditAnimeResult.Saved, repo.save(EditAnimeInput("a", r.fields, r.fields.copy(seriesId = s.id))))
        val changed = requireNotNull(repo.load("a"))
        assertEquals(EditAnimeResult.Saved, repo.save(EditAnimeInput("a", changed.fields, changed.fields.copy(seriesId = null))))
        assertNotNull(db.animeSeriesDao().getActiveById(s.id))
        assertTrue(repo.delete("a", 201)); assertFalse(repo.delete("a", 202))
        assertEquals(201L, db.animeDao().getById("a")?.deletedAt)
        assertEquals(EditAnimeResult.Missing, repo.save(EditAnimeInput("a", r.fields, r.fields.copy(description = "new"))))
        assertEquals(1, db.animeStatusEventDao().getTimelineAsc("a").size)
    } }
    @Test fun secondFieldFailureRollsBackFirstField() = runBlocking<Unit> { fixture { db, repo, r ->
        withContext(Dispatchers.IO) {
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_description BEFORE UPDATE OF description ON anime BEGIN SELECT RAISE(ABORT, 'test failure'); END")
        }
        var failed = false
        try { repo.save(EditAnimeInput("a", r.fields, r.fields.copy(title = "new", description = "new"))) }
        catch (e: android.database.sqlite.SQLiteException) { failed = true }
        assertTrue(failed); assertEquals(r.fields, repo.load("a")?.fields)
    } }
}
