package com.example.otakumaster.ui.screens.home.model

import org.junit.Assert.*
import org.junit.Test

class HomeSeriesLayoutTest {
    private val keys = listOf("anime_a", "series_s", "anime_b", "series_t", "anime_c", "anime_d")
    private val panel = listOf(homeSeriesPanelKey("s"), homeSeriesMemberKey("s", "1"), homeSeriesMemberKey("s", "2"))
    @Test fun threeColumnsKeepLeftAndPushRight() {
        assertEquals(listOf(listOf("anime_a", "series_s")) + panel.map { listOf(it) } +
            listOf(listOf("anime_b", "series_t", "anime_c"), listOf("anime_d")), buildHomeSeriesRows(keys, 3, "series_s", panel))
    }
    @Test fun firstAndLastColumnBothPreserveOrder() {
        val first = buildHomeSeriesRows(keys.drop(1), 2, "series_s", panel)
        assertEquals(listOf("series_s"), first.first()); assertEquals(listOf("anime_b", "series_t"), first[4])
        val last = buildHomeSeriesRows(keys, 2, "series_s", panel)
        assertEquals(listOf("anime_a", "series_s"), last.first()); assertEquals(listOf("anime_b", "series_t"), last[4])
    }
    @Test fun listAndNarrowGridAlwaysUseSingleMemberRows() {
        for (columns in listOf(0, 1)) {
            val rows = buildHomeSeriesRows(keys, columns, "series_s", panel)
            assertTrue(rows.all { it.size == 1 }); assertEquals(keys.take(2) + panel + keys.drop(2), rows.flatten())
        }
    }
    @Test fun collapseOrFilteredSeriesReturnsNormalRows() {
        assertEquals(keys.chunked(2), buildHomeSeriesRows(keys, 2, null, panel))
        assertEquals(keys.chunked(2), buildHomeSeriesRows(keys, 2, "series_gone", panel))
        assertEquals(keys.chunked(2), buildHomeSeriesRows(keys, 2, "series_s", emptyList()))
    }
    @Test fun onlyOneSeriesPerTabAndTabsIndependent() {
        val all = AnimeStatusTab.ALL; val plan = AnimeStatusTab.PLAN
        val a = HomeSeriesExpansion().toggle(all, "s").toggle(plan, "t"); val b = a.toggle(all, "t")
        assertEquals(mapOf(all to "t", plan to "t"), b.byTab)
        assertEquals(mapOf(plan to "t"), b.toggle(all, "t").byTab); assertEquals(mapOf(all to "s", plan to "t"), a.byTab)
    }
    @Test fun onlyFullSnapshotCanPruneSeries() {
        val a = HomeSeriesExpansion().toggle(AnimeStatusTab.ALL, "s").toggle(AnimeStatusTab.PLAN, "t")
        assertEquals(a, a.retain(setOf("s", "t", "other")))
        assertEquals(mapOf(AnimeStatusTab.PLAN to "t"), a.retain(setOf("t")).byTab)
    }
    @Test fun collapseRestoresParentAnchorNotMemberOrdinal() {
        val key = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
        val expanded = buildHomeSeriesRows(keys, 2, "series_s", panel)
        for (memberIndex in 1..3) {
            val captured = captureHomeBrowsePosition(HomeBrowseSnapshot(headerOffsetPx = null), key,
                expanded, 2, true, HOME_BROWSE_FIRST_ROW + memberIndex, 15)
            assertEquals(HomeBrowsePosition(HOME_BROWSE_FIRST_ROW, 0), resolveHomeBrowsePosition(captured, key, keys.chunked(2), 2, true))
        }
    }
    @Test fun sharedHeaderRemainsHigherPriorityThanExpandedMember() {
        val key = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
        val snapshot = HomeBrowseSnapshot(headerOffsetPx = 31, anchors = mapOf(key to HomeBrowseAnchor(HomeBrowseAnchorKind.Item, panel.last(), 9, 12, 2)))
        assertEquals(HomeBrowsePosition(0, 31), resolveHomeBrowsePosition(snapshot, key, keys.chunked(2), 2, true))
    }
    @Test fun memberKeysCannotCollideForSeparatorInId() {
        val a = homeSeriesMemberKey("a:b", "c"); val b = homeSeriesMemberKey("a", "b:c")
        assertTrue(a != b); assertEquals("series_a:b", homeSeriesParentKey(a)); assertEquals("series_a", homeSeriesParentKey(b))
        assertNull(homeSeriesParentKey("anime_123")); assertNull(homeSeriesParentKey("expanded_member_bad"))
    }
}
