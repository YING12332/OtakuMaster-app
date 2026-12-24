package com.example.otakumaster.ui.glass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.ui.screens.settings.CustomGlassDialog
import com.example.otakumaster.ui.screens.settings.glassTuningSaver

/** 只使用本地绘制的图形，拖动时不改变玻璃的位置。 */
class GlassPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val systemDark = isSystemInDarkTheme()
            var dark by rememberSaveable { mutableStateOf(systemDark) }
            var quality by rememberSaveable { mutableStateOf(GlassQuality.Standard) }
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                enableEdgeToEdge(bars, bars)
            }
            var tuning by rememberSaveable(stateSaver = glassTuningSaver) { mutableStateOf(GlassTuning.Full) }
            var editing by rememberSaveable { mutableStateOf(false) }
            OtakuMasterTheme(darkTheme = dark, glassQuality = quality, glassTuning = tuning) {
                GlassPreview(dark, quality, { dark = !dark }) {
                    if (it == GlassQuality.Custom) editing = true else quality = it
                }
                if (editing) CustomGlassDialog(tuning, onDismiss = { editing = false }) {
                    tuning = it
                    quality = it.quality
                    editing = false
                }
            }
        }
    }
}

@Composable
private fun GlassPreview(
    dark: Boolean,
    quality: GlassQuality,
    toggleDark: () -> Unit,
    select: (GlassQuality) -> Unit
) {
    var shift by rememberSaveable { mutableFloatStateOf(0f) }
    val ink = if (dark) Color.White else Color(0xFF102E3D)
    OtakuGlassHost(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
            detectHorizontalDragGestures { _, delta ->
                shift = (shift + delta / size.width).coerceIn(-.85f, .85f)
            }
        },
        background = { RibbonBackdrop(dark) { shift } }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth >= 680.dp
            val gap = if (wide) 12.dp else 20.dp
            CompositionLocalProvider(LocalContentColor provides ink) {
                Column(
                    Modifier.align(Alignment.TopCenter).widthIn(max = if (wide) 840.dp else 500.dp)
                        .fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = if (wide) 8.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("OTAKUMASTER", fontSize = 12.sp, letterSpacing = 2.sp,
                                fontWeight = FontWeight.Bold)
                            Text("液态玻璃", fontSize = 32.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)
                        }
                        OtakuGlassSurface(shape = CircleShape, style = GlassStyle.Clear) {
                            IconButton(onClick = toggleDark) {
                                Icon(if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    if (dark) "切换浅色" else "切换深色")
                            }
                        }
                    }
                    Text("左右拖动背景，观察玻璃边缘的折射", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = if (wide) 3 else 1,
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalArrangement = Arrangement.spacedBy(gap)) {
                        GlassStyle.entries.forEach { style ->
                            val (title, usage, icon) = when (style) {
                                GlassStyle.Clear -> Triple("清透", "滑块与按钮", Icons.Outlined.WaterDrop)
                                GlassStyle.Regular -> Triple("标准", "导航与搜索", Icons.Outlined.Layers)
                                GlassStyle.Frosted -> Triple("磨砂", "弹窗与面板", Icons.Outlined.BlurOn)
                            }
                            OtakuGlassSurface(Modifier.weight(1f), style, exportSurface = true) {
                                Row(Modifier.padding(if (wide) 16.dp else 20.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    OtakuGlassSurface(Modifier.size(48.dp), GlassStyle.Clear, CircleShape) {
                                        Icon(icon, null, Modifier.align(Alignment.Center))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text(usage, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("渲染质量", style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.fillMaxWidth().clip(CircleShape).background(
                            MaterialTheme.colorScheme.surface.copy(alpha = .86f)
                        ).padding(4.dp).selectableGroup()) {
                            GlassQuality.entries.forEach { level ->
                                val selected = level == quality
                                val text = when (level) {
                                    GlassQuality.Off -> "关闭"
                                    GlassQuality.Standard -> "标准"
                                    GlassQuality.Full -> "完整"
                                    GlassQuality.Custom -> "自定义"
                                }
                                Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                                    .background(if (selected) ink else Color.Transparent)
                                    .selectable(selected, role = Role.RadioButton) { select(level) },
                                    contentAlignment = Alignment.Center) {
                                    Text(text, color = if (selected) MaterialTheme.colorScheme.surface else ink,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RibbonBackdrop(dark: Boolean, shift: () -> Float) {
    val colors = if (dark) listOf(Color(0xFF10182C), Color(0xFF193846), Color(0xFF241934))
        else listOf(Color(0xFFE2FAF7), Color(0xFFEAF1FF), Color(0xFFFFE4EC))
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(colors))
        val w = size.width
        val h = size.height
        val d = size.minDimension
        translate(left = w * shift()) {
            drawCircle(if (dark) Color(0xFFB2638E) else Color(0xFFFFB2BD),
                d * .29f, Offset(w * .87f, h * .33f))
            val ribbon = Path().apply {
                moveTo(-w, h * .42f)
                cubicTo(w * .2f, h * .95f, w * .7f, h * .06f, 2f * w, h * .64f)
                lineTo(2f * w, h * .82f)
                cubicTo(w * .85f, h * .3f, w * .17f, h * 1.14f, -w, h * .52f)
                close()
            }
            val gradient = Brush.linearGradient(
                listOf(Color(0xFF29BDB3), Color(0xFF78CEE6), Color(0xFF9579E6)),
                Offset(0f, h * .65f), Offset(w, h * .35f)
            )
            drawPath(ribbon, gradient, alpha = if (dark) .64f else .90f)
            drawPath(ribbon, Color.White.copy(alpha = .65f), style = Stroke(1.dp.toPx()))
            drawCircle(if (dark) Color(0xFF357C93) else Color(0xFF8FE4D8), d * .17f,
                Offset(w * .18f, h * .66f))
            repeat(4) { i ->
                drawCircle(Color.White.copy(alpha = .75f), d * (.28f + i * .035f),
                    Offset(w * .74f, h * .57f), style = Stroke(1.dp.toPx()))
            }
        }
    }
}
