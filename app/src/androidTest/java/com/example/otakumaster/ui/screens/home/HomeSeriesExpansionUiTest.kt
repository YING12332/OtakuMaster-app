package com.example.otakumaster.ui.screens.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.ui.screens.home.components.HomeSearchLibraryFeed
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.ui.screens.home.search.*
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 真正的首页 Feed + 搜索结果；不读取用户数据库。固定字体比例，尽可能使用双列。 */
@RunWith(AndroidJUnit4::class)
class HomeSeriesExpansionUiTest {
    @get:Rule val compose = createComposeRule()
    private val records = listOf(
        HomeSearchRecord("s1", "Fate", "plan", "s", "Fate 系列", 100, 100, tags = listOf("奇幻")),
        HomeSearchRecord("s2", "Zero", "watching", "s", "Fate 系列", 20, 20, episode = 12),
        HomeSearchRecord("x", "独立番剧", "plan", null, null, 90, 90),
        HomeSearchRecord("t1", "其他作品", "plan", "t", "其他系列", 80, 80)
    )
    private val index = HomeSearchIndex(SearchDocumentBuilder(AndroidIcuPinyinProvider()))
    private val mode = mutableStateOf(HomeLibraryDisplayMode.Grid)
    private val current = mutableStateOf<HomeSearchResult?>(null)
    private val animeClicks = mutableListOf<String>()
    private val seriesClicks = mutableListOf<String>()
    private fun result(tab: AnimeStatusTab = AnimeStatusTab.ALL, raw: String = "", folded: Boolean = true) = runBlocking {
        HomeSearchEngine.search(index.prepare(records), HomeSearchRequest.fromRaw(raw, tab, folded))
    }
    @Composable private fun Sample() {
        OtakuMasterTheme {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                val r = requireNotNull(current.value)
                Box(Modifier.width(350.dp).fillMaxHeight()) {
                    HomeSearchLibraryFeed(HomeSearchPresentation.from(HomeSearchUiState.Ready(r), r.request),
                        rememberLazyListState(), mode.value, rememberHomeCategoryBrowseState(),
                        { animeClicks.add(it) }, { seriesClicks.add(it) }, {},
                        scrollableHeader = { Spacer(Modifier.height(8.dp)) },
                        pinnedControls = { Spacer(Modifier.height(32.dp)) }, gridSpacing = 10.dp)
                }
            }
        }
    }
    private fun series(id: String) = compose.onNodeWithTag("home_item_series_$id")
    private fun panel(id: String) = compose.onNodeWithTag("home_series_panel_$id", useUnmergedTree = true)
    private fun scrollTo(tag: String) {
        compose.onNodeWithTag("home_library_feed").performScrollToNode(hasTestTag(tag))
    }
    private fun open(id: String) {
        scrollTo("home_item_series_$id"); series(id).performClick(); compose.waitForIdle()
    }
    private fun assertArrow(id: String, description: String) {
        scrollTo("home_item_series_$id")
        compose.onNode(hasContentDescription(description) and hasAnyAncestor(hasTestTag("home_item_series_$id")),
            useUnmergedTree = true).assertExists()
    }
    @Test fun gridExpansionMembersUseFullWidthListAndDetailsStayIndependent() {
        current.value = result()
        compose.setContent { Sample() }
        val initialWidth = series("s").fetchSemanticsNode().size.width
        // 详情按钮独立，不会触发展开。
        compose.onNode(hasTestTag("home_series_detail") and hasAnyAncestor(hasTestTag("home_item_series_s")),
            useUnmergedTree = true).performClick()
        compose.runOnIdle { assertEquals(listOf("s"), seriesClicks) }
        panel("s").assertDoesNotExist()
        open("s")
        scrollTo("home_item_anime_s1")
        val member = compose.onNodeWithTag("home_item_anime_s1")
        assertTrue(member.fetchSemanticsNode().size.width > initialWidth)
        member.performClick()
        compose.runOnIdle { assertEquals(listOf("s1"), animeClicks) }
        scrollTo("home_item_anime_s2")
        compose.onNodeWithText("第12集", useUnmergedTree = true).assertExists()
        scrollTo("home_item_anime_x")
        compose.onNodeWithTag("home_item_anime_x").assertExists()
    }
    @Test fun secondSeriesClosesFirstAndClickAgainCollapses() {
        current.value = result()
        compose.setContent { Sample() }
        open("s"); open("t")
        assertArrow("s", "已收起"); assertArrow("t", "已展开")
        open("t"); assertArrow("t", "已收起")
        panel("t").assertDoesNotExist()
    }
    @Test fun categoryModeAndFoldRestoreIndependentExpansion() {
        val all = result(); val plan = result(AnimeStatusTab.PLAN); val unfolded = result(folded = false)
        current.value = all
        compose.setContent { Sample() }
        open("s")
        compose.runOnIdle { mode.value = HomeLibraryDisplayMode.List }
        assertArrow("s", "已展开")
        compose.runOnIdle { current.value = plan }
        open("t"); assertArrow("t", "已展开"); assertArrow("s", "已收起")
        compose.runOnIdle { current.value = all }
        assertArrow("s", "已展开"); assertArrow("t", "已收起")
        compose.runOnIdle { current.value = unfolded }
        series("s").assertDoesNotExist()
        compose.runOnIdle { current.value = all }
        assertArrow("s", "已展开")
    }
    @Test fun filteredSeriesShowsAllMembersWithoutIncreasingMatchCount() {
        current.value = result(AnimeStatusTab.PLAN, "Fate")
        mode.value = HomeLibraryDisplayMode.List
        compose.setContent { Sample() }
        compose.onNodeWithText("搜索结果 1 部 · 系列 1 个").assertExists()
        open("s")
        scrollTo("home_series_panel_s")
        compose.onNodeWithText("当前匹配 1 部 / 共 2 部", useUnmergedTree = true).assertExists()
        scrollTo("home_item_anime_s2")
        compose.onNodeWithText("非当前匹配", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("home_item_anime_s2").performClick()
        compose.runOnIdle { assertEquals(listOf("s2"), animeClicks) }
    }
    @Test fun savedStateRestoresExpandedSeries() {
        current.value = result()
        val restore = StateRestorationTester(compose)
        restore.setContent { Sample() }
        open("s")
        restore.emulateSavedInstanceStateRestore()
        assertArrow("s", "已展开")
    }
    @Test fun panelHeightAnimatesDuringExpandAndCollapse() {
        current.value = result()
        mode.value = HomeLibraryDisplayMode.List
        compose.setContent { Sample() }
        val reveal = compose.onNodeWithTag("home_series_reveal_s", useUnmergedTree = true)
        compose.mainClock.autoAdvance = false
        try {
            series("s").performClick()
            compose.mainClock.advanceTimeBy(96)
            compose.waitForIdle()
            val partial = reveal.fetchSemanticsNode().size.height
            compose.mainClock.advanceTimeBy(300)
            compose.waitForIdle()
            val full = reveal.fetchSemanticsNode().size.height
            assertTrue(partial in 1 until full)
            series("s").performClick()
            compose.mainClock.advanceTimeBy(96)
            compose.waitForIdle()
            val shrinking = reveal.fetchSemanticsNode().size.height
            assertTrue(shrinking in 1 until full)
            compose.mainClock.advanceTimeBy(300)
            compose.waitForIdle()
            reveal.assertDoesNotExist()
        } finally { compose.mainClock.autoAdvance = true }
    }
}
