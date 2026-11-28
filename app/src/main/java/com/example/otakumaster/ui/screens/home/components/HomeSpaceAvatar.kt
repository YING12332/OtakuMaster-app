package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 本地装饰头像，不代表真实用户资料。自定义内容由调用方提供。 */
@Composable
fun HomeSpaceAvatar(
    modifier: Modifier = Modifier,
    avatarSize: Dp = 60.dp,
    avatarContent: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.size(avatarSize).clip(CircleShape)
            .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.secondaryContainer)))
            .border(2.dp, scheme.surface, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        if (avatarContent != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { avatarContent() }
        } else {
            // 简化动漫猫耳角色：矢量绘制，不依赖图片、字体或网络。
            Canvas(Modifier.fillMaxSize()) {
                val u = minOf(size.width, size.height)
                val origin = Offset((size.width-u)/2f, (size.height-u)/2f)
                fun pt(x: Float, y: Float) = origin + Offset(u*x, u*y)
                val hair = Color(0xFFE992B6)
                val skin = Color(0xFFFFE9DF)
                val ink = Color(0xFF60475F)
                drawCircle(hair, u*.34f, pt(.5f,.51f))
                for (left in listOf(true,false)) {
                    val x = if (left) .25f else .75f
                    val ear = Path().apply {
                        moveTo(pt(x-.13f,.37f).x,pt(x-.13f,.37f).y)
                        lineTo(pt(x,.12f).x,pt(x,.12f).y)
                        lineTo(pt(x+.13f,.37f).x,pt(x+.13f,.37f).y)
                        close()
                    }
                    drawPath(ear,hair)
                }
                drawOval(skin, pt(.23f,.34f), Size(u*.54f,u*.46f))
                val fringe = Path().apply {
                    moveTo(pt(.20f,.43f).x,pt(.20f,.43f).y)
                    quadraticBezierTo(pt(.50f,.12f).x,pt(.50f,.12f).y,pt(.80f,.43f).x,pt(.80f,.43f).y)
                    lineTo(pt(.64f,.50f).x,pt(.64f,.50f).y)
                    lineTo(pt(.53f,.35f).x,pt(.53f,.35f).y)
                    lineTo(pt(.40f,.49f).x,pt(.40f,.49f).y)
                    close()
                }
                drawPath(fringe,hair)
                listOf(.38f,.62f).forEach { x ->
                    drawOval(ink,pt(x-.035f,.51f),Size(u*.07f,u*.10f))
                    drawCircle(Color.White,u*.015f,pt(x-.01f,.53f))
                    drawOval(Color(0xFFF4A6B5),pt(x-.055f,.64f),Size(u*.11f,u*.045f))
                }
                drawCircle(ink,u*.022f,pt(.5f,.68f))
                drawOval(Color(0xFF39C5BB),pt(.29f,.79f),Size(u*.42f,u*.29f))
            }
        }
    }
}
