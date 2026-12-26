package com.example.otakumaster.ui.screens.add

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import com.example.otakumaster.core.GlassQuality
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class AnimeTagDialogUiTest {
    @get:Rule val compose = createComposeRule()
    private fun waitFor(tag: String) = compose.waitUntil(8000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun waitText(text: String) = compose.waitUntil(8000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
    @Test fun searchesBeyondThirtyAndUsesRealIcuWithoutRereadingDatabase() {
        val calls = AtomicInteger()
        var confirmed: List<String>? = null
        val visible = mutableStateOf(true)
        compose.setContent { OtakuMasterTheme {
            if (visible.value) AddAnimeTagDialog(emptyList(), { visible.value = false }, loadRows = {
                calls.incrementAndGet(); List(2) { (1..40).map { "tag%02d".format(it) } } + listOf(listOf("奇幻"))
            }) { confirmed = it; visible.value = false }
        } }
        waitFor("add_preset_tag01")
        compose.onNodeWithTag("add_preset_奇幻").assertDoesNotExist()
        compose.onNodeWithTag("add_preset_tag31").assertDoesNotExist()
        val input = compose.onNodeWithTag("add_tag_search")
        input.performTextInput("qh")
        waitFor("add_preset_奇幻")
        compose.onNodeWithTag("add_preset_奇幻").performScrollTo().performClick().assertIsSelected()
        input.performTextReplacement(" 奇幻 ")
        compose.onNodeWithTag("add_tag_create").assertIsNotEnabled()
        compose.onNodeWithText("确定").performClick()
        compose.runOnIdle { assertEquals(listOf("奇幻"), confirmed); assertEquals(1, calls.get()) }
    }
    @Test fun customTagAndCancelRemainTemporaryAndDialogSizeIsStable() {
        var confirmed: List<String>? = null
        val visible = mutableStateOf(true)
        compose.setContent { OtakuMasterTheme {
            if (visible.value) AddAnimeTagDialog(listOf("旧标签"), { visible.value = false }, loadRows = { emptyList() }) {
                confirmed = it; visible.value = false
            }
        } }
        waitFor("add_preset_青春")
        val input = compose.onNodeWithTag("add_tag_search")
        input.performTextInput(" 公路片 ")
        waitText("没有匹配的标签")
        // 在相同键盘/窗口约束下比较；键盘本身允许导致弹窗重新适配。
        val before = compose.onNodeWithTag("add_tag_dialog", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.size
        compose.onNodeWithTag("add_tag_create").performClick()
        waitText("公路片 ×")
        input.performTextReplacement("公路片")
        waitFor("add_preset_公路片")
        compose.onNodeWithTag("add_preset_公路片").performScrollTo().assertIsSelected().performClick()
        compose.onNodeWithTag("add_preset_公路片").assertIsNotSelected()
        assertEquals(before, compose.onNodeWithTag("add_tag_dialog", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.size)
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { assertNull(confirmed) }
    }
    @Test fun failureDisablesCreateAndRetryPreservesSelectedTags() {
        val calls = AtomicInteger()
        compose.setContent { OtakuMasterTheme {
            AddAnimeTagDialog(listOf("保留"), {}, loadRows = {
                if (calls.incrementAndGet() == 1) error("read failed") else listOf(listOf("奇幻"))
            }, onConfirm = {})
        } }
        waitText("读取失败 · 重试")
        compose.onNodeWithTag("add_tag_search").performTextInput("奇幻")
        compose.onNodeWithTag("add_tag_create").assertIsNotEnabled()
        compose.onNodeWithText("保留 ×").assertExists()
        compose.onNodeWithText("读取失败 · 重试").performScrollTo().performClick()
        waitFor("add_preset_奇幻")
        compose.onNodeWithTag("add_tag_create").assertIsEnabled()
        compose.onNodeWithText("保留 ×").assertExists()
        compose.runOnIdle { assertEquals(2, calls.get()) }
    }
    @Test fun dialogUsesNeutralFallbackAndGlassFollowsBothThemesEvenWithInheritedElevation() {
        val dark = mutableStateOf(false)
        val quality = mutableStateOf(GlassQuality.Off)
        compose.setContent { OtakuMasterTheme(darkTheme = dark.value, glassQuality = quality.value) {
            CompositionLocalProvider(LocalAbsoluteTonalElevation provides 12.dp) {
                AddFormDialog("测试", "neutral_dialog", {}, {}) {
                    Box(Modifier.fillMaxSize().testTag("neutral_sample"))
                }
            }
        } }
        fun sample(): Int {
            val pixels = compose.onNodeWithTag("neutral_sample", useUnmergedTree = true).captureToImage().toPixelMap()
            return pixels[pixels.width / 2, pixels.height / 2].toArgb()
        }
        assertEquals(Color.White.toArgb(), sample())
        compose.runOnIdle { dark.value = true }
        assertEquals(Color(0xFF242424).toArgb(), sample())
        compose.runOnIdle { quality.value = GlassQuality.Standard }
        val darkGlass = sample()
        compose.runOnIdle { dark.value = false }
        val lightGlass = sample()
        assertTrue(android.graphics.Color.luminance(darkGlass) < .2f)
        assertTrue(android.graphics.Color.luminance(lightGlass) > .7f)
    }
}
