package com.example.otakumaster.ui.screens.home.model

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.*
import org.junit.Test

class HomeSortFilterStateTest {
    @Test fun applyingSettingsIsAtomicAndKeepsOtherControls() {
        val initial = HomeUiState("Fate", AnimeStatusTab.WATCHING, true, HomeLibraryDisplayMode.List)
        val state = HomeState(initial)
        val settings = HomeSortFilterSettings(HomeLibrarySort.TraceOldest, HomeTagFilter.of(listOf("A", "B"), HomeTagMatchMode.Any))
        state.applySortFilter(settings)
        val expected = initial.copy(sortMode = settings.sort, tagFilter = settings.filter)
        assertEquals(expected, state.uiState)
        val saved = with(HomeState.Saver) { with(SaverScope { true }) { save(state) } }
        assertEquals(expected, HomeState.Saver.restore(requireNotNull(saved))!!.uiState)
    }
    @Test fun filterChangeInvalidatesBothAnchorBanksButNotHeader() {
        val key = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
        val criteria = HomeBrowseCriteria("fate", true, HomeLibrarySort.Recent)
        val anchor = mapOf(key to HomeBrowseAnchor(HomeBrowseAnchorKind.Item, "anime_1", 2))
        val snapshot = HomeBrowseSnapshot(criteria, null, anchor, anchor)
        val next = snapshot.forCriteria(criteria.copy(filter = HomeTagFilter.of(listOf("A"))))
        assertTrue(next.anchors.isEmpty()); assertTrue(next.normalAnchors.isEmpty()); assertNull(next.headerOffsetPx)
    }
    @Test fun criteriaSaverV3PreservesExactTagsAndAnchors() {
        val criteria = HomeBrowseCriteria("fate", false, HomeLibrarySort.TraceRecent, HomeTagFilter.of(listOf("A, B", "\"标签\""), HomeTagMatchMode.Any))
        val key = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.List)
        val anchors = mapOf(key to HomeBrowseAnchor(HomeBrowseAnchorKind.Item, "anime_a", 3))
        val original = HomeBrowseSnapshot(criteria, 4, anchors, anchors)
        val saved = with(HomeCategoryBrowseState.Saver) { with(SaverScope { true }) { save(HomeCategoryBrowseState(original)) } }
        assertEquals(original, HomeCategoryBrowseState.Saver.restore(requireNotNull(saved))!!.snapshot())
    }
}
