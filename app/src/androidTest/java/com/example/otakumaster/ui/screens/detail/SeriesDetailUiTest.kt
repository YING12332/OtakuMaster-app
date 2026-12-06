package com.example.otakumaster.ui.screens.detail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.query.SeriesTextEntryRecord
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeriesDetailUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun mobileViewSwitcherChangesBetweenWorksAndTraces() {
        var selected = SeriesDetailView.Works
        compose.setContent {
            OtakuMasterTheme {
                SeriesDetailViewSwitcher(8, 3, selected, { selected = it })
            }
        }
        compose.onNodeWithTag("series_view_slider").assertExists()
        compose.onNodeWithTag("series_view_works").assertExists()
        compose.onNodeWithTag("series_view_traces").performClick()
        compose.runOnIdle { assertEquals(SeriesDetailView.Traces, selected) }
    }

    @Test fun mobileFeedPinsSwitcherAfterIntroAndHorizontalSwipeChangesOnlyTheList() {
        val members = (0 until 16).map { index ->
            AnimeEntity(
                id = "anime-$index",
                title = "系列作品 $index",
                currentStatus = "watching",
                createdAt = index.toLong()
            )
        }
        val traces = members.mapIndexed { index, anime ->
            SeriesTextEntryRecord(
                entry = AnimeTextEntryEntity(
                    id = "trace-$index",
                    animeId = anime.id,
                    content = "系列痕迹内容 $index",
                    timeAt = index.toLong()
                ),
                animeTitle = anime.title
            )
        }
        val snapshot = SeriesDetailSnapshot(
            series = AnimeSeriesEntity(id = "series", name = "测试系列"),
            animeList = members,
            traces = traces
        )
        val selected = mutableStateOf(SeriesDetailView.Works)

        compose.setContent {
            OtakuMasterTheme {
                SeriesMobileDetailFeed(
                    snapshot = snapshot,
                    selectedView = selected.value,
                    onViewChange = { selected.value = it },
                    displayMode = HomeLibraryDisplayMode.List,
                    onDisplayModeChange = {},
                    canAct = true,
                    listState = rememberLazyListState(),
                    worksScrollIndex = remember { mutableIntStateOf(0) },
                    worksScrollOffset = remember { mutableIntStateOf(0) },
                    hasWorksScrollPosition = remember { mutableStateOf(false) },
                    tracesScrollIndex = remember { mutableIntStateOf(0) },
                    tracesScrollOffset = remember { mutableIntStateOf(0) },
                    hasTracesScrollPosition = remember { mutableStateOf(false) },
                    onAnimeClick = {},
                    onAddTrace = {},
                    onEditTrace = {},
                    onDeleteTrace = {},
                    modifier = Modifier.fillMaxWidth().height(640.dp)
                )
            }
        }

        compose.onNodeWithTag("series_detail_intro").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(SeriesDetailView.Works, selected.value) }

        compose.onNodeWithTag("series_detail_mobile_feed")
            .performScrollToNode(hasTestTag("series_works_swipe_anime-15"))
        compose.onNodeWithTag("series_works_swipe_anime-15").assertIsDisplayed()
        compose.onNodeWithTag("series_view_switcher_sticky").assertIsDisplayed()
        compose.onNodeWithTag("series_detail_intro").assertDoesNotExist()

        val sliderBeforeSwipe = compose.onNodeWithTag("series_view_slider")
            .fetchSemanticsNode().boundsInRoot.left
        compose.onNodeWithTag("series_works_swipe_anime-15").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { selected.value == SeriesDetailView.Traces }
        compose.waitForIdle()
        val sliderAfterSwipe = compose.onNodeWithTag("series_view_slider")
            .fetchSemanticsNode().boundsInRoot.left
        assertTrue("列表切换后胶囊滑块应同步移动到痕迹侧", sliderAfterSwipe > sliderBeforeSwipe)
        compose.onNodeWithTag("series_view_traces").assertIsSelected()
        compose.onNodeWithTag("series_view_switcher_sticky").assertIsDisplayed()
        compose.onNodeWithTag("series_detail_intro").assertDoesNotExist()
        compose.onNodeWithTag("series_detail_mobile_feed").assertExists()
    }

    @Test fun seriesSwitcherSliderCanBeDraggedToTheOtherView() {
        val selected = mutableStateOf(SeriesDetailView.Works)
        compose.setContent {
            OtakuMasterTheme {
                SeriesDetailViewSwitcher(worksCount = 12, tracesCount = 8,
                    selected = selected.value, onSelected = { selected.value = it })
            }
        }

        compose.onNodeWithTag("series_view_slider").assertExists()
        compose.onNodeWithTag("series_view_slider").performTouchInput {
            down(center)
            moveTo(Offset(center.x * 2.8f, center.y))
            up()
        }
        compose.waitUntil(5_000) { selected.value == SeriesDetailView.Traces }
        compose.waitForIdle()
    }

    @Test fun mobileFeedRestoresWorksAndTracesScrollPositionsIndependently() {
        val members = (0 until 20).map { index ->
            AnimeEntity(
                id = "anime-$index",
                title = "系列作品 $index",
                currentStatus = "watching",
                createdAt = index.toLong()
            )
        }
        val traces = members.mapIndexed { index, anime ->
            SeriesTextEntryRecord(
                entry = AnimeTextEntryEntity(
                    id = "trace-$index",
                    animeId = anime.id,
                    content = "系列痕迹内容 $index",
                    timeAt = index.toLong()
                ),
                animeTitle = anime.title
            )
        }
        val snapshot = SeriesDetailSnapshot(
            series = AnimeSeriesEntity(id = "series-scroll-memory", name = "滚动记忆测试"),
            animeList = members,
            traces = traces
        )
        val selected = mutableStateOf(SeriesDetailView.Works)

        compose.setContent {
            OtakuMasterTheme {
                SeriesMobileDetailFeed(
                    snapshot = snapshot,
                    selectedView = selected.value,
                    onViewChange = { selected.value = it },
                    displayMode = HomeLibraryDisplayMode.List,
                    onDisplayModeChange = {},
                    canAct = true,
                    listState = rememberLazyListState(),
                    worksScrollIndex = remember { mutableIntStateOf(0) },
                    worksScrollOffset = remember { mutableIntStateOf(0) },
                    hasWorksScrollPosition = remember { mutableStateOf(false) },
                    tracesScrollIndex = remember { mutableIntStateOf(0) },
                    tracesScrollOffset = remember { mutableIntStateOf(0) },
                    hasTracesScrollPosition = remember { mutableStateOf(false) },
                    onAnimeClick = {},
                    onAddTrace = {},
                    onEditTrace = {},
                    onDeleteTrace = {},
                    modifier = Modifier.fillMaxWidth().height(640.dp)
                )
            }
        }

        compose.onNodeWithTag("series_detail_mobile_feed")
            .performScrollToNode(hasTestTag("series_works_swipe_anime-15"))
        compose.onNodeWithTag("series_works_swipe_anime-15").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { selected.value == SeriesDetailView.Traces }
        compose.waitForIdle()

        compose.onNodeWithTag("series_detail_mobile_feed")
            .performScrollToNode(hasTestTag("series_trace_swipe_trace-15"))
        compose.onNodeWithTag("series_trace_swipe_trace-15").performTouchInput { swipeRight() }
        compose.waitUntil(5_000) { selected.value == SeriesDetailView.Works }
        compose.waitForIdle()
        compose.onNodeWithTag("series_works_swipe_anime-15").assertIsDisplayed()

        compose.onNodeWithTag("series_works_swipe_anime-15").performTouchInput { swipeLeft() }
        compose.waitUntil(5_000) { selected.value == SeriesDetailView.Traces }
        compose.waitForIdle()
        compose.onNodeWithTag("series_trace_swipe_trace-15").assertIsDisplayed()
    }

    @Test fun switchingBackToWorksKeepsTheSharedHeaderCollapsed() {
        val members = (0 until 20).map { index ->
            AnimeEntity(
                id = "header-anime-$index",
                title = "顶部记忆作品 $index",
                currentStatus = "watching",
                createdAt = index.toLong()
            )
        }
        val traces = members.mapIndexed { index, anime ->
            SeriesTextEntryRecord(
                entry = AnimeTextEntryEntity(
                    id = "header-trace-$index",
                    animeId = anime.id,
                    content = "顶部记忆痕迹 $index",
                    timeAt = index.toLong()
                ),
                animeTitle = anime.title
            )
        }
        val snapshot = SeriesDetailSnapshot(
            series = AnimeSeriesEntity(id = "series-header-memory", name = "顶部位置记忆"),
            animeList = members,
            traces = traces
        )
        val selected = mutableStateOf(SeriesDetailView.Works)

        compose.setContent {
            OtakuMasterTheme {
                SeriesMobileDetailFeed(
                    snapshot = snapshot,
                    selectedView = selected.value,
                    onViewChange = { selected.value = it },
                    displayMode = HomeLibraryDisplayMode.List,
                    onDisplayModeChange = {},
                    canAct = true,
                    listState = rememberLazyListState(),
                    worksScrollIndex = remember { mutableIntStateOf(0) },
                    worksScrollOffset = remember { mutableIntStateOf(0) },
                    hasWorksScrollPosition = remember { mutableStateOf(false) },
                    tracesScrollIndex = remember { mutableIntStateOf(0) },
                    tracesScrollOffset = remember { mutableIntStateOf(0) },
                    hasTracesScrollPosition = remember { mutableStateOf(false) },
                    onAnimeClick = {},
                    onAddTrace = {},
                    onEditTrace = {},
                    onDeleteTrace = {},
                    modifier = Modifier.fillMaxWidth().height(640.dp)
                )
            }
        }

        // 首次切换时简介仍在原位；滚动痕迹后，顶部简介应已经离开屏幕。
        compose.onNodeWithTag("series_view_traces").performClick()
        compose.waitUntil(5_000) { selected.value == SeriesDetailView.Traces }
        compose.onNodeWithTag("series_detail_mobile_feed")
            .performScrollToNode(hasTestTag("series_trace_swipe_header-trace-15"))
        compose.onNodeWithTag("series_detail_intro").assertDoesNotExist()

        // 返回作品时应保留共享的折叠头部，而不是恢复作品视图最初的顶部位置。
        compose.onNodeWithTag("series_trace_swipe_header-trace-15")
            .performTouchInput { swipeRight() }
        compose.waitUntil(5_000) { selected.value == SeriesDetailView.Works }
        compose.onNodeWithTag("series_view_switcher_sticky").assertIsDisplayed()
        compose.onNodeWithTag("series_detail_intro").assertDoesNotExist()
    }

    @Test fun wideSeriesToolbarStaysInsideTheWorksColumn() {
        compose.setContent {
            OtakuMasterTheme {
                SeriesDetailWideLayout(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        androidx.compose.foundation.layout.Box(
                            Modifier.fillMaxWidth().height(64.dp)
                                .testTag("series_detail_wide_top_bar")
                        )
                    },
                    worksContent = { paneModifier ->
                        androidx.compose.foundation.layout.Box(paneModifier)
                    },
                    tracesContent = { paneModifier ->
                        androidx.compose.foundation.layout.Box(paneModifier)
                    }
                )
            }
        }

        val panes = compose.onNodeWithTag("series_detail_wide_panes")
            .fetchSemanticsNode().boundsInRoot
        val toolbar = compose.onNodeWithTag("series_detail_wide_top_bar")
            .fetchSemanticsNode().boundsInRoot
        val traces = compose.onNodeWithTag("series_detail_wide_traces_pane")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(toolbar.width < panes.width)
        assertTrue(toolbar.right <= traces.left)
    }

    @Test fun listAndGridControlsExposeOnlyTheTwoConfirmedModes() {
        var mode = HomeLibraryDisplayMode.Grid
        compose.setContent {
            OtakuMasterTheme {
                SeriesWorksToolbar(8, mode, { mode = it })
            }
        }
        compose.onNodeWithTag("series_display_grid").assertExists()
        compose.onNodeWithTag("series_display_list").performClick()
        compose.runOnIdle { assertEquals(HomeLibraryDisplayMode.List, mode) }
        compose.onNodeWithText("筛选").assertDoesNotExist()
        compose.onNodeWithText("排序").assertDoesNotExist()
    }

    @Test fun addTraceRequiresSelectingAnAnimeBeforeSave() {
        val draft = AnimeTraceDraft(original = null, text = "有内容的痕迹")
        compose.setContent {
            OtakuMasterTheme {
                AnimeTraceEditor(
                    draft = draft,
                    busy = false,
                    canAct = true,
                    refreshFailed = false,
                    onText = {},
                    onToggleFullscreen = {},
                    onDismiss = {},
                    onCancel = {},
                    onSave = {},
                    saveAllowed = false,
                    extraContent = { androidx.compose.material3.Text("请选择番剧") }
                )
            }
        }
        compose.onNodeWithTag("detail_trace_save").assertIsNotEnabled()
        compose.onNodeWithText("请选择番剧").assertExists()
    }

    @Test fun seriesTraceCardShowsSeriesAndMemberButCopyFormatOnlyUsesSeries() {
        val trace = AnimeTextEntryEntity(
            id = "trace-1", animeId = "anime-1", content = "有些故事值得反复回味。", timeAt = 1L
        )
        compose.setContent {
            OtakuMasterTheme {
                AnimeTraceCard(trace, "物语", true, onEdit = {}, onDelete = {}, relatedTitle = "化物语")
            }
        }
        compose.onNodeWithText("——物语").assertExists()
        compose.onNodeWithText("——物语系列").assertDoesNotExist()
        compose.onNodeWithText("· 化物语").assertExists()
        assertEquals("有些故事值得反复回味。   ——物语", buildAnimeTraceCopyText(trace.content, "物语"))
    }

    @Test fun seriesIntroKeepsAnExtremelyLongNameAndRealMemberCount() {
        val longName = "关于在漫长旅途中遇见形形色色的人们并将那些未曾说出口的话语与无数个春夏秋冬的回忆一同收藏在这本属于我们自己的故事之中的那件事".repeat(2)
        val snapshot = SeriesDetailSnapshot(
            series = AnimeSeriesEntity(id = "series", name = longName),
            animeList = listOf(AnimeEntity(id = "a", title = "作品", currentStatus = "watching", createdAt = 1L)),
            traces = emptyList()
        )
        compose.setContent { OtakuMasterTheme { SeriesIntro(snapshot) } }
        compose.onNodeWithTag("series_detail_name").assertTextEquals(longName)
        compose.onNodeWithText("共 1 部番剧").assertExists()
    }

    @Test fun seriesTraceAnimePickerSelectsOnlyProvidedActiveMembers() {
        val members = listOf(
            AnimeEntity(id = "a", title = "化物语", currentStatus = "watching", createdAt = 1L),
            AnimeEntity(id = "b", title = "伪物语", currentStatus = "completed", createdAt = 2L)
        )
        var selected: String? = null
        compose.setContent {
            OtakuMasterTheme {
                SeriesTraceAnimePicker(members, selected, enabled = true, onSelected = { selected = it })
            }
        }
        compose.onNodeWithTag("series_trace_anime_select").performClick()
        compose.onNodeWithTag("series_trace_anime_option_b").performClick()
        compose.runOnIdle { assertEquals("b", selected) }
    }
}
