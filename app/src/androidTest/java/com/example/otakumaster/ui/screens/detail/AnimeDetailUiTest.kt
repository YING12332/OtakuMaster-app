package com.example.otakumaster.ui.screens.detail

import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.ui.screens.add.AddAnimeDraft
import com.example.otakumaster.ui.screens.add.AddAnimeForm
import com.example.otakumaster.ui.screens.add.AddAnimeUi
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnimeDetailUiTest {
    @get:Rule val compose = createComposeRule()

    private val anime = AnimeEntity(id = "a", title = "测试作品", description = "测试简介",
        currentStatus = "watching", seriesId = "s", createdAt = 1L, episode = 12)
    private val series = AnimeSeriesEntity(id = "s", name = "测试系列")

    @Test fun wideDetailToolbarIsConstrainedToTheLeftInformationColumn() {
        compose.setContent {
            OtakuMasterTheme {
                DetailBody(
                    snapshot = AnimeDetailSnapshot(anime, series, emptyList()),
                    enabled = true,
                    expanded = true,
                    refreshFailed = false,
                    onRetry = {},
                    onToggle = {},
                    onStatus = {},
                    onSeries = {},
                    onAddSeries = {},
                    onAddTrace = {},
                    onEditTrace = {},
                    onDeleteTrace = {},
                    wideLayout = true,
                    wideTopBar = {
                        androidx.compose.foundation.layout.Box(
                            Modifier.fillMaxWidth().height(64.dp)
                                .testTag("anime_detail_wide_top_bar")
                        )
                    }
                )
            }
        }

        val panes = compose.onNodeWithTag("anime_detail_two_panes")
            .fetchSemanticsNode().boundsInRoot
        val toolbar = compose.onNodeWithTag("anime_detail_wide_top_bar")
            .fetchSemanticsNode().boundsInRoot
        val traces = compose.onNodeWithTag("anime_detail_trace_list")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(toolbar.width < panes.width)
        assertTrue(toolbar.right <= traces.left)
    }

    @Test fun statusDropdownSeriesAndEpisodeVisibility() {
        val current = mutableStateOf(anime)
        var selected: String? = null
        var seriesId: String? = null
        compose.setContent { OtakuMasterTheme {
            DetailHeader(AnimeDetailSnapshot(current.value, series, emptyList()), true,
                onStatus = { selected = it; current.value = current.value.copy(currentStatus = it) },
                onSeries = { seriesId = it }, onAddSeries = {})
        } }
        compose.onNodeWithTag("detail_episode").assertExists()
        compose.onNodeWithText("第 12 集").assertExists()
        compose.onNodeWithTag("detail_status").performClick()
        compose.onNodeWithText("想看").performClick()
        compose.runOnIdle { assertEquals("plan", selected) }
        compose.onNodeWithTag("detail_series").performClick()
        compose.runOnIdle { assertEquals("s", seriesId); current.value = current.value.copy(episode = 0) }
        compose.onNodeWithTag("detail_episode").assertDoesNotExist()
        compose.runOnIdle { current.value = current.value.copy(episode = null) }
        compose.onNodeWithTag("detail_episode").assertDoesNotExist()
    }

    @Test fun refreshKeepsLastSuccessfulSnapshotUntilNewDataArrives() {
        val session = AnimeDetailSession()
        val original = AnimeDetailSnapshot(anime, series, emptyList())
        val updated = original.copy(anime = anime.copy(title = "修改后的名称"))
        val pending = CompletableDeferred<AnimeDetailSnapshot?>()
        compose.setContent { OtakuMasterTheme {
            session.snapshot?.let { DetailHeader(it, session.canAct, {}, {}, {}) }
        } }
        compose.runOnIdle { session.refresh { original } }
        compose.onNodeWithText("测试作品").assertExists()
        compose.runOnIdle { session.refresh { pending.await() } }
        compose.runOnIdle { assertTrue(session.refreshing); assertEquals(original, session.snapshot) }
        compose.onNodeWithText("测试作品").assertExists()
        compose.runOnIdle { pending.complete(updated) }
        compose.waitUntil(5000) { session.snapshot == updated }
        compose.onNodeWithText("修改后的名称").assertExists()
        compose.runOnIdle { session.refresh { error("模拟读取失败") } }
        compose.runOnIdle { assertNotNull(session.error); assertEquals(updated, session.snapshot) }
        compose.onNodeWithText("修改后的名称").assertExists()
    }

    @Test fun detailInformationCanCollapseAndExpand() {
        val expanded = mutableStateOf(true)
        compose.setContent { OtakuMasterTheme {
            DetailInformation(anime, expanded.value) { expanded.value = !expanded.value }
        } }
        compose.onNodeWithText("测试简介").assertExists()
        compose.onNodeWithTag("detail_info_toggle").performClick()
        compose.onNodeWithText("测试简介").assertDoesNotExist()
        compose.onNodeWithTag("detail_info_toggle").performClick()
        compose.onNodeWithText("测试简介").assertExists()
    }

    @Test fun traceMenuExposesEditAndDelete() {
        var edited = false
        var deleted = false
        val trace = AnimeTextEntryEntity(id = "t", animeId = "a", content = "测试痕迹", timeAt = 1L, isEdited = 1)
        compose.setContent { OtakuMasterTheme {
            AnimeTraceCard(trace, "测试系列", true, onEdit = { edited = true }, onDelete = { deleted = true })
        } }
        compose.onNodeWithTag("detail_trace_menu_t").assertDoesNotExist()
        compose.onNodeWithTag("detail_trace_card_t").performTouchInput { longClick() }
        compose.onNodeWithText("编辑").performClick()
        compose.runOnIdle { assertTrue(edited) }
        compose.onNodeWithTag("detail_trace_card_t").performTouchInput { longClick() }
        compose.onNodeWithText("删除").performClick()
        compose.runOnIdle { assertTrue(deleted) }
    }

    @Test fun noSeriesShowsOnlyDirectSelectionEntry() {
        var opened = false
        compose.setContent { OtakuMasterTheme {
            DetailHeader(AnimeDetailSnapshot(anime.copy(seriesId = null), null, emptyList()), true,
                onStatus = {}, onSeries = {}, onAddSeries = { opened = true })
        } }
        compose.onNodeWithText("当前未加入系列").assertDoesNotExist()
        compose.onNodeWithText("所属系列：").assertDoesNotExist()
        compose.onNodeWithTag("detail_add_series").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun informationOnlyShowsActualTagsAndDateWithoutLabels() {
        val current = mutableStateOf(anime.copy(tags = emptyList()))
        compose.setContent { OtakuMasterTheme { DetailInformation(current.value, true) {} } }
        compose.onNodeWithText("标签").assertDoesNotExist()
        compose.onNodeWithText("暂无标签").assertDoesNotExist()
        compose.onNodeWithText("添加时间").assertDoesNotExist()
        compose.onNodeWithText(com.example.otakumaster.utils.TimeUtils.formatDate(anime.createdAt)).assertExists()
        compose.runOnIdle { current.value = current.value.copy(tags = listOf("奇幻")) }
        compose.onNodeWithText("奇幻").assertExists()
        compose.onNodeWithText("标签").assertDoesNotExist()
    }

    @Test fun addFormCoverIsLeftOfTitle() {
        compose.setContent { OtakuMasterTheme {
            AddAnimeForm(AddAnimeUi(AddAnimeDraft("test")), update = {}, onTitle = {}, onPreview = {}, onRetry = {},
                onDuplicate = {}, onSeries = {}, onTags = {}, onDate = {}, onSave = {})
        } }
        val cover = compose.onNodeWithTag("add_cover_empty", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithTag("add_anime_title", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(cover.right <= title.left)
    }
}
