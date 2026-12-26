package com.example.otakumaster.ui.screens.memories

import com.example.otakumaster.data.db.dao.MemoryRecord
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.components.cover.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.unit.sp
import com.example.otakumaster.ui.screens.home.components.homeStatusCapsulePalette
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import kotlin.math.*
import java.util.Locale

@Composable
internal fun Archive(data: MemoryData) {
    var weekly by rememberSaveable { mutableStateOf(false) }
    var mask by rememberSaveable { mutableIntStateOf(7) }
    val scheme = MaterialTheme.colorScheme
    val colors = listOf(AnimeStatusTab.PLAN, AnimeStatusTab.WATCHING, AnimeStatusTab.COMPLETED)
        .map { homeStatusCapsulePalette(it).background }
    val labels = listOf("想看", "在看", "看完")
    val tap = rememberTapFeedback()
    var large by rememberSaveable { mutableStateOf(false) }
    var zoom by rememberSaveable(weekly) { mutableFloatStateOf(1f) }
    var offset by rememberSaveable(weekly) { mutableFloatStateOf(0f) }
    val legend: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { index, label ->
                val bit = 1 shl index
                val shown = mask and bit != 0
                Row(Modifier.clip(RoundedCornerShape(20.dp)).semantics { selected = shown }.clickable {
                    if (mask != bit) { tap(); mask = mask xor bit }
                }.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(10.dp).background(if (shown) colors[index] else scheme.outlineVariant,
                        androidx.compose.foundation.shape.CircleShape))
                    Text(label, style = MaterialTheme.typography.labelMedium,
                        color = if (shown) scheme.onSurface else scheme.outline)
                }
            }
        }
    }
    val plot: @Composable (Boolean) -> Unit = { expanded ->
        HistoryPlot(if (weekly) data.weeks else data.months, colors, labels, mask, expanded,
            zoom, offset) { factor, scroll -> zoom = factor; offset = scroll }
    }
    if (large) Dialog({ large = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(10.dp)) {
            val short = maxHeight < 440.dp
            FrostedPanel {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (weekly) "每周变化" else "每月变化", Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton({ zoom = 1f; offset = 0f }) { Text("复位") }
                        IconButton({ large = false }) { Icon(Icons.Outlined.FullscreenExit, "收起图表") }
                    }
                    plot(!short)
                    legend()
                }
            }
        }
    }
    val number = SpanStyle(color = scheme.primary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    Column(Modifier.fillMaxWidth().softPanel(26).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(buildAnnotatedString {
            append("你在 ")
            withStyle(number) { append(data.tracedWorks.toString()) }
            append(" 部作品中留下了 ")
            withStyle(number) { append(data.traces.size.toString()) }
            append(" 条痕迹，共写下了 ")
            withStyle(number) { append(String.format(Locale.US, "%,d", data.characters)) }
            append(" 个字。")
        }, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 29.sp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("状态变化", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            IconButton({ large = true }) { Icon(Icons.Outlined.Fullscreen, "放大图表") }
            Box(Modifier.width(126.dp)) {
                GlassSegments(listOf(true, false), weekly, { if (it) "周" else "月" }, { "chart_$it" }, ripple = false, compact = true) { weekly = it }
            }
        }
        plot(false)
        legend()
    }
}

@Composable
private fun HistoryPlot(series: HistorySeries, colors: List<Color>, labels: List<String>, mask: Int,
    expanded: Boolean, zoom: Float, offset: Float, onViewport: (Float, Float) -> Unit) {
    val text = rememberTextMeasurer()
    val scheme = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant, fontSize = 10.sp)
    val motion = LocalAnimations.current
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played) 1f else 0f) }
    var previous by remember { mutableStateOf(series.period) }
    LaunchedEffect(series.period, motion) {
        val switched = previous != series.period
        previous = series.period
        if (motion && (switched || !played)) {
            played = true
            progress.snapTo(0f)
            progress.animateTo(1f, tween(if (switched) 300 else 700))
        } else progress.snapTo(1f)
    }
    var selected by rememberSaveable(series.period) { mutableIntStateOf(-1) }
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gutter = 34.dp * scale
        val usable = (maxWidth - gutter - 22.dp * scale).coerceAtLeast(20.dp)
        val base = (usable / (52.dp * scale)).toInt().coerceAtLeast(1).toFloat()
        val width = with(LocalDensity.current) { usable.toPx() }
        val left = with(LocalDensity.current) { gutter.toPx() }
        val slots = base / zoom.coerceAtMost(base)
        val step = width / slots
        val history = maxOf(series.size - 1f, base)
        val scroll = offset.coerceIn(0f, history - slots)
        val first = series.size - 1 - slots - scroll
        val currentZoom by rememberUpdatedState(zoom)
        val currentOffset by rememberUpdatedState(scroll)
        val range = floor(first).toInt() .. ceil(first + slots).toInt()
        val active = (0..2).filter { mask and (1 shl it) != 0 }
        val peak = range.maxOf { i -> series.counts(i).let { row -> active.maxOf { row[it] } } }
        val top = (ceil(peak / 3f).coerceAtLeast(1f) * 3f)
        // 放大纵轴时立即容纳新峰值，避免拖动时曲线被截断。
        val animatedMaximum by animateFloatAsState(top, if (motion) tween(220) else snap(), label = "纵轴")
        val maximum = maxOf(top, animatedMaximum)
        val focus = if (selected in range) selected else floor(first + slots).toInt()
        val values = series.counts(focus)
        val hint = series.period.caption(series.date(focus)) + "  " +
            labels.indices.joinToString("  ") { labels[it] + values[it] }
        Column {
            Text(hint, style = MaterialTheme.typography.labelSmall,
                color = if (selected < 0) scheme.onSurfaceVariant else scheme.primary)
            Canvas(Modifier.fillMaxWidth().height((if (expanded) 300.dp else 168.dp) * scale)
                .semantics { contentDescription = hint }
                .pointerInput(series.period, width, base, history, motion) {
                    coroutineScope {
                    val gestureScope = this
                    var glide: Job? = null
                    // 缩放时保持双指中心对应的历史位置，纵向单指手势仍交给外层列表。
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        glide?.cancel()
                        val velocity = VelocityTracker()
                        velocity.addPosition(down.uptimeMillis, down.position)
                        var pinching = false
                        var dragging = false
                        var factor = currentZoom.coerceAtMost(base)
                        var position = currentOffset
                        val slop = viewConfiguration.touchSlop
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.changes.any { it.isConsumed }) break
                            val pressed = event.changes.count { it.pressed }
                            if (pressed > 1) pinching = true
                            val pointer = event.changes.first()
                            if (!pinching) velocity.addPosition(pointer.uptimeMillis, pointer.position)
                            if (pressed == 0) {
                                if (dragging && motion && !pinching) {
                                    val speed = velocity.calculateVelocity().x / width
                                    val visible = base / factor
                                    val limit = history - visible
                                    if (abs(speed) > .18f && limit > 0f) {
                                        glide = gestureScope.launch {
                                            val scrollPosition = Animatable(position)
                                            scrollPosition.updateBounds(0f, limit)
                                            scrollPosition.animateDecay(speed.coerceIn(-4f, 4f) * visible,
                                                exponentialDecay(frictionMultiplier = 1.75f)) {
                                                onViewport(factor, value)
                                            }
                                        }
                                    }
                                }
                                if (!dragging) {
                                    val index = series.size - 1 - position - (1f - (down.position.x - left) / width) * base / factor
                                    selected = if (selected == index.roundToInt()) -1 else index.roundToInt()
                                    event.changes.forEach { it.consume() }
                                }
                                break
                            }
                            val distance = event.changes.first().position - down.position
                            if (!dragging && pressed == 1) {
                                if (abs(distance.y) > slop && abs(distance.y) > abs(distance.x)) break
                                if (abs(distance.x) < slop) continue
                            }
                            dragging = true
                            selected = -1
                            val oldSlots = base / factor
                            val center = event.calculateCentroid(useCurrent = false)
                            if (center.isSpecified) {
                                factor = (factor * event.calculateZoom()).coerceIn(1f, minOf(4f, base))
                                val newSlots = base / factor
                                val anchor = ((center.x - left) / width).coerceIn(0f, 1f)
                                position = (position + (1f - anchor) * (oldSlots - newSlots) +
                                    event.calculatePan().x / width * newSlots).coerceIn(0f, history - newSlots)
                                onViewport(factor, position)
                            }
                            event.changes.forEach { it.consume() }
                        }
                    }
                    }
                }) {
                val y0 = 16.dp.toPx()
                val bottom = size.height - 36.dp.toPx() * scale
                fun x(i: Int) = left + (i - first) * step
                fun y(value: Float) = bottom - (bottom - y0) * value / maximum
                for (line in 0..3) {
                    val value = maximum * line / 3
                    val y = y(value)
                    drawLine(scheme.outlineVariant.copy(alpha = .55f), Offset(left, y), Offset(left + slots * step, y))
                    val label = text.measure(value.roundToInt().toString(), style)
                    drawText(label, topLeft = Offset(0f, y - label.size.height / 2))
                }
                for (i in range) {
                    if (i < first || i > first + slots) continue
                    val date = series.date(i)
                    val month = series.period == Period.Month
                    val year = i == ceil(first).toInt() || series.date(i - 1).year != date.year
                    val caption = (if (month) "${date.monthValue}月" else "${date.monthValue}/${date.dayOfMonth}") +
                        if (year) "\n${date.year}" else ""
                    val label = text.measure(caption, style.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center))
                    drawText(label, topLeft = Offset(x(i) - label.size.width / 2, bottom + 4.dp.toPx()))
                }
                val canvas = drawContext.canvas
                canvas.save()
                canvas.clipRect(left - 4.dp.toPx(), 0f, left + slots * step + 4.dp.toPx(), bottom + 5.dp.toPx())
                if (selected in range) drawLine(scheme.primary, Offset(x(selected), y0), Offset(x(selected), bottom))
                for (k in active) {
                    val color = colors[k]
                    val curve = Path()
                    val dots = range.map { i -> Offset(x(i), y(series.counts(i)[k] * progress.value)) }
                    curve.moveTo(dots.first().x, dots.first().y)
                    for (index in 1 until dots.size) {
                        val a = dots[index - 1]
                        val b = dots[index]
                        val mid = (a.x + b.x) / 2
                        curve.cubicTo(mid, a.y, mid, b.y, b.x, b.y)
                    }
                    val fill = Path().apply {
                        addPath(curve)
                        lineTo(dots.last().x, bottom)
                        lineTo(dots.first().x, bottom)
                        close()
                    }
                    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = .26f), Color.Transparent), y0, bottom))
                    drawPath(curve, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                    dots.forEachIndexed { index, point ->
                        drawCircle(color, if (index + range.first == selected) 4.5.dp.toPx() else 3.dp.toPx(), point)
                        drawCircle(scheme.surface, 1.5.dp.toPx(), point)
                    }
                }
                canvas.restore()
            }
        }
    }
}
