package com.example.otakumaster.ui.screens.add

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.query.SeriesDeleteResult
import com.example.otakumaster.data.query.SeriesRenameResult
import com.example.otakumaster.data.repository.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeriesManagementRoomTest {
    private suspend fun fixture(block: suspend (OtakuDatabase, AnimeSeriesRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, OtakuDatabase::class.java).build()
        try { block(db, AnimeSeriesRepository(db)) } finally { db.close() }
    }
    private fun member(id: String, sid: String?, deleted: Boolean = false, status: String = "watching") =
        AnimeEntity(id = id, title = id, description = "保留", currentStatus = status, tags = listOf("音乐"),
            seriesId = sid, createdAt = 12L, isDeleted = deleted, deletedAt = if (deleted) 20L else null, episode = 13, extraJson = "{\"x\":1}")

    @Test fun projectionCountsActiveAcrossStatusesAndObservesEmptySeries() = runBlocking<Unit> { fixture { db, repo ->
        val a = requireNotNull(repo.createManagedSeries("a")); val b = requireNotNull(repo.createManagedSeries("b"))
        listOf("plan", "watching", "completed", "dropped").forEach { status -> db.animeDao().insert(member(status, a.id, status = status)) }
        db.animeDao().insert(member("old", a.id, true)); db.animeDao().insert(member("independent", null))
        assertEquals(mapOf(a.id to 4, b.id to 0), repo.observeManagementRows().first().associate { it.id to it.animeCount })
        db.animeDao().editSeries("watching", b.id)
        assertEquals(mapOf(a.id to 3, b.id to 1), repo.observeManagementRows().first().associate { it.id to it.animeCount })
    } }
    @Test fun strictCreateAndSelectorShareTransactionWithoutFalseSuccess() = runBlocking<Unit> { fixture { _, repo ->
        val results = (1..12).map { async { repo.createManagedSeries(" Fate%_ ") } }.awaitAll()
        val created = results.filterNotNull().single()
        assertEquals(created.id, repo.createOrGetActiveSeries("Fate%_").id)
        assertNull(repo.createManagedSeries("Fate%_")); assertNotNull(repo.createManagedSeries("fate%_"))
        repo.softDeleteSeries(created.id, 5L)
        assertNotNull(repo.createManagedSeries("Fate%_"))
    } }
    @Test fun renameUpdatesNameOnlyAndRejectsDuplicateOrStaleName() = runBlocking<Unit> { fixture { db, repo ->
        val a = requireNotNull(repo.createManagedSeries("a")); repo.createManagedSeries("b")
        val before = a.copy(extraJson = "{\"x\":1}"); db.animeSeriesDao().update(before)
        val anime = member("m", a.id); db.animeDao().insert(anime)
        assertEquals(SeriesRenameResult.Duplicate, repo.renameManagedSeries(a.id, "a", "b"))
        assertEquals(SeriesRenameResult.Unchanged, repo.renameManagedSeries(a.id, "a", " a "))
        assertEquals(SeriesRenameResult.Applied, repo.renameManagedSeries(a.id, "a", " A "))
        assertEquals(SeriesRenameResult.Changed, repo.renameManagedSeries(a.id, "a", "c"))
        assertEquals(before.copy(name = "A"), repo.getActiveById(a.id))
        assertEquals(anime, db.animeDao().getById("m"))
    } }
    @Test fun defaultDeleteDetachesEveryMemberAndPreservesExistingDeletionTime() = runBlocking<Unit> { fixture { db, repo ->
        val s = requireNotNull(repo.createManagedSeries("series")); val other = requireNotNull(repo.createManagedSeries("other"))
        val active = member("a", s.id); val old = member("old", s.id, true); val unrelated = member("b", other.id)
        listOf(active, old, unrelated).forEach { db.animeDao().insert(it) }
        val p = requireNotNull(repo.previewManagedDelete(s.id))
        assertEquals(1, p.animeCount)
        assertEquals(SeriesDeleteResult.Deleted(0), repo.deleteManagedSeries(p, false, 99L))
        assertEquals(active.copy(seriesId = null), db.animeDao().getById("a"))
        assertEquals(old.copy(seriesId = null), db.animeDao().getById("old"))
        assertEquals(unrelated, db.animeDao().getById("b"))
        assertEquals(s.copy(isDeleted = true, deletedAt = 99L), repo.getById(s.id))
        assertEquals(SeriesDeleteResult.Missing, repo.deleteManagedSeries(p, true, 100L))
    } }
    @Test fun syncDeletePreservesHistoryAndRestoreRemainsStandalone() = runBlocking<Unit> { fixture { db, repo ->
        val s = requireNotNull(repo.createManagedSeries("series"))
        assertEquals(AddAnimeResult.Saved, AddAnimeRepository(db).save(NewAnimeInput("a", "Anime", "intro", "plan", listOf("音乐"), s.id, 100L)))
        val before = requireNotNull(db.animeDao().getById("a"))
        val old = member("old", s.id, true); db.animeDao().insert(old)
        val textRepo = AnimeTextEntryRepository(db); val text = textRepo.addText("a", "保留痕迹", 120L)
        val history = db.animeStatusEventDao().getTimelineAsc("a")
        val p = requireNotNull(repo.previewManagedDelete(s.id))
        assertEquals(SeriesDeleteResult.Deleted(1), repo.deleteManagedSeries(p, true, 200L))
        assertEquals(before.copy(seriesId = null, isDeleted = true, deletedAt = 200L), db.animeDao().getById("a"))
        assertEquals(old.copy(seriesId = null), db.animeDao().getById("old"))
        assertEquals(history, db.animeStatusEventDao().getTimelineAsc("a"))
        assertEquals(text, textRepo.getById(text.id))
        db.animeDao().restore("a")
        assertEquals(before.copy(seriesId = null), db.animeDao().getActiveById("a"))
    } }
    @Test fun sameMemberCountButDifferentIdsRequiresFreshConfirmation() = runBlocking<Unit> { fixture { db, repo ->
        val s = requireNotNull(repo.createManagedSeries("series"))
        db.animeDao().insert(member("a", s.id)); db.animeDao().insert(member("b", null))
        val p = requireNotNull(repo.previewManagedDelete(s.id))
        db.animeDao().editSeries("a", null); db.animeDao().editSeries("b", s.id)
        val result = repo.deleteManagedSeries(p, true, 200L)
        assertTrue(result is SeriesDeleteResult.Changed)
        assertEquals(listOf("b"), (result as SeriesDeleteResult.Changed).preview.activeIds)
        assertNotNull(repo.getActiveById(s.id)); assertNotNull(db.animeDao().getActiveById("b"))
    } }
    @Test fun lastStepFailureRollsBackMemberDeletionAndDetachment() = runBlocking<Unit> { fixture { db, repo ->
        val s = requireNotNull(repo.createManagedSeries("series")); val a = member("a", s.id); val old = member("old", s.id, true)
        db.animeDao().insert(a); db.animeDao().insert(old)
        val p = requireNotNull(repo.previewManagedDelete(s.id))
        withContext(Dispatchers.IO) { db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_series_delete BEFORE UPDATE OF isDeleted ON anime_series BEGIN SELECT RAISE(ABORT, 'test failure'); END") }
        assertTrue(runCatching { repo.deleteManagedSeries(p, true, 200L) }.isFailure)
        assertEquals(a, db.animeDao().getById("a")); assertEquals(old, db.animeDao().getById("old")); assertEquals(s, repo.getActiveById(s.id))
    } }
}
