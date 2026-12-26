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
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import java.time.temporal.IsoFields
import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.otakumaster.ui.screens.detail.TimelineYear
import com.example.otakumaster.ui.screens.detail.TimelineNode
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.platform.LocalWindowInfo
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun MemoryBrowser(section: MemorySection, back: () -> Unit, detail: (String) -> Unit) {
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val compact = with(LocalDensity.current) { windowHeight.toDp() < 480.dp }
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        GlassPageBar(section.title, back, compact = compact, modifier = Modifier.widthIn(max = 1100.dp))
        val data = rememberMemoryData() ?: return@Column
        var period by rememberSaveable { mutableStateOf(if (section == MemorySection.Timeline) Period.Month else Period.All) }
        var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
        var search by rememberSaveable { mutableStateOf("") }
        var ascending by rememberSaveable { mutableStateOf(false) }
        var category by rememberSaveable { mutableIntStateOf(0) }
        var traceId by rememberSaveable { mutableStateOf<String?>(null) }
        val reading = data.traceById[traceId]
        if (reading != null) TraceDialog(reading, { traceId = null }, detail)
        val query = search.trim()
        val source = when (section) {
            MemorySection.Traces -> if (query.isEmpty()) data.traceIndex else {
                val results by produceState<MemoryIndex?>(null, data, query) {
                    value = withContext(Dispatchers.Default) {
                        MemoryIndex(data.traces.filter {
                            it.title.contains(query, true) || it.body.contains(query, true)
                        })
                    }
                }
                results
            }
            MemorySection.Timeline -> data.timelineIndex
            MemorySection.Works -> data.workIndexes[category]
        }
        val periods = source?.get(period)
        val dates = periods?.dates.orEmpty()
        val index = periods?.indexOf(period.first(LocalDate.ofEpochDay(day))) ?: -1
        val first = dates.getOrNull(index)
        val slice = periods?.slices?.get(first)
        val rows = remember(slice, ascending) {
            val records = slice?.rows.orEmpty()
            if (ascending) records.asReversed() else records
        }
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val key = "$period|$first|$ascending|$category|$query"
        val filters: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (section == MemorySection.Traces) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val colors = MaterialTheme.colorScheme
                        BasicTextField(search, { search = it }, Modifier.weight(1f).softPanel(22),
                            singleLine = true, cursorBrush = SolidColor(colors.primary),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                            decorationBox = { field ->
                                Row(Modifier.heightIn(min = 44.dp).padding(start = 14.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Search, null, Modifier.size(18.dp))
                                    Box(Modifier.weight(1f)) {
                                        if (search.isEmpty()) Text("搜索番剧或痕迹内容", maxLines = 1,
                                            overflow = TextOverflow.Ellipsis, color = colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyMedium)
                                        field()
                                    }
                                    if (search.isNotEmpty()) IconButton({ search = "" }, Modifier.size(40.dp)) {
                                        Icon(Icons.Outlined.Close, "清空", Modifier.size(18.dp))
                                    }
                                }
                            })
                        TextButton({ ascending = !ascending }) { Text(if (ascending) "↑ 正序" else "↓ 倒序") }
                    }
                }
                if (section == MemorySection.Works) {
                    val options = listOf("新增作品", "看完作品", "有痕迹")
                    GlassSegments(options.indices.toList(), category, { options[it] }, { "works_$it" }, ripple = false, compact = true) { category = it }
                }
                val options = Period.entries.filterNot { section == MemorySection.Timeline && it == Period.Year }
                Box(Modifier.widthIn(max = 540.dp)) {
                    GlassSegments(options, period, { it.label }, { "period_$it" }, ripple = false, compact = true) { period = it }
                }
                if (period != Period.All && index >= 0 && dates.first() != LocalDate.MIN) {
                    DateBar(period, dates, index) { choice ->
                        day = periods?.slices?.get(choice)?.anchorDate?.toEpochDay() ?: day
                    }
                }
                if (section == MemorySection.Timeline) Spacer(Modifier.height(4.dp))
            }
        }
        val empty: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth().softPanel().padding(28.dp), contentAlignment = Alignment.Center) {
                if (source == null) CircularProgressIndicator()
                else Text(if (query.isEmpty()) "这段时间还没有记录" else "没有找到匹配的痕迹")
            }
        }
        val area = Modifier.widthIn(max = if (section == MemorySection.Timeline) 800.dp else 1100.dp).fillMaxSize()
        var filterKey by rememberSaveable { mutableStateOf("") }
        if (section == MemorySection.Traces) {
            val state = rememberLazyStaggeredGridState()
            LaunchedEffect(key) {
                if (filterKey.isNotEmpty() && filterKey != key) state.scrollToItem(0)
                filterKey = key
            }
            LazyVerticalStaggeredGrid(StaggeredGridCells.Adaptive(330.dp * scale), area, state = state,
                contentPadding = PaddingValues(16.dp), verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item("filters", span = StaggeredGridItemSpan.FullLine) { filters() }
                if (rows.isEmpty()) item(span = StaggeredGridItemSpan.FullLine) { empty() }
                staggeredItems(rows, key = { it.recordId }, contentType = { "trace" }) { trace ->
                    TraceCard(trace, { traceId = trace.recordId }, query = query)
                }
            }
            return@Column
        }
        val state = rememberLazyGridState()
        LaunchedEffect(key) {
            if (filterKey.isNotEmpty() && filterKey != key) state.scrollToItem(0)
            filterKey = key
        }
        val works = section == MemorySection.Works
        var expanded by rememberSaveable(key) { mutableStateOf(emptyList<Long>()) }
        val timeline = remember(slice, expanded) {
            if (expanded.isEmpty()) slice?.entries.orEmpty() else slice?.visibleEntries(expanded).orEmpty()
        }
        LazyVerticalGrid(if (works) GridCells.Adaptive(102.dp * scale) else GridCells.Fixed(1),
            area, state = state, contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(if (works) 12.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            item("filters", span = { GridItemSpan(maxLineSpan) }) { filters() }
            if (rows.isEmpty() && timeline.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { empty() }
            if (works) {
                items(rows, key = { "work_" + it.animeId }) { work ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { detail(work.animeId) },
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OtakuAnimeCover(title = work.title, stableKey = work.animeId,
                            coverType = OtakuCoverType.Anime, format = OtakuCoverFormat.Portrait,
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                        Text(work.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else items(timeline, key = { it.key }, contentType = { it is HistoryEntry.Year }) { entry ->
                when (entry) {
                    is HistoryEntry.Year -> TimelineYear(entry.year)
                    is HistoryEntry.Event -> {
                        val group = entry.day.events
                        val stamp = entry.day.stamp
                        val showAll = stamp in expanded
                        val row = entry.row
                        val trace = row.kind == "trace"
                        val copy = copyTrace()
                        val local = row.time()
                        val status = row.body.takeUnless { trace }
                        TimelineNode(monthDay.format(local), clock.format(local),
                            entry.first, entry.last,
                            status, trace, row.edited != 0,
                            Modifier.combinedClickable(hapticFeedbackEnabled = false,
                                onLongClick = if (trace) ({ copy(row) }) else null,
                                onClick = { if (trace) traceId = row.recordId else detail(row.animeId) })
                        ) { foreground ->
                            Text(row.title, fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (trace) {
                                Text(row.body, style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            } else {
                                val label = statuses[status].orEmpty()
                                Text(if (row.kind == "add") "新增作品  $label" else "移至$label",
                                    style = MaterialTheme.typography.labelLarge, color = foreground,
                                    fontWeight = FontWeight.Bold)
                            }
                            if (entry.canToggle) TextButton({
                                expanded = if (showAll) expanded - stamp else expanded + stamp
                            }) { Text(if (showAll) "收起当天记录" else "展开当天剩余 ${group.size - 8} 条") }
                        }
                    }
                }
            }
        }
    }
}

private val monthDay = DateTimeFormatter.ofPattern("MM/dd")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun DateBar(period: Period, dates: List<LocalDate>, index: Int, select: (LocalDate) -> Unit) {
    var picking by rememberSaveable(period) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        IconButton({ select(dates[index + 1]) }, enabled = index < dates.lastIndex) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "上一" + period.label)
        }
        TextButton({ picking = true }, Modifier.weight(1f, fill = false)) {
            Text(period.pickerLabel(dates[index]), style = MaterialTheme.typography.labelLarge)
        }
        IconButton({ select(dates[index - 1]) }, enabled = index > 0) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "下一" + period.label)
        }
    }
    if (picking) Dialog(onDismissRequest = { picking = false }) {
        PeriodWheel(period, dates, index) { selected ->
            select(dates[selected])
            picking = false
        }
    }
}

// 跨年周按 ISO 周年显示，12 月底的星期一可能已属于下一年的第 1 周。
private fun Period.pickerLabel(date: LocalDate): String =
    if (this == Period.Week) "${date[IsoFields.WEEK_BASED_YEAR]}年 第${date[IsoFields.WEEK_OF_WEEK_BASED_YEAR]}周"
    else caption(date)

@Composable
private fun PeriodWheel(period: Period, dates: List<LocalDate>, index: Int, confirm: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val state = rememberLazyListState(index)
    val scope = rememberCoroutineScope()
    val motion = LocalAnimations.current
    val tick = rememberTapFeedback()
    val itemHeight = 48.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val pixels = with(LocalDensity.current) { itemHeight.roundToPx().coerceAtLeast(1) }
    val current by remember(state, pixels, dates) {
        derivedStateOf {
            (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset >= pixels / 2) 1 else 0)
                .coerceIn(dates.indices)
        }
    }
    LaunchedEffect(current) { if (state.isScrollInProgress) tick() }
    FrostedPanel {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            val padding = when {
                maxHeight >= itemHeight * 5 + 54.dp -> itemHeight * 2
                maxHeight >= itemHeight * 3 + 54.dp -> itemHeight
                else -> 0.dp
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val unit = when (period) {
                        Period.Week -> "周次"
                        Period.Month -> "月份"
                        Period.Year -> "年份"
                        Period.All -> ""
                    }
                    Text("选择$unit", Modifier.weight(1f).padding(start = 6.dp),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton({ confirm(current) }, enabled = !state.isScrollInProgress) {
                        Icon(Icons.Outlined.Check, "确定", tint = colors.primary)
                    }
                }
                Box(Modifier.fillMaxWidth().height(itemHeight + padding * 2), contentAlignment = Alignment.Center) {
                    OtakuGlassSurface(Modifier.fillMaxWidth().height(itemHeight), GlassStyle.Clear,
                        RoundedCornerShape(22.dp)) {
                        Box(Modifier.fillMaxSize().background(colors.primary.copy(alpha = .14f)))
                    }
                    LazyColumn(Modifier.fillMaxSize(), state = state,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
                        contentPadding = PaddingValues(vertical = padding)) {
                        items(dates.size, key = { dates[it].toEpochDay() }) { i ->
                            Box(Modifier.fillMaxWidth().height(itemHeight).graphicsLayer {
                                val distance = i - state.firstVisibleItemIndex - state.firstVisibleItemScrollOffset.toFloat() / pixels
                                alpha = (1f - abs(distance) * .34f).coerceIn(.16f, 1f)
                                if (motion) {
                                    rotationX = distance * -17f
                                    cameraDistance = 18f * density
                                    scaleX = 1f - .07f * abs(distance).coerceAtMost(3f)
                                    scaleY = scaleX
                                }
                            }.clickable(interactionSource = null, indication = null) {
                                if (current == i) confirm(i)
                                else scope.launch {
                                    if (motion) state.animateScrollToItem(i) else state.scrollToItem(i)
                                }
                            }, contentAlignment = Alignment.Center) {
                                Text(period.pickerLabel(dates[i]), textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (i == current) colors.primary else colors.onSurface,
                                    fontWeight = if (i == current) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}
