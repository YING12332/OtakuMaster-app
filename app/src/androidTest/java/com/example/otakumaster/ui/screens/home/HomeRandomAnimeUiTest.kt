package com.example.otakumaster.ui.screens.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.ui.screens.home.components.HomeRandomAnimeDialog
import com.example.otakumaster.ui.screens.home.model.HomeRandomAnime
import com.example.otakumaster.ui.screens.home.model.HomeRandomUi
import com.example.otakumaster.ui.screens.home.model.HomeRandomOperation
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeRandomAnimeUiTest {
    @get:Rule val compose = createComposeRule()
    private fun item(id: String, title: String, tags: List<String> = emptyList()) =
        HomeRandomAnime(id, title, "plan", 0, tags)
    private fun ready(item: HomeRandomAnime) = HomeRandomUi(item, item.id, 1, 1)

    @Test fun cardAndDialogBoundsRemainFixed() {
        val state = mutableStateOf(ready(item("a", "AIR")))
        compose.setContent { OtakuMasterTheme { HomeRandomAnimeDialog(state.value, {}, {}, {}) } }
        fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val dialog = bounds("home_random_dialog")
        val card = bounds("home_item_anime_a")
        val next = bounds("home_random_next")
        compose.runOnIdle { state.value = ready(item("b", "非常长的番剧名称".repeat(12), List(15) { "标签$it" })) }
        assertEquals(dialog, bounds("home_random_dialog"))
        assertEquals(card, bounds("home_item_anime_b"))
        assertEquals(next, bounds("home_random_next"))
        compose.onNodeWithTag("home_card_status", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("home_card_tags", useUnmergedTree = true).assertExists()
    }
    @Test fun cardClickOpensDetailAndExhaustedButtonIsDisabled() {
        var opened = 0
        var next = 0
        val state = mutableStateOf(ready(item("a", "AIR")))
        compose.setContent { OtakuMasterTheme { HomeRandomAnimeDialog(state.value, {}, { next++ }, { opened++ }) } }
        compose.onNodeWithTag("home_item_anime_a").performClick()
        compose.onNodeWithTag("home_random_next").performClick()
        compose.runOnIdle { assertEquals(1, opened); assertEquals(1, next); state.value = state.value.copy(remaining = 0) }
        compose.onNodeWithTag("home_random_next").assertIsNotEnabled()
        compose.onNodeWithTag("home_item_anime_a").assertHasClickAction()
    }
    @Test fun placeholdersAndRetryKeepDialogBounds() {
        val state = mutableStateOf(HomeRandomUi(busy = true))
        var retry = 0
        compose.setContent { OtakuMasterTheme { HomeRandomAnimeDialog(state.value, {}, { retry++ }, {}) } }
        fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val dialog = bounds("home_random_dialog")
        val next = bounds("home_random_next")
        compose.onNodeWithTag("home_random_next").assertIsNotEnabled()
        compose.runOnIdle { state.value = HomeRandomUi(failed = HomeRandomOperation.Load) }
        compose.onNodeWithTag("home_random_next").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, retry); state.value = HomeRandomUi() }
        compose.onNodeWithTag("home_random_next").assertIsNotEnabled()
        assertEquals(dialog, bounds("home_random_dialog"))
        assertEquals(next, bounds("home_random_next"))
    }
}
