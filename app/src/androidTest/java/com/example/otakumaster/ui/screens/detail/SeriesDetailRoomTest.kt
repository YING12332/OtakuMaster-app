package com.example.otakumaster.ui.screens.detail

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.repository.AnimeSeriesRepository
import com.example.otakumaster.data.repository.AnimeTextEntryRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeriesDetailRoomTest {
    private suspend fun fixture(block: suspend (OtakuDatabase, AnimeSeriesRepository, AnimeTextEntryRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            OtakuDatabase::class.java
        ).build()
        try {
            block(db, AnimeSeriesRepository(db), AnimeTextEntryRepository(db))
        } finally {
            db.close()
        }
    }

    private fun anime(id: String, title: String, seriesId: String?, deleted: Boolean = false) = AnimeEntity(
        id = id,
        title = title,
        description = "简介",
        currentStatus = "watching",
        seriesId = seriesId,
        createdAt = 100L,
        isDeleted = deleted,
        deletedAt = if (deleted) 200L else null
    )

    @Test fun seriesTraceQueryOnlyReturnsActiveTracesFromActiveCurrentMembers() = runBlocking<Unit> {
        fixture { db, seriesRepo, textRepo ->
            val series = requireNotNull(seriesRepo.createSeries("物语"))
            val otherSeries = requireNotNull(seriesRepo.createSeries("其他系列"))
            db.animeDao().insert(anime("a", "化物语", series.id))
            db.animeDao().insert(anime("b", "伪物语", series.id))
            db.animeDao().insert(anime("deleted", "已删除成员", series.id, deleted = true))
            db.animeDao().insert(anime("other", "其他作品", otherSeries.id))
            db.animeDao().insert(anime("standalone", "独立作品", null))

            val first = textRepo.addText("a", "第一条痕迹", 100L)
            val second = textRepo.addText("b", "第二条痕迹", 200L)
            textRepo.addText("deleted", "已删除成员的痕迹", 300L)
            textRepo.addText("other", "其他系列的痕迹", 400L)
            textRepo.addText("standalone", "独立作品的痕迹", 500L)
            val hidden = textRepo.addText("a", "软删除痕迹", 600L)
            textRepo.softDeleteText(hidden.id, 700L)

            val rows = textRepo.listBySeriesTimeDesc(series.id)
            assertEquals(listOf(second.id, first.id), rows.map { it.entry.id })
            assertEquals(listOf("伪物语", "化物语"), rows.map { it.animeTitle })
            assertTrue(rows.all { !it.entry.isDeleted })

            // 移出系列只改变当前聚合范围，不删除番剧自己的历史痕迹。
            db.animeDao().editSeries("b", otherSeries.id)
            assertEquals(listOf(first.id), textRepo.listBySeriesTimeDesc(series.id).map { it.entry.id })
            assertEquals(second, textRepo.getById(second.id))

            seriesRepo.softDeleteSeries(series.id, 800L)
            assertTrue(textRepo.listBySeriesTimeDesc(series.id).isEmpty())
        }
    }

    @Test fun emptySeriesReturnsNoTracesAndDoesNotBorrowOtherSeriesData() = runBlocking<Unit> {
        fixture { db, seriesRepo, textRepo ->
            val empty = requireNotNull(seriesRepo.createSeries("空系列"))
            val populated = requireNotNull(seriesRepo.createSeries("有内容"))
            db.animeDao().insert(anime("member", "作品", populated.id))
            textRepo.addText("member", "只属于另一个系列", 100L)
            assertTrue(textRepo.listBySeriesTimeDesc(empty.id).isEmpty())
        }
    }
}
