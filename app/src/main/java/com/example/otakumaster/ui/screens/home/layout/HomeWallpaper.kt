package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.ui.glass.glassAt
import com.example.otakumaster.ui.glass.LocalGlassSource
import com.example.otakumaster.ui.glass.PanelBackdrop
import com.example.otakumaster.ui.glass.PageContent
import com.kyant.backdrop.Backdrop

/** 图片加载与权限交给上层。遮罩跟随当前主题，背景独立于列表滚动和键盘。 */
data class HomeWallpaper(
    val painter: Painter,
    val alignment: Alignment = Alignment.Center,
    val contentScale: ContentScale = ContentScale.Crop,
    val scrimAlpha: Float = .36f,
    val blurPercent: Int = 0
)

internal val LocalHomeWallpaperSource = compositionLocalOf<Backdrop?> { null }
internal val LocalHasHomeWallpaper = compositionLocalOf { false }

/** 壁纸或默认渐变属于首页，随页面一起转场。导航栏直接采样已合成的页面。 */
@Composable
internal fun HomeWallpaperHost(
    wallpaper: HomeWallpaper?,
    blurCache: WallpaperBlurCache?,
    content: @Composable () -> Unit
) {
    val controls = glassAt(GlassLocation.Controls).quality
    val quality = if (wallpaper == null) controls else listOf(controls,
        glassAt(GlassLocation.Header).quality, glassAt(GlassLocation.Cards).quality)
        .firstOrNull { it != GlassQuality.Off } ?: GlassQuality.Off
    val image: (@Composable (Modifier) -> Unit)? = if (wallpaper == null) null else { layer ->
        val base = MaterialTheme.colorScheme.background
        val status = WindowInsets.statusBars
        val edges = layer.drawWithCache {
            val top = status.getTop(this).toFloat()
            val tint = base.copy(alpha = .38f * (1f - wallpaper.scrimAlpha.coerceIn(0f, 1f)))
            val brush = if (top > 0) Brush.verticalGradient(
                listOf(tint, tint.copy(alpha = 0f)), endY = top * 1.5f
            ) else null
            onDrawWithContent {
                drawContent()
                if (brush != null) drawRect(brush)
            }
        }
        if (blurCache == null) {
            HomeWallpaperLayer(wallpaper, base, edges)
        } else {
            var size by remember { mutableStateOf(IntSize.Zero) }
            var cached by remember(blurCache, size) { mutableStateOf(blurCache.peek(size)) }
            LaunchedEffect(blurCache, size) {
                if (size != IntSize.Zero && cached == null) {
                    delay(100) // 等待分屏拖动或旋转时的尺寸稳定。
                    cached = blurCache.render(size)
                }
            }
            val painter = remember(cached) { cached?.let { BitmapPainter(it.asImageBitmap()) } }
            val layerImage = if (painter == null) wallpaper else wallpaper.copy(painter = painter, blurPercent = 0)
            HomeWallpaperLayer(layerImage, base, edges.onSizeChanged { size = it })
        }
    }
    PanelBackdrop(Modifier.fillMaxSize(), quality = quality, background = image) {
        CompositionLocalProvider(
            LocalHomeWallpaperSource provides LocalGlassSource.current,
            LocalHasHomeWallpaper provides (wallpaper != null),
            LocalGlassSource provides null
        ) { PageContent(content) }
    }
}

@Composable
internal fun HomeWallpaperLayer(
    wallpaper: HomeWallpaper,
    base: Color,
    modifier: Modifier
) {
    Box(modifier.background(base)) {
        val blur = wallpaper.blurPercent.coerceIn(0, 100)
        // 只模糊底图，预览和首页按短边的相同比例取半径，边缘夹取避免留白。
        val effect = if (blur == 0) Modifier else Modifier.graphicsLayer {
            val radius = size.minDimension * blur * .001f
            renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Clamp) else null
        }
        Image(
            painter = wallpaper.painter,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().then(effect),
            alignment = wallpaper.alignment,
            contentScale = wallpaper.contentScale
        )
        Box(Modifier.matchParentSize().background(base.copy(alpha = wallpaper.scrimAlpha.coerceIn(0f, 1f))))
    }
}
