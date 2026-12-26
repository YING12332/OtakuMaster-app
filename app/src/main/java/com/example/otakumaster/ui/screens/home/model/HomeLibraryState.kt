package com.example.otakumaster.ui.screens.home.model

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember

enum class HomeLibraryDisplayMode { Grid, List }

@Stable
internal class HomeLibraryState(
    val library: HomeState,
    val libraryGridRowsState: LazyListState,
    val libraryListState: LazyListState,
    val categoryBrowseState: HomeCategoryBrowseState
)

@Composable
internal fun rememberHomeLibraryState(initialLibraryState: HomeUiState = HomeUiState()): HomeLibraryState {
    val library = rememberHomeState(initialLibraryState)
    val grid = rememberLazyListState()
    val list = rememberLazyListState()
    val browse = rememberHomeCategoryBrowseState()
    return remember(library, grid, list, browse) { HomeLibraryState(library, grid, list, browse) }
}
