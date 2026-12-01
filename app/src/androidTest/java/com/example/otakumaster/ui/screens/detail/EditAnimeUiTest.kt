package com.example.otakumaster.ui.screens.detail

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.ui.screens.add.*
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditAnimeUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun editShowsOnlyEditableFieldsAndSaveRequiresChanges() {
        val initial = AddAnimeDraft("id", title = "AIR", previewTitle = "AIR", description = "原简介", expanded = true)
        val state = mutableStateOf(AddAnimeUi(initial, check = TitleCheck.Available))
        compose.setContent { OtakuMasterTheme {
            AddAnimeForm(state.value, update = { transform -> state.value = state.value.copy(draft = transform(state.value.draft)) },
                onTitle = { title -> state.value = state.value.copy(draft = state.value.draft.copy(title = title)) },
                onPreview = { state.value = state.value.copy(draft = state.value.draft.copy(previewTitle = state.value.draft.title)) },
                onRetry = {}, onDuplicate = {}, onSeries = {}, onTags = {}, onDate = {}, onSave = {}, editMode = true,
                hasChanges = state.value.draft.title != initial.title || state.value.draft.description != initial.description)
        } }
        compose.onNodeWithText("观看状态").assertDoesNotExist(); compose.onNodeWithText("添加时间").assertDoesNotExist()
        compose.onNodeWithText("详细信息").assertDoesNotExist(); compose.onNodeWithText("保存修改").assertIsNotEnabled()
        compose.onNodeWithTag("add_anime_title").performClick().performTextReplacement("New AIR")
        compose.onNodeWithText("保存修改").assertIsEnabled()
        compose.onNodeWithTag("add_anime_title").performTextReplacement("AIR")
        compose.onNodeWithText("保存修改").assertIsNotEnabled()
    }
    @Test fun discardIsLeftOfContinueAndContinueDoesNotDiscard() {
        var discarded = false; var continued = false
        compose.setContent { OtakuMasterTheme { EditDiscardDialog(onContinue = { continued = true }, onDiscard = { discarded = true }) } }
        val left = compose.onNodeWithTag("edit_discard").fetchSemanticsNode().boundsInRoot
        val right = compose.onNodeWithTag("edit_continue").fetchSemanticsNode().boundsInRoot
        assertTrue(left.left < right.left)
        compose.onNodeWithTag("edit_continue").performClick()
        compose.runOnIdle { assertTrue(continued); assertFalse(discarded) }
    }
    @Test fun deletionRequiresConfirmAndBusyDisablesBothActions() {
        var deleted = 0; var cancelled = 0
        val busy = mutableStateOf(false)
        compose.setContent { OtakuMasterTheme { AnimeDeleteConfirmation(busy.value, true,
            onCancel = { cancelled++ }, onConfirm = { deleted++; busy.value = true }) } }
        compose.onNodeWithTag("edit_delete_cancel").performClick()
        compose.runOnIdle { assertEquals(1, cancelled); assertEquals(0, deleted) }
        compose.onNodeWithTag("edit_delete_confirm").performClick()
        compose.onNodeWithTag("edit_delete_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("edit_delete_cancel").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, deleted) }
    }

}
