package com.example.otakumaster.ui.screens.add

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.repository.AddAnimeRepository
import com.example.otakumaster.data.repository.AnimeSeriesRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 使用独立内存库，不操作用户数据。 */
@RunWith(AndroidJUnit4::class)
class SeriesSelectorRoomTest {
    private fun database() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, OtakuDatabase::class.java).build()

    @Test fun concurrentSelectorAndAddRepositoryCreationReuseOneActiveRecord() = runBlocking<Unit> {
        val db = database()
        try {
            val results = (1..12).map { n -> async {
                if (n % 2 == 0) requireNotNull(AddAnimeRepository(db).createSeries("  Fate  "))
                else AnimeSeriesRepository(db).createOrGetActiveSeries("Fate")
            } }.awaitAll()
            assertEquals(1, results.map { it.id }.distinct().size)
            assertEquals(1, db.animeSeriesDao().countByExactNameActive("Fate"))
        } finally { db.close() }
    }
    @Test fun exactIdentityIgnoresDeletedAndHandlesWildcardsLiterally() = runBlocking<Unit> {
        val db = database()
        try {
            val repo = AnimeSeriesRepository(db)
            val dead = repo.createOrGetActiveSeries("Fate%_")
            repo.softDeleteSeries(dead.id, 20L)
            val current = repo.createOrGetActiveSeries(" Fate%_ ")
            assertNotEquals(dead.id, current.id)
            assertEquals(current.id, repo.createOrGetActiveSeries("Fate%_").id)
            assertNotEquals(current.id, repo.createOrGetActiveSeries("fate%_").id)
            assertNotEquals(current.id, repo.createOrGetActiveSeries("FateXY").id)
            assertNull(repo.getActiveById(dead.id))
            assertEquals(3, repo.listCreatedAtDesc().size)
            assertTrue(runCatching { repo.createOrGetActiveSeries("  ") }.isFailure)
        } finally { db.close() }
    }
    @Test fun historicalDuplicatesReturnStableIdWithoutRewritingOrDeleting() = runBlocking<Unit> {
        val db = database()
        try {
            val dao = db.animeSeriesDao()
            dao.insert(AnimeSeriesEntity(id = "z", name = "系列", createdAt = 100))
            dao.insert(AnimeSeriesEntity(id = "a", name = "系列", createdAt = 1))
            val repo = AnimeSeriesRepository(db)
            assertEquals("a", repo.createOrGetActiveSeries("系列").id)
            assertEquals(2, dao.countByExactNameActive("系列"))
            assertEquals(listOf("z", "a"), repo.listCreatedAtDesc().map { it.id })
            assertEquals(100L, repo.getActiveById("z")?.createdAt)
        } finally { db.close() }
    }
}
