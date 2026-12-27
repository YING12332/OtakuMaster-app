package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.otakumaster.OtakuMasterApp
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 显式内容优先，其次为当前账号的私有头像，游客与缺图时绘制本地猫咪。 */
@Composable
fun HomeSpaceAvatar(
    modifier: Modifier = Modifier,
    avatarSize: Dp = 60.dp,
    avatarContent: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val accounts = (LocalContext.current.applicationContext as? OtakuMasterApp)?.accounts
    val avatar = accounts?.avatar?.collectAsStateWithLifecycle()?.value
    val image = remember(avatar) {
        avatar?.bytes?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    Box(
        modifier = modifier.size(avatarSize).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF72DBD0), Color(0xFF7E89CF))))
            .border(2.dp, scheme.surface, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        if (avatarContent != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { avatarContent() }
        } else if (image != null) {
            Image(image, null, Modifier.fillMaxSize())
        } else {
            // 以 100 × 100 为画板，让小尺寸头像保持清晰的表情和轮廓。
            Canvas(Modifier.fillMaxSize()) {
                val ink = Color(0xFF403555)
                val coral = Color(0xFFFF849E)
                val fur = Color(0xFFFFF7EE)
                val stroke = Stroke(3.5f, cap = StrokeCap.Round)
                scale(size.minDimension / 100f, pivot = Offset.Zero) {
                    drawCircle(Color(0xFFFFE7A7), 23f, Offset(84f, 14f))
                    drawCircle(Color.White.copy(alpha = .44f), 4f, Offset(10f, 31f))
                    val head = Path().apply {
                        moveTo(13f, 43f)
                        cubicTo(10f, -1f, 16f, 4f, 38f, 24f)
                        quadraticTo(49f, 21f, 62f, 24f)
                        cubicTo(85f, 2f, 88f, 3f, 87f, 43f)
                        cubicTo(110f, 82f, 76f, 89f, 50f, 89f)
                        cubicTo(24f, 89f, -10f, 82f, 13f, 43f)
                        close()
                    }
                    drawPath(head, fur)
                    drawPath(head, ink, style = stroke)
                    for (x in listOf(0f, 100f)) {
                        val side = if (x == 0f) 1f else -1f
                        val ear = Path().apply {
                            moveTo(x + 20f * side, 36f)
                            lineTo(x + 19f * side, 18f)
                            lineTo(x + 31f * side, 28f)
                            close()
                        }
                        drawPath(ear, coral)
                        drawOval(Color(0xFFFFB8BD), Offset(x + 21f * side - 8f, 62f), Size(16f, 8f))
                    }
                    drawOval(ink, Offset(25f, 44f), Size(14f, 19f))
                    drawCircle(Color(0xFF49CCBE), 4f, Offset(32f, 57f))
                    drawCircle(Color.White, 3f, Offset(30f, 49f))
                    drawPath(Path().apply {
                        moveTo(62f, 55f)
                        quadraticTo(69f, 44f, 76f, 54f)
                    }, ink, style = Stroke(5f, cap = StrokeCap.Round))
                    drawPath(Path().apply {
                        moveTo(42f, 64f)
                        quadraticTo(46f, 71f, 50f, 64f)
                        quadraticTo(54f, 71f, 58f, 64f)
                    }, ink, style = stroke)
                    drawCircle(coral, 2.8f, Offset(50f, 60f))
                    drawOval(ink, Offset(17f, 81f), Size(66f, 31f))
                    drawOval(Color(0xFF38CBB8), Offset(21f, 84f), Size(58f, 29f))
                    drawCircle(Color(0xFFFFD067), 7f, Offset(50f, 92f))
                    val flower = Offset(79f, 32f)
                    repeat(5) { i ->
                        rotate(72f * i, flower) {
                            drawOval(coral, Offset(74f, 19f), Size(10f, 15f))
                        }
                    }
                    drawCircle(Color(0xFFFFE59A), 5f, flower)
                }
            }
        }
    }
}
