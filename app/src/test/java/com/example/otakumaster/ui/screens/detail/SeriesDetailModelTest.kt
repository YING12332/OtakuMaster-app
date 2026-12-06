package com.example.otakumaster.ui.screens.detail

import com.example.otakumaster.data.db.entities.AnimeEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SeriesDetailModelTest {
    @Test fun distributionCountsFourKnownStatusesAndUnknownValues() {
        val anime = listOf(
            anime("a", "plan"),
            anime("b", "watching"),
            anime("c", "completed"),
            anime("d", "dropped"),
            anime("e", "legacy-status")
        )
        val result = seriesDistribution(anime)
        assertEquals(1, result.plan)
        assertEquals(1, result.watching)
        assertEquals(1, result.completed)
        assertEquals(1, result.dropped)
        assertEquals(1, result.unknown)
        assertEquals(anime.size, result.total)
    }

    @Test fun emptySeriesHasZeroDistribution() {
        assertEquals(0, seriesDistribution(emptyList()).total)
    }

    @Test fun traceClipboardContainsSeriesNameButNotMemberTitleOrTimestamp() {
        val copied = buildAnimeTraceCopyText("有些故事值得反复回味。", "物语")
        assertEquals("有些故事值得反复回味。   ——物语", copied)
    }

    private fun anime(id: String, status: String) = AnimeEntity(
        id = id,
        title = id,
        currentStatus = status,
        createdAt = 1L
    )
}
