package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme

/** 共享头部背景：由内容决定高度，不添加页面 Insets，也不拦截触摸。 */
@Composable
fun HomeSpaceDecoration(
    modifier: Modifier = Modifier,
    showDecoration: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = isOtakuInDarkTheme()
    val sky = if (dark) listOf(Color(0xFF182948), Color(0xFF494975), Color(0xFFB36687))
        else listOf(Color(0xFFADE6F6), Color(0xFFFFD9DC), Color(0xFFFFE7CB))
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.verticalGradient(sky))) {
        if (showDecoration) {
            Canvas(Modifier.matchParentSize().clearAndSetSemantics {}) {
                val w = size.width
                val h = size.height
                val veil = if (dark) Color(0xFF182941) else Color(0xFFDCF8FA)
                drawRect(Brush.horizontalGradient(listOf(veil, veil.copy(alpha = 0f)), endX = w * .66f))
                val horizon = Path().apply {
                    moveTo(0f, h * .54f)
                    cubicTo(w * .28f, h * .2f, w * .46f, h * .76f, w * .73f, h * .44f)
                    quadraticTo(w * .89f, h * .23f, w, h * .39f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(horizon, if (dark) Color(0xFF313B62) else Color(0xFFB0D4EC))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, veil),
                    startY = h * .42f, endY = h))
            }
        }
        content()
    }
}

/** 让远景透过玻璃，雪线、星芒和花瓣留在前景。左边留给标题与头像。 */
@Composable
internal fun HomeSkyDetails(modifier: Modifier) {
    val dark = isOtakuInDarkTheme()
    Canvas(modifier.clip(RoundedCornerShape(24.dp)).clearAndSetSemantics {}) {
        val w = size.width
        val h = size.height
        val unit = minOf(h, w * .42f)
        if (unit <= 0f || w < 220.dp.toPx()) return@Canvas
        val peak = Offset(w * .691f, h * .27f)
        val sun = Offset(peak.x + unit * .13f, peak.y - unit * .065f)
        val light = if (dark) Color(0xFFFFF6DB) else Color(0xFFFFFAEE)
        drawCircle(light.copy(alpha = .18f), unit * .205f, sun)
        drawCircle(light.copy(alpha = .28f), unit * .16f, sun)
        drawCircle(if (dark) light else Color(0xFFFFAF82), unit * .119f, sun)

        fun point(x: Float, y: Float) = peak + Offset(x * unit, y * unit)
        fun polygon(points: List<Offset>) = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            close()
        }
        val ridge = polygon(listOf(point(-.64f, .30f), point(-.20f, .13f), point(-.065f, .006f),
            point(.045f, 0f), point(.19f, .124f), point(.61f, .30f)))
        val slope = if (dark) Color(0xFF767BB3) else Color(0xFF849FD2)
        drawPath(ridge, Brush.verticalGradient(listOf(slope, slope.copy(alpha = .06f)),
            startY = peak.y, endY = peak.y + unit * .32f))
        drawPath(polygon(listOf(point(-.155f, .087f), point(-.065f, .006f), point(.045f, 0f),
            point(.158f, .097f), point(.061f, .067f), point(.064f, .122f),
            point(-.012f, .06f), point(-.088f, .11f), point(-.067f, .058f))), light)
        repeat(6) { i ->
            val x = w * (.56f + (i * 19 % 35) / 100f)
            val y = h * (.33f + .033f * i)
            drawRoundRect(light.copy(alpha = .53f), Offset(x, y),
                Size(unit * (.09f + .028f * i), 1.3.dp.toPx()), CornerRadius(2.dp.toPx()))
        }
        val petal = if (dark) Color(0xFFF097BF) else Color(0xFFF78FAE)
        for ((x, y, scale) in listOf(Triple(.88f, .025f, .087f), Triple(.82f, .07f, .051f),
            Triple(.57f, .13f, .038f), Triple(.97f, .47f, .065f))) {
            val center = Offset(w * x, h * y)
            val r = unit * scale
            repeat(5) { i ->
                rotate(i * 72f + x * 180f, center) {
                    drawOval(petal.copy(alpha = .85f), center - Offset(r * .38f, r),
                        Size(r * .76f, r * 1.04f))
                }
            }
            drawCircle(light, r * .22f, center)
        }
        for (i in 0..8) {
            val center = Offset(w * (.52f + (i * 17 % 44) / 100f), h * (.045f + (i * 13 % 31) / 100f))
            val r = unit * (if (i % 3 == 0) .033f else .016f)
            drawPath(polygon(listOf(center - Offset(0f, r), center + Offset(r * .2f, -r * .2f),
                center + Offset(r, 0f), center + Offset(r * .2f, r * .2f), center + Offset(0f, r),
                center + Offset(-r * .2f, r * .2f), center - Offset(r, 0f), center - Offset(r * .2f, r * .2f))), light)
        }
    }
}
