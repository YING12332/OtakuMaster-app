package com.example.otakumaster.ui.screens.detail

import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AnimeTimelineModelTest {
    private val anime = AnimeEntity(id = "a", title = "测试作品", currentStatus = "dropped", createdAt = 1L)
    private fun status(id: String, time: Long, status: String = "watching", animeId: String = "a") =
        AnimeStatusEventEntity(id, animeId, status, time)
    private fun trace(id: String, time: Long, edited: Int = 0, deleted: Boolean = false, animeId: String = "a") =
        AnimeTextEntryEntity(id, animeId, "痕迹正文", time, edited, deleted)

    @Test fun mergeUsesDescendingTimeAndStableCompositeKeysWithoutInventingHistory() {
        val statuses = listOf(status("same", 5), status("b", 5), status("old", 1, "plan"), status("other", 9, animeId = "b"))
        val traces = listOf(trace("same", 5), trace("new", 8, edited = 1), trace("deleted", 10, deleted = true),
            trace("other", 11, animeId = "b"))
        val snapshot = buildAnimeTimeline(anime, statuses, traces)
        assertEquals(listOf("trace_new", "status_b", "status_same", "trace_same", "status_old"), snapshot.events.map { it.key })
        assertEquals(snapshot, buildAnimeTimeline(anime, statuses.reversed(), traces.reversed()))
        assertEquals(3, snapshot.statusCount)
        assertEquals(2, snapshot.traceCount)
        assertEquals("dropped", snapshot.currentStatus)
        assertNull(snapshot.latestStatusKey) // 两条状态同毫秒，不能断言哪条实际最后发生。
        assertTrue((snapshot.events.first() as AnimeTimelineEvent.Trace).edited)
        assertEquals("痕迹正文", (snapshot.events.first() as AnimeTimelineEvent.Trace).content)
    }

    @Test fun filtersNeverRemoveStatusOrDuplicateEvents() {
        val snapshot = buildAnimeTimeline(anime, listOf(status("s", 1), status("s2", 3)), listOf(trace("t", 2)))
        val off = animeTimelineRows(snapshot, false).filterIsInstance<AnimeTimelineRow.Event>()
        val on = animeTimelineRows(snapshot, true).filterIsInstance<AnimeTimelineRow.Event>()
        assertEquals(listOf("status_s2", "status_s"), off.map { it.key })
        assertEquals(listOf("status_s2", "trace_t", "status_s"), on.map { it.key })
        assertEquals("status_s2", snapshot.latestStatusKey)
        assertTrue(off.first().firstInYear)
        assertTrue(off.last().lastInYear)
    }

    @Test fun yearBoundariesUseLocalZoneAndRegroupAfterFiltering() {
        val before = Instant.parse("2025-12-31T15:59:00Z").toEpochMilli()
        val after = Instant.parse("2025-12-31T16:00:00Z").toEpochMilli()
        val snapshot = buildAnimeTimeline(anime, listOf(status("s", before)), listOf(trace("t", after)))
        val zone = ZoneId.of("Asia/Singapore")
        val rows = animeTimelineRows(snapshot, true, zone)
        assertEquals(listOf("year_2026", "trace_t", "year_2025", "status_s"), rows.map { it.key })
        val first = rows[1] as AnimeTimelineRow.Event
        assertEquals("01/01", first.date)
        assertEquals("00:00", first.clock)
        assertTrue(first.firstInYear && first.lastInYear)
        assertEquals(listOf("year_2025", "status_s"), animeTimelineRows(snapshot, false, zone).map { it.key })
    }

    @Test fun emptyTraceOnlyAndUnknownStatusAreSafe() {
        val empty = buildAnimeTimeline(anime, emptyList(), emptyList())
        assertTrue(animeTimelineRows(empty, false).isEmpty())
        assertTrue(animeTimelineRows(empty, true).isEmpty())
        val traceOnly = buildAnimeTimeline(anime, emptyList(), listOf(trace("t", 1)))
        assertTrue(animeTimelineRows(traceOnly, false).isEmpty())
        assertEquals(1, animeTimelineRows(traceOnly, true).filterIsInstance<AnimeTimelineRow.Event>().size)
        assertNull(traceOnly.latestStatusKey)
        assertEquals("未知状态", animeTimelineStatusLabel("invalid"))
    }

    @Test fun editedTraceMovesUsingStoredTimeAndDeletedTraceDisappears() {
        val statuses = listOf(status("s", 10))
        val initial = trace("t", 5)
        assertEquals("status_s", buildAnimeTimeline(anime, statuses, listOf(initial)).events.first().key)
        val edited = initial.copy(timeAt = 20, isEdited = 1)
        val after = buildAnimeTimeline(anime, statuses, listOf(edited))
        assertEquals(AnimeTimelineEvent.Trace("t", 20, true, edited.content), after.events.first())
        assertEquals("status_s", after.latestStatusKey)
        assertEquals(listOf("status_s"), buildAnimeTimeline(anime, statuses, listOf(edited.copy(isDeleted = true))).events.map { it.key })
    }
}
