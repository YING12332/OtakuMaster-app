package com.example.otakumaster.ui.screens.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.query.LibraryStatistics
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.ui.screens.home.components.HomeLibraryFeed
import com.example.otakumaster.ui.screens.home.components.HomeLibraryControls
import com.example.otakumaster.ui.screens.home.components.HomeGridResult
import com.example.otakumaster.ui.screens.home.components.HomeListItem
import com.example.otakumaster.ui.screens.home.components.HomeTopRegion
import com.example.otakumaster.ui.screens.home.components.HomeSpaceHeader
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.rememberHomeState
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import com.example.otakumaster.ui.screens.home.components.HomeStatisticsRow
import com.example.otakumaster.ui.screens.home.components.HomeViewSwitcher
import com.example.otakumaster.ui.screens.home.layout.HomeDualViewLayout
import com.example.otakumaster.ui.screens.home.model.HomeView
import com.example.otakumaster.ui.screens.home.model.HomeStatisticsState
import com.example.otakumaster.ui.screens.home.model.rememberHomeDualViewState
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 真实 Compose 语义测试；不依赖应用收藏数据。 */
@RunWith(AndroidJUnit4::class)
class HomeIntegratedUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun selectingViewsRetainsLibraryQuery() {
        compose.setContent {
            OtakuMasterTheme {
                val state = rememberHomeDualViewState(memoriesAvailable = true)
                Column(Modifier.fillMaxWidth()) {
                    HomeViewSwitcher(state.selectedView, onViewChange = state::selectView)
                    androidx.compose.material3.Text(state.library.query.ifEmpty { "查询为空" })
                    androidx.compose.material3.TextButton(onClick = { state.library.updateQuery("Fate") }) {
                        androidx.compose.material3.Text("设置搜索")
                    }
                }
            }
        }
        compose.onNodeWithText("番剧库").assertIsSelected()
        compose.onNodeWithText("设置搜索").performClick()
        compose.onNodeWithText("我的回忆").performClick()
        compose.onNodeWithText("我的回忆").assertIsSelected()
        compose.onNodeWithText("Fate").assertExists()
        compose.onNodeWithText("番剧库").performClick()
        compose.onNodeWithText("番剧库").assertIsSelected()
        compose.onNodeWithText("Fate").assertExists()
    }

    @Test fun loadingAndRealZeroHaveDifferentSemantics() {
        compose.setContent {
            OtakuMasterTheme {
                var state by remember { mutableStateOf<HomeStatisticsState>(HomeStatisticsState.Loading) }
                Column(Modifier.fillMaxWidth()) {
                    HomeStatisticsRow(state, animateNumbers = false)
                    androidx.compose.material3.TextButton(onClick = {
                        state = HomeStatisticsState.Ready(LibraryStatistics(0, 0, 0))
                    }) { androidx.compose.material3.Text("加载完成") }
                }
            }
        }
        compose.onNodeWithContentDescription("想看：统计加载中").assertExists()
        compose.onNodeWithText("加载完成").performClick()
        compose.onNodeWithContentDescription("想看：0").assertExists()
        compose.onNodeWithContentDescription("在看：0").assertExists()
        compose.onNodeWithContentDescription("系列：0").assertExists()
    }

    @Test fun unavailableMemoriesFallsBackToLibraryWithoutAnEntry() {
        compose.setContent {
            OtakuMasterTheme {
                HomeDualViewLayout(
                    selectedView = HomeView.Memories,
                    statistics = HomeStatisticsState.Ready(LibraryStatistics(0, 0, 0)),
                    onViewChange = {},
                    libraryControls = {},
                    libraryContent = { _, header, controls ->
                        Column {
                            header()
                            controls()
                            androidx.compose.material3.Text("正式番剧库")
                        }
                    }
                )
            }
        }
        compose.onNodeWithText("正式番剧库").assertExists()
        compose.onNodeWithText("我的回忆").assertDoesNotExist()
    }

    @Test fun enablingSwitcherKeepsSearchAnchorAndCompressesCard() {
        compose.setContent {
            OtakuMasterTheme {
                var show by remember { mutableStateOf(false) }
                Column(Modifier.width(358.dp)) {
                    HomeTopRegion(HomeStatisticsState.Ready(LibraryStatistics(16, 3, 4, 12)),
                        HomeView.Library, {}, show)
                    androidx.compose.material3.Text("搜索栏位置", Modifier.testTag("test_search_anchor"))
                    androidx.compose.material3.TextButton(onClick = { show = !show }) { androidx.compose.material3.Text("开放双视图") }
                }
            }
        }
        val before = compose.onNodeWithTag("test_search_anchor").fetchSemanticsNode().boundsInRoot.top
        val cardBefore = compose.onNodeWithTag("home_space_card").fetchSemanticsNode().boundsInRoot.height
        compose.onNodeWithText("我的回忆").assertDoesNotExist()
        compose.onNodeWithText("开放双视图").performClick()
        compose.waitForIdle()
        val after = compose.onNodeWithTag("test_search_anchor").fetchSemanticsNode().boundsInRoot.top
        val cardAfter = compose.onNodeWithTag("home_space_card").fetchSemanticsNode().boundsInRoot.height
        assertEquals(before, after, 1f)
        assertTrue(cardAfter < cardBefore)
        compose.onNodeWithText("我的回忆").assertIsDisplayed()
    }

    @Test fun headerScrollsOutAndControlsStayPinnedForBothModes() {
        compose.setContent {
            OtakuMasterTheme {
                val library = rememberHomeState()
                val grid = rememberLazyListState()
                val list = rememberLazyListState()
                val rows = remember {
                    List(40) { i -> HomeListItem.Anime(AnimeEntity(id = "test-$i", title = "示例番剧 $i", currentStatus = "plan", createdAt = i.toLong())) }
                }
                HomeLibraryFeed(HomeGridResult.Content(rows, rows.size, rows.size),
                    if (library.displayMode == HomeLibraryDisplayMode.Grid) grid else list,
                    library.displayMode, library.selectedTab, library.query, {}, {},
                    scrollableHeader = { Box(Modifier.fillMaxWidth().height(120.dp).testTag("test_scroll_header")) },
                    pinnedControls = { HomeLibraryControls(library, {}, {}, gridRowsState = grid, listState = list) })
            }
        }
        val feed = compose.onNodeWithTag("home_library_feed")
        compose.onNodeWithTag("test_scroll_header").assertIsDisplayed()
        feed.performScrollToIndex(8)
        compose.waitForIdle()
        compose.onNodeWithTag("test_scroll_header").assertIsNotDisplayed()
        val top = feed.fetchSemanticsNode().boundsInRoot.top
        val controls = compose.onNodeWithTag("home_pinned_controls")
        assertEquals(top, controls.fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.onNodeWithContentDescription("切换为垂直列表").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("切换为网格").assertExists()
        feed.performScrollToIndex(12)
        assertEquals(top, controls.fetchSemanticsNode().boundsInRoot.top, 1f)
        feed.performScrollToIndex(0)
        compose.onNodeWithTag("test_scroll_header").assertIsDisplayed()
    }

    @Test
    fun toolbarSortAndLayoutButtonsUpdateRealLibraryState() {

        android.util.Log.d("OtakuUiTest", "01 开始测试")

        compose.setContent {
            OtakuMasterTheme {
                HomeLibraryControls(rememberHomeState(), {}, {})
            }
        }

        android.util.Log.d("OtakuUiTest", "02 setContent 完成")

        compose.onNodeWithContentDescription("排序：最近更新")
            .performClick()

        android.util.Log.d("OtakuUiTest", "03 排序按钮点击完成")

        compose.onNodeWithText("名称 A–Z")
            .performClick()

        android.util.Log.d("OtakuUiTest", "04 排序选项点击完成")

        compose.onNodeWithContentDescription("排序：名称 A–Z")
            .assertExists()

        android.util.Log.d("OtakuUiTest", "05 排序状态验证完成")

        compose.onNodeWithContentDescription("切换为垂直列表")
            .performClick()

        android.util.Log.d("OtakuUiTest", "06 列表切换完成")

        compose.onNodeWithContentDescription("切换为网格")
            .assertExists()

        android.util.Log.d("OtakuUiTest", "07 列表状态验证完成")

        compose.onNodeWithContentDescription("系列聚合：已关闭")
            .performClick()

        android.util.Log.d("OtakuUiTest", "08 系列聚合切换完成")

        compose.onNodeWithContentDescription("系列聚合：已开启")
            .assertExists()

        android.util.Log.d("OtakuUiTest", "09 全部测试断言通过")
    }

    @Test fun normalFontSwitcherMatchesLegacyHeaderAnchor() {
        compose.setContent {
            OtakuMasterTheme {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) {
                    var legacy by remember { mutableStateOf(true) }
                    val stats = HomeStatisticsState.Ready(LibraryStatistics(150, 12, 86, 128))
                    Column(Modifier.requiredWidth(358.dp)) {
                        if (legacy) HomeSpaceHeader(stats, animateNumbers = false)
                        else HomeTopRegion(stats, HomeView.Library, {}, true,
                            headerAction = { androidx.compose.material3.IconButton(onClick = {}) {} })
                        androidx.compose.material3.Text("搜索位置", Modifier.testTag("legacy_search_anchor"))
                        androidx.compose.material3.TextButton(onClick = { legacy = false }) { androidx.compose.material3.Text("切换新版头部") }
                    }
                }
            }
        }
        val original = compose.onNodeWithTag("legacy_search_anchor").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithText("切换新版头部").performClick()
        val updated = compose.onNodeWithTag("legacy_search_anchor").fetchSemanticsNode().boundsInRoot.top
        assertEquals(original, updated, 1f)
    }

    @Test fun shortLibraryCanStillCollapseHeader() {
        compose.setContent {
            OtakuMasterTheme {
                val row = HomeListItem.Anime(AnimeEntity(id = "short", title = "唯一番剧", currentStatus = "plan", createdAt = 1))
                HomeLibraryFeed(HomeGridResult.Content(listOf(row), 1, 1), rememberLazyListState(),
                    HomeLibraryDisplayMode.List, AnimeStatusTab.ALL, "", {}, {},
                    scrollableHeader = { Box(Modifier.fillMaxWidth().height(120.dp).testTag("short_header")) },
                    pinnedControls = { androidx.compose.material3.Text("固定搜索区", Modifier.height(96.dp)) })
            }
        }
        val feed = compose.onNodeWithTag("home_library_feed")
        feed.performScrollToIndex(1)
        compose.waitForIdle()
        compose.onNodeWithTag("short_header").assertIsNotDisplayed()
        assertEquals(feed.fetchSemanticsNode().boundsInRoot.top,
            compose.onNodeWithTag("home_pinned_controls").fetchSemanticsNode().boundsInRoot.top, 1f)
    }
}
