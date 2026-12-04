package com.example.otakumaster.ui.screens.detail

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnimeTimelineUiTest {
    @get:Rule val compose = createComposeRule()
    private val anime = AnimeEntity(id = "a", title = "测试作品", currentStatus = "completed", createdAt = 1)
    private val status = AnimeStatusEventEntity("s", "a", "watching", 10)
    private val trace = AnimeTextEntryEntity("t", "a", "测试痕迹正文", 20, isEdited = 1)
    private val listTag = "anime_timeline_list"
    private val switchTag = "anime_timeline_trace_switch"

    // 验证实际排版：操作必须紧跟省略号，并处于同一行，而不是单独占一行。
    private fun assertInlineAction(tag: String, action: String, maxLines: Int) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(tag, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        val text = layout.layoutInput.text.text
        assertTrue(text.endsWith("…$action"))
        assertTrue(layout.lineCount <= maxLines)
        val actionStart = text.length - action.length
        assertEquals(layout.getLineForOffset(actionStart - 1), layout.getLineForOffset(actionStart))
        assertFalse(layout.hasVisualOverflow)
    }

    @Test fun defaultOffToggleAndReopenWithoutFooter() {
        val open = mutableStateOf(true)
        val snapshot = buildAnimeTimeline(anime, listOf(status), listOf(trace))
        compose.setContent { OtakuMasterTheme {
            if (open.value) AnimeTimelineContent(snapshot, false, null, {}, { open.value = false })
        } }
        compose.onNodeWithTag(switchTag).assertIsOff()
        compose.onNodeWithTag("anime_timeline_trace_t").assertDoesNotExist()
        compose.onNodeWithText("最新记录在上方 · 只读").assertDoesNotExist()
        compose.onNodeWithText("关闭", substring = false).assertDoesNotExist()
        val before = compose.onNodeWithTag("anime_timeline_dialog").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag(switchTag).performClick().assertIsOn()
        compose.onNodeWithTag(listTag).performScrollToKey("trace_t")
        compose.onNodeWithText("编辑痕迹").assertDoesNotExist()
        compose.onNodeWithText("编辑", substring = false).assertExists()
        compose.onNodeWithTag("anime_timeline_trace_text_t").assertTextEquals(trace.content)
        compose.onNodeWithTag("anime_timeline_trace_expand_t", useUnmergedTree = true).assertDoesNotExist()
        val after = compose.onNodeWithTag("anime_timeline_dialog").fetchSemanticsNode().boundsInRoot
        assertEquals(before.width, after.width, 1f)
        assertEquals(before.height, after.height, 1f)
        compose.onNodeWithTag(switchTag).performClick().assertIsOff()
        compose.onNodeWithTag("anime_timeline_trace_t").assertDoesNotExist()
        compose.onNodeWithTag(switchTag).performClick()
        compose.onNodeWithTag("anime_timeline_close").performClick()
        compose.onNodeWithTag("anime_timeline_dialog").assertDoesNotExist()
        compose.runOnIdle { open.value = true }
        compose.onNodeWithTag(switchTag).assertIsOff()
    }

    @Test fun hundredCharacterTitleExpandsInListAndKeepsControlsAvailable() {
        val longTitle = "关于某个春日午后".repeat(13).take(100)
        assertEquals(100, longTitle.length)
        val snapshot = buildAnimeTimeline(anime.copy(title = longTitle), listOf(status), listOf(trace))
        compose.setContent { OtakuMasterTheme { AnimeTimelineContent(snapshot, false, null, {}, {}) } }
        compose.onNodeWithTag(listTag).performScrollToIndex(0)
        compose.onNodeWithText("展开", useUnmergedTree = true).assertExists()
        assertInlineAction("anime_timeline_title", "展开", 2)
        compose.onNodeWithTag("anime_timeline_title_toggle", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("anime_timeline_title").assertTextContains(longTitle, substring = true)
        compose.onNodeWithText("收起", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(switchTag).assertIsDisplayed().performClick().assertIsOn()
        compose.onNodeWithTag("anime_timeline_close").assertIsDisplayed()
        compose.onNodeWithTag(listTag).performScrollToIndex(0)
        compose.onNodeWithTag("anime_timeline_title_toggle", useUnmergedTree = true).performClick()
        compose.onNodeWithText("展开", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("anime_timeline_full_title").assertDoesNotExist()
    }

    @Test fun emptyAndTraceOnlyShowHonestEmptyState() {
        val snapshot = mutableStateOf(buildAnimeTimeline(anime, emptyList(), emptyList()))
        compose.setContent { OtakuMasterTheme { AnimeTimelineContent(snapshot.value, false, null, {}, {}) } }
        compose.onNodeWithTag(listTag).performScrollToKey("timeline_empty")
        compose.onNodeWithText("暂无状态记录").assertExists()
        compose.runOnIdle { snapshot.value = buildAnimeTimeline(anime, emptyList(), listOf(trace.copy(isEdited = 0))) }
        compose.onNodeWithTag(listTag).performScrollToKey("timeline_empty")
        compose.onNodeWithText("打开「显示痕迹」查看已有记录").assertExists()
        compose.onNodeWithTag(switchTag).performClick()
        compose.onNodeWithTag(listTag).performScrollToKey("trace_t")
        compose.onNodeWithText("添加痕迹").assertDoesNotExist()
        compose.onNodeWithText("记录添加时间").assertDoesNotExist()
        compose.onNodeWithTag("anime_timeline_trace_text_t").assertTextEquals(trace.content)
        compose.onNodeWithText("最新状态记录").assertDoesNotExist()
    }

    @Test fun longTraceExpandsOnlyOnceAndResetsWhenDialogReopens() {
        val open = mutableStateOf(true)
        val longContent = "一段很长的痕迹，记录每一次观看时的真实感受。".repeat(10)
        val other = trace.copy(id = "other", content = longContent)
        val snapshot = buildAnimeTimeline(anime, listOf(status), listOf(trace.copy(content = longContent), other))
        compose.setContent { OtakuMasterTheme {
            if (open.value) AnimeTimelineContent(snapshot, false, null, {}, { open.value = false })
        } }
        val expandTag = "anime_timeline_trace_expand_t"
        compose.onNodeWithTag(switchTag).performClick()
        compose.onNodeWithTag(listTag).performScrollToKey("trace_t")
        assertInlineAction("anime_timeline_trace_text_t", "⌄", 2)
        compose.onNodeWithTag(expandTag, useUnmergedTree = true).assertIsDisplayed().performClick()
        compose.onNodeWithTag("anime_timeline_trace_text_t").assertTextEquals(longContent)
        compose.onNodeWithTag(expandTag, useUnmergedTree = true).assertDoesNotExist()
        // 各条记录独立，展开一条不会展开另一条。
        compose.onNodeWithTag(listTag).performScrollToKey("trace_other")
        compose.onNodeWithTag("anime_timeline_trace_expand_other", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(switchTag).performClick().assertIsOff()
        compose.onNodeWithTag(switchTag).performClick().assertIsOn()
        compose.onNodeWithTag(listTag).performScrollToKey("trace_t")
        compose.onNodeWithTag("anime_timeline_trace_text_t").assertTextEquals(longContent)
        compose.onNodeWithTag(expandTag, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("anime_timeline_close").performClick()
        compose.runOnIdle { open.value = true }
        compose.onNodeWithTag(switchTag).assertIsOff().performClick()
        compose.onNodeWithTag(listTag).performScrollToKey("trace_t")
        compose.onNodeWithTag(expandTag, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun largeHistoryScrollsWhileSwitchAndCloseRemainFixed() {
        val statuses = List(100) { status.copy(id = "s$it", changedAt = it.toLong()) }
        val snapshot = buildAnimeTimeline(anime, statuses, listOf(trace))
        compose.setContent { OtakuMasterTheme { AnimeTimelineContent(snapshot, false, null, {}, {}) } }
        compose.onNodeWithTag(listTag).performScrollToKey("status_s0")
        compose.onNodeWithTag("anime_timeline_status_s0").assertIsDisplayed()
        compose.onNodeWithTag(switchTag).assertIsDisplayed()
        compose.onNodeWithTag("anime_timeline_close").assertIsDisplayed()
    }
}
