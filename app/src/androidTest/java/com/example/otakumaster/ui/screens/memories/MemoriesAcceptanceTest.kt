package com.example.otakumaster.ui.screens.memories

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.dao.MemoryRecord
import com.example.otakumaster.ui.glass.GlassQuality
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class TraceLayoutTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun landscapeShortTextCentersAndLongTextScrolls() {
        ui.runOnUiThread { ui.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        ui.waitUntil(timeoutMillis = 8000) {
            ui.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
        ui.waitForIdle()
        val short = "短痕迹"
        val title = "布局检查"
        val body = mutableStateOf(short)
        val quality = mutableStateOf(GlassQuality.Standard)
        val dark = mutableStateOf(false)
        ui.setContent {
            OtakuMasterTheme(darkTheme = dark.value, glassQuality = quality.value) {
                TraceDialog(MemoryRecord("layout", title, 1000L, "trace", "entry", body.value), {}, {})
            }
        }
        for (mode in listOf(GlassQuality.Standard, GlassQuality.Off, GlassQuality.Full)) {
            ui.runOnIdle { quality.value = mode; dark.value = mode == GlassQuality.Full }
            val info = ui.onNodeWithText(title).fetchSemanticsNode().boundsInWindow
            val text = ui.onNodeWithText(short).fetchSemanticsNode().boundsInWindow
            assertTrue("two columns", text.left >= info.right - 1)
            assertTrue("center delta ${abs(info.center.y - text.center.y)}", abs(info.center.y - text.center.y) <= 2f)
        }
        ui.runOnIdle { body.value = "长文滚动检查\n".repeat(150) }
        val scroll = ui.onNode(hasScrollAction() and (hasText("长文滚动检查", substring = true) or hasAnyDescendant(hasText("长文滚动检查", substring = true))), useUnmergedTree = true)
        scroll.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, 250f) }
        ui.waitForIdle()
        assertTrue(scroll.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value() > 0)
    }
}

