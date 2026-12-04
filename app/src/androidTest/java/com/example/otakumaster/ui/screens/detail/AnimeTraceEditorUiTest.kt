package com.example.otakumaster.ui.screens.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnimeTraceEditorUiTest {
    @get:Rule val compose = createComposeRule()
    private val trace = AnimeTextEntryEntity(id = "trace", animeId = "a", content = "原始痕迹", timeAt = 1L)

    @Test fun unchangedBlankAndRevertedTextCannotSave() {
        val draft = mutableStateOf(AnimeTraceDraft(trace, trace.content))
        var saves = 0
        compose.setContent { OtakuMasterTheme {
            AnimeTraceEditor(draft.value, busy = false, canAct = true, refreshFailed = false,
                onText = { draft.value = draft.value.copy(text = it) }, onToggleFullscreen = {},
                onDismiss = {}, onCancel = {}, onSave = { saves++ })
        } }
        val save = compose.onNodeWithTag("detail_trace_save")
        val input = compose.onNodeWithTag("detail_trace_input")
        save.assertIsNotEnabled()
        input.performTextReplacement("  原始痕迹  ")
        save.assertIsNotEnabled()
        input.performTextReplacement("   ")
        save.assertIsNotEnabled()
        input.performTextReplacement("修改后的痕迹")
        save.assertIsEnabled()
        input.performTextReplacement(trace.content)
        save.assertIsNotEnabled()
        input.performTextReplacement("最终内容")
        save.performClick()
        compose.runOnIdle { assertEquals(1, saves) }
    }

    @Test fun addingRequiresTextAndBusyDisablesActions() {
        val draft = mutableStateOf(AnimeTraceDraft())
        val busy = mutableStateOf(false)
        compose.setContent { OtakuMasterTheme {
            AnimeTraceEditor(draft.value, busy.value, canAct = true, refreshFailed = false,
                onText = { draft.value = draft.value.copy(text = it) }, onToggleFullscreen = {},
                onDismiss = {}, onCancel = {}, onSave = { busy.value = true })
        } }
        val save = compose.onNodeWithTag("detail_trace_save")
        save.assertIsNotEnabled()
        compose.runOnIdle { draft.value = draft.value.copy(text = "\n  ") }
        save.assertIsNotEnabled()
        compose.runOnIdle { draft.value = draft.value.copy(text = "新的痕迹") }
        save.assertIsEnabled().performClick()
        save.assertIsNotEnabled()
        compose.onNodeWithTag("detail_trace_cancel").assertIsNotEnabled()
        compose.onNodeWithTag("detail_trace_fullscreen").assertIsNotEnabled()
    }

    @Test fun fullscreenUsesSameSessionDraftAndDismissReturnsToNormal() {
        val session = AnimeDetailSession()
        val snapshot = AnimeDetailSnapshot(AnimeEntity(id = "a", title = "测试番剧", currentStatus = "watching", createdAt = 1L), null, listOf(trace))
        compose.setContent { OtakuMasterTheme {
            AnimeTraceDialogs(session, onSave = {}, onDelete = {})
        } }
        compose.runOnIdle { session.refresh { snapshot } }
        compose.runOnIdle { session.openTrace(trace); session.updateTrace("尚未保存的内容") }
        compose.onNodeWithTag("detail_trace_fullscreen").performClick()
        compose.onNodeWithContentDescription("退出全屏").assertExists()
        compose.runOnIdle {
            assertTrue(session.traceDraft!!.fullscreen)
            assertEquals("尚未保存的内容", session.traceDraft!!.text)
        }
        compose.onNodeWithTag("detail_trace_input").performTextReplacement("全屏修改后的内容")
        compose.onNodeWithTag("detail_trace_fullscreen").performClick()
        compose.onNodeWithContentDescription("全屏编辑").assertExists()
        compose.runOnIdle {
            assertFalse(session.traceDraft!!.fullscreen)
            assertEquals("全屏修改后的内容", session.traceDraft!!.text)
        }
        compose.onNodeWithTag("detail_trace_fullscreen").performClick()
        compose.runOnIdle { session.dismissTraceEditor() }
        compose.onNodeWithContentDescription("全屏编辑").assertExists()
        compose.onNodeWithTag("detail_trace_cancel").performClick()
        compose.runOnIdle { assertNull(session.traceDraft) }
    }

    @Test fun longTextDoesNotResizeNormalEditor() {
        val draft = mutableStateOf(AnimeTraceDraft())
        compose.setContent { OtakuMasterTheme {
            AnimeTraceEditor(draft.value, busy = false, canAct = true, refreshFailed = false,
                onText = { draft.value = draft.value.copy(text = it) }, onToggleFullscreen = {},
                onDismiss = {}, onCancel = {}, onSave = {})
        } }
        val editor = compose.onNodeWithTag("detail_trace_editor", useUnmergedTree = true)
        val field = compose.onNodeWithTag("detail_trace_input", useUnmergedTree = true)
        val before = editor.fetchSemanticsNode().boundsInRoot
        val beforeField = field.fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { draft.value = draft.value.copy(text = (1..60).joinToString("\n") { "第${it}行长文本" }) }
        val after = editor.fetchSemanticsNode().boundsInRoot
        val afterField = field.fetchSemanticsNode().boundsInRoot
        assertEquals(before.width, after.width, 1f)
        assertEquals(before.height, after.height, 1f)
        assertEquals(beforeField.height, afterField.height, 1f)
        compose.onNodeWithTag("detail_trace_save").assertIsEnabled()
    }

    @Test fun traceMenuAnchorFollowsTwoDifferentTouchPositions() {
        compose.setContent { OtakuMasterTheme {
            Box(Modifier.fillMaxWidth().padding(12.dp)) {
                AnimeTraceCard(trace, "测试番剧", true, onEdit = {}, onDelete = {})
            }
        } }
        val card = compose.onNodeWithTag("detail_trace_card_trace")
        val anchor = compose.onNodeWithTag("detail_trace_anchor_trace", useUnmergedTree = true)
        card.performTouchInput { longClick(Offset(width * .20f, height * .30f)) }
        compose.onNodeWithText("编辑").assertExists()
        val first = anchor.fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("编辑").performClick()
        card.performTouchInput { longClick(Offset(width * .75f, height * .65f)) }
        compose.onNodeWithText("删除").assertExists()
        val second = anchor.fetchSemanticsNode().boundsInRoot
        assertTrue(second.left > first.left)
        assertTrue(second.top > first.top)
        compose.onNodeWithText("删除").performClick()
    }

    @Test fun traceDeleteUsesSharedConfirmationAndDisablesDuringDelete() {
        val busy = mutableStateOf(false)
        var cancelled = 0
        var confirmed = 0
        compose.setContent { OtakuMasterTheme {
            DetailDeleteConfirmation("痕迹", "detail_trace_delete", busy.value, true,
                onCancel = { cancelled++ }, onConfirm = { confirmed++; busy.value = true })
        } }
        compose.onNodeWithText("确认删除痕迹？").assertExists()
        val cancel = compose.onNodeWithTag("detail_trace_delete_cancel")
        val confirm = compose.onNodeWithTag("detail_trace_delete_confirm")
        cancel.performClick()
        compose.runOnIdle { assertEquals(1, cancelled); assertEquals(0, confirmed) }
        confirm.performClick()
        cancel.assertIsNotEnabled()
        confirm.assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, confirmed) }
    }
}
