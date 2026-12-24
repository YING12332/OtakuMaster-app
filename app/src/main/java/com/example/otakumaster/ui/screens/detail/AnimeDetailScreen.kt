package com.example.otakumaster.ui.screens.detail

import com.example.otakumaster.ui.components.action.MenuAction
import com.example.otakumaster.ui.components.action.OtakuActionMenu
import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.ui.components.chip.OtakuTagChip
import com.example.otakumaster.ui.components.SeriesSelectorDialog
import com.example.otakumaster.data.repository.AddAnimeRepository
import com.example.otakumaster.ui.components.cover.OtakuAnimeCover
import com.example.otakumaster.ui.components.cover.OtakuCoverFormat
import com.example.otakumaster.ui.components.cover.OtakuCoverType
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.screens.home.components.homeCardStatusCapsulePalette
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.theme.LightPrimaryForeground
import com.example.otakumaster.ui.theme.DarkPrimaryForeground
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme
import com.example.otakumaster.ui.theme.otakuDialogPalette
import com.example.otakumaster.utils.CopyToClipboard.copyTextToClipboard
import com.example.otakumaster.utils.TimeUtils.formatDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** AnimeDetailScreen：番剧详情页。OTK-20 按文字档案、详细信息及痕迹重组。 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeDetailScreen(navController: NavHostController, animeId: String) {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val entry = owner as? NavBackStackEntry
    val session = remember(owner, animeId) {
        ViewModelProvider(owner).get("anime_detail_$animeId", AnimeDetailSession::class.java)
    }
    var resumed by remember(entry) { mutableStateOf(entry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true) }
    // 返回详情时重新读取（包括编辑、重复详情返回、删除后状态）。
    // 观察任务与返回栈绑定，刷新期间不销毁已经显示的正文。
    DisposableEffect(entry, session, animeId, app) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { resumed = true; session.refresh(app, animeId) }
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        if (entry == null) session.refresh(app, animeId) else entry.lifecycle.addObserver(observer)
        onDispose { entry?.lifecycle?.removeObserver(observer) }
    }
    val message = session.message
    LaunchedEffect(message, resumed) {
        if (resumed && message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            session.consumeMessage()
        }
    }
    LaunchedEffect(session.deleted, resumed) {
        if (session.deleted && resumed && (entry == null || navController.currentBackStackEntry == entry)) {
            navController.popBackStack()
        }
    }
    BackHandler(enabled = session.busy) { /* 等待当前写入完成 */ }
    val enabled = session.canAct && resumed
    // OTK-16：独立编辑页面持有草稿；详情不再保存资料字段。
    var showDeleteDialog by rememberSaveable(animeId) { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) { if (!enabled) moreExpanded = false }
    var showTraceCard by rememberSaveable(animeId) { mutableStateOf(false) }
    var expanded by rememberSaveable(animeId) { mutableStateOf(true) }
    var showSeriesSelector by rememberSaveable(animeId) { mutableStateOf(false) }
    fun openEdit() {
        if (enabled) navController.navigate(AppRoute.EditAnime.create(animeId)) { launchSingleTop = true }
    }
    // ---------- UI ----------
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fontScale = LocalDensity.current.fontScale
        // 与 OTK-20 已交付的详情双栏阈值保持一致；字体放大时自动提高门槛。
        val wideLayout = maxWidth >= (600f + 280f * (fontScale - 1f).coerceAtLeast(0f)).dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                if (!wideLayout) {
                    AnimeDetailTopBar(
                        busy = session.busy,
                        enabled = enabled,
                        moreExpanded = moreExpanded,
                        onBack = { navController.popBackStack() },
                        onShowTimeline = { showTraceCard = true },
                        onMoreExpandedChange = { moreExpanded = it },
                        onEdit = ::openEdit,
                        onDelete = { showDeleteDialog = true },
                        testTag = "anime_detail_top_bar"
                    )
                }
            }
        ) { padding ->
            Box(
                Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val snapshot = session.snapshot
                if (snapshot == null) {
                    if (wideLayout) {
                        Row(
                            Modifier.widthIn(max = 1280.dp).fillMaxWidth().fillMaxHeight()
                                .testTag("anime_detail_two_panes"),
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            Column(Modifier.weight(1f).fillMaxHeight()) {
                                AnimeDetailTopBar(
                                    busy = session.busy,
                                    enabled = enabled,
                                    moreExpanded = moreExpanded,
                                    onBack = { navController.popBackStack() },
                                    onShowTimeline = { showTraceCard = true },
                                    onMoreExpandedChange = { moreExpanded = it },
                                    onEdit = ::openEdit,
                                    onDelete = { showDeleteDialog = true },
                                    testTag = "anime_detail_wide_top_bar"
                                )
                                Box(
                                    Modifier.weight(1f).fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AnimeDetailLoadingContent(session, onRetry = { session.refresh(app, animeId) })
                                }
                            }
                            Box(
                                Modifier.width(1.dp).fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Spacer(Modifier.weight(1.12f).fillMaxHeight())
                        }
                    } else {
                        AnimeDetailLoadingContent(session, Modifier.align(Alignment.Center), onRetry = { session.refresh(app, animeId) })
                    }
                } else {
                    DetailBody(
                        snapshot = snapshot,
                        enabled = enabled,
                        expanded = expanded,
                        refreshFailed = session.error != null,
                        onRetry = { session.refresh(app, animeId) },
                        onToggle = { expanded = !expanded },
                        onStatus = { session.changeStatus(app, animeId, it) },
                        onSeries = { id ->
                            if (enabled) navController.navigate(AppRoute.SeriesDetail.create(id)) {
                                launchSingleTop = true
                            }
                        },
                        onAddSeries = { if (enabled) showSeriesSelector = true },
                        onAddTrace = { session.openTrace() },
                        onEditTrace = { session.openTrace(it) },
                        onDeleteTrace = { session.askDeleteTrace(it) },
                        wideLayout = wideLayout,
                        wideTopBar = {
                            AnimeDetailTopBar(
                                busy = session.busy,
                                enabled = enabled,
                                moreExpanded = moreExpanded,
                                onBack = { navController.popBackStack() },
                                onShowTimeline = { showTraceCard = true },
                                onMoreExpandedChange = { moreExpanded = it },
                                onEdit = ::openEdit,
                                onDelete = { showDeleteDialog = true },
                                testTag = "anime_detail_wide_top_bar"
                            )
                        }
                    )
                }
            }
        }
    }
    LaunchedEffect(session.snapshot?.series, session.loaded, session.snapshot == null, session.deleted) {
        if (session.snapshot?.series != null || (session.loaded && session.snapshot == null) || session.deleted) {
            showSeriesSelector = false
        }
    }
    // 复用添加/编辑的公共系列选择器。确认才写关联；单独创建系列仍按原选择器规则持久化。
    if (showSeriesSelector && session.snapshot?.series == null && session.snapshot != null && !session.deleted) {
        SeriesSelectorDialog(initialId = null, initialName = "",
            loadSeries = { AddAnimeRepository(app.database).searchSeries("") },
            createSeries = { AddAnimeRepository(app.database).createSeries(it) },
            activeSeries = { AddAnimeRepository(app.database).activeSeries(it) },
            onDismiss = { showSeriesSelector = false }, onConfirm = { selected ->
                if (selected != null && session.canAct) {
                    showSeriesSelector = false
                    session.addToSeries(app, animeId, selected.id)
                } else if (selected != null) {
                    Toast.makeText(context, "资料正在刷新或暂不可操作，请稍后重试", Toast.LENGTH_SHORT).show()
                }
            })
    }
    // ---------- 删除确认 ----------
    if (showDeleteDialog && !session.deleted && session.snapshot != null) {
        AnimeDeleteConfirmation(busy = session.busy, canConfirm = enabled,
            onCancel = { if (!session.busy) showDeleteDialog = false },
            onConfirm = { session.deleteAnime(app, animeId) })
    }

    if (showTraceCard && session.snapshot != null && !session.deleted) {
        AnimeTimelineDialog(
            app = app,
            animeId = animeId,
            resumed = resumed,
            onDismiss = { showTraceCard = false }
        )
    }
    AnimeTraceDialogs(session, onSave = { session.saveTrace(app, animeId) }, onDelete = { session.deleteTrace(app, animeId) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnimeDetailTopBar(
    busy: Boolean,
    enabled: Boolean,
    moreExpanded: Boolean,
    onBack: () -> Unit,
    onShowTimeline: () -> Unit,
    onMoreExpandedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    testTag: String
) {
    TopAppBar(
        modifier = Modifier.detailBar().testTag(testTag),
        title = {
            Text("番剧详情", fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        },
        navigationIcon = {
            IconButton(enabled = !busy, onClick = onBack) {
                Icon(Icons.Default.ArrowBackIosNew, contentDescription = "返回")
            }
        },
        actions = {
            // 查看当前番剧的全部状态历史，状态写入完成后才允许打开。
            IconButton(enabled = enabled, onClick = onShowTimeline) {
                Icon(Icons.Default.AccessTime, contentDescription = "查看观看时间线")
            }
            Box {
                IconButton(enabled = enabled, onClick = { onMoreExpandedChange(true) }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
                }
                OtakuActionMenu(
                    moreExpanded && enabled,
                    { onMoreExpandedChange(false) },
                    MenuAction("编辑番剧", onClick = onEdit),
                    MenuAction("删除番剧", destructive = true, onClick = onDelete)
                )
            }
        },
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (detailGlass) Color.Transparent else MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
private fun AnimeDetailLoadingContent(
    session: AnimeDetailSession,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit
) {
    Column(
        modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            session.error != null -> {
                Text("加载失败：${session.error}", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text("重试") }
            }
            session.loaded -> Text("番剧不存在或已删除")
            else -> {
                CircularProgressIndicator()
                Text("加载中…")
            }
        }
    }
}

/** 窄屏共用一个列表；宽屏两列拥有独立滚动状态，不嵌套纵向滚动容器。 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
internal fun DetailBody(snapshot: AnimeDetailSnapshot, enabled: Boolean, expanded: Boolean,
                        refreshFailed: Boolean, onRetry: () -> Unit, onToggle: () -> Unit,
                        onStatus: (String) -> Unit, onSeries: (String) -> Unit, onAddSeries: () -> Unit,
                        onAddTrace: () -> Unit,
                        onEditTrace: (AnimeTextEntryEntity) -> Unit,
                        onDeleteTrace: (AnimeTextEntryEntity) -> Unit,
                        wideLayout: Boolean = false,
                        wideTopBar: @Composable () -> Unit = {}) {
    // 三种列表状态均放在布局分支外，旋转/窗口变化不清除各自浏览位置。
    val singleState = rememberLazyListState()
    val infoState = rememberLazyListState()
    val tracesState = rememberLazyListState()
    val info: LazyListScope.() -> Unit = {
        item(key = "detail_header") {
            DetailOverview { DetailHeader(snapshot, enabled, onStatus, onSeries, onAddSeries) }
        }
        item(key = "detail_info") { DetailInformation(snapshot.anime, expanded, onToggle) }
        if (refreshFailed) item(key = "detail_refresh_error") {
            Column {
                Text("刷新失败，当前显示上次读取的内容。", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text("重试") }
            }
        }
    }
    val traces: LazyListScope.() -> Unit = {
        item(key = "detail_trace_header") { AnimeTraceHeader(snapshot.traces.size, enabled, onAddTrace) }
        if (snapshot.traces.isEmpty()) item(key = "detail_trace_empty") {
            Surface(shape = RoundedCornerShape(if (detailGlass) 20.dp else 12.dp), color = detailReadingColor(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("暂无痕迹", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(snapshot.traces, key = { "trace_${it.id}" }) { item ->
            AnimeTraceCard(item, snapshot.sourceTitle, enabled,
                onEdit = { onEditTrace(item) }, onDelete = { onDeleteTrace(item) })
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (wideLayout) {
            Row(Modifier.widthIn(max = 1280.dp).fillMaxWidth().fillMaxHeight()
                .testTag("anime_detail_two_panes"), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight().testTag("anime_detail_info_pane")) {
                    // 宽屏标题栏属于左侧信息列，不再横跨整个双栏页面。
                    wideTopBar()
                    LazyColumn(state = infoState, modifier = Modifier.weight(1f).fillMaxWidth()
                        .testTag("anime_detail_info_list"), contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp), content = info)
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                LazyColumn(state = tracesState, modifier = Modifier.weight(1.12f).fillMaxHeight()
                    .testTag("anime_detail_trace_list"), contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp), content = traces)
            }
        } else {
            LazyColumn(state = singleState, modifier = Modifier.widthIn(max = 960.dp).fillMaxWidth().fillMaxHeight()
                .testTag("anime_detail_list"), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                info()
                traces()
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun DetailHeader(snapshot: AnimeDetailSnapshot, enabled: Boolean, onStatus: (String) -> Unit,
                          onSeries: (String) -> Unit, onAddSeries: () -> Unit) {
    val a = snapshot.anime
    val context = LocalContext.current
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val coverWidth = (maxWidth * (if (scale > 1.5f) .25f else .34f)).coerceAtMost(156.dp)
        val glass = detailGlass
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (maxWidth < 300.dp) 10.dp else 16.dp), verticalAlignment = Alignment.Top) {
            OtakuAnimeCover(title = a.title, stableKey = a.id, format = OtakuCoverFormat.DetailPortrait,
                coverType = OtakuCoverType.Anime, modifier = Modifier.width(coverWidth), shape = RoundedCornerShape(if (glass) 18.dp else 12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(a.title, style = if (glass) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = {}, onLongClick = { copyTextToClipboard(context, a.title) }))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
                    DetailStatusButton(a.currentStatus, enabled, onStatus)
                    a.episode?.takeIf { it > 0 }?.let { episode ->
                        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                            Surface(shape = RoundedCornerShape(if (glass) 20.dp else 12.dp),
                                color = if (glass) detailReadingColor() else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.testTag("detail_episode")) {
                                Text("第 $episode 集", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                // 原“添加到系列”入口曾进入编辑草稿；R2 改为直接选择，确定才写关联。
                if (snapshot.series != null) {
                    val series = snapshot.series
                    val seriesStyle = MaterialTheme.typography.bodyMedium
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val link: @Composable (Modifier) -> Unit = { modifier ->
                            Text(series.name, style = seriesStyle, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = modifier.clickable(enabled = enabled, role = Role.Button,
                                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                                    onClick = { onSeries(series.id) }).testTag("detail_series"))
                        }
                        if (maxWidth >= (112f * scale).dp) {
                            // 同一行、同字号、基线对齐；超长系列名在剩余宽度中自然换行。
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("所属系列：", style = seriesStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.alignByBaseline().padding(vertical = 12.dp))
                                link(Modifier.weight(1f).alignByBaseline().padding(vertical = 12.dp))
                            }
                        } else {
                            // 极窄窗口或大字体优先保证文字可读，不强制挤在一行。
                            Column {
                                Text("所属系列：", style = seriesStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                link(Modifier.padding(vertical = 8.dp))
                            }
                        }
                    }
                } else {
                    TextButton(enabled = enabled, onClick = onAddSeries, modifier = Modifier.testTag("detail_add_series")) {
                        Text("添加到系列", color = if (enabled) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                    }
                }
            }
        }
    }
}

// 保留弹窗文字的品牌前景色；R2 系列名称与添加痕迹按钮单独使用真实主题 primary。
@Composable
internal fun detailPrimaryForeground() = if (isOtakuInDarkTheme()) DarkPrimaryForeground else LightPrimaryForeground

/** 与首页添加下拉框一致：使用 surface，并在局部消除 Material3 的绿色色调高程。 */
@Composable
internal fun DetailDropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit,
                                modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = scheme.copy(surfaceTint = scheme.surface)) {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest,
            modifier = modifier.background(scheme.surface), content = content)
    }
}

@Composable
private fun DetailStatusButton(status: String, enabled: Boolean, onStatus: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val tab = AnimeStatusTab.entries.firstOrNull { it.name.lowercase(Locale.ROOT) == status }
    val palette = homeCardStatusCapsulePalette(tab)
    val foreground = if (isOtakuInDarkTheme() && tab in listOf(AnimeStatusTab.PLAN, AnimeStatusTab.WATCHING, AnimeStatusTab.COMPLETED))
        palette.background.copy(alpha = 1f) else palette.foreground
    Box {
        // 无箭头；整个状态胶囊是直接打开下拉菜单的入口，实际触区至少 48dp。
        Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, interactionSource = remember { MutableInteractionSource() },
                indication = null, onClick = { menu = true }).testTag("detail_status"),
            contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(if (detailGlass) 20.dp else 12.dp), color = palette.background) {
                Text(status.toDetailZhStatus(), Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = foreground, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            }
        }
        DetailDropdownMenu(expanded = menu && enabled, onDismissRequest = { menu = false }) {
            listOf("plan", "watching", "completed", "dropped").forEach { to ->
                StatusMenuItem(to.toDetailZhStatus(), enabled = to != status) { menu = false; onStatus(to) }
            }
        }
    }
    LaunchedEffect(enabled) { if (!enabled) menu = false }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun DetailInformation(a: AnimeEntity, expanded: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val angle by animateFloatAsState(if (expanded) 180f else 0f, tween(OtakuMotion.SelectionChange), label = "detail_arrow")
    val glass = detailGlass
    Surface(shape = RoundedCornerShape(if (glass) 20.dp else 12.dp), color = detailReadingColor(),
        border = BorderStroke(1.dp, if (glass) scheme.surface.copy(alpha = .72f) else scheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().background(if (glass) scheme.surface.copy(alpha = .45f) else scheme.primaryContainer)
                .clickable(role = Role.Button, onClick = onToggle)
                .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp).testTag("detail_info_toggle"),
                verticalAlignment = Alignment.CenterVertically) {
                Text("详细信息", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = if (glass) scheme.onSurface else scheme.onPrimaryContainer)
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = if (expanded) "收起" else "展开",
                    modifier = Modifier.rotate(angle), tint = scheme.onPrimaryContainer)
            }
            AnimatedVisibility(expanded, enter = expandVertically(tween(OtakuMotion.ExpandCollapse)),
                exit = shrinkVertically(tween(OtakuMotion.ExpandCollapse))) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("作品简介", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val displayDesc = a.description.ifBlank { "目前没有简介哦" }
                    Text(displayDesc, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = {}, onLongClick = { copyTextToClipboard(context, a.description.ifBlank { "" }) }))
                    // R2：只保留实际标签；移除标签/添加时间标题与内部横向分隔线。
                    if (a.tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        a.tags.forEach { tag -> OtakuTagChip(text = tag, selected = true, showSelectionIcon = false) }
                    }
                    Text(formatDate(a.createdAt), style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ---------- 状态历史时间轴（最新记录在最上方） ----------
@Composable
private fun AnimeDetailHistory(app: OtakuMasterApp, animeId: String, onDismiss: () -> Unit) {
        // 状态限定在弹窗内，每次重新打开都会查询，避免展示上次的旧记录。
        var events by remember(animeId) { mutableStateOf(emptyList<AnimeStatusEventEntity>()) }
        var traceLoading by remember(animeId) { mutableStateOf(true) }
        var traceError by remember(animeId) { mutableStateOf<String?>(null) }
        var retryCount by remember(animeId) { mutableStateOf(0) }
        val latestColor = MaterialTheme.colorScheme.primary
        val nodeColor = MaterialTheme.colorScheme.outline
        val lineColor = MaterialTheme.colorScheme.outlineVariant

        LaunchedEffect(animeId, retryCount) {
            traceLoading = true
            traceError = null
            try {
                // 仓库已按 changedAt 倒序返回，不去重、不截断历史记录。
                events = withContext(Dispatchers.IO) {
                    app.animeStatusEventRepository.timelineDesc(animeId)
                }
            } catch (e: CancellationException) {
                // 关闭弹窗或切换番剧时正常取消，不当作加载失败。
                throw e
            } catch (e: Exception) {
                traceError = "加载状态历史失败，请重试"
            } finally {
                traceLoading = false
            }
        }

        AlertDialog(
            onDismissRequest = onDismiss,
            // 固定宽度，避免加载提示和时间轴列表的宽度不同。
            modifier = Modifier.width(320.dp),
            title = { Text("状态历史") },
            text = {
                // 所有状态共用固定高度；窄屏或横屏时仍遵守父布局约束。
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).height((LocalConfiguration.current.screenHeightDp * .48f).dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        traceLoading -> Text("正在加载状态历史…")
                        traceError != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(traceError.orEmpty(), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { retryCount++ }) { Text("重试") }
                        }
                        events.isEmpty() -> Text("暂无状态变化记录")
                        else -> LazyColumn(
                            // 列表填满预留区域，记录增多时只滚动，不改变弹窗大小。
                            modifier = Modifier.fillMaxSize()
                        ) {
                        itemsIndexed(events, key = { _, event -> event.id }) { index, event ->
                            val isLatest = index == 0
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        // 竖线连接各节点，首尾收口；节点高度随文字区域自适应。
                                        val x = 6.dp.toPx()
                                        val y = 10.dp.toPx()
                                        val startY = if (isLatest) y else 0f
                                        val endY = if (index == events.lastIndex) y else size.height
                                        if (endY > startY) {
                                            drawLine(
                                                color = lineColor,
                                                start = Offset(x, startY),
                                                end = Offset(x, endY),
                                                strokeWidth = 2.dp.toPx()
                                            )
                                        }
                                        drawCircle(
                                            color = if (isLatest) latestColor else nodeColor,
                                            radius = 4.dp.toPx(),
                                            center = Offset(x, y)
                                        )
                                    }
                                    .padding(start = 24.dp, bottom = 20.dp)
                            ) {
                                Text(
                                    text = event.status.toDetailZhStatus() + if (isLatest) "（最新）" else "",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isLatest) latestColor else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatDate(event.changedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        }
                    }
                }
            },
            confirmButton = {
                // 原关闭按钮曾被注释；现在提供显式关闭入口。
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        )
}

/** 选择菜单不会写库；只有确认按钮才触发软删除。 */
@Composable
internal fun AnimeDeleteConfirmation(busy: Boolean, canConfirm: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    OtakuNeutralAlertDialog(onDismissRequest = { if (!busy) onCancel() },
        title = { Text("确认删除番剧？") },
        text = { Text("确定要删除该番剧吗？\n删除后将不会在正常列表中显示。") },
        dismissButton = { TextButton(enabled = !busy, onClick = onCancel, modifier = Modifier.testTag("edit_delete_cancel")) { Text("取消", color = if (busy) MaterialTheme.colorScheme.onSurface.copy(alpha = .38f) else otakuDialogPalette().title) } },
        confirmButton = { TextButton(enabled = !busy && canConfirm, onClick = onConfirm, modifier = Modifier.testTag("edit_delete_confirm")) {
            Text(if (busy) "删除中…" else "确认删除", color = MaterialTheme.colorScheme.error)
        } })
}

@Composable
private fun StatusMenuItem(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        onClick = onClick
    )
}

internal fun String.toDetailZhStatus(): String = when (this) {
    "plan" -> "想看"
    "watching" -> "在看"
    "completed" -> "看完"
    "dropped" -> "弃番"
    else -> this
}

// OTK-16 原内联编辑注释归档（已迁移至独立编辑页，不再执行旧写入逻辑）。
// ---------- Edit states ----------
// dialogs
// series picker dialog
// 保存标题、简介和标签；失败时保留编辑模式和输入内容，便于重试。
// 在启动后台写入前固定本次提交的数据，避免异步读取可变的编辑状态。
// 顶部负责进入编辑和保存；取消操作移至底部。
// 编辑模式操作区：删除 + 取消；保存由顶部按钮执行。
// 复用原顶部取消行为，退出编辑并恢复未保存的字段。
// ---------- 系列卡片 ----------
// ---------- 添加标签弹窗 ----------


// OTK-20：原详情页面布局说明（历史记录，非当前布局）：
// - 顶部：状态下拉菜单（移动到 想看/在看/看完/弃番）
// - 顶部：编辑↔保存；保存成功后退出编辑模式（旧版，现独立编辑路由）
// - 编辑模式下：底部提供删除（软删除 + 二次确认）和取消（回滚未保存内容）（旧版；删除迁至详情更多菜单）
// - 信息顺序：标题、标签、简介、添加时间、系列
//   - 无系列：显示“添加到系列”按钮（现进入编辑页，保存才写入）
//   - 有系列：显示系列名；要修改系列必须进入编辑模式
// ---------- Load states ---------- 已迁至 AnimeDetailSession。
// status menu / saving flags：状态菜单局部保存，写入标记由会话管理。
// ✅ 必须在 TopAppBar 使用之前定义（旧 changeStatus 局部函数，已迁至会话）。
// tint = OtakuPrimary（旧返回按钮注释，现跟随主题）。
// ① 状态下拉（放顶部）：现移至头部信息区。
// 顶部负责进入编辑和保存；取消操作移至底部（旧行为，现进入独立编辑页）。
// 窄屏和大字体将编辑入口也放进更多菜单，避免挤压标题与状态历史入口。
// OTK-20：统一将编辑入口放进更多菜单。
// 1) 标题 / 2) 标签 / 3) 简介 / 4) 添加时间 / 5) 系列：旧信息顺序归档。
// 原状态历史弹窗关闭按钮：TextButton(onClick = { showTraceCard = false }) { Text("关闭") }
