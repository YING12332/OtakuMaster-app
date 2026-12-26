package com.example.otakumaster.ui.screens.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.ui.theme.NeutralDialogElevation
import com.example.otakumaster.ui.theme.OtakuDialogShape
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme
import com.example.otakumaster.ui.theme.otakuDialogPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import android.icu.text.BreakIterator

/** OTK-24/25：仍从原状态历史入口打开；每次打开重新查询真实记录。 */
@Composable
internal fun AnimeTimelineDialog(app: OtakuMasterApp, animeId: String, resumed: Boolean, onDismiss: () -> Unit) {
    var snapshot by remember(animeId) { mutableStateOf<AnimeTimelineSnapshot?>(null) }
    var loading by remember(animeId) { mutableStateOf(true) }
    var error by remember(animeId) { mutableStateOf<String?>(null) }
    var retry by remember(animeId) { mutableStateOf(0) }
    LaunchedEffect(app, animeId, retry, resumed) {
        if (!resumed) return@LaunchedEffect
        loading = true
        error = null
        try {
            // 读取活动番剧、状态及痕迹的完整快照；不清空已有成功数据。
            snapshot = withContext(Dispatchers.IO) { readAnimeTimeline(app.database, animeId) }
        } catch (e: CancellationException) {
            // 关闭弹窗或离开前台时正常取消，不当作加载失败。
            throw e
        } catch (_: Exception) {
            error = "加载时间线失败，请重试"
        } finally {
            loading = false
        }
    }
    AnimeTimelineContent(snapshot, loading, error, onRetry = { retry++ }, onDismiss = onDismiss)
}

/** 与正式页面共用的内容组件，开关和长标题状态只属于本次弹窗会话。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnimeTimelineContent(snapshot: AnimeTimelineSnapshot?, loading: Boolean, error: String?,
                                  onRetry: () -> Unit, onDismiss: () -> Unit) {
    val palette = otakuDialogPalette()
    val primary = MaterialTheme.colorScheme.primary
    val configuration = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale
    val wide = configuration.screenWidthDp >= 600
    val horizontalMargin = 24.dp
    val verticalMargin = if (configuration.screenHeightDp < 480) 16.dp else 34.dp
    val width = minOf(if (wide) 560.dp else 382.dp,
        (configuration.screenWidthDp.dp - horizontalMargin).coerceAtLeast(1.dp))
    val height = minOf(if (wide) 500.dp else 658.dp,
        (configuration.screenHeightDp.dp - verticalMargin).coerceAtLeast(1.dp))
    var showTraces by rememberSaveable { mutableStateOf(false) }
    var titleExpanded by rememberSaveable { mutableStateOf(false) }
    // 展开状态属于本次弹窗，不属于 LazyColumn 的临时行；滚出屏幕或切换痕迹开关也保留。
    // 关闭后重新打开时初始化为空；旋转屏幕则保留本次查看状态。
    var expandedTraceKeys by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    fun expandTrace(key: String) {
        if (key !in expandedTraceKeys) expandedTraceKeys = ArrayList(expandedTraceKeys).apply { add(key) }
    }
    val zone = ZoneId.systemDefault()
    val rows = remember(snapshot, showTraces, zone) {
        snapshot?.let { animeTimelineRows(it, showTraces, zone) }.orEmpty()
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // 稳定复合键让 LazyColumn 在过滤时尽量保持仍存在的首个可见项；在顶部则继续显示最新记录。
    fun toggleTraces(value: Boolean) {
        val atTop = !listState.canScrollBackward
        showTraces = value
        if (atTop) scope.launch { listState.scrollToItem(0) }
    }
    fun toggleTitle() {
        titleExpanded = !titleExpanded
        scope.launch { listState.scrollToItem(0) }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NeutralDialogElevation {
            // 固定首选尺寸，记录数量及标题展开不改变弹窗大小；实际窗口约束优先。
            Surface(Modifier.size(width, height).testTag("anime_timeline_dialog"), shape = OtakuDialogShape,
                color = palette.container, contentColor = palette.title, tonalElevation = 0.dp, shadowElevation = 6.dp) {
                com.example.otakumaster.ui.glass.GlassScope(com.example.otakumaster.core.GlassLocation.Dialogs) {
                TimelineGlass {
                    val compact = maxHeight < (420f * fontScale).dp || maxWidth < 270.dp
                    val padding = if (maxWidth < 326.dp || compact) 15.dp else 22.dp
                    // 极短窗口把标题与元数据放到列表内；关闭和痕迹开关仍固定在顶部。
                    val inlineSwitch = compact && maxWidth >= (360f * fontScale).dp
                    val titleLines = if (compact) 1 else 2
                    val titleSize = if (compact) 16.sp else if (maxWidth < 326.dp) 17.sp else 18.sp
                    val titleMaxHeight = maxHeight * .36f
                    val titleBlock: @Composable () -> Unit = {
                        if (snapshot != null) {
                            // 标题只出现一次，展开仍在原位置。普通窗口中极长标题可在原区域滚动，
                            // 防止挤掉固定的痕迹开关和时间线；紧凑窗口沿用列表内的标题布局。
                            Box(Modifier.fillMaxWidth().then(if (compact) Modifier else
                                Modifier.heightIn(max = titleMaxHeight).verticalScroll(rememberScrollState()))) {
                                TimelineTitle(snapshot.title, titleExpanded, titleLines, titleSize, onToggle = ::toggleTitle)
                            }
                            Spacer(Modifier.height(8.dp))
                            TimelineMetadata(snapshot, showTraces)
                        }
                    }
                    Column(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxWidth().padding(start = padding, end = padding,
                            top = if (compact) 4.dp else 14.dp)) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, tint = detailPrimaryForeground(),
                                        modifier = Modifier.size(17.dp))
                                    Text("观看时间线", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                        color = detailPrimaryForeground(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (inlineSwitch) TimelineSwitch(showTraces, ::toggleTraces, compact = true, inline = true)
                                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp).testTag("anime_timeline_close")) {
                                    Icon(Icons.Default.Close, contentDescription = "关闭时间线", tint = palette.secondary,
                                        modifier = Modifier.size(20.dp))
                                }
                            }
                            if (!compact) {
                                titleBlock()
                                Spacer(Modifier.height(12.dp))
                                Divider(color = palette.border)
                            }
                            if (!inlineSwitch) TimelineSwitch(showTraces, ::toggleTraces, compact = compact)
                        }
                        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()
                            .testTag("anime_timeline_list"), contentPadding = PaddingValues(start = padding, end = padding,
                            bottom = if (compact) 12.dp else 18.dp)) {
                            // 顶部始终有稳定锚点，展开/收起及空历史均可安全回到列表开头。
                            item(key = "timeline_intro") {
                                Column(Modifier.fillMaxWidth()) {
                                    if (compact) {
                                        titleBlock()
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    if (error != null) {
                                        Text(if (snapshot == null) error else "$error（当前显示上次读取的记录）",
                                            color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                        TextButton(onClick = onRetry,
                                            colors = ButtonDefaults.textButtonColors(contentColor = primary)) { Text("重试") }
                                    }
                                }
                            }
                            if (snapshot == null) {
                                item(key = "timeline_empty_snapshot") {
                                    if (loading) Box(Modifier.fillMaxWidth().heightIn(min = 100.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
                                    } else if (error == null) TimelineEmpty("番剧不存在或已删除", "")
                                }
                            } else if (rows.isEmpty()) {
                                item(key = "timeline_empty") {
                                    TimelineEmpty(if (showTraces) "暂无时间线记录" else "暂无状态记录",
                                        if (!showTraces && snapshot.traceCount > 0) "打开「显示痕迹」查看已有记录"
                                        else "有新的记录后将在这里展示")
                                }
                            } else {
                                timelineItems(rows, snapshot.latestStatusKey, expandedTraceKeys, ::expandTrace)
                            }
                        }
                        // R1：不再提供底部“最新记录在上方 · 只读”及重复关闭按钮。
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun TimelineTitle(title: String, expanded: Boolean, maxLines: Int, fontSize: androidx.compose.ui.unit.TextUnit,
                          onToggle: () -> Unit) {
    val palette = otakuDialogPalette()
    TimelineExpandableText(text = title, expanded = expanded, collapsedLines = maxLines,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = fontSize,
            lineHeight = fontSize * 1.3f, fontWeight = FontWeight.Bold, color = palette.title),
        textTag = "anime_timeline_title", toggleTag = "anime_timeline_title_toggle",
        allowCollapse = true, onToggle = onToggle)
}

/** 用实际字体、宽度和占位尺寸测量正文，给末尾的省略号及操作留出空间。
 *  不按固定字数截断，避免中日韩、英文、换行或字体缩放时把按钮挤到第三行。
 *  标题支持展开/收起；痕迹只允许在本次查看中展开一次。
 */
@Composable
private fun TimelineExpandableText(text: String, expanded: Boolean, collapsedLines: Int, style: TextStyle,
                                   textTag: String, toggleTag: String, allowCollapse: Boolean, onToggle: () -> Unit) {
    if (expanded && !allowCollapse) {
        Text(text, modifier = Modifier.fillMaxWidth().testTag(textTag), style = style)
        return
    }
    val action = if (allowCollapse) (if (expanded) "收起" else "展开") else "⌄"
    val primary = detailPrimaryForeground()
    val placeholder = if (allowCollapse) Placeholder(26.sp, 18.sp, PlaceholderVerticalAlign.TextCenter)
        else Placeholder(16.sp, 16.sp, PlaceholderVerticalAlign.TextCenter)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        val display = remember(text, expanded, collapsedLines, style, action, placeholder, measurer, widthPx) {
            fun withAction(prefix: String, ellipsis: Boolean) = buildAnnotatedString {
                append(prefix)
                if (ellipsis) append('…')
                appendInlineContent("timeline_inline_action", action)
            }
            if (expanded) withAction(text, false) to true
            else {
                val limit = Constraints(maxWidth = widthPx)
                val full = measurer.measure(AnnotatedString(text), style = style, maxLines = collapsedLines,
                    overflow = TextOverflow.Clip, constraints = limit)
                if (!full.hasVisualOverflow) AnnotatedString(text) to false
                else {
                    // 用 ICU 字符边界保护代理对、组合字符和 emoji；只搜索本来可见的前缀。
                    val visibleEnd = full.getLineEnd(full.lineCount - 1, visibleEnd = true)
                    val iterator = BreakIterator.getCharacterInstance().apply { setText(text) }
                    val ends = mutableListOf(0)
                    var end = iterator.next()
                    while (end != BreakIterator.DONE && end <= visibleEnd) {
                        ends.add(end)
                        end = iterator.next()
                    }
                    fun fits(candidate: AnnotatedString): Boolean {
                        val actionStart = candidate.length - action.length
                        val result = measurer.measure(candidate, style = style, maxLines = collapsedLines,
                            overflow = TextOverflow.Clip, constraints = limit,
                            placeholders = listOf(AnnotatedString.Range(placeholder, actionStart, candidate.length)))
                        return !result.hasVisualOverflow &&
                            result.getLineForOffset(actionStart - 1) == result.getLineForOffset(actionStart)
                    }
                    var low = 0
                    var high = ends.lastIndex
                    var best = withAction("", true)
                    while (low <= high) {
                        val mid = (low + high) / 2
                        val candidate = withAction(text.substring(0, ends[mid]).trimEnd(), true)
                        if (fits(candidate)) { best = candidate; low = mid + 1 }
                        else high = mid - 1
                    }
                    best to true
                }
            }
        }
        val inlineContent = if (display.second) mapOf("timeline_inline_action" to InlineTextContent(placeholder) {
            Box(Modifier.fillMaxSize().testTag(toggleTag).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                role = Role.Button, onClick = onToggle), contentAlignment = Alignment.Center) {
                if (allowCollapse) Text(action, fontSize = 11.sp, lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold, color = primary, maxLines = 1)
                else Icon(Icons.Default.KeyboardArrowDown, contentDescription = "展开痕迹",
                    tint = primary, modifier = Modifier.size(12.dp))
            }
        }) else emptyMap()
        Text(display.first, modifier = Modifier.fillMaxWidth().testTag(textTag), style = style,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Clip, inlineContent = inlineContent)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineMetadata(snapshot: AnimeTimelineSnapshot, showTraces: Boolean) {
    val palette = otakuDialogPalette()
    val style = timelineStyle(snapshot.currentStatus)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("当前状态", fontSize = 12.sp, color = palette.secondary)
            Row(Modifier.background(style.background, RoundedCornerShape(100.dp)).padding(horizontal = 9.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(style.accent, CircleShape))
                Text(animeTimelineStatusLabel(snapshot.currentStatus), fontSize = 12.sp, color = style.foreground,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("anime_timeline_current_status"))
            }
        }
        Text("${snapshot.statusCount} 条状态记录" + if (showTraces) " · ${snapshot.traceCount} 条痕迹" else "",
            Modifier.align(Alignment.CenterVertically).testTag("anime_timeline_summary"), fontSize = 12.sp, color = palette.secondary)
    }
}

@Composable
private fun TimelineSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, compact: Boolean, inline: Boolean = false) {
    val palette = otakuDialogPalette()
    val primary = MaterialTheme.colorScheme.primary
    Row(Modifier.then(if (inline) Modifier else Modifier.fillMaxWidth()).heightIn(min = 48.dp)
        .padding(vertical = if (compact) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(if (inline) Modifier else Modifier.weight(1f)) {
            Text("显示痕迹", fontSize = 13.sp, color = palette.title, fontWeight = FontWeight.SemiBold)
            if (!compact) Text(if (checked) "状态历史与痕迹时间混合展示" else "仅展示观看状态的变化",
                fontSize = 11.sp, color = palette.secondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag("anime_timeline_trace_switch").semantics { contentDescription = "显示痕迹" },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = primary,
                uncheckedThumbColor = Color(0xFF96999C), uncheckedTrackColor = palette.input,
                uncheckedBorderColor = palette.border))
    }
}

private fun LazyListScope.timelineItems(rows: List<AnimeTimelineRow>, latestStatusKey: String?,
                                        expandedTraceKeys: List<String>, onExpandTrace: (String) -> Unit) {
    items(rows, key = { it.key }, contentType = { if (it is AnimeTimelineRow.Year) "year" else "event" }) { row ->
        when (row) {
            is AnimeTimelineRow.Year -> TimelineYear(row.year)
            is AnimeTimelineRow.Event -> TimelineEventRow(row, row.key == latestStatusKey,
                row.key in expandedTraceKeys, onExpand = { onExpandTrace(row.key) })
        }
    }
}

@Composable
internal fun TimelineYear(year: Int) {
    val palette = otakuDialogPalette()
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$year 年", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.secondary,
            modifier = Modifier.testTag("anime_timeline_year_$year"))
        Box(Modifier.weight(1f).height(1.dp).background(palette.border))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineEventRow(row: AnimeTimelineRow.Event, latest: Boolean, expanded: Boolean, onExpand: () -> Unit) {
    val palette = otakuDialogPalette()
    val event = row.event
    TimelineNode(row.date, row.clock, row.firstInYear, row.lastInYear,
        (event as? AnimeTimelineEvent.Status)?.status, event is AnimeTimelineEvent.Trace,
        event is AnimeTimelineEvent.Trace && event.edited, Modifier.testTag("anime_timeline_${event.key}")) { foreground ->
        when (event) {
            is AnimeTimelineEvent.Trace -> TimelineExpandableText(text = event.content, expanded = expanded,
                collapsedLines = 2, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp,
                    lineHeight = 20.sp, fontWeight = FontWeight.Normal, color = palette.title),
                textTag = "anime_timeline_trace_text_${event.id}",
                toggleTag = "anime_timeline_trace_expand_${event.id}", allowCollapse = false, onToggle = onExpand)
            is AnimeTimelineEvent.Status -> FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(animeTimelineStatusLabel(event.status), fontSize = 16.sp, color = foreground,
                    fontWeight = FontWeight.Bold)
                if (latest) Surface(shape = RoundedCornerShape(5.dp), color = palette.container,
                    border = BorderStroke(1.dp, palette.border), tonalElevation = 0.dp,
                    modifier = Modifier.align(Alignment.CenterVertically)) {
                    Text("最新状态记录", Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        fontSize = 10.sp, color = palette.secondary)
                }
            }
        }
    }
}

@Composable
internal fun TimelineNode(date: String, clock: String, first: Boolean, last: Boolean,
    status: String?, trace: Boolean, edited: Boolean, modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(Color) -> Unit) {
    val palette = otakuDialogPalette()
    val style = timelineStyle(status, trace)
    val fontScale = LocalDensity.current.fontScale
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val narrow = maxWidth < 290.dp
        val dateWidth = ((if (narrow) 53f else 62f) * fontScale.coerceAtLeast(1f)).dp.coerceAtMost(maxWidth * .30f)
        val gap = if (narrow) 7.dp else 9.dp
        val nodeSize = if (narrow) 26.dp else 30.dp
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).drawBehind {
            // 每年首尾独立收口；线条随记录实际高度增长，而不依赖固定行高。
            val logicalX = (dateWidth + gap + nodeSize / 2).toPx()
            val x = if (rtl) size.width - logicalX else logicalX
            val radius = nodeSize.toPx() / 2
            if (!first) drawLine(palette.border, Offset(x, 0f), Offset(x, radius), strokeWidth = 1.dp.toPx())
            if (!last) drawLine(palette.border, Offset(x, radius), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        }.padding(bottom = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Top) {
            Column(Modifier.width(dateWidth).padding(top = 3.dp), horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(date, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.title, textAlign = TextAlign.End)
                Text(clock, fontSize = 11.sp, color = palette.secondary, textAlign = TextAlign.End)
                // 编辑会覆盖 timeAt，保留简短标记，避免将编辑时间误当作添加时间。
                if (edited)
                    Text("编辑", fontSize = 10.sp, color = palette.secondary, textAlign = TextAlign.End)
            }
            Box(Modifier.size(nodeSize).drawBehind {
                drawCircle(style.background)
                val stroke = 1.dp.toPx()
                drawCircle(style.accent.copy(alpha = .75f), radius = size.minDimension / 2 - stroke / 2,
                    style = Stroke(width = stroke, pathEffect = if (trace)
                        PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())) else null))
            }, contentAlignment = Alignment.Center) {
                Icon(style.icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = style.foreground)
            }
            Column(Modifier.weight(1f).padding(top = 3.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                content(style.foreground)
            }
        }
    }
}

@Composable
private fun TimelineEmpty(title: String, description: String) {
    val palette = otakuDialogPalette()
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.title, textAlign = TextAlign.Center)
        if (description.isNotEmpty()) Text(description, fontSize = 13.sp, color = palette.secondary, textAlign = TextAlign.Center)
    }
}

private data class TimelineStyle(val accent: Color, val foreground: Color, val background: Color, val icon: ImageVector)

/** R1 原型的状态色及深浅主题对比色；仅限时间线，不改变全局主题。 */
@Composable
private fun timelineStyle(status: String?, trace: Boolean = false): TimelineStyle {
    val dark = isOtakuInDarkTheme()
    fun style(accent: Long, lightText: Long, darkText: Long, lightBackground: Long, darkBackground: Long, icon: ImageVector) =
        TimelineStyle(Color(accent), Color(if (dark) darkText else lightText),
            Color(if (dark) darkBackground else lightBackground), icon)
    return when {
        trace -> style(0xFF8996A4, 0xFF566475, 0xFFC2CBD5, 0xFFEFF1F4, 0xFF343C46, Icons.Default.Description)
        status == "plan" -> style(0xFFF5A9C4, 0xFF994765, 0xFFF5A9C4, 0xFFFCEBF2, 0xFF49303E, Icons.Default.BookmarkBorder)
        status == "watching" -> style(0xFF39C5BB, 0xFF00766F, 0xFF39C5BB, 0xFFE0F7F4, 0xFF19423F, Icons.Default.PlayArrow)
        status == "completed" -> style(0xFFF6BB83, 0xFF91551D, 0xFFF6BB83, 0xFFFFF0E1, 0xFF493425, Icons.Default.Check)
        else -> style(0xFF9B9DA5, 0xFF62646D, 0xFFC5C7CF, 0xFFEEEEF0, 0xFF3A3B40,
            if (status == "dropped") Icons.Default.Pause else Icons.Default.HelpOutline)
    }
}
