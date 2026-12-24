package com.example.otakumaster.ui.screens.detail

import com.example.otakumaster.ui.components.action.MenuAction
import com.example.otakumaster.ui.components.action.OtakuActionMenu
import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.itemsIndexed as indexedListItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import com.example.otakumaster.ui.glass.GlassStyle
import com.example.otakumaster.ui.glass.OtakuGlassSurface
import com.example.otakumaster.ui.screens.home.components.LocalHomeGlassCards
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.data.query.SeriesTextEntryRecord
import com.example.otakumaster.ui.components.cover.OtakuAnimeCover
import com.example.otakumaster.ui.components.cover.OtakuCoverFormat
import com.example.otakumaster.ui.components.cover.OtakuCoverType
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderGeometry
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderPhysicsConfig
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderState
import com.example.otakumaster.ui.navigation.slider.OtakuSliderSnapMode
import com.example.otakumaster.ui.navigation.slider.navigationSliderGesture
import com.example.otakumaster.ui.navigation.slider.rememberOtakuNavigationSliderState
import com.example.otakumaster.ui.screens.add.SeriesManageDeleteDialog
import com.example.otakumaster.ui.screens.add.SeriesManageRenameDialog
import com.example.otakumaster.ui.screens.home.components.HomeSeriesDistributionBar
import com.example.otakumaster.ui.screens.home.components.HomeTextCard
import com.example.otakumaster.ui.screens.home.components.homeStatusCapsulePalette
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.utils.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

internal enum class SeriesDetailView { Works, Traces }

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SeriesDetailScreen(
    navController: NavHostController,
    seriesId: String
) {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val entry = owner as? NavBackStackEntry
    val session = remember(owner, seriesId) {
        ViewModelProvider(owner).get("series_detail_$seriesId", SeriesDetailSession::class.java)
    }

    var resumed by remember(entry) {
        mutableStateOf(entry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true)
    }
    var managementBusy by remember { mutableStateOf(false) }
    var showEditDialog by rememberSaveable(seriesId) { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable(seriesId) { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }
    var selectedViewName by rememberSaveable(seriesId) { mutableStateOf(SeriesDetailView.Works.name) }
    var displayModeName by rememberSaveable(seriesId) { mutableStateOf(HomeLibraryDisplayMode.Grid.name) }
    // 宽屏作品网格、作品列表及痕迹列表分别保留滚动锚点。
    val worksGridState = rememberLazyGridState()
    val worksListState = rememberLazyListState()
    val tracesListState = rememberLazyListState()
    // 手机端共用一个纵向 LazyColumn；作品与痕迹分别保存滚动锚点，切换时恢复各自位置。
    // 状态放在布局分支外，切换到宽屏再返回时也不会丢失。
    val mobileDetailListState = rememberLazyListState()
    val mobileWorksScrollIndex = rememberSaveable(seriesId) { mutableIntStateOf(0) }
    val mobileWorksScrollOffset = rememberSaveable(seriesId) { mutableIntStateOf(0) }
    val hasMobileWorksScrollPosition = rememberSaveable(seriesId) { mutableStateOf(false) }
    val mobileTracesScrollIndex = rememberSaveable(seriesId) { mutableIntStateOf(0) }
    val mobileTracesScrollOffset = rememberSaveable(seriesId) { mutableIntStateOf(0) }
    val hasMobileTracesScrollPosition = rememberSaveable(seriesId) { mutableStateOf(false) }
    // 手机端顶部简介/吸顶胶囊的折叠状态由两个列表共享，避免切换视图时突然回到页面顶部。
    val mobileHeaderCollapsed = rememberSaveable(seriesId) { mutableStateOf(false) }

    val selectedView = SeriesDetailView.entries.firstOrNull { it.name == selectedViewName }
        ?: SeriesDetailView.Works
    val displayMode = HomeLibraryDisplayMode.entries.firstOrNull { it.name == displayModeName }
        ?: HomeLibraryDisplayMode.Grid

    DisposableEffect(entry, session, seriesId, app) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    resumed = true
                    session.refresh(app, seriesId)
                }
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        if (entry == null) session.refresh(app, seriesId) else entry.lifecycle.addObserver(observer)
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

    val canAct = session.canAct && resumed && !managementBusy
    LaunchedEffect(canAct) { if (!canAct) moreExpanded = false }
    BackHandler(enabled = session.busy || managementBusy) { /* 等待当前写入或安全删除操作完成 */ }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 沿用系列详情原有 840dp 宽屏门槛；宽屏时标题栏只属于左侧作品列。
        val wide = maxWidth >= 840.dp
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                if (!wide) {
                    SeriesDetailTopBar(
                        busy = session.busy || managementBusy,
                        canAct = canAct,
                        moreExpanded = moreExpanded,
                        onBack = { navController.popBackStack() },
                        onMoreExpandedChange = { moreExpanded = it },
                        onEdit = { showEditDialog = true },
                        onDelete = { showDeleteDialog = true },
                        testTag = "series_detail_top_bar"
                    )
                }
            }
        ) { innerPadding ->
            Box(
                Modifier.padding(innerPadding).fillMaxSize()
            ) {
                val snapshot = session.snapshot
                if (wide) {
                    SeriesDetailWideLayout(
                        modifier = Modifier.fillMaxSize(),
                        topBar = {
                            SeriesDetailTopBar(
                                busy = session.busy || managementBusy,
                                canAct = canAct,
                                moreExpanded = moreExpanded,
                                onBack = { navController.popBackStack() },
                                onMoreExpandedChange = { moreExpanded = it },
                                onEdit = { showEditDialog = true },
                                onDelete = { showDeleteDialog = true },
                                testTag = "series_detail_wide_top_bar"
                            )
                        },
                        worksContent = { paneModifier ->
                            if (snapshot == null) {
                                SeriesDetailLoadingContent(
                                    session = session,
                                    onRetry = { session.refresh(app, seriesId) },
                                    modifier = paneModifier
                                )
                            } else {
                                SeriesWorksPane(
                                    snapshot = snapshot,
                                    displayMode = displayMode,
                                    onDisplayModeChange = { displayModeName = it.name },
                                    selectedView = selectedView,
                                    onViewChange = { selectedViewName = it.name },
                                    showViewSwitcher = false,
                                    canAct = canAct,
                                    listState = worksListState,
                                    gridState = worksGridState,
                                    context = context,
                                    onAnimeClick = { id ->
                                        navController.navigate(AppRoute.AnimeDetail.create(id)) { launchSingleTop = true }
                                    },
                                    modifier = paneModifier
                                )
                            }
                        },
                        tracesContent = { paneModifier ->
                            if (snapshot == null) {
                                Spacer(paneModifier)
                            } else {
                                SeriesTracesPane(
                                    snapshot = snapshot,
                                    includeSeriesHeader = false,
                                    selectedView = selectedView,
                                    onViewChange = { selectedViewName = it.name },
                                    canAct = canAct,
                                    listState = tracesListState,
                                    onAdd = { session.openTrace() },
                                    onEdit = { session.openTrace(it) },
                                    onDelete = { session.askDeleteTrace(it) },
                                    modifier = paneModifier
                                )
                            }
                        }
                    )
                } else if (snapshot == null) {
                    SeriesDetailLoadingContent(
                        session = session,
                        onRetry = { session.refresh(app, seriesId) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    SeriesMobileDetailFeed(
                        snapshot = snapshot,
                        selectedView = selectedView,
                        onViewChange = { selectedViewName = it.name },
                        displayMode = displayMode,
                        onDisplayModeChange = { displayModeName = it.name },
                        canAct = canAct,
                        listState = mobileDetailListState,
                        worksScrollIndex = mobileWorksScrollIndex,
                        worksScrollOffset = mobileWorksScrollOffset,
                        hasWorksScrollPosition = hasMobileWorksScrollPosition,
                        tracesScrollIndex = mobileTracesScrollIndex,
                        tracesScrollOffset = mobileTracesScrollOffset,
                        hasTracesScrollPosition = hasMobileTracesScrollPosition,
                        headerCollapsedState = mobileHeaderCollapsed,
                        onAnimeClick = { id ->
                            navController.navigate(AppRoute.AnimeDetail.create(id)) { launchSingleTop = true }
                        },
                        onAddTrace = { session.openTrace() },
                        onEditTrace = { session.openTrace(it) },
                        onDeleteTrace = { session.askDeleteTrace(it) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (snapshot != null && session.error != null) {
                    Row(
                        Modifier.align(Alignment.TopCenter).fillMaxWidth()
                            .padding(top = if (wide) 64.dp else 0.dp)
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("刷新失败，当前显示上次资料", Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { session.refresh(app, seriesId) }) { Text("重试") }
                    }
                } else if (snapshot != null && session.refreshing) {
                    androidx.compose.material3.LinearProgressIndicator(
                        Modifier.align(Alignment.TopCenter).fillMaxWidth()
                            .padding(top = if (wide) 64.dp else 0.dp)
                    )
                }
            }
        }
    }

    val currentSeries = session.snapshot?.series
    if (showEditDialog && currentSeries != null) {
        SeriesManageRenameDialog(
            repo = app.animeSeriesRepository,
            id = seriesId,
            initialName = currentSeries.name,
            onDismiss = { showEditDialog = false },
            onSaved = { newName ->
                session.updateSeriesName(newName)
                showEditDialog = false
                Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
            },
            onBusyChanged = { managementBusy = it }
        )
    }
    if (showDeleteDialog && currentSeries != null) {
        SeriesManageDeleteDialog(
            repo = app.animeSeriesRepository,
            id = seriesId,
            initialName = currentSeries.name,
            onDismiss = { showDeleteDialog = false },
            onDeleted = { _ ->
                session.markDeleted()
                showDeleteDialog = false
            },
            onBusyChanged = { managementBusy = it }
        )
    }

    val draft = session.traceDraft
    if (draft != null) {
        val selectedTitle = session.snapshot?.animeList?.firstOrNull { it.id == session.selectedAnimeId }?.title
        AnimeTraceEditor(
            draft = draft,
            busy = session.busy,
            canAct = session.canAct && resumed,
            refreshFailed = session.error != null,
            onText = session::updateTrace,
            onToggleFullscreen = session::toggleTraceFullscreen,
            onDismiss = session::dismissTraceEditor,
            onCancel = session::closeTrace,
            onSave = { session.saveTrace(app, seriesId) },
            saveAllowed = selectedTitle != null,
            extraContent = {
                if (draft.original == null) {
                    SeriesTraceAnimePicker(
                        animeList = session.snapshot?.animeList.orEmpty(),
                        selectedAnimeId = session.selectedAnimeId,
                        enabled = session.canAct && resumed,
                        onSelected = session::selectTraceAnime
                    )
                } else {
                    Text(
                        text = "所属番剧 · ${selectedTitle ?: "已不属于当前系列"}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().testTag("series_trace_edit_owner")
                    )
                }
            }
        )
    }
    if (session.traceToDelete != null) {
        DetailDeleteConfirmation(
            subject = "痕迹",
            tagPrefix = "series_trace_delete",
            busy = session.busy,
            canConfirm = session.canAct && resumed,
            onCancel = session::closeTraceDelete,
            onConfirm = { session.deleteTrace(app, seriesId) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeriesDetailTopBar(
    busy: Boolean,
    canAct: Boolean,
    moreExpanded: Boolean,
    onBack: () -> Unit,
    onMoreExpandedChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    testTag: String
) {
    TopAppBar(
        modifier = Modifier.detailBar().testTag(testTag),
        title = {
            Text("系列详情", fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        },
        navigationIcon = {
            IconButton(enabled = !busy, onClick = onBack) {
                Icon(Icons.Default.ArrowBackIosNew, contentDescription = "返回")
            }
        },
        actions = {
            Box {
                IconButton(enabled = canAct, onClick = { onMoreExpandedChange(true) }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
                }
                OtakuActionMenu(
                    moreExpanded && canAct,
                    { onMoreExpandedChange(false) },
                    MenuAction("编辑系列", onClick = onEdit),
                    MenuAction("删除系列", destructive = true, onClick = onDelete)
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
internal fun SeriesDetailWideLayout(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit,
    worksContent: @Composable (Modifier) -> Unit,
    tracesContent: @Composable (Modifier) -> Unit
) {
    Row(
        modifier.fillMaxSize().padding(horizontal = 12.dp)
            .testTag("series_detail_wide_panes"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            topBar()
            worksContent(Modifier.weight(1f).fillMaxWidth().testTag("series_detail_wide_works_pane"))
        }
        Box(Modifier.width(1.dp).fillMaxHeight()
            .background(MaterialTheme.colorScheme.outlineVariant))
        tracesContent(Modifier.weight(1.12f).fillMaxHeight().testTag("series_detail_wide_traces_pane"))
    }
}

@Composable
private fun SeriesDetailLoadingContent(
    session: SeriesDetailSession,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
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
            session.loaded -> Text("系列不存在或已删除", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                androidx.compose.material3.CircularProgressIndicator()
                Text("加载中…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}



/**
 * 手机端系列详情的单一纵向滚动区域。
 *
 * 系列简介和状态统计属于普通列表项，会随纵向滚动自然移出屏幕；
 * 系列作品／痕迹切换胶囊使用 LazyColumn stickyHeader，
 * 到达内容视口顶部后持续吸顶。
 *
 * 横向手势只附加在下方列表项目上，不作用于系列简介或切换胶囊；
 * 切换时列表内容跟随手指滑动，松手后通过弹簧进入目标视图。
 * 作品与痕迹分别保存纵向滚动锚点，同时保留同一个 LazyListState 和吸顶头部。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SeriesMobileDetailFeed(
    snapshot: SeriesDetailSnapshot,
    selectedView: SeriesDetailView,
    onViewChange: (SeriesDetailView) -> Unit,
    displayMode: HomeLibraryDisplayMode,
    onDisplayModeChange: (HomeLibraryDisplayMode) -> Unit,
    canAct: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    worksScrollIndex: MutableIntState,
    worksScrollOffset: MutableIntState,
    hasWorksScrollPosition: MutableState<Boolean>,
    tracesScrollIndex: MutableIntState,
    tracesScrollOffset: MutableIntState,
    hasTracesScrollPosition: MutableState<Boolean>,
    onAnimeClick: (String) -> Unit,
    onAddTrace: () -> Unit,
    onEditTrace: (SeriesTextEntryRecord) -> Unit,
    onDeleteTrace: (AnimeTextEntryEntity) -> Unit,
    headerCollapsedState: MutableState<Boolean>? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localHeaderCollapsed = rememberSaveable(snapshot.series.id) { mutableStateOf(false) }
    val sharedHeaderCollapsed = headerCollapsedState ?: localHeaderCollapsed
    val selectedIndex = if (selectedView == SeriesDetailView.Works) 0 else 1
    // 列表拖动与顶部胶囊共用同一份导航滑块状态。
    // 每次手指移动都会直接更新 positionFraction，不等松手后再同步。
    val viewSliderState = rememberOtakuNavigationSliderState(
        initialSelectedIndex = selectedIndex,
        itemCount = 2
    )
    val viewSliderPhysics = remember {
        OtakuNavigationSliderPhysicsConfig(
            stiffness = 520f,
            dampingRatio = .86f,
            snapMode = OtakuSliderSnapMode.VelocityAware
        )
    }

    // 作品与痕迹共用简介和吸顶胶囊，但分别记忆各自列表的滚动锚点。
    // 首次进入另一视图时继承当前锚点，避免切换后简介重新出现、胶囊离开吸顶位置。
    var pendingRestore by remember(snapshot.series.id) {
        mutableStateOf<Pair<Int, Int>?>(null)
    }

    val swipeOffsetPx = remember(snapshot.series.id) { mutableFloatStateOf(0f) }
    val swipeAnimationInProgress = remember(snapshot.series.id) { mutableStateOf(false) }
    val swipeScope = rememberCoroutineScope()

    fun storeScrollPosition(view: SeriesDetailView, position: Pair<Int, Int>) {
        when (view) {
            SeriesDetailView.Works -> {
                worksScrollIndex.intValue = position.first
                worksScrollOffset.intValue = position.second
                hasWorksScrollPosition.value = true
            }
            SeriesDetailView.Traces -> {
                tracesScrollIndex.intValue = position.first
                tracesScrollOffset.intValue = position.second
                hasTracesScrollPosition.value = true
            }
        }
    }

    fun savedScrollPosition(view: SeriesDetailView): Pair<Int, Int> = when (view) {
        SeriesDetailView.Works -> worksScrollIndex.intValue to worksScrollOffset.intValue
        SeriesDetailView.Traces -> tracesScrollIndex.intValue to tracesScrollOffset.intValue
    }

    fun hasSavedScrollPosition(view: SeriesDetailView): Boolean = when (view) {
        SeriesDetailView.Works -> hasWorksScrollPosition.value
        SeriesDetailView.Traces -> hasTracesScrollPosition.value
    }

    fun requestViewChange(target: SeriesDetailView) {
        if (target == selectedView) return

        val currentPosition = listState.firstVisibleItemIndex to
            listState.firstVisibleItemScrollOffset
        storeScrollPosition(selectedView, currentPosition)

        // 顶部简介/吸顶头部是两个列表共享的页面区域，不应分别恢复。
        // 当前列表已经滚过简介时，目标列表即使曾停留在 index 0，也必须至少恢复到吸顶胶囊。
        val headerIsCollapsed = currentPosition.first >= 1
        sharedHeaderCollapsed.value = headerIsCollapsed
        val targetSavedPosition = savedScrollPosition(target)
        val targetPosition = when {
            hasSavedScrollPosition(target) && headerIsCollapsed && targetSavedPosition.first == 0 -> 1 to 0
            hasSavedScrollPosition(target) -> targetSavedPosition
            else -> currentPosition.also { storeScrollPosition(target, it) }
        }

        pendingRestore = targetPosition
        onViewChange(target)
    }

    // 视图切换后恢复目标列表自己的锚点；共享的简介/吸顶头部索引保持一致。
    LaunchedEffect(listState, selectedView, pendingRestore) {
        val targetPosition = pendingRestore ?: return@LaunchedEffect
        listState.scrollToItem(
            index = targetPosition.first.coerceAtLeast(0),
            scrollOffset = targetPosition.second.coerceAtLeast(0)
        )
        pendingRestore = null
    }

    // 顶部折叠状态在两个视图间共享；列表锚点仍分别保存。
    LaunchedEffect(listState, sharedHeaderCollapsed) {
        androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemIndex >= 1 }
            .collect { sharedHeaderCollapsed.value = it }
    }

    // 持续保存当前视图的锚点，支持离开页面或系统重建后的恢复。
    LaunchedEffect(listState, selectedView) {
        androidx.compose.runtime.snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { position ->
            if (pendingRestore == null) {
                storeScrollPosition(selectedView, position)
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val horizontalPadding = 16.dp
        val swipeWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        // 与吸顶胶囊内部轨道保持相同宽度：外层左右各 16dp，胶囊内部再各 4dp。
        val sliderTrackWidthPx = with(density) {
            (maxWidth - horizontalPadding * 2 - 8.dp).toPx()
        }.coerceAtLeast(1f)
        // 与首页 HomeStatusCapsule 一致，滑块左右端各保留 3dp 内边距。
        val sliderEdgePaddingPx = with(density) { 3.dp.toPx() }
        val sliderGeometry = remember(sliderTrackWidthPx, sliderEdgePaddingPx) {
            OtakuNavigationSliderGeometry(
                trackLengthPx = sliderTrackWidthPx,
                sliderLengthPx = ((sliderTrackWidthPx - sliderEdgePaddingPx * 2f) / 2f).coerceAtLeast(1f),
                edgePaddingPx = sliderEdgePaddingPx,
                itemCount = 2
            )
        }
        LaunchedEffect(swipeWidthPx) {
            swipeOffsetPx.floatValue = 0f
            swipeAnimationInProgress.value = false
        }
        val swipeModifier = Modifier.seriesDetailSwipe(
            selectedView = selectedView,
            onViewChange = ::requestViewChange,
            offsetState = swipeOffsetPx,
            widthPx = swipeWidthPx,
            scope = swipeScope,
            animationInProgress = swipeAnimationInProgress,
            sliderState = viewSliderState,
            sliderGeometry = sliderGeometry,
            sliderPhysics = viewSliderPhysics
        )
        val gridSpacing = 12.dp
        val innerWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(0.dp)
        val fontScale = density.fontScale.coerceAtLeast(1f)
        val minCellWidth = 136.dp * fontScale
        val columns = if (displayMode == HomeLibraryDisplayMode.Grid) {
            ((innerWidth + gridSpacing) / (minCellWidth + gridSpacing)).toInt().coerceAtLeast(1)
        } else {
            1
        }
        val workRows = remember(snapshot.animeList, columns) {
            snapshot.animeList.chunked(columns)
        }
        val bodyKeys = remember(snapshot, selectedView, displayMode, columns) {
            buildList<String> {
                when (selectedView) {
                    SeriesDetailView.Works -> {
                        add("series_works_toolbar")
                        if (snapshot.animeList.isEmpty()) {
                            add("series_works_empty")
                        } else if (displayMode == HomeLibraryDisplayMode.Grid) {
                            workRows.forEach { row -> add("series_works_grid_row_${row.first().id}") }
                        } else {
                            snapshot.animeList.forEach { anime -> add("series_works_list_${anime.id}") }
                        }
                    }
                    SeriesDetailView.Traces -> {
                        add("series_trace_header")
                        if (snapshot.traces.isEmpty()) {
                            add("series_trace_empty")
                        } else {
                            snapshot.traces.forEach { record -> add("series_trace_${record.entry.id}") }
                        }
                    }
                }
            }
        }
        val bottomPaddingPx = with(density) { 20.dp.roundToPx() }
        val itemSpacingPx = with(density) { 12.dp.roundToPx() }
        val viewportHeightPx = with(density) { maxHeight.roundToPx() }
        var switcherHeightPx by remember(listState) { mutableStateOf(0) }
        val bodyTargetHeightPx = (
            viewportHeightPx - switcherHeightPx - itemSpacingPx - bottomPaddingPx
        ).coerceAtLeast(0)
        var tailHeightPx by remember(listState, bodyKeys, bodyTargetHeightPx) {
            mutableStateOf(bodyTargetHeightPx)
        }

        // 短系列或空列表也保留足够的滚动范围，使简介能够先滚出屏幕、胶囊随后吸顶。
        // 仅在所有列表项目的实测高度不足以填满视口时补齐尾部空间；长列表不增加空白。
        LaunchedEffect(listState, bodyKeys, bodyTargetHeightPx) {
            if (bodyKeys.isEmpty() || bodyTargetHeightPx <= 0) {
                tailHeightPx = 0
                return@LaunchedEffect
            }
            val expectedKeys: Set<Any> = bodyKeys.toSet()
            val measuredSizes = LinkedHashMap<Any, Int>()
            var enough = false
            androidx.compose.runtime.snapshotFlow {
                listState.layoutInfo.visibleItemsInfo.map { it.key to it.size }
            }.collect { visibleItems ->
                if (enough) return@collect
                visibleItems.forEach { (key, size) ->
                    if (key in expectedKeys) measuredSizes[key] = size
                }
                val measuredHeight = measuredSizes.values.sumOf { it.toLong() }
                if (measuredHeight >= bodyTargetHeightPx.toLong()) {
                    tailHeightPx = 0
                    enough = true
                } else if (measuredSizes.size == expectedKeys.size) {
                    tailHeightPx = (bodyTargetHeightPx - measuredHeight.toInt()).coerceAtLeast(0)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("series_detail_mobile_feed"),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "series_detail_intro", contentType = "series_intro") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 12.dp).padding(horizontal = horizontalPadding)
                        .testTag("series_detail_intro"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SeriesOverview(snapshot)
                }
            }

            stickyHeader(key = "series_detail_view_switcher", contentType = "series_view_switcher") {
                Box(
                    Modifier.fillMaxWidth()
                        .detailStickyBackground()
                        .onSizeChanged { switcherHeightPx = it.height }
                        .padding(horizontal = horizontalPadding, vertical = 4.dp)
                        .testTag("series_view_switcher_sticky")
                ) {
                    SeriesDetailViewSwitcher(
                        worksCount = snapshot.animeList.size,
                        tracesCount = snapshot.traces.size,
                        selected = selectedView,
                        onSelected = ::requestViewChange,
                        sliderState = viewSliderState,
                        sliderGeometry = sliderGeometry,
                        physicsConfig = viewSliderPhysics
                    )
                }
            }

            when (selectedView) {
                SeriesDetailView.Works -> {
                    item(key = "series_works_toolbar", contentType = "series_works_toolbar") {
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                                .then(swipeModifier)
                        ) {
                            SeriesWorksToolbar(
                                count = snapshot.animeList.size,
                                displayMode = displayMode,
                                onDisplayModeChange = onDisplayModeChange
                            )
                        }
                    }
                    if (snapshot.animeList.isEmpty()) {
                        item(key = "series_works_empty", contentType = "series_empty") {
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                                    .then(swipeModifier)
                                    .testTag("series_works_empty")
                            ) {
                                SeriesEmptyState("该系列下暂无番剧", Modifier.fillMaxWidth().padding(vertical = 28.dp))
                            }
                        }
                    } else if (displayMode == HomeLibraryDisplayMode.Grid) {
                        indexedListItems(
                            items = workRows,
                            key = { _, row -> "series_works_grid_row_${row.first().id}" },
                            contentType = { _, _ -> "series_works_grid_row" }
                        ) { _, row ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                                    .then(swipeModifier)
                                    .testTag("series_works_grid_row_${row.first().id}"),
                                horizontalArrangement = Arrangement.spacedBy(gridSpacing)
                            ) {
                                row.forEach { anime ->
                                    Box(Modifier.weight(1f)) {
                                        SeriesAnimeCard(anime, displayMode, context, enabled = canAct) {
                                            onAnimeClick(anime.id)
                                        }
                                    }
                                }
                                repeat((columns - row.size).coerceAtLeast(0)) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        listItems(
                            items = snapshot.animeList,
                            key = { "series_works_list_${it.id}" },
                            contentType = { "series_works_list_item" }
                        ) { anime ->
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                                    .then(swipeModifier)
                                    .testTag("series_works_swipe_${anime.id}")
                            ) {
                                SeriesAnimeCard(anime, displayMode, context, enabled = canAct) {
                                    onAnimeClick(anime.id)
                                }
                            }
                        }
                    }
                }

                SeriesDetailView.Traces -> {
                    item(key = "series_trace_header", contentType = "series_trace_header") {
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                                .then(swipeModifier)
                        ) {
                            AnimeTraceHeader(
                                count = snapshot.traces.size,
                                enabled = canAct && snapshot.animeList.isNotEmpty(),
                                onAdd = onAddTrace
                            )
                        }
                    }
                    if (snapshot.traces.isEmpty()) {
                        item(key = "series_trace_empty", contentType = "series_empty") {
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                                    .then(swipeModifier)
                                    .testTag("series_trace_empty")
                            ) {
                                SeriesEmptyState("暂无痕迹", Modifier.fillMaxWidth().padding(vertical = 28.dp))
                            }
                        }
                    } else {
                        listItems(
                            items = snapshot.traces,
                            key = { "series_trace_${it.entry.id}" },
                            contentType = { "series_trace_item" }
                        ) { record ->
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                                    .then(swipeModifier)
                                    .testTag("series_trace_swipe_${record.entry.id}")
                            ) {
                                AnimeTraceCard(
                                    item = record.entry,
                                    source = snapshot.series.name,
                                    enabled = canAct,
                                    onEdit = { onEditTrace(record) },
                                    onDelete = { onDeleteTrace(record.entry) },
                                    relatedTitle = record.animeTitle
                                )
                            }
                        }
                    }
                }
            }

            if (tailHeightPx > 0) {
                item(key = "series_detail_scroll_tail", contentType = "series_scroll_tail") {
                    Spacer(
                        Modifier.fillMaxWidth()
                            .height(with(density) { tailHeightPx.toDp() })
                            .then(swipeModifier)
                    )
                }
            }
        }
    }
}

private fun Modifier.seriesDetailSwipe(
    selectedView: SeriesDetailView,
    onViewChange: (SeriesDetailView) -> Unit,
    offsetState: MutableFloatState,
    widthPx: Float,
    scope: CoroutineScope,
    animationInProgress: androidx.compose.runtime.MutableState<Boolean>,
    sliderState: OtakuNavigationSliderState,
    sliderGeometry: OtakuNavigationSliderGeometry,
    sliderPhysics: OtakuNavigationSliderPhysicsConfig
): Modifier = graphicsLayer {
    // 所有可见列表项读取同一偏移量，因此整组列表会跟随手指移动。
    translationX = offsetState.floatValue
}.pointerInput(
    selectedView,
    onViewChange,
    offsetState,
    widthPx,
    scope,
    animationInProgress,
    sliderState,
    sliderGeometry,
    sliderPhysics
) {
    if (widthPx <= 0f || sliderGeometry.travelDistancePx <= 0f) return@pointerInput

    // 列表完整宽度映射到胶囊滑块完整移动距离。
    // 列表向左移动时，胶囊应向右移动，因此增量和速度均反向映射。
    val sliderDeltaScale = sliderGeometry.travelDistancePx / widthPx
    var totalDragPx = 0f
    var dragSession: Long? = null
    var acceptsDrag = false
    var velocityTracker: VelocityTracker? = null

    detectHorizontalDragGestures(
        onDragStart = {
            totalDragPx = 0f
            acceptsDrag = !animationInProgress.value
            if (acceptsDrag) {
                dragSession = sliderState.beginDrag()
                velocityTracker = VelocityTracker()
            }
        },
        onHorizontalDrag = { change, dragAmount ->
            val session = dragSession
            if (acceptsDrag && session != null &&
                sliderState.isDragSessionActive(session)
            ) {
                totalDragPx += dragAmount
                offsetState.floatValue =
                    (offsetState.floatValue + dragAmount).coerceIn(-widthPx, widthPx)
                velocityTracker?.addPosition(change.uptimeMillis, change.position)

                // 列表拖动的每个增量都同步写入顶部胶囊的共享滑块状态。
                sliderState.dragBy(
                    deltaPx = -dragAmount * sliderDeltaScale,
                    geometry = sliderGeometry,
                    session = session
                )
                change.consume()
            }
        },
        onDragEnd = {
            val session = dragSession
            if (acceptsDrag && session != null &&
                sliderState.isDragSessionActive(session)
            ) {
                val releaseVelocity = velocityTracker?.calculateVelocity()?.x
                    ?.takeIf { it.isFinite() } ?: 0f
                val nearestTargetIndex = sliderState.endDrag(
                    scope = scope,
                    geometry = sliderGeometry,
                    releaseVelocityPxPerSecond = -releaseVelocity * sliderDeltaScale,
                    physicsConfig = sliderPhysics,
                    session = session
                )

                // 保留原有列表切换阈值；快速短滑仍由 VelocityAware 吸附处理。
                val threshold = maxOf(64.dp.toPx(), widthPx * .18f)
                val distanceTargetIndex = when {
                    totalDragPx <= -threshold &&
                        selectedView == SeriesDetailView.Works -> 1
                    totalDragPx >= threshold &&
                        selectedView == SeriesDetailView.Traces -> 0
                    else -> null
                }
                val targetIndex = distanceTargetIndex ?: nearestTargetIndex
                if (targetIndex != nearestTargetIndex) {
                    sliderState.animateToIndex(
                        scope = scope,
                        index = targetIndex,
                        physicsConfig = sliderPhysics
                    )
                }
                val targetView = if (targetIndex == 0) {
                    SeriesDetailView.Works
                } else {
                    SeriesDetailView.Traces
                }

                animationInProgress.value = true
                scope.launch {
                    if (targetView != selectedView) {
                        // 松手即刻替换内容，新列表从手指释放时的偏移量继续滑入，
                        // 不再等待旧列表完整退出后才创建目标列表。
                        onViewChange(targetView)
                    }
                    animateSeriesDetailSwipeOffset(offsetState, 0f)
                    animationInProgress.value = false
                }
            } else {
                animationInProgress.value = true
                scope.launch {
                    animateSeriesDetailSwipeOffset(offsetState, 0f)
                    animationInProgress.value = false
                }
            }
            dragSession = null
            velocityTracker = null
        },
        onDragCancel = {
            val session = dragSession
            if (session != null && sliderState.isDragSessionActive(session)) {
                sliderState.cancelDrag(
                    scope = scope,
                    physicsConfig = sliderPhysics,
                    session = session
                )
            }
            dragSession = null
            velocityTracker = null
            if (acceptsDrag) {
                animationInProgress.value = true
                scope.launch {
                    animateSeriesDetailSwipeOffset(offsetState, 0f)
                    animationInProgress.value = false
                }
            }
        }
    )
}

private suspend fun animateSeriesDetailSwipeOffset(
    offsetState: MutableFloatState,
    targetPx: Float
) {
    val animation = Animatable(offsetState.floatValue)
    animation.animateTo(
        targetValue = targetPx,
        animationSpec = spring(
            stiffness = 520f,
            dampingRatio = .86f
        )
    ) {
        offsetState.floatValue = value
    }
}

@Composable
private fun SeriesWorksPane(
    snapshot: SeriesDetailSnapshot,
    displayMode: HomeLibraryDisplayMode,
    onDisplayModeChange: (HomeLibraryDisplayMode) -> Unit,
    selectedView: SeriesDetailView,
    onViewChange: (SeriesDetailView) -> Unit,
    showViewSwitcher: Boolean,
    canAct: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    context: android.content.Context,
    onAnimeClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (displayMode == HomeLibraryDisplayMode.Grid) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 136.dp),
            state = gridState,
            modifier = modifier.testTag("series_works_grid"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "series_works_header", span = { GridItemSpan(maxLineSpan) }) {
                SeriesWorksHeader(snapshot, displayMode, onDisplayModeChange,
                    selectedView, onViewChange, showViewSwitcher)
            }
            if (snapshot.animeList.isEmpty()) {
                item(key = "series_works_empty", span = { GridItemSpan(maxLineSpan) }) {
                    SeriesEmptyState("该系列下暂无番剧", Modifier.fillMaxWidth().padding(vertical = 28.dp))
                }
            } else {
                gridItems(snapshot.animeList, key = { it.id }) { anime ->
                    SeriesAnimeCard(anime, displayMode, context, enabled = canAct) { onAnimeClick(anime.id) }
                }
            }
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier.testTag("series_works_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "series_works_header") {
                SeriesWorksHeader(snapshot, displayMode, onDisplayModeChange,
                    selectedView, onViewChange, showViewSwitcher)
            }
            if (snapshot.animeList.isEmpty()) {
                item(key = "series_works_empty") {
                    SeriesEmptyState("该系列下暂无番剧", Modifier.fillMaxWidth().padding(vertical = 28.dp))
                }
            } else {
                listItems(snapshot.animeList, key = { it.id }) { anime ->
                    SeriesAnimeCard(anime, displayMode, context, enabled = canAct) { onAnimeClick(anime.id) }
                }
            }
        }
    }
}

@Composable
private fun SeriesWorksHeader(
    snapshot: SeriesDetailSnapshot,
    displayMode: HomeLibraryDisplayMode,
    onDisplayModeChange: (HomeLibraryDisplayMode) -> Unit,
    selectedView: SeriesDetailView,
    onViewChange: (SeriesDetailView) -> Unit,
    showViewSwitcher: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SeriesOverview(snapshot)
        if (showViewSwitcher) {
            SeriesDetailViewSwitcher(snapshot.animeList.size, snapshot.traces.size,
                selectedView, onViewChange)
        }
        SeriesWorksToolbar(snapshot.animeList.size, displayMode, onDisplayModeChange)
    }
}

@Composable
private fun SeriesAnimeCard(
    anime: AnimeEntity,
    displayMode: HomeLibraryDisplayMode,
    context: android.content.Context,
    enabled: Boolean,
    onClick: () -> Unit
) {
    CompositionLocalProvider(LocalHomeGlassCards provides detailGlass) {
        HomeTextCard(
            title = anime.title,
            stableKey = anime.id,
            sub = anime.currentStatus.toSeriesZhStatus(),
            isSeries = false,
            onClick = onClick,
            context = context,
            displayMode = displayMode,
            enabled = enabled,
            episode = anime.episode,
            tags = anime.tags
        )
    }
}

@Composable
private fun SeriesTracesPane(
    snapshot: SeriesDetailSnapshot,
    includeSeriesHeader: Boolean,
    selectedView: SeriesDetailView,
    onViewChange: (SeriesDetailView) -> Unit,
    canAct: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onAdd: () -> Unit,
    onEdit: (com.example.otakumaster.data.query.SeriesTextEntryRecord) -> Unit,
    onDelete: (AnimeTextEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = listState,
        modifier = modifier.testTag(if (includeSeriesHeader) "series_traces_mobile" else "series_traces_wide"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (includeSeriesHeader) {
            item(key = "series_trace_intro") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SeriesOverview(snapshot)
                    SeriesDetailViewSwitcher(snapshot.animeList.size, snapshot.traces.size,
                        selectedView, onViewChange)
                }
            }
        }
        item(key = "series_trace_header") {
            AnimeTraceHeader(count = snapshot.traces.size,
                enabled = canAct && snapshot.animeList.isNotEmpty(), onAdd = onAdd)
        }
        if (snapshot.traces.isEmpty()) {
            item(key = "series_trace_empty") {
                SeriesEmptyState("暂无痕迹", Modifier.fillMaxWidth().padding(vertical = 28.dp))
            }
        } else {
            listItems(snapshot.traces, key = { "series_trace_${it.entry.id}" }) { record ->
                AnimeTraceCard(
                    item = record.entry,
                    source = snapshot.series.name,
                    enabled = canAct,
                    onEdit = { onEdit(record) },
                    onDelete = { onDelete(record.entry) },
                    relatedTitle = record.animeTitle
                )
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun SeriesOverview(snapshot: SeriesDetailSnapshot) {
    DetailOverview {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SeriesIntro(snapshot)
            SeriesStatusSummary(snapshot)
        }
    }
}

@Composable
internal fun SeriesIntro(snapshot: SeriesDetailSnapshot) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val coverWidth = (maxWidth * .34f).coerceIn(minOf(88.dp, maxWidth * .38f), 156.dp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (maxWidth < 300.dp) 10.dp else 16.dp),
            verticalAlignment = Alignment.Top
        ) {
            OtakuAnimeCover(
                title = snapshot.series.name,
                stableKey = snapshot.series.id,
                format = OtakuCoverFormat.DetailPortrait,
                coverType = OtakuCoverType.Series,
                modifier = Modifier.width(coverWidth).testTag("series_detail_cover")
            )
            Column(Modifier.weight(1f).padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(snapshot.series.name, style = if (detailGlass) MaterialTheme.typography.headlineSmall
                    else MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("series_detail_name"))
                Text("共 ${snapshot.animeList.size} 部番剧",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("series_detail_count"))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesStatusSummary(snapshot: SeriesDetailSnapshot) {
    val distribution = snapshot.distribution
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("series_status_summary")) {
        HomeSeriesDistributionBar(distribution, Modifier.fillMaxWidth())
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SeriesStatusCount(AnimeStatusTab.PLAN, "想看", distribution.plan)
            SeriesStatusCount(AnimeStatusTab.WATCHING, "在看", distribution.watching)
            SeriesStatusCount(AnimeStatusTab.COMPLETED, "看完", distribution.completed)
            SeriesStatusCount(AnimeStatusTab.DROPPED, "弃番", distribution.dropped)
            if (distribution.unknown > 0) SeriesStatusCount(null, "未知", distribution.unknown)
        }
    }
}

@Composable
private fun SeriesStatusCount(tab: AnimeStatusTab?, label: String, count: Int) {
    val dotColor = if (tab == null) MaterialTheme.colorScheme.onSurfaceVariant
        else homeStatusCapsulePalette(tab).background
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Text("$label $count", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun SeriesDetailViewSwitcher(
    worksCount: Int,
    tracesCount: Int,
    selected: SeriesDetailView,
    onSelected: (SeriesDetailView) -> Unit,
    modifier: Modifier = Modifier,
    sliderState: OtakuNavigationSliderState? = null,
    sliderGeometry: OtakuNavigationSliderGeometry? = null,
    physicsConfig: OtakuNavigationSliderPhysicsConfig? = null
) {
    val selectedIndex = if (selected == SeriesDetailView.Works) 0 else 1
    val scope = rememberCoroutineScope()
    val internalSliderState = rememberOtakuNavigationSliderState(
        initialSelectedIndex = selectedIndex,
        itemCount = 2
    )
    val activeSliderState = sliderState ?: internalSliderState
    val physics = physicsConfig ?: remember {
        OtakuNavigationSliderPhysicsConfig(
            stiffness = 520f,
            dampingRatio = .86f,
            snapMode = OtakuSliderSnapMode.VelocityAware
        )
    }

    LaunchedEffect(activeSliderState, selectedIndex) {
        activeSliderState.synchronizeSelection(
            scope = scope,
            index = selectedIndex,
            physicsConfig = physics
        )
    }
    DisposableEffect(activeSliderState) {
        onDispose { activeSliderState.resetToSelection() }
    }

    val density = LocalDensity.current
    val touchHeight = 48.dp
    val trackHeight = 38.dp
    val sliderHeight = 32.dp
    BoxWithConstraints(modifier.fillMaxWidth().height(touchHeight)) {
        val trackWidthPx = with(density) { (maxWidth - 8.dp).toPx() }.coerceAtLeast(1f)
        val edgePaddingPx = with(density) { 3.dp.toPx() }
        val localGeometry = remember(trackWidthPx, edgePaddingPx) {
            OtakuNavigationSliderGeometry(
                trackLengthPx = trackWidthPx,
                sliderLengthPx = ((trackWidthPx - edgePaddingPx * 2f) / 2f).coerceAtLeast(1f),
                edgePaddingPx = edgePaddingPx,
                itemCount = 2
            )
        }
        val geometry = sliderGeometry ?: localGeometry
        val itemWidth = with(density) { geometry.sliderLengthPx.toDp() }
        val touchHeightPx = with(density) { touchHeight.toPx() }

        Box(
            Modifier.padding(horizontal = 4.dp).fillMaxWidth().height(touchHeight)
                .navigationSliderGesture(
                    scope = scope,
                    sliderState = activeSliderState,
                    geometry = geometry,
                    orientation = Orientation.Horizontal,
                    crossAxisStartPx = 0f,
                    crossAxisLengthPx = touchHeightPx,
                    selectedIndex = selectedIndex,
                    enabled = true,
                    physicsConfig = { physics },
                    onTargetSelected = { index ->
                        val target = if (index == 0) SeriesDetailView.Works else SeriesDetailView.Traces
                        if (target != selected) onSelected(target)
                    }
                )
        ) {
            val scheme = MaterialTheme.colorScheme
            val track = Modifier.align(Alignment.Center).fillMaxWidth().height(trackHeight)
            // 手势、整页横滑与视觉滑块仍然使用同一套位移和点击区域。
            val thumb = Modifier.align(Alignment.CenterStart)
                .graphicsLayer { translationX = activeSliderState.offsetPx(geometry) }
                .width(itemWidth).height(sliderHeight).testTag("series_view_slider")
            if (detailGlass) {
                OtakuGlassSurface(track, GlassStyle.Regular, CircleShape, exportSurface = true) {
                    Box(Modifier.fillMaxSize().background(scheme.surface.copy(alpha = .44f)))
                    OtakuGlassSurface(thumb, GlassStyle.Clear, CircleShape) {
                        Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = .20f)))
                    }
                }
            } else {
                Box(track.clip(CircleShape).background(scheme.surfaceVariant)
                    .border(.5.dp, scheme.outlineVariant, CircleShape))
                Box(thumb.clip(CircleShape).background(scheme.primary.copy(alpha = .20f)))
            }

            Row(Modifier.fillMaxSize()) {
                SeriesDetailView.entries.forEachIndexed { index, view ->
                    val isSelected = selected == view
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab
                            ) {
                                if (activeSliderState.targetIndex != index || activeSliderState.isDragging) {
                                    activeSliderState.animateToIndex(scope, index, physics)
                                }
                                if (view != selected) onSelected(view)
                            }
                            .semantics { this.selected = isSelected }
                            .testTag(
                                if (view == SeriesDetailView.Works) "series_view_works"
                                else "series_view_traces"
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (view == SeriesDetailView.Works) {
                                "系列作品 $worksCount"
                            } else {
                                "痕迹 $tracesCount"
                            },
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeriesWorksToolbar(
    count: Int,
    displayMode: HomeLibraryDisplayMode,
    onDisplayModeChange: (HomeLibraryDisplayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("系列作品", style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text("$count 部", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(if (detailGlass) 20.dp else 12.dp))
                .background(if (detailGlass) detailReadingColor() else MaterialTheme.colorScheme.surfaceVariant)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SeriesDisplayModeButton(
                mode = HomeLibraryDisplayMode.Grid,
                selected = displayMode == HomeLibraryDisplayMode.Grid,
                onClick = { onDisplayModeChange(HomeLibraryDisplayMode.Grid) }
            )
            SeriesDisplayModeButton(
                mode = HomeLibraryDisplayMode.List,
                selected = displayMode == HomeLibraryDisplayMode.List,
                onClick = { onDisplayModeChange(HomeLibraryDisplayMode.List) }
            )
        }
    }
}

@Composable
private fun SeriesDisplayModeButton(
    mode: HomeLibraryDisplayMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isSelected = selected
    val background by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
        animationSpec = androidx.compose.animation.core.tween(OtakuMotion.SelectionChange),
        label = "series_display_${mode.name}"
    )
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(9.dp)).background(background)
            .clickable(interactionSource = remember { MutableInteractionSource() },
                indication = null, onClick = onClick)
            .semantics { this.selected = isSelected }
            .testTag(if (mode == HomeLibraryDisplayMode.Grid) "series_display_grid" else "series_display_list"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (mode == HomeLibraryDisplayMode.Grid) Icons.Default.GridView
                else Icons.AutoMirrored.Filled.ViewList,
            contentDescription = if (mode == HomeLibraryDisplayMode.Grid) "网格展示" else "列表展示",
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SeriesTraceAnimePicker(
    animeList: List<AnimeEntity>,
    selectedAnimeId: String?,
    enabled: Boolean,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedTitle = animeList.firstOrNull { it.id == selectedAnimeId }?.title
    Row(
        Modifier.fillMaxWidth().testTag("series_trace_anime_picker"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("所属番剧", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            TextButton(
                onClick = { expanded = true },
                enabled = enabled && animeList.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .testTag("series_trace_anime_select")
            ) {
                Text(selectedTitle ?: "请选择番剧", modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DetailDropdownMenu(expanded = expanded && enabled,
                onDismissRequest = { expanded = false }, modifier = Modifier.widthIn(min = 180.dp)) {
                animeList.forEach { anime ->
                    DropdownMenuItem(
                        text = { Text(anime.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        onClick = { expanded = false; onSelected(anime.id) },
                        modifier = Modifier.testTag("series_trace_anime_option_${anime.id}")
                    )
                }
            }
        }
    }
    LaunchedEffect(enabled) { if (!enabled) expanded = false }
}

@Composable
private fun SeriesEmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun String.toSeriesZhStatus(): String = when (this) {
    "plan" -> "想看"
    "watching" -> "在看"
    "completed" -> "看完"
    "dropped" -> "弃番"
    else -> "未知状态"
}
