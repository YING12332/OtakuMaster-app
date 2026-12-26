package com.example.otakumaster.ui.glass

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class OtakuGlassTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // 直接读取窗口已提交的硬件帧。避免冷启动时 captureToImage 强制重绘静态图层超时。
    private fun pixels(tag: String): PixelMap {
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.runOnUiThread { compose.activity.hasWindowFocus() }
        }
        val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
        val rect = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(),
            bounds.right.roundToInt(), bounds.bottom.roundToInt())
        val bitmap = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
        val result = CompletableFuture<Int>()
        compose.runOnIdle {
            val window = compose.activity.window
            window.decorView.postOnAnimation {
                window.decorView.postOnAnimation {
                    PixelCopy.request(window, rect, bitmap, { result.complete(it) }, Handler(Looper.getMainLooper()))
                }
            }
        }
        assertEquals(PixelCopy.SUCCESS, result.get(5, TimeUnit.SECONDS))
        return bitmap.asImageBitmap().toPixelMap()
    }

    private fun center(tag: String): Color {
        val pixels = pixels(tag)
        return pixels[pixels.width / 2, pixels.height / 2]
    }

    @Test fun samplingFollowsBackgroundAndCanBeTurnedOffAndBackOn() {
        val color = mutableStateOf(Color.Red)
        val quality = mutableStateOf(GlassQuality.Standard)
        val dark = mutableStateOf(false)
        var clicks = 0
        compose.setContent {
            OtakuMasterTheme(darkTheme = dark.value, glassQuality = quality.value) {
                OtakuGlassHost(Modifier.size(180.dp), background = {
                    Box(Modifier.fillMaxSize().background(color.value))
                }) {
                    OtakuGlassSurface(
                        Modifier.align(Alignment.Center).size(104.dp).testTag("glass")
                            // 测量材质本身，避免点击波纹覆盖被采样的中心像素。
                            .clickable(interactionSource = null, indication = null) { clicks++ },
                        style = GlassStyle.Clear, shape = CircleShape
                    ) {}
                }
            }
        }
        val node = compose.onNodeWithTag("glass")
        val initialBounds = node.getUnclippedBoundsInRoot()
        val red = center("glass")
        assertTrue("Red source: $red", red.red > red.blue + .4f)
        compose.runOnIdle { color.value = Color.Blue }
        val blue = center("glass")
        assertTrue("Blue source: $blue", blue.blue > blue.red + .4f)
        node.performClick()
        compose.runOnIdle { quality.value = GlassQuality.Off }
        val off = center("glass")
        assertEquals("Opaque light surface", Color.White, off)
        compose.runOnIdle { color.value = Color.Red }
        assertEquals(off, center("glass"))
        assertEquals(initialBounds, node.getUnclippedBoundsInRoot())
        node.performClick()
        compose.runOnIdle { dark.value = true }
        assertTrue(center("glass").red < .2f)
        compose.runOnIdle { quality.value = GlassQuality.Full }
        val restored = center("glass")
        assertTrue("Restored: $restored", restored.red > restored.blue + .3f)
        assertEquals(initialBounds, node.getUnclippedBoundsInRoot())
        compose.runOnIdle { assertEquals(2, clicks) }
    }

    @Test fun nestedSurfacesSampleExportedLayerWithoutRecursion() {
        val style = mutableStateOf(GlassStyle.Regular)
        compose.setContent {
            OtakuMasterTheme(darkTheme = false) {
                OtakuGlassHost(Modifier.size(180.dp), quality = GlassQuality.Full, background = {
                    Box(Modifier.fillMaxSize().background(Color.Blue))
                }) {
                    OtakuGlassSurface(Modifier.fillMaxSize(), style.value, exportSurface = true) {
                        OtakuGlassSurface(Modifier.align(Alignment.Center).size(64.dp).testTag("child"),
                            GlassStyle.Clear, CircleShape) {}
                    }
                }
            }
        }
        val regular = center("child")
        assertTrue(regular.blue > regular.red + .2f)
        compose.runOnIdle { style.value = GlassStyle.Frosted }
        val frosted = center("child")
        assertTrue("Parent tint: $regular -> $frosted", frosted.red > regular.red + .08f)
    }

    @Test fun blurMixesAdjacentColorsOnlyNearTheBoundary() {
        compose.setContent {
            OtakuMasterTheme(darkTheme = false) {
                OtakuGlassHost(Modifier.size(180.dp), background = {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color.Red))
                        Box(Modifier.weight(1f).fillMaxHeight().background(Color.Blue))
                    }
                }) {
                    OtakuGlassSurface(Modifier.fillMaxSize().testTag("split")) {}
                }
            }
        }
        val pixels = pixels("split")
        val left = pixels[pixels.width / 4, pixels.height / 2]
        val middle = pixels[pixels.width / 2, pixels.height / 2]
        val right = pixels[pixels.width * 3 / 4, pixels.height / 2]
        assertTrue("Left: $left", left.red > left.blue + .4f)
        assertTrue("Right: $right", right.blue > right.red + .4f)
        assertTrue("Blur: $middle", middle.red > right.red + .12f && middle.blue > left.blue + .12f)
    }

    @Test fun previewAndMissingSourceUseOpaqueFallback() {
        compose.setContent {
            OtakuMasterTheme(darkTheme = false) {
                Column(Modifier.background(Color.Red)) {
                    OtakuGlassSurface(Modifier.size(48.dp).testTag("standalone")) {}
                    CompositionLocalProvider(LocalInspectionMode provides true) {
                        OtakuGlassHost(Modifier.size(72.dp), background = {
                            Box(Modifier.fillMaxSize().background(Color.Blue))
                        }) {
                            OtakuGlassSurface(Modifier.fillMaxSize().testTag("preview")) {}
                        }
                    }
                }
            }
        }
        assertEquals(Color.White, center("standalone"))
        assertEquals(Color.White, center("preview"))
    }
}
