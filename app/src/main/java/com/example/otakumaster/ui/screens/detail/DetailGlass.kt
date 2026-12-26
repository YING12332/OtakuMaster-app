package com.example.otakumaster.ui.screens.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.components.cover.OtakuCoverType
import com.example.otakumaster.ui.components.cover.OtakuCoverColors
import com.example.otakumaster.ui.components.cover.resolveOtakuCoverColors
import com.example.otakumaster.ui.components.cover.resolveOtakuCoverPalette
import com.example.otakumaster.ui.glass.GlassQuality
import com.example.otakumaster.ui.glass.GlassStyle
import com.example.otakumaster.ui.glass.LocalGlassQuality
import com.example.otakumaster.ui.glass.LocalGlassSource
import com.example.otakumaster.ui.glass.OtakuGlassHost
import com.example.otakumaster.ui.glass.glassFinish
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme
import com.example.otakumaster.ui.theme.OtakuDialogShape
import com.example.otakumaster.ui.theme.otakuDialogPalette
import com.kyant.backdrop.drawPlainBackdrop

private val LocalDetailColors = compositionLocalOf<OtakuCoverColors?> { null }

/** 两栏共用独立于列表的固定底图。配色沿用封面的稳定 ID，不读取或修改用户数据。 */
@Composable
internal fun DetailScene(id: String, series: Boolean, content: @Composable () -> Unit) {
    val dark = isOtakuInDarkTheme()
    val colors = remember(id, series, dark) {
        val type = if (series) OtakuCoverType.Series else OtakuCoverType.Anime
        resolveOtakuCoverColors(resolveOtakuCoverPalette("", id, type), dark)
    }
    val base = MaterialTheme.colorScheme.background
    val enabled = LocalGlassQuality.current != GlassQuality.Off
    OtakuGlassHost(Modifier.fillMaxSize(), background = {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(base)
            if (!enabled || size.isEmpty()) return@Canvas
            val w = size.width
            val h = minOf(size.height, 510.dp.toPx())
            val strength = if (dark) .62f else .54f
            // 两处色光之间留出标题阅读区，下方平滑回到主题底色。
            drawRect(Brush.radialGradient(
                listOf(colors.start.copy(alpha = strength), colors.start.copy(alpha = 0f)),
                center = Offset(w * .06f, h * .23f), radius = h * .86f))
            drawRect(Brush.radialGradient(
                listOf(colors.end.copy(alpha = strength), colors.end.copy(alpha = 0f)),
                center = Offset(w * .87f, h * .08f), radius = h * .81f))
            repeat(3) { index ->
                val dy = index * h * .065f
                val ribbon = Path().apply {
                    moveTo(0f, h * .16f + dy)
                    cubicTo(w * .38f, h * .72f + dy, w * .68f, -h * .15f + dy, w, h * .32f + dy)
                }
                drawPath(ribbon, Color.White.copy(alpha = (if (dark) .07f else .32f) / (index + 1)),
                    style = Stroke(if (index == 0) 2.dp.toPx() else 1.dp.toPx()))
            }
        }
    }) {
        CompositionLocalProvider(LocalDetailColors provides colors) {
            com.example.otakumaster.ui.glass.PageContent(content)
        }
    }
}

internal val detailGlass: Boolean
    @Composable get() = LocalGlassSource.current != null && LocalGlassQuality.current != GlassQuality.Off

@Composable
internal fun Modifier.detailBar(): Modifier {
    if (!detailGlass) return this
    return padding(horizontal = 12.dp, vertical = 6.dp)
        .glassFinish(LocalGlassSource.current, GlassStyle.Regular, RoundedCornerShape(24.dp))
}

@Composable
internal fun DetailOverview(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val colors = MaterialTheme.colorScheme
    val finish = if (detailGlass) Modifier
        .glassFinish(LocalGlassSource.current, GlassStyle.Clear, shape)
        .background(Brush.horizontalGradient(listOf(
            colors.surface.copy(alpha = .18f), colors.surface.copy(alpha = .61f)
        )), shape)
        .padding(14.dp)
    else Modifier
    Box(Modifier.fillMaxWidth().then(finish)) { content() }
}

/** 吸顶工具条的留白也绘制固定底图，防止滚动时下方文字从按钮边缘穿过。 */
@Composable
internal fun Modifier.detailStickyBackground(): Modifier {
    val source = LocalGlassSource.current ?: return background(MaterialTheme.colorScheme.background)
    return drawPlainBackdrop(backdrop = source, shape = { RectangleShape }, effects = {})
}

/** Dialog 有独立的窗口坐标，只继承封面颜色，在窗口内创建采样层。 */
@Composable
internal fun TimelineGlass(content: @Composable BoxWithConstraintsScope.() -> Unit) {
    val colors = LocalDetailColors.current
    if (colors == null || LocalGlassQuality.current == GlassQuality.Off) {
        BoxWithConstraints(Modifier.fillMaxSize(), content = content)
        return
    }
    if (!isOtakuInDarkTheme()) {
        com.example.otakumaster.ui.glass.FrostedPanel(Modifier.fillMaxSize(), OtakuDialogShape,
            accent = colors.start, secondary = colors.end) {
            BoxWithConstraints(Modifier.fillMaxSize(), content = content)
        }
        return
    }
    val base = otakuDialogPalette().container
    OtakuGlassHost(Modifier.fillMaxSize(), background = {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(base)
            drawRect(Brush.linearGradient(0f to colors.start.copy(alpha = .60f),
                .38f to colors.end.copy(alpha = .44f), .76f to base,
                end = Offset(size.width, size.height * .56f)))
        }
    }) {
        BoxWithConstraints(Modifier.fillMaxSize().glassFinish(LocalGlassSource.current, GlassStyle.Regular, OtakuDialogShape)
            .background(base.copy(alpha = .48f), OtakuDialogShape), content = content)
    }
}

/** 正文与长列表使用浅色高光边缘，避免为每条痕迹启动单独的折射和模糊。 */
@Composable
internal fun detailReadingColor(): Color {
    val surface = MaterialTheme.colorScheme.surface
    return if (detailGlass) surface.copy(alpha = .82f) else surface
}
