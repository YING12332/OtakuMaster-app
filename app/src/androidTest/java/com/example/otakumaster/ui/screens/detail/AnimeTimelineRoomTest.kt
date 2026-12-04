package com.example.otakumaster.ui.screens.detail

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 仅使用隔离内存库；时间线查询不得改变番剧、历史或痕迹。 */
@RunWith(AndroidJUnit4::class)
class AnimeTimelineRoomTest {
    private suspend fun fixture(block: suspend (OtakuDatabase) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            OtakuDatabase::class.java).build()
        try { block(db) } finally { db.close() }
    }

    @Test fun readsOnlyActiveTargetRecordsAndNeverWritesHistory() = runBlocking<Unit> { fixture { db ->
        val anime = AnimeEntity(id = "a", title = "测试作品", currentStatus = "completed", createdAt = 1)
        val other = anime.copy(id = "b")
        db.animeDao().insert(anime)
        db.animeDao().insert(other)
        val event = AnimeStatusEventEntity("shared", "a", "watching", 10)
        db.animeStatusEventDao().insert(event)
        db.animeStatusEventDao().insert(event.copy(id = "other_s", animeId = "b"))
        val trace = AnimeTextEntryEntity("shared", "a", "私密正文", 12, isEdited = 1)
        val deleted = trace.copy(id = "deleted", isDeleted = true, deletedAt = 15)
        val otherTrace = trace.copy(id = "other_t", animeId = "b")
        for (item in listOf(trace, deleted, otherTrace)) db.animeTextEntryDao().insert(item)
        val snapshot = requireNotNull(readAnimeTimeline(db, "a"))
        assertEquals(listOf("trace_shared", "status_shared"), snapshot.events.map { it.key })
        assertEquals("completed", snapshot.currentStatus)
        assertEquals(1, snapshot.traceCount)
        assertEquals(trace.content, (snapshot.events.first() as AnimeTimelineEvent.Trace).content)
        assertEquals(1, snapshot.statusCount)
        assertEquals(anime, db.animeDao().getActiveById("a"))
        assertEquals(listOf(event), db.animeStatusEventDao().getTimelineDesc("a"))
        assertEquals(trace, db.animeTextEntryDao().getById("shared"))
        assertEquals(deleted, db.animeTextEntryDao().getById("deleted"))
        assertEquals(otherTrace, db.animeTextEntryDao().getById("other_t"))
    } }

    @Test fun rereadReflectsEditedTimeSoftDeletionAndMissingAnime() = runBlocking<Unit> { fixture { db ->
        db.animeDao().insert(AnimeEntity(id = "a", title = "测试", currentStatus = "plan", createdAt = 1))
        db.animeStatusEventDao().insert(AnimeStatusEventEntity("s", "a", "plan", 10))
        val trace = AnimeTextEntryEntity("t", "a", "原文", 5)
        db.animeTextEntryDao().insert(trace)
        assertEquals("status_s", readAnimeTimeline(db, "a")?.events?.first()?.key)
        db.animeTextEntryDao().update(trace.copy(timeAt = 20, isEdited = 1, content = "新正文"))
        assertEquals(AnimeTimelineEvent.Trace("t", 20, true, "新正文"), readAnimeTimeline(db, "a")?.events?.first())
        db.animeTextEntryDao().softDelete("t", 21)
        assertEquals(listOf("status_s"), readAnimeTimeline(db, "a")?.events?.map { it.key })
        db.animeDao().softDelete("a", 22)
        assertNull(readAnimeTimeline(db, "a"))
        assertNull(readAnimeTimeline(db, "missing"))
        assertEquals(1, db.animeStatusEventDao().getTimelineDesc("a").size)
    } }
}
