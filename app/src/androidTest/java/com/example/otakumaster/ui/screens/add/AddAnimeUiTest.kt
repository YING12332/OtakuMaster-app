package com.example.otakumaster.ui.screens.add

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddAnimeUiTest {
    @get:Rule val compose = createComposeRule()
    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test fun titleStartsSingleLineGrowsAndPreviewCommitsOnBlur() {
        val state = mutableStateOf(AddAnimeUi(AddAnimeDraft("id")))
        compose.setContent { OtakuMasterTheme {
            AddAnimeForm(state.value, update = { transform -> state.value = state.value.copy(draft = transform(state.value.draft)) },
                onTitle = { t -> state.value = state.value.copy(draft = state.value.draft.copy(title = t)) },
                onPreview = { state.value = state.value.copy(draft = state.value.draft.copy(previewTitle = state.value.draft.title.trim())) },
                onRetry = {}, onDuplicate = {}, onSeries = {}, onTags = {}, onDate = {}, onSave = {})
        } }
        val title = compose.onNodeWithTag("add_anime_title")
        val initialHeight = bounds("add_anime_title").height
        title.performClick(); title.performTextInput("非常长的番剧名称".repeat(16))
        assertTrue(bounds("add_anime_title").height > initialHeight)
        compose.onNodeWithTag("add_cover_empty", useUnmergedTree = true).assertExists()
        title.performTextReplacement("AIR")
        assertEquals(initialHeight, bounds("add_anime_title").height, 1f)
        // 触摸事件经过父容器清除名称焦点；状态回调也提供键盘/无障碍路径。
        compose.onNodeWithText("在看").performClick()
        compose.onNodeWithTag("add_cover_preview", useUnmergedTree = true).assertExists()
        compose.runOnIdle { assertEquals("watching", state.value.draft.status) }
        compose.onNodeWithText("全部").assertDoesNotExist()
    }
    @Test fun presetSelectionDoesNotMoveOtherTagsAndCancelDoesNotCommit() {
        var confirmed: List<String>? = null
        val visible = mutableStateOf(true)
        compose.setContent { OtakuMasterTheme {
            if (visible.value) AddAnimeTagDialog(emptyList(), { visible.value = false }, loadRows = { emptyList() }) { confirmed = it; visible.value = false }
        } }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("add_preset_青春").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("add_preset_青春").performScrollTo()
        val tags = listOf("青春", "热血", "日常", "恋爱")
        val before = tags.map { bounds("add_preset_$it") }
        compose.onNodeWithTag("add_preset_青春").performClick().assertIsSelected()
        assertEquals(before, tags.map { bounds("add_preset_$it") })
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { assertNull(confirmed) }
    }
    @Test fun seriesCreateKeepsDialogSizeAndNoEmptyChoice() {
        val records = mutableListOf(AnimeSeriesEntity(id = "old", name = "已有系列"))
        val selected = java.util.concurrent.atomic.AtomicReference<AnimeSeriesEntity?>(null)
        compose.setContent { OtakuMasterTheme {
            AddAnimeSeriesDialog(null, "", search = { q -> synchronized(records) { records.filter { it.name.contains(q) } } },
                createSeries = { q -> AnimeSeriesEntity(id = "new", name = q).also { synchronized(records) { records.add(it) } } },
                activeSeries = { id -> synchronized(records) { records.firstOrNull { it.id == id } } }, onDismiss = {}, onConfirm = { selected.set(it) })
        } }
        compose.waitUntil(5000) { compose.onAllNodesWithText("已有系列").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("无系列").assertDoesNotExist()
        compose.onNodeWithTag("add_series_search").performTextInput("新系列")
        compose.waitUntil(5000) { compose.onAllNodesWithText("没有匹配的系列").fetchSemanticsNodes().isNotEmpty() }
        val before = bounds("add_series_dialog").size
        compose.onNodeWithTag("add_series_create").assertIsEnabled().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("已选：新系列").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(before, bounds("add_series_dialog").size)
        compose.onNodeWithText("确定").performClick()
        compose.waitUntil(5000) { selected.get() != null }
        compose.runOnIdle { assertEquals("new", selected.get()?.id) }
    }

    @Test fun seriesCapsuleClearsQueryAndRetainsSelection() {
        val records = listOf(
            AnimeSeriesEntity(id = "old", name = "已有系列"),
            AnimeSeriesEntity(id = "other", name = "另一个系列")
        )
        val selected = java.util.concurrent.atomic.AtomicReference<AnimeSeriesEntity?>(null)
        compose.setContent { OtakuMasterTheme {
            AddAnimeSeriesDialog("old", "已有系列", search = { q -> records.filter { it.name.contains(q) } },
                createSeries = { error("搜索和清空不应创建系列") },
                activeSeries = { id -> records.firstOrNull { it.id == id } },
                onDismiss = {}, onConfirm = { selected.set(it) })
        } }
        compose.waitUntil(5000) { compose.onAllNodesWithText("另一个系列").fetchSemanticsNodes().isNotEmpty() }
        val input = compose.onNodeWithTag("add_series_search")
        val clear = compose.onNodeWithTag("add_series_search_clear")
        compose.onNodeWithTag("add_series_search_pill", useUnmergedTree = true).assertExists()
        clear.assertIsNotEnabled()
        val pillHeight = bounds("add_series_search_pill").height
        input.performTextInput("另一个")
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("已有系列").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithText("另一个系列").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("已选：已有系列").assertExists()
        clear.assertIsEnabled().performClick().assertIsNotEnabled()
        compose.waitUntil(5000) { compose.onAllNodesWithText("已有系列").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("另一个系列").assertExists()
        compose.onNodeWithText("已选：已有系列").assertExists()
        assertEquals(pillHeight, bounds("add_series_search_pill").height, 1f)
        compose.onNodeWithText("确定").performClick()
        compose.waitUntil(5000) { selected.get() != null }
        compose.runOnIdle { assertEquals("old", selected.get()?.id) }
    }
}
