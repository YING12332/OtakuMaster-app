package com.example.otakumaster.ui.screens.memories

import com.example.otakumaster.data.db.dao.MemoryRecord
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class MemoryIndexTest {
    private fun row(id: String, day: String, status: String, kind: String = "status") =
        MemoryRecord(id, id, LocalDate.parse(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            kind, "$id$day$status", status)

    @Test fun independentSeriesAndRepeatTransitions() {
        val data = MemoryData(listOf(
            row("a","2024-07-15","completed"), row("a","2024-07-14","watching"),
            row("a","2024-07-13","plan"), row("a","2024-07-12","watching"),
            row("a","2024-07-11","plan"), row("a","2024-07-11","completed","add"),
            row("b","2024-07-10","completed","add")
        ))
        assertEquals(listOf(1,1,2), data.months.counts(0))
        assertEquals(listOf(1,1,1), data.weeks.counts(0))
        assertEquals(listOf(0,0,1), data.weeks.counts(1))
        assertEquals(listOf(0,0,0), data.months.counts(1))
        assertEquals(6, data.timelineIndex[Period.All].slices.values.single().entries.count { it is HistoryEntry.Event })
    }

    @Test fun dateBoundsAndYearCrossingWeek() {
        val rows = listOf(row("a","2025-01-01","春","trace"), row("a","2024-12-30","冬","trace"),
            row("b","2023-04-01","雪","trace"))
        val data = MemoryData(rows)
        val weeks = data.traceIndex[Period.Week]
        assertEquals(2, weeks.dates.size)
        assertEquals(LocalDate.parse("2024-12-30"), weeks.dates.first())
        assertEquals(2, weeks.slices.values.first().rows.size)
        assertEquals(1, data.workIndexes[2][Period.Week].slices.values.first().rows.size)
        assertEquals(0, weeks.indexOf(LocalDate.MAX))
        assertEquals(1, weeks.indexOf(LocalDate.MIN))
        assertEquals(1, weeks.indexOf(LocalDate.parse("2024-02-01")))
        assertEquals(2, data.timelineIndex[Period.Week].slices.values.first().entries.count { it is HistoryEntry.Year })
        assertEquals(-1, MemoryIndex(emptyList())[Period.Month].indexOf(LocalDate.now()))
    }

    @Test fun bulkInputKeepsCountsAndFullTimeline() {
        val rows = (0 until 100).map { row("$it","2020-06-01","completed","add") }
        val data = MemoryData(rows)
        assertEquals(listOf(0,0,100), data.months.counts(0))
        val slice = data.timelineIndex[Period.Month].slices.values.single()
        assertEquals(9, slice.entries.size)
        assertEquals(101, slice.visibleEntries(listOf(slice.anchorDate.toEpochDay())).size)
    }
}
