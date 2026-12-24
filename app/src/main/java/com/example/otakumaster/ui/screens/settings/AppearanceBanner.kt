package com.example.otakumaster.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaper
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaperLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.glass.OtakuGlassHost
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme

/** 日夜两套山景，前景组件可以直接采样。颜色只用于插画。 */
@Composable
internal fun AppearanceBanner(
    modifier: Modifier = Modifier,
    wallpaper: HomeWallpaper? = null,
    overlay: @Composable BoxScope.() -> Unit
) {
    val dark = isOtakuInDarkTheme()
    OtakuGlassHost(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)),
        background = {
            if (wallpaper != null) {
                HomeWallpaperLayer(wallpaper, MaterialTheme.colorScheme.background, null, Modifier.fillMaxSize())
            } else Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val sky = if (dark) listOf(0xFF132842, 0xFF555087, 0xFFE890A5)
                    else listOf(0xFF86DBEA, 0xFFFFE1DC, 0xFFFFB4AD)
                drawRect(Brush.verticalGradient(sky.map { Color(it) }))
                val sun = Offset(w * .75f, h * .36f)
                val radius = minOf(h * .22f, w * .12f)
                drawCircle(Color.White.copy(alpha = .14f), radius * 1.42f, sun)
                drawCircle(if (dark) Color(0xFFFFF1DC) else Color(0xFFFFFAE4), radius, sun)
                for (i in 1..23) {
                    val point = Offset(w * ((i * 37 % 101) / 101f), h * ((i * 13 % 47) / 100f))
                    drawCircle(Color.White.copy(alpha = if (dark) .85f else .65f),
                        (if (i % 4 == 0) 1.5.dp else .8.dp).toPx(), point)
                }
                fun ridge(color: Color, start: Float, lift: Float, end: Float) {
                    val path = Path().apply {
                        moveTo(0f, start * h)
                        cubicTo(.28f * w, lift * h, .6f * w, (1.35f - lift) * h, w, end * h)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(path, color)
                }
                ridge(if (dark) Color(0xFF7162A2) else Color(0xFFF8ABBA), .58f, .08f, .77f)
                ridge(if (dark) Color(0xFF276580) else Color(0xFF6CCDCB), .84f, .98f, .43f)
                ridge(if (dark) Color(0xFF153D53) else Color(0xFF289FA5), .69f, .36f, .74f)
            }
        },
        overlay = overlay
    )
}
