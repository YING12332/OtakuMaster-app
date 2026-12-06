package com.example.otakumaster.ui.screens.detail

import android.view.View
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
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

    /**
     * 通过指定节点找到它所属的真实 Compose Dialog，运行该 Dialog 的返回分发器。
     * 编辑器与放弃确认使用不同 Window，必须明确指定目标，不能用 Activity 的分发器。
     * 不向系统注入物理按键，不依赖窗口焦点或 INJECT_EVENTS 权限。
     */
    private fun pressDialogBack(tag: String) {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        val root = checkNotNull(node.root as? ViewRootForTest) {
            "未找到 Compose 根视图：$tag"
        }

        // Window 和返回分发器均在 UI 线程访问。
        compose.runOnIdle {
            var view: View? = root.view
            while (view != null && view !is DialogWindowProvider) {
                view = view.parent as? View
            }

            val provider = checkNotNull(view as? DialogWindowProvider) {
                "节点不属于 Dialog：$tag"
            }
            val owner = checkNotNull(provider.window.callback as? OnBackPressedDispatcherOwner) {
                "Dialog 未提供返回分发器：$tag"
            }

            // 触发真实 Dialog 的 BackPressed 回调，而非直接调用业务 onDismiss。
            owner.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
    }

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
        compose.onNodeWithText("放弃未保存的修改？").assertExists()
        compose.runOnIdle { assertEquals("全屏修改后的内容", session.traceDraft!!.text) }
        compose.onNodeWithTag("detail_trace_keep_editing").performClick()
        compose.onNodeWithTag("detail_trace_input").assertTextContains("全屏修改后的内容")
        compose.onNodeWithTag("detail_trace_cancel").performClick()
        compose.onNodeWithTag("detail_trace_discard_confirm").performClick()
        compose.runOnIdle { assertNull(session.traceDraft) }
    }

    @Test fun backFromDirtyEditorAsksBeforeClosingAndBackFromConfirmationKeepsDraft() {
        val draft = mutableStateOf<AnimeTraceDraft?>(AnimeTraceDraft(trace, "未保存的编辑"))
        compose.setContent { OtakuMasterTheme {
            draft.value?.let {
                AnimeTraceEditor(it, busy = false, canAct = true, refreshFailed = false,
                    onText = { value -> draft.value = draft.value?.copy(text = value) },
                    onToggleFullscreen = {},
                    onDismiss = { draft.value = null }, onCancel = { draft.value = null }, onSave = {})
            }
        } }

        // 明确向编辑器、确认弹窗各自的返回分发器发送返回事件。
        pressDialogBack("detail_trace_editor")
        compose.onNodeWithTag("detail_trace_discard_confirm").assertExists()
        pressDialogBack("detail_trace_discard_confirm")
        compose.onNodeWithTag("detail_trace_discard_confirm").assertDoesNotExist()
        compose.runOnIdle { assertEquals("未保存的编辑", draft.value!!.text) }

        pressDialogBack("detail_trace_editor")
        compose.onNodeWithTag("detail_trace_discard_confirm").performClick()
        compose.runOnIdle { assertNull(draft.value) }
    }

    @Test fun backFromDirtyFullscreenOnlyShrinksThenNormalBackAsksToDiscard() {
        val draft = mutableStateOf<AnimeTraceDraft?>(AnimeTraceDraft(text = "全屏草稿", fullscreen = true))
        compose.setContent { OtakuMasterTheme {
            draft.value?.let {
                AnimeTraceEditor(it, busy = false, canAct = true, refreshFailed = false,
                    onText = {},
                    onToggleFullscreen = { draft.value = draft.value?.copy(fullscreen = !it.fullscreen) },
                    onDismiss = {
                        if (draft.value?.fullscreen == true) draft.value = draft.value?.copy(fullscreen = false)
                        else draft.value = null
                    },
                    onCancel = { draft.value = null }, onSave = {})
            }
        } }
        pressDialogBack("detail_trace_editor")
        compose.onNodeWithContentDescription("全屏编辑").assertExists()
        compose.onNodeWithTag("detail_trace_discard_confirm").assertDoesNotExist()
        compose.runOnIdle { assertEquals("全屏草稿", draft.value!!.text) }

        pressDialogBack("detail_trace_editor")
        compose.onNodeWithTag("detail_trace_discard_confirm").assertExists()
        compose.onNodeWithTag("detail_trace_keep_editing").performClick()
        compose.runOnIdle { assertFalse(draft.value!!.fullscreen); assertEquals("全屏草稿", draft.value!!.text) }
    }

    @Test fun unchangedOrWhitespaceOnlyNewDraftClosesWithoutConfirmation() {
        val draft = mutableStateOf<AnimeTraceDraft?>(AnimeTraceDraft(trace, "  ${trace.content}  "))
        compose.setContent { OtakuMasterTheme {
            draft.value?.let {
                AnimeTraceEditor(it, busy = false, canAct = true, refreshFailed = false,
                    onText = {}, onToggleFullscreen = {},
                    onDismiss = { draft.value = null }, onCancel = { draft.value = null }, onSave = {})
            }
        } }
        val cancel = compose.onNodeWithTag("detail_trace_cancel")
        cancel.performClick()
        compose.onNodeWithTag("detail_trace_discard_confirm").assertDoesNotExist()
        compose.runOnIdle { assertNull(draft.value); draft.value = AnimeTraceDraft(text = "  \n ") }
        cancel.performClick()
        compose.onNodeWithTag("detail_trace_discard_confirm").assertDoesNotExist()
        compose.runOnIdle { assertNull(draft.value) }
    }

    @Test fun clearingExistingTextIsStillDirtyEvenThoughItCannotBeSaved() {
        val draft = mutableStateOf<AnimeTraceDraft?>(AnimeTraceDraft(trace, ""))
        compose.setContent { OtakuMasterTheme {
            draft.value?.let {
                AnimeTraceEditor(it, busy = false, canAct = true, refreshFailed = false,
                    onText = {}, onToggleFullscreen = {},
                    onDismiss = { draft.value = null }, onCancel = { draft.value = null }, onSave = {})
            }
        } }
        compose.onNodeWithTag("detail_trace_save").assertIsNotEnabled()
        compose.onNodeWithTag("detail_trace_cancel").performClick()
        compose.onNodeWithTag("detail_trace_discard_confirm").assertExists()
        compose.onNodeWithTag("detail_trace_keep_editing").performClick()
        compose.runOnIdle { assertNotNull(draft.value); assertEquals("", draft.value!!.text) }
    }

    @Test fun dirtyNewTraceWithoutSeriesMemberStillNeedsConfirmation() {
        val draft = mutableStateOf<AnimeTraceDraft?>(AnimeTraceDraft(text = "还未选择所属番剧", fullscreen = true))
        compose.setContent { OtakuMasterTheme {
            draft.value?.let {
                AnimeTraceEditor(it, busy = false, canAct = true, refreshFailed = false,
                    onText = {}, onToggleFullscreen = {},
                    onDismiss = { draft.value = draft.value?.copy(fullscreen = false) },
                    onCancel = { draft.value = null }, onSave = {},
                    saveAllowed = false, extraContent = { androidx.compose.material3.Text("请选择番剧") })
            }
        } }
        compose.onNodeWithTag("detail_trace_save").assertIsNotEnabled()
        // 全屏下显式取消表示结束编辑，需要确认而非仅收起。
        compose.onNodeWithTag("detail_trace_cancel").performClick()
        compose.onNodeWithTag("detail_trace_keep_editing").performClick()
        compose.runOnIdle { assertTrue(draft.value!!.fullscreen); assertEquals("还未选择所属番剧", draft.value!!.text) }
        compose.onNodeWithTag("detail_trace_cancel").performClick()
        compose.onNodeWithTag("detail_trace_discard_confirm").performClick()
        compose.runOnIdle { assertNull(draft.value) }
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
