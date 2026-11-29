package com.example.otakumaster.ui.screens.home.model

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.*
import org.junit.Test

class HomeSearchBrowseSaverTest {
    private val criteria = HomeBrowseCriteria("xrcx", false, HomeLibrarySort.Recent)
    private val key = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
    private val ordinary = HomeBrowseAnchor(HomeBrowseAnchorKind.Item, "anime_1", 7, 4, 2)
    private val search = HomeBrowseAnchor(HomeBrowseAnchorKind.Item, "anime_2", 3, 2, 2)
    @Test fun bothBanksAndSharedHeaderRoundTrip() {
        val snapshot = HomeBrowseSnapshot(criteria, null, mapOf(key to search), mapOf(key to ordinary))
        val saved = with(HomeCategoryBrowseState.Saver) {
            with(SaverScope { true }) { save(HomeCategoryBrowseState(snapshot)) }
        }
        val restored = HomeCategoryBrowseState.Saver.restore(requireNotNull(saved))!!.snapshot()
        assertEquals(snapshot, restored)
        assertEquals(mapOf(key to ordinary), restored.forCriteria(criteria.copy(keyword = "")).anchors)
    }
    @Test fun readsOldOtk08Saver() {
        val old = listOf("", false, "Recent", -1, "ALL", "Grid", "Item", "anime_1", 7, 4, 2)
        val restored = HomeCategoryBrowseState.Saver.restore(old)!!.snapshot()
        assertEquals(mapOf(key to ordinary), restored.anchors)
        assertTrue(restored.normalAnchors.isEmpty()); assertNull(restored.headerOffsetPx)
    }
    @Test fun unknownEnumSafelyIgnored() {
        val old = listOf("", false, "Recent", 8, "UNKNOWN", "Grid", "Item", "anime_1", 7, 4, 2)
        val restored = HomeCategoryBrowseState.Saver.restore(old)!!.snapshot()
        assertTrue(restored.anchors.isEmpty()); assertEquals(8, restored.headerOffsetPx)
    }
}
