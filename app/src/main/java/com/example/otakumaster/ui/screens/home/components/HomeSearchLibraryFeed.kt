package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.layout.PaddingValues
import com.example.otakumaster.ui.navigation.components.LocalBottomNavigationInset
import com.example.otakumaster.ui.screens.home.layout.LocalHomeFeedPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.model.HomeBrowseCriteria
import com.example.otakumaster.ui.screens.home.model.HomeCategoryBrowseState
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.screens.home.search.HomeSearchPresentation

/** G：正式搜索使用轻量记录，不制造不完整 AnimeEntity；复用 OTK-08 的唯一 LazyColumn。 */
@Composable
fun HomeSearchLibraryFeed(
    presentation: HomeSearchPresentation,
    state: LazyListState,
    displayMode: HomeLibraryDisplayMode,
    browseState: HomeCategoryBrowseState,
    onAnimeClick: (String) -> Unit,
    onSeriesClick: (String) -> Unit,
    onRetry: () -> Unit,
    scrollableHeader: @Composable () -> Unit,
    pinnedControls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    gridSpacing: Dp = 10.dp,
    onRemoveTag: ((String) -> Unit)? = null,
    onClearTags: (() -> Unit)? = null
) {
    val displayed = presentation.displayed
    // 兼容旧 Feed 的内容/反馈分支；轻量作品由 searchPresentation 单独提供，不走旧实体列表。
    val result = remember(displayed, displayed == null && presentation.failed) {
        if (displayed != null) HomeGridResult.Content(emptyList(), displayed.animeCount, displayed.groupCount)
        else if (presentation.failed) HomeGridResult.Error else HomeGridResult.Loading
    }
    val request = presentation.request
    val side = LocalHomeFeedPadding.current
    HomeLibraryFeed(result, state, displayMode, request.tab, request.keyword, onAnimeClick, onSeriesClick,
        modifier = modifier, contentPadding = PaddingValues(start = side, end = side,
            bottom = 12.dp + LocalBottomNavigationInset.current),
        gridSpacing = gridSpacing,
        scrollableHeader = scrollableHeader, pinnedControls = pinnedControls, onRetry = onRetry,
        categoryBrowseState = browseState,
        browseCriteria = HomeBrowseCriteria(request.keyword, request.folded, request.sort, request.filter),
        searchPresentation = presentation, onRemoveTag = onRemoveTag, onClearTags = onClearTags)
}
