package com.example.otakumaster.ui.screens.home.model

import org.junit.Assert.*
import org.junit.Test

class HomeCategoryScrollPolicyTest {
    private val grid = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
    private val plan = HomeBrowseKey(AnimeStatusTab.PLAN, HomeLibraryDisplayMode.Grid)
    private val list = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.List)
    private val criteria = HomeBrowseCriteria("", false, HomeLibrarySort.Recent)
    private val pinned = HomeBrowseSnapshot(criteria, null)
    private val rows = listOf(listOf("a", "b"), listOf("c", "d"), listOf("e", "f"))
    private fun capture(data: HomeBrowseSnapshot = pinned, key: HomeBrowseKey = grid,
                        index: Int = 4, offset: Int = 12) =
        captureHomeBrowsePosition(data, key, rows, 2, true, index, offset)
    private fun resolve(data: HomeBrowseSnapshot, key: HomeBrowseKey = grid,
                        items: List<List<String>> = rows, columns: Int = 2, content: Boolean = true) =
        resolveHomeBrowsePosition(data, key, items, columns, content)

    @Test fun defaultHeaderExpanded() { assertEquals(HomeBrowsePosition(0), resolve(HomeBrowseSnapshot())) }
    @Test fun newCategoryKeepsPinnedHeader() { assertEquals(HomeBrowsePosition(1), resolve(capture(), plan)) }
    @Test fun itemAnchorRetainsOffset() { assertEquals(HomeBrowsePosition(4, 12), resolve(capture())) }
    @Test fun allTenKeysIndependent() {
        var data = pinned
        for (tab in AnimeStatusTab.entries) for (mode in HomeLibraryDisplayMode.entries) {
            val key = HomeBrowseKey(tab, mode)
            data = capture(data, key, 4, tab.ordinal * 2 + mode.ordinal)
        }
        assertEquals(10, data.anchors.size)
        for (tab in AnimeStatusTab.entries) for (mode in HomeLibraryDisplayMode.entries) {
            assertEquals(HomeBrowsePosition(4, tab.ordinal * 2 + mode.ordinal), resolve(data, HomeBrowseKey(tab, mode)))
        }
    }
    @Test fun modeSwitchDoesNotShareAnchor() { assertEquals(HomeBrowsePosition(1), resolve(capture(), list)) }
    @Test fun partialHeaderWinsWithoutErasingBody() {
        val data = capture(capture(), index = 0, offset = 37)
        assertEquals(HomeBrowsePosition(0, 37), resolve(data))
        assertEquals(HomeBrowsePosition(4, 12), resolve(data.copy(headerOffsetPx = null)))
    }
    @Test fun loadingDoesNotRestoreDeepIndex() { assertEquals(HomeBrowsePosition(1), resolve(capture(), content = false)) }
    @Test fun loadingDoesNotOverwriteAnchor() {
        val data = capture()
        val feedback = captureHomeBrowsePosition(data, grid, emptyList(), 2, false, 2, 0)
        assertEquals(data, feedback)
    }
    @Test fun feedbackCanExpandHeader() {
        val data = captureHomeBrowsePosition(capture(), grid, emptyList(), 2, false, 0, 9)
        assertEquals(HomeBrowsePosition(0, 9), resolve(data))
        assertEquals(capture().anchors, data.anchors)
    }
    @Test fun emptyCategoryKeepsPinned() { assertEquals(HomeBrowsePosition(1), resolve(capture(), items = emptyList())) }
    @Test fun emptyRefreshDoesNotEraseAnchor() {
        assertEquals(capture(), captureHomeBrowsePosition(capture(), grid, emptyList(), 2, true, 1, 0))
    }
    @Test fun stableIdAfterInsert() {
        assertEquals(HomeBrowsePosition(5, 12), resolve(capture(), items = listOf(listOf("x", "y")) + rows))
    }
    @Test fun regroupAfterColumnChange() {
        assertEquals(HomeBrowsePosition(3), resolve(capture(), items = listOf(listOf("a", "b", "c"), listOf("d", "e", "f")), columns = 3))
    }
    @Test fun deletedAnchorFallsBackToOrdinal() {
        assertEquals(HomeBrowsePosition(4), resolve(capture(), items = listOf(listOf("a", "b"), listOf("d", "e"))))
    }
    @Test fun shortResultClampsFallback() {
        assertEquals(HomeBrowsePosition(3), resolve(capture(), items = listOf(listOf("a"))))
    }
    @Test fun countsOffsetRetained() { assertEquals(HomeBrowsePosition(2, 12), resolve(capture(index = 2))) }
    @Test fun tailDoesNotOverwriteAnchor() { assertEquals(capture(), capture(capture(), index = 6)) }
    @Test fun searchChangeClearsAnchorsButNotHeader() {
        val data = capture().forCriteria(criteria.copy(keyword = "Fate"))
        assertTrue(data.anchors.isEmpty()); assertNull(data.headerOffsetPx)
    }
    @Test fun sortAndFoldChangesClearAnchors() {
        assertTrue(capture().forCriteria(criteria.copy(sort = HomeLibrarySort.Oldest)).anchors.isEmpty())
        assertTrue(capture().forCriteria(criteria.copy(folded = true)).anchors.isEmpty())
    }
    @Test fun sameCriteriaRetainsAnchors() { assertEquals(capture(), capture().forCriteria(criteria)) }
}
