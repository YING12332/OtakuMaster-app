package com.example.otakumaster.ui.screens.home.model

import org.junit.Assert.*
import org.junit.Test
import com.example.otakumaster.ui.screens.home.search.HomeSearchRequest

/** F：只重置正文，普通/搜索锚点互不覆盖。 */
class HomeSearchBrowsePolicyTest {
    private val normal = HomeBrowseCriteria("", false, HomeLibrarySort.Recent)
    private val search = normal.copy(keyword = "xrcx")
    private val key = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
    private val rows = List(50) { listOf("anime_$it") }
    private val base = HomeBrowseSnapshot(normal, null)
    private fun capture(data: HomeBrowseSnapshot, k: HomeBrowseKey = key, index: Int = 20, offset: Int = 7,
                        valid: Boolean = true) = captureHomeBrowsePosition(data, k, rows, 1, valid, index, offset)
    private fun resolve(data: HomeBrowseSnapshot, k: HomeBrowseKey = key) = resolveHomeBrowsePosition(data, k, rows, 1, true)

    @Test fun enterSearchParksNormalAnchorAndKeepsPinned() {
        val saved = capture(base)
        val active = saved.forCriteria(search)
        assertEquals(saved.anchors, active.normalAnchors)
        assertTrue(active.anchors.isEmpty())
        assertEquals(HomeBrowsePosition(1), resolve(active))
    }
    @Test fun clearSearchRestoresNormalAndDiscardsSearch() {
        val saved = capture(base)
        val active = capture(saved.forCriteria(search), index = 9)
        val cleared = active.forCriteria(normal)
        assertEquals(saved.anchors, cleared.anchors)
        assertTrue(cleared.normalAnchors.isEmpty())
        assertEquals(HomeBrowsePosition(20, 7), resolve(cleared))
    }
    @Test fun newKeywordClearsOnlySearchAnchors() {
        val saved = capture(base)
        val active = capture(saved.forCriteria(search), index = 9).forCriteria(search.copy(keyword = "fs"))
        assertTrue(active.anchors.isEmpty())
        assertEquals(saved.anchors, active.normalAnchors)
    }
    @Test fun equivalentKeywordDoesNotReset() {
        val a = normal.copy(keyword = HomeSearchRequest.fromRaw("ＦＡＴＥ").keyword)
        val b = normal.copy(keyword = HomeSearchRequest.fromRaw(" fate ").keyword)
        val saved = capture(capture(base).forCriteria(a), index = 12)
        assertEquals(saved, saved.forCriteria(b))
    }
    @Test fun bothBanksHaveIndependentTenKeys() {
        var saved = base
        val keys = AnimeStatusTab.entries.flatMap { tab -> HomeLibraryDisplayMode.entries.map { HomeBrowseKey(tab, it) } }
        keys.forEachIndexed { i, k -> saved = capture(saved, k, index = 10 + i) }
        var active = saved.forCriteria(search)
        keys.forEachIndexed { i, k -> active = capture(active, k, index = 30 + i) }
        assertEquals(10, active.anchors.size); assertEquals(10, active.normalAnchors.size)
        keys.forEachIndexed { i, k -> assertEquals(HomeBrowsePosition(30 + i, 7), resolve(active, k)) }
        assertEquals(saved.anchors, active.forCriteria(normal).anchors)
    }
    @Test fun headerPartialSurvivesSearchAndClear() {
        val saved = capture(base).copy(headerOffsetPx = 42)
        assertEquals(HomeBrowsePosition(0, 42), resolve(saved.forCriteria(search)))
        assertEquals(HomeBrowsePosition(0, 42), resolve(saved.forCriteria(search).forCriteria(normal)))
    }
    @Test fun userExpandedHeaderDuringSearchWinsOnClear() {
        val saved = capture(base)
        val active = saved.forCriteria(search).copy(headerOffsetPx = 0)
        val cleared = active.forCriteria(normal)
        assertEquals(HomeBrowsePosition(0), resolve(cleared))
        assertEquals(saved.anchors, cleared.anchors)
    }
    @Test fun sortingDuringSearchInvalidatesBothBanks() {
        val active = capture(capture(base).forCriteria(search), index = 9)
        val changed = active.forCriteria(search.copy(sort = HomeLibrarySort.Oldest))
        assertTrue(changed.anchors.isEmpty()); assertTrue(changed.normalAnchors.isEmpty())
        assertNull(changed.headerOffsetPx)
    }
    @Test fun foldingDuringSearchInvalidatesBothBanks() {
        val active = capture(capture(base).forCriteria(search), index = 9)
        val changed = active.forCriteria(search.copy(folded = true))
        assertTrue(changed.anchors.isEmpty()); assertTrue(changed.normalAnchors.isEmpty())
    }
    @Test fun staleRowsCannotWriteAnchors() {
        val active = capture(capture(base).forCriteria(search), index = 9)
        assertEquals(active, capture(active, index = 40, valid = false))
    }
    @Test fun staleRowsStillRecordSharedHeader() {
        val active = capture(capture(base).forCriteria(search), index = 9)
        val changed = capture(active, index = 0, offset = 15, valid = false)
        assertEquals(active.anchors, changed.anchors)
        assertEquals(active.normalAnchors, changed.normalAnchors)
        assertEquals(15, changed.headerOffsetPx)
    }
    @Test fun emptyResultPreservesParkedOrdinaryAnchor() {
        val saved = capture(base)
        val active = saved.forCriteria(search)
        val empty = captureHomeBrowsePosition(active, key, emptyList(), 1, true, 1, 0)
        assertEquals(saved.anchors, empty.forCriteria(normal).anchors)
    }
    @Test fun clearingBeforeSearchCompletesStillRestores() {
        val saved = capture(base)
        val active = capture(saved.forCriteria(search), index = 1, valid = false)
        assertEquals(saved, active.forCriteria(normal))
    }
}
