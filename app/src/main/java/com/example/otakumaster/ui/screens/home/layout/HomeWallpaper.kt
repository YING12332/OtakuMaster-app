package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop

/** 图片加载与权限交给上层。遮罩跟随当前主题，背景独立于列表滚动和键盘。 */
data class HomeWallpaper(
    val painter: Painter,
    val alignment: Alignment = Alignment.Center,
    val contentScale: ContentScale = ContentScale.Crop,
    val scrimAlpha: Float = .36f
)

internal val LocalHomeWallpaperSource = compositionLocalOf<Backdrop?> { null }
internal val LocalHasHomeWallpaper = compositionLocalOf { false }

@Composable
internal fun HomeWallpaperLayer(
    wallpaper: HomeWallpaper,
    base: Color,
    source: LayerBackdrop?,
    modifier: Modifier
) {
    val recording = if (source != null) Modifier.layerBackdrop(source) else Modifier
    Box(modifier.then(recording).background(base)) {
        Image(
            painter = wallpaper.painter,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            alignment = wallpaper.alignment,
            contentScale = wallpaper.contentScale
        )
        Box(Modifier.matchParentSize().background(base.copy(alpha = wallpaper.scrimAlpha.coerceIn(0f, 1f))))
    }
}
