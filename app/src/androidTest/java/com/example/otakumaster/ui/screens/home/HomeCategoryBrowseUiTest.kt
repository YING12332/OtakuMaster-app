package com.example.otakumaster.ui.screens.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.ui.screens.home.components.*
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 使用真实列表与工具栏，测试数据只存在于 androidTest。 */
@RunWith(AndroidJUnit4::class)
class HomeCategoryBrowseUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var browseState: HomeCategoryBrowseState
    private val feedback = mutableStateOf<HomeGridResult?>(null)
    private val allGrid = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.Grid)
    private val planGrid = HomeBrowseKey(AnimeStatusTab.PLAN, HomeLibraryDisplayMode.Grid)
    private val allList = HomeBrowseKey(AnimeStatusTab.ALL, HomeLibraryDisplayMode.List)

    private fun saved(key: HomeBrowseKey): HomeBrowseAnchor {
        var anchor: HomeBrowseAnchor? = null
        compose.runOnIdle { anchor = browseState.snapshot().anchors[key] }
        assertNotNull(anchor)
        return requireNotNull(anchor)
    }

    @Composable
    private fun Sample() {
        OtakuMasterTheme {
            val library = rememberHomeState()
            val browse = rememberHomeCategoryBrowseState()
            SideEffect { browseState = browse }
            val legacy = rememberLazyListState()
            val items = remember(library.selectedTab) {
                List(if (library.selectedTab == AnimeStatusTab.DROPPED) 0 else 80) { i ->
                    HomeListItem.Anime(AnimeEntity(id = "${library.selectedTab.name}-$i", title = "作品 $i",
                        currentStatus = "plan", createdAt = i.toLong()))
                }
            }
            HomeLibraryFeed(feedback.value ?: HomeGridResult.Content(items, items.size, items.size), legacy,
                library.displayMode, library.selectedTab, library.query, {}, {},
                scrollableHeader = { Box(Modifier.fillMaxWidth().height(120.dp).testTag("test_category_header")) },
                pinnedControls = { HomeLibraryControls(library, {}, {}) },
                categoryBrowseState = browse,
                browseCriteria = HomeBrowseCriteria(library.query.trim(), library.folded, library.sortMode))
        }
    }

    /** 仅定位分类 Tab，避免合并语义中的番剧状态文字与分类名称重复匹配。 */
    private fun selectCategory(label: String) {
        compose.onNode(
            hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        ).performScrollTo().performClick()
    }

    @Test fun categoryAndDisplayModeRestoreSeparateAnchors() {
        compose.setContent { Sample() }
        val feed = compose.onNodeWithTag("home_library_feed")
        val controls = compose.onNodeWithTag("home_pinned_controls")
        feed.performScrollToIndex(8)
        compose.waitForIdle()
        val top = feed.fetchSemanticsNode().boundsInRoot.top
        assertEquals(top, controls.fetchSemanticsNode().boundsInRoot.top, 1f)
        val gridAnchor = saved(allGrid)
        assertEquals(HomeBrowseAnchorKind.Item, gridAnchor.kind)
        selectCategory("想看")
        compose.waitForIdle()
        compose.onNodeWithTag("test_category_header").assertIsNotDisplayed()
        feed.performScrollToIndex(12)
        val planAnchor = saved(planGrid)
        assertEquals(HomeBrowseAnchorKind.Item, planAnchor.kind)
        selectCategory("全部")
        compose.waitForIdle()
        assertEquals(gridAnchor, saved(allGrid))
        assertEquals(top, controls.fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.onNodeWithContentDescription("切换为垂直列表").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("test_category_header").assertIsNotDisplayed()
        feed.performScrollToIndex(15)
        val listAnchor = saved(allList)
        assertEquals(HomeBrowseAnchorKind.Item, listAnchor.kind)
        compose.onNodeWithContentDescription("切换为网格").performClick()
        compose.waitForIdle()
        assertEquals(gridAnchor, saved(allGrid))
        selectCategory("想看")
        compose.waitForIdle()
        assertEquals(planAnchor, saved(planGrid))
        selectCategory("全部")
        compose.onNodeWithContentDescription("切换为垂直列表").performClick()
        compose.waitForIdle()
        assertEquals(listAnchor, saved(allList))
        assertEquals(top, controls.fetchSemanticsNode().boundsInRoot.top, 1f)
    }

    @Test fun loadingAndErrorPreserveAnchorAndPinnedHeader() {
        compose.setContent { Sample() }
        val feed = compose.onNodeWithTag("home_library_feed")
        feed.performScrollToIndex(10)
        val before = saved(allGrid)
        assertEquals(HomeBrowseAnchorKind.Item, before.kind)
        compose.runOnIdle { feedback.value = HomeGridResult.Loading }
        compose.onNodeWithText("加载中…").assertIsDisplayed()
        compose.onNodeWithTag("test_category_header").assertIsNotDisplayed()
        assertEquals(before, saved(allGrid))
        compose.runOnIdle { feedback.value = HomeGridResult.Error }
        compose.onNodeWithText("加载失败，请重试").assertIsDisplayed()
        assertEquals(before, saved(allGrid))
        compose.runOnIdle { feedback.value = null }
        compose.waitForIdle()
        assertEquals(before, saved(allGrid))
        compose.onNodeWithTag("test_category_header").assertIsNotDisplayed()
    }

    @Test fun emptyCategoryDoesNotExpandSharedHeader() {
        compose.setContent { Sample() }
        val feed = compose.onNodeWithTag("home_library_feed")
        feed.performScrollToIndex(8)
        compose.waitForIdle()
        // 分类胶囊可横滚，语义节点的点击可能需要先滚动至可见范围。
        selectCategory("弃番")
        compose.waitForIdle()
        compose.onNodeWithText("没有符合条件的番剧").assertIsDisplayed()
        compose.onNodeWithTag("test_category_header").assertIsNotDisplayed()
        feed.performScrollToIndex(0)
        compose.onNodeWithTag("test_category_header").assertIsDisplayed()
    }
}
