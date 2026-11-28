package com.example.otakumaster.ui.screens.home.model

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 仅验证状态及保存协议；不声称验证真实滚动容器的恢复行为。 */
class HomeDualViewStateTest {
    private val scope = object : SaverScope {
        override fun canBeSaved(value: Any): Boolean = true
    }

    private fun <T, S : Any> save(saver: Saver<T, S>, value: T): S =
        with(saver) { requireNotNull(scope.save(value)) }

    @Test fun defaultLibraryConditions() {
        val state = HomeState(HomeUiState())
        assertEquals(HomeLibraryDisplayMode.Grid, state.displayMode)
        assertEquals(AnimeStatusTab.ALL, state.selectedTab)
        assertFalse(state.folded)
        assertEquals("", state.query)
    }

    @Test fun switchingViewPreservesLibraryConditions() {
        val library = HomeState(HomeUiState("Fate", AnimeStatusTab.WATCHING, true))
        library.updateDisplayMode(HomeLibraryDisplayMode.List)
        val before = library.uiState
        val selection = HomeViewSelection(HomeView.Library)
        repeat(20) {
            selection.select(HomeView.Memories)
            assertEquals(HomeView.Memories, selection.selectedView)
            selection.select(HomeView.Library)
        }
        assertEquals(HomeView.Library, selection.selectedView)
        assertEquals(before, library.uiState)
    }

    @Test fun displayModeDoesNotChangeFilters() {
        val state = HomeState(HomeUiState("  Fate  ", AnimeStatusTab.PLAN, true))
        val before = state.uiState
        state.updateDisplayMode(HomeLibraryDisplayMode.List)
        assertEquals(before.copy(displayMode = HomeLibraryDisplayMode.List), state.uiState)
    }

    @Test fun clearingFiltersPreservesModeAndFold() {
        val state = HomeState(HomeUiState("Fate", AnimeStatusTab.PLAN, true, HomeLibraryDisplayMode.List))
        state.clearFilters()
        assertEquals(HomeUiState(folded = true, displayMode = HomeLibraryDisplayMode.List), state.uiState)
    }

    @Test fun resetRestoresLibraryDefaults() {
        val state = HomeState(HomeUiState("Fate", AnimeStatusTab.PLAN, true, HomeLibraryDisplayMode.List))
        state.reset()
        assertEquals(HomeUiState(), state.uiState)
    }

    @Test fun librarySaverRoundTrip() {
        val initial = HomeUiState("  Fate  ", AnimeStatusTab.WATCHING, true, HomeLibraryDisplayMode.List)
        val restored = requireNotNull(HomeState.Saver.restore(save(HomeState.Saver, HomeState(initial))))
        assertEquals(initial, restored.uiState)
    }

    @Test fun oldThreeFieldSaverRestoresWithGridDefault() {
        val restored = requireNotNull(HomeState.Saver.restore(arrayListOf<Any>("Fate", "PLAN", true)))
        assertEquals(HomeUiState("Fate", AnimeStatusTab.PLAN, true), restored.uiState)
    }

    @Test fun unknownSavedModeAndTabFallBack() {
        val restored = requireNotNull(HomeState.Saver.restore(arrayListOf<Any>("Fate", "UNKNOWN", true, "UNKNOWN")))
        assertEquals(HomeUiState("Fate", AnimeStatusTab.ALL, true), restored.uiState)
    }

    @Test fun viewSaverRoundTrip() {
        val selection = HomeViewSelection(HomeView.Memories)
        val restored = requireNotNull(HomeViewSelection.Saver.restore(save(HomeViewSelection.Saver, selection)))
        assertEquals(HomeView.Memories, restored.selectedView)
    }

    @Test fun unknownViewFallsBackToLibrary() {
        assertEquals(HomeView.Library, HomeViewSelection.Saver.restore("UNKNOWN")?.selectedView)
    }

    @Test fun libraryQueryRetainsOriginalWhitespace() {
        val state = HomeState(HomeUiState())
        state.updateQuery("  Fate  ")
        assertTrue(state.uiState.hasQuery)
        assertEquals("  Fate  ", state.query)
    }

    @Test fun sortingDoesNotChangeOtherConditions() {
        val initial = HomeUiState("Fate", AnimeStatusTab.PLAN, true, HomeLibraryDisplayMode.List)
        val state = HomeState(initial)
        state.updateSortMode(HomeLibrarySort.NameDescending)
        assertEquals(initial.copy(sortMode = HomeLibrarySort.NameDescending), state.uiState)
        state.clearFilters()
        assertEquals(HomeLibrarySort.NameDescending, state.sortMode)
    }

    @Test fun fiveFieldSaverRestoresSort() {
        val initial = HomeUiState("Fate", AnimeStatusTab.WATCHING, true, HomeLibraryDisplayMode.List, HomeLibrarySort.Oldest)
        val restored = requireNotNull(HomeState.Saver.restore(save(HomeState.Saver, HomeState(initial))))
        assertEquals(initial, restored.uiState)
    }

    @Test fun oldOrUnknownSortRestoresRecent() {
        val old = requireNotNull(HomeState.Saver.restore(arrayListOf<Any>("Fate", "PLAN", false, "List")))
        val unknown = requireNotNull(HomeState.Saver.restore(arrayListOf<Any>("Fate", "PLAN", false, "List", "UNKNOWN")))
        assertEquals(HomeLibrarySort.Recent, old.sortMode)
        assertEquals(old.uiState, unknown.uiState)
    }
}
