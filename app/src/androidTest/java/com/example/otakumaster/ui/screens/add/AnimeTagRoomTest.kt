package com.example.otakumaster.ui.screens.add

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.repository.AnimeTagRepository
import com.example.otakumaster.data.db.Converters
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 独立内存库，不读写正式用户数据库。 */
@RunWith(AndroidJUnit4::class)
class AnimeTagRoomTest {
    private fun database() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, OtakuDatabase::class.java).build()
    private fun anime(id: String, tags: List<String>, deleted: Boolean = false, status: String = "plan") =
        AnimeEntity(id = id, title = id, tags = tags, isDeleted = deleted, createdAt = 1L, currentStatus = status)

    @Test fun activeRowsCountAcrossStatusesAndIgnoreDeleted() = runBlocking<Unit> {
        val db = database()
        try {
            db.animeDao().insert(anime("a", listOf("奇幻", "奇幻", "  ", "Sci-Fi")))
            db.animeDao().insert(anime("b", listOf("奇幻", "sci-fi"), status = "completed"))
            db.animeDao().insert(anime("c", listOf("deleted-only"), deleted = true))
            val rows = AnimeTagRepository(db).loadRows()
            assertEquals(2, rows.size)
            assertEquals(mapOf("奇幻" to 2, "Sci-Fi" to 1, "sci-fi" to 1), countAnimeTags(rows))
            assertEquals(listOf("奇幻", "奇幻", "  ", "Sci-Fi"), db.animeDao().getById("a")?.tags)
        } finally { db.close() }
    }
    @Test fun newSnapshotObservesEditDeleteAndRestoreWithoutMutatingOldSnapshot() = runBlocking<Unit> {
        val db = database()
        try {
            val dao = db.animeDao(); val repo = AnimeTagRepository(db)
            dao.insert(anime("a", listOf("old")))
            val before = repo.loadRows()
            dao.editTags("a", Converters().toString(listOf("new")))
            assertEquals(mapOf("new" to 1), countAnimeTags(repo.loadRows()))
            dao.softDelete("a", 5L); assertTrue(repo.loadRows().isEmpty())
            dao.restore("a"); assertEquals(mapOf("new" to 1), countAnimeTags(repo.loadRows()))
            assertEquals(mapOf("old" to 1), countAnimeTags(before))
        } finally { db.close() }
    }
    @Test fun malformedJsonReportsFailureInsteadOfEmptyLibrary() = runBlocking<Unit> {
        val db = database()
        try {
            db.animeDao().insert(anime("a", listOf("old")))
            db.animeDao().editTags("a", "malformed")
            var failed = false
            try { AnimeTagRepository(db).loadRows() } catch (_: org.json.JSONException) { failed = true }
            assertTrue(failed)
        } finally { db.close() }
    }
}
