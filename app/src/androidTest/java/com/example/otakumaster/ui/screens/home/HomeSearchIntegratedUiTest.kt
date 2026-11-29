package com.example.otakumaster.ui.screens.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.ui.screens.home.components.*
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.ui.screens.home.search.*
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 真正的搜索核心、卡片及共享头部；模拟数据/错误只在 androidTest 中使用。 */
@RunWith(AndroidJUnit4::class)
class HomeSearchIntegratedUiTest {
    @get:Rule val compose = createComposeRule()
    private val ordinary = HomeSearchRequest.fromRaw()
    private val keyword = HomeSearchRequest.fromRaw("xrcx")
    private val records = List(80) { i -> HomeSearchRecord("$i", if (i == 0) "夏日重现" else "作品 $i",
        "plan", null, null, i.toLong(), i.toLong()) }
    private val index = HomeSearchIndex(SearchDocumentBuilder(AndroidIcuPinyinProvider()))
    private lateinit var browse: HomeCategoryBrowseState
    private val key = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
    private val clicked = mutableListOf<String>()
    private var retries = 0
    private val feedTag = "home_library_feed"
    private val headerTag = "test_search_header"
    private val target = mutableStateOf(ordinary)
    private val ui = mutableStateOf<HomeSearchUiState>(HomeSearchUiState.Pending(ordinary, null, HomeSearchStage.Data, true))
    private fun result(request: HomeSearchRequest, rows: List<HomeSearchRecord> = records) = runBlocking {
        HomeSearchEngine.search(index.prepare(rows), request)
    }
    @Composable private fun Sample() {
        OtakuMasterTheme {
            val library = rememberHomeState()
            val b = rememberHomeCategoryBrowseState()
            SideEffect { browse = b }
            HomeSearchLibraryFeed(HomeSearchPresentation.from(ui.value, target.value), rememberLazyListState(),
                library.displayMode, b, { clicked.add(it) }, {}, { retries++ },
                scrollableHeader = { Box(Modifier.fillMaxWidth().height(120.dp).testTag(headerTag)) },
                pinnedControls = { HomeLibraryControls(library, {}, {}) })
        }
    }
    private fun current(): HomeBrowseSnapshot {
        var result: HomeBrowseSnapshot? = null
        compose.runOnIdle { result = browse.snapshot() }
        return requireNotNull(result)
    }
    @Test fun clearRestoresOrdinaryAnchorWithoutOpeningHeader() {
        val all = result(ordinary); val found = result(keyword)
        ui.value = HomeSearchUiState.Ready(all)
        compose.setContent { Sample() }
        val feed = compose.onNodeWithTag(feedTag)
        feed.performScrollToIndex(12)
        val before = current().anchors.getValue(key)
        compose.runOnIdle { target.value = keyword; ui.value = HomeSearchUiState.Pending(keyword, all, HomeSearchStage.Matching, false) }
        assertEquals(before, current().normalAnchors[key])
        compose.runOnIdle { ui.value = HomeSearchUiState.Ready(found) }
        compose.onNodeWithText("搜索结果 1 部 · 分组 1 个").assertIsDisplayed()
        compose.onNodeWithTag(headerTag).assertIsNotDisplayed()
        compose.runOnIdle { target.value = ordinary; ui.value = HomeSearchUiState.Pending(ordinary, found, HomeSearchStage.Matching, false) }
        compose.waitForIdle()
        compose.runOnIdle { ui.value = HomeSearchUiState.Ready(all) }
        assertEquals(before, current().anchors[key])
        compose.onNodeWithTag(headerTag).assertIsNotDisplayed()
    }
    @Test fun pendingAndFailureDisableOldCardAndRetry() {
        val old = result(ordinary, records.take(1))
        ui.value = HomeSearchUiState.Ready(old)
        compose.setContent { Sample() }
        val card = compose.onNodeWithTag("home_item_anime_0")
        card.assertIsEnabled()
        compose.runOnIdle { target.value = keyword; ui.value = HomeSearchUiState.Pending(keyword, old, HomeSearchStage.Matching, true) }
        card.assertIsNotEnabled()
        compose.onNodeWithText("上次结果 · 番剧 1 部 · 分组 1 个").assertIsDisplayed()
        compose.onNodeWithText("正在搜索…").assertIsDisplayed()
        compose.runOnIdle { ui.value = HomeSearchUiState.Failed(keyword, old, HomeSearchStage.Matching, IllegalStateException()) }
        card.assertIsNotEnabled()
        compose.onNodeWithText("重试").performClick()
        compose.runOnIdle { assertEquals(1, retries); assertTrue(clicked.isEmpty()) }
        val found = result(keyword)
        compose.runOnIdle { ui.value = HomeSearchUiState.Ready(found) }
        card.assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf("0"), clicked) }
    }
    @Test fun distinctEmptyFeedbackAndPinnedHeader() {
        ui.value = HomeSearchUiState.Ready(result(ordinary))
        compose.setContent { Sample() }
        compose.onNodeWithTag(feedTag).performScrollToIndex(8)
        val miss = HomeSearchRequest.fromRaw("no-match-zz")
        val empty = result(miss)
        compose.runOnIdle { target.value = miss; ui.value = HomeSearchUiState.Ready(empty) }
        compose.onNodeWithText("未找到匹配的番剧").assertIsDisplayed()
        compose.onNodeWithTag(headerTag).assertIsNotDisplayed()
        val category = HomeSearchRequest.fromRaw("x", AnimeStatusTab.DROPPED)
        val categoryResult = result(category)
        compose.runOnIdle { target.value = category; ui.value = HomeSearchUiState.Ready(categoryResult) }
        compose.onNodeWithText("当前分类暂无番剧").assertIsDisplayed()
        val noLibrary = result(ordinary, emptyList())
        compose.runOnIdle { target.value = ordinary; ui.value = HomeSearchUiState.Ready(noLibrary) }
        compose.onNodeWithText("暂无番剧").assertIsDisplayed()
        compose.onNodeWithTag(headerTag).assertIsNotDisplayed()
    }
    @Test fun pinyinHighlightUsesOriginalTitleSpan() {
        val request = HomeSearchRequest.fromRaw("cx")
        target.value = request
        ui.value = HomeSearchUiState.Ready(result(request))
        compose.setContent { Sample() }
        val title = compose.onNodeWithText("夏日重现", useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsProperties.Text].first { it.text == "夏日重现" }
        assertEquals("夏日重现", title.text)
        assertTrue(title.spanStyles.any { it.start == 2 && it.end == 4 && it.item.fontWeight == FontWeight.SemiBold })
    }
    @Test fun realControllerInputAndClearWithoutDatabase() {
        val source = MutableStateFlow(records)
        compose.setContent {
            OtakuMasterTheme {
                val library = rememberHomeState()
                val b = rememberHomeCategoryBrowseState()
                val observe = remember { { source } }
                val request = remember(library.query, library.selectedTab, library.folded, library.sortMode) {
                    HomeSearchRequest.fromRaw(library.query, library.selectedTab, library.folded, library.sortMode)
                }
                val controller = rememberHomeSearchController(observe, index, request)
                val p = homeSearchPresentation(controller, request)
                HomeSearchLibraryFeed(p, rememberLazyListState(), library.displayMode, b, {}, {}, { controller?.retry() },
                    scrollableHeader = { Box(Modifier.fillMaxWidth().height(100.dp)) },
                    pinnedControls = { HomeLibraryControls(library, {}, {}) })
            }
        }
        fun waitForText(text: String) = compose.waitUntil(10_000L) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        waitForText("番剧 80 部 · 分组 80 个")
        val input = compose.onNodeWithTag("home_search_input")
        input.performClick().performTextInput("xrcx")
        waitForText("搜索结果 1 部 · 分组 1 个")
        compose.onNodeWithTag("home_item_anime_0").assertExists()
        input.performImeAction()
        compose.onNodeWithContentDescription("清空").performClick()
        waitForText("番剧 80 部 · 分组 80 个")
    }
}
