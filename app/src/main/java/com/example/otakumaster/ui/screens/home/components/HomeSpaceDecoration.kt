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
    val colors = if (dark) listOf(Color(0xFF233746), Color(0xFF282C3D), Color(0xFF3A2B3D))
    else listOf(Color(0xFFDDF1FC), Color(0xFFF2FAF9), Color(0xFFFCE7EF))
    Box(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(colors))
    ) {
        if (showDecoration) {
            Canvas(Modifier.matchParentSize().clearAndSetSemantics {}) {
                val unit = minOf(size.width, size.height)
                if (unit <= 0f) return@Canvas
                val pink = Color(0xFFF5A9C4).copy(alpha = if (dark) 0.19f else 0.43f)
                val glow = if (dark) Color(0xFF39C5BB).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.52f)
                drawCircle(glow, unit * 0.64f, Offset(size.width * .97f, -unit * .10f))
                drawCircle(glow, unit * .35f, Offset(size.width * .08f, size.height * .95f))
                // 固定位置的花瓣，不使用随机数或无限动画。
                listOf(Triple(.93f, .16f, 30f), Triple(.85f, .32f, -35f), Triple(.97f, .72f, 60f), Triple(.76f, .86f, -20f)).forEach { (x, y, angle) ->
                    val center = Offset(size.width * x, size.height * y)
                    val r = unit * .045f
                    rotate(angle, center) {
                        val petal = Path().apply {
                            moveTo(center.x, center.y - r)
                            quadraticBezierTo(center.x + r, center.y - r, center.x + r * .55f, center.y + r * .45f)
                            quadraticBezierTo(center.x, center.y + r * 1.3f, center.x - r * .55f, center.y + r * .45f)
                            quadraticBezierTo(center.x - r, center.y - r, center.x, center.y - r)
                            close()
                        }
                        drawPath(petal, pink)
                    }
                }
                val star = if (dark) Color(0xFFF6BB83).copy(alpha = .45f) else Color(0xFFE6AD62).copy(alpha = .65f)
                listOf(Offset(size.width * .78f, size.height * .18f), Offset(size.width * .91f, size.height * .52f)).forEach { point ->
                    val r = unit * .045f
                    val path = Path().apply {
                        moveTo(point.x, point.y-r); lineTo(point.x+r*.25f, point.y-r*.25f)
                        lineTo(point.x+r, point.y); lineTo(point.x+r*.25f, point.y+r*.25f)
                        lineTo(point.x, point.y+r); lineTo(point.x-r*.25f, point.y+r*.25f)
                        lineTo(point.x-r, point.y); lineTo(point.x-r*.25f, point.y-r*.25f); close()
                    }
                    drawPath(path, star)
                }
            }
        }
        content()
    }
}
