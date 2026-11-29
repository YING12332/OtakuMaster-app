package com.example.otakumaster.ui.screens.home.components

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.R
import com.example.otakumaster.data.query.AnimeQueryParams
import com.example.otakumaster.data.query.AnimeScope
import com.example.otakumaster.data.query.AnimeStatus
import com.example.otakumaster.ui.components.cover.OtakuAnimeCover
import com.example.otakumaster.ui.components.cover.OtakuCoverFormat
import com.example.otakumaster.ui.components.cover.OtakuCoverType
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import com.example.otakumaster.ui.screens.home.model.HomeBrowseKey
import com.example.otakumaster.ui.screens.home.model.HomeBrowseCriteria
import com.example.otakumaster.ui.screens.home.model.HomeCategoryBrowseState
import com.example.otakumaster.ui.screens.home.model.rememberHomeCategoryFeedState
import com.example.otakumaster.core.search.SearchRange
import com.example.otakumaster.ui.screens.home.search.HomeSearchItem
import com.example.otakumaster.ui.screens.home.search.HomeSearchPresentation
import com.example.otakumaster.utils.CopyToClipboard.copyTextToClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.withContext

/**
 * Step 4-1：支持 folded 折叠
 * - folded=false：全部显示为单番卡片
 * - folded=true：有 seriesId 的合并为系列卡片；无 seriesId 仍单番显示
 *
 * OTK-07 D3：查询快照、局部宽度网格、长文本安全。
 * 保留旧调用方式；正式展示样式由 OTK-10 完成。
 * OTK-07 D3.5-B：接入公共渐变占位封面，保持查询及交互不变。
 * scrollableHeader 仅由外层决定是否传入，不创建嵌套滚动容器。
 * G-R1：新增 stickyHeader 单一 LazyColumn 分支，网格使用自适应的等宽行，
 * 纵向列表使用独立 LazyListState；旧 LazyGridState 调用方式保留供独立旧组件使用。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeAnimeList(
    selectedTab: AnimeStatusTab,
    query: String,
    folded: Boolean,
    gridState: LazyGridState,
    onAnimeClick: (String) -> Unit,
    onSeriesClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
    gridSpacing: androidx.compose.ui.unit.Dp = 10.dp,
    scrollableHeader: (@Composable () -> Unit)? = null,
    refreshKey: Int = 0,
    displayMode: HomeLibraryDisplayMode = HomeLibraryDisplayMode.Grid,
    sortMode: HomeLibrarySort = HomeLibrarySort.Recent,
    gridRowsState: LazyListState? = null,
    listState: LazyListState? = null,
    pinnedControls: (@Composable () -> Unit)? = null,
    categoryBrowseState: HomeCategoryBrowseState? = null
) {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val animeRepo = remember(app) { app.animeRepository }
    val seriesRepo = remember(app) { app.animeSeriesRepository }

    // 查询参数（tab + keyword），保留原有查询及排序口径。
    val params = remember(selectedTab, query, sortMode) {
        AnimeQueryParams(
            scope = if (selectedTab == AnimeStatusTab.ALL) AnimeScope.ALL else AnimeScope.BY_STATUS,
            status = if (selectedTab == AnimeStatusTab.ALL) null else selectedTab.toAnimeStatus(),
            keyword = query.trim().ifBlank { null },
            sortField = sortMode.field,
            sortDirection = sortMode.direction
        )
    }
    var retry by remember { mutableStateOf(0) }

    // 每次条件改变创建独立请求状态容器。旧协程只能写入旧容器，
    // 即使 A→B→A 快速切换也不会把旧结果当成新结果。
    // 同条件重新查询保留最近成功的列表，避免刷新导致滚动位置收缩。
    // 切换搜索/分类/折叠时不复用其他条件的结果。
    val lastContent = remember(params, folded, app) { mutableStateOf<HomeGridResult.Content?>(null) }
    val requestState = remember(params, folded, retry, refreshKey, app) {
        mutableStateOf<HomeGridResult>(lastContent.value?.copy(isRefreshing = true, refreshFailed = false) ?: HomeGridResult.Loading)
    }
    val result = requestState.value

    // 拉取 DB + 组装 uiItems；数量和内容一次性发布。
    LaunchedEffect(requestState) {
        try {
            val snapshot = withContext(Dispatchers.IO) {
                val list = animeRepo.list(params)
                coroutineContext.ensureActive()
                val withSeriesDist = list.mapNotNull { it.seriesId?.takeIf { id -> id.isNotBlank() } }.distinct().size
                val withoutSeries = list.count { it.seriesId.isNullOrBlank() }
                val built = buildHomeListItems(list, folded, sortMode) { seriesId ->
                    coroutineContext.ensureActive()
                    seriesRepo.getActiveById(seriesId)?.name
                }
                HomeGridResult.Content(built, list.size, withSeriesDist + withoutSeries)
            }
            coroutineContext.ensureActive()
            lastContent.value = snapshot
            requestState.value = snapshot
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            Log.e("OtakuHomeLibrary", "番剧库查询失败", e)
            requestState.value = lastContent.value?.copy(isRefreshing = false, refreshFailed = true) ?: HomeGridResult.Error
        }
    }

    // OTK-08 D：沿用原有按请求隔离及取消保护，不在手势拖动中查询。
    // 正式首页将查询反馈与真实作品位置交给同一共享头部协调器。
    if (categoryBrowseState != null && gridRowsState != null && listState != null &&
        scrollableHeader != null && pinnedControls != null) {
        HomeLibraryFeed(result, if (displayMode == HomeLibraryDisplayMode.Grid) gridRowsState else listState,
            displayMode, selectedTab, query, onAnimeClick, onSeriesClick, modifier, contentPadding,
            gridSpacing, scrollableHeader, pinnedControls, onRetry = { retry++ },
            categoryBrowseState = categoryBrowseState,
            browseCriteria = HomeBrowseCriteria(query.trim(), folded, sortMode))
        return
    }

    if (gridRowsState != null && listState != null) {
        // G-R1：共享头部、吸顶控件、作品行在同一个 LazyColumn 内，
        // 搜索和状态工具始终只有一份，滚动时不重建或重挂载输入框。
        val activeState = if (displayMode == HomeLibraryDisplayMode.Grid) gridRowsState else listState
        // 加载/首次失败时临时状态只保留头部折叠程度，不让短反馈把已恢复的真实作品行索引压缩。
        val feedbackListState = remember(activeState, requestState) {
            LazyListState(
                firstVisibleItemIndex = if (pinnedControls != null && activeState.firstVisibleItemIndex >= 1) 1 else 0,
                firstVisibleItemScrollOffset = if (activeState.firstVisibleItemIndex == 0)
                    activeState.firstVisibleItemScrollOffset else 0
            )
        }
        val renderedState = if (result is HomeGridResult.Content) activeState else feedbackListState
        val criteria = params to folded
        val appliedGridCriteria = remember(gridRowsState, app) { mutableStateOf(criteria) }
        val appliedListCriteria = remember(listState, app) { mutableStateOf(criteria) }
        val applied = if (displayMode == HomeLibraryDisplayMode.Grid) appliedGridCriteria else appliedListCriteria
        LaunchedEffect(activeState, criteria, result is HomeGridResult.Content) {
            if (result is HomeGridResult.Content && applied.value != criteria) {
                val pinned = pinnedControls != null && (feedbackListState.firstVisibleItemIndex >= 1 || activeState.firstVisibleItemIndex >= 1)
                activeState.scrollToItem(if (pinned && scrollableHeader != null) 1 else 0)
                applied.value = criteria
            }
        }
        HomeLibraryFeed(result, renderedState, displayMode, selectedTab, query,
            onAnimeClick, onSeriesClick, modifier, contentPadding, gridSpacing,
            scrollableHeader, pinnedControls, onRetry = { retry++ })
        return
    }

    // 以下保留旧 LazyVerticalGrid 调用分支，兼容未使用 G-R1 吸顶框架的旧组件。
    // 自适应列数：GridCells.Adaptive 使用 LazyGrid 实际约束及 padding，
    // 普通手机优先接近已确认草图的双列；大字体或窄窗口自然降为单列。
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val minCellWidth = 156.dp * fontScale
    val spacing = gridSpacing.coerceAtLeast(0.dp)

    // E/G：加载或失败时使用临时控制器，避免短反馈列表将真实浏览位置压回顶部。
    // 内容成功后恢复外层持有的 gridState；数据变化导致项目消失时仍由 LazyGrid 正常校正。
    val feedbackGridState = rememberLazyGridState()
    val activeGridState = if (result is HomeGridResult.Content) gridState else feedbackGridState

    // UI：空/加载/错误；始终保留同一个滚动容器及可选头部。
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = minCellWidth),
        state = activeGridState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalArrangement = Arrangement.spacedBy(spacing)
    ) {
        if (scrollableHeader != null) {
            item(key = "home_header", span = { GridItemSpan(maxLineSpan) }) {
                scrollableHeader()
            }
        }
        when (result) {
            HomeGridResult.Loading -> item(key = "home_loading", span = { GridItemSpan(maxLineSpan) }) {
                HomeGridFeedback("加载中…", loading = true)
            }
            HomeGridResult.Error -> item(key = "home_error", span = { GridItemSpan(maxLineSpan) }) {
                HomeGridFeedback("加载失败，请重试", onRetry = { retry++ })
            }
            is HomeGridResult.Content -> {
                // 顶部数量统计，跟随列表滚动。
                // 原 seriesCount 实际是分组数（含独立番剧），不是全库系列数。
                item(key = "home_counts", span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "番剧 ${result.animeCount} 部 · 分组 ${result.groupCount} 个",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (result.refreshFailed) {
                            Text("刷新失败，当前显示上次查询结果", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { retry++ }) { Text("重试") }
                        }
                        if (result.isRefreshing) {
                            Text("正在刷新…", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (result.items.isEmpty()) {
                    item(key = "home_empty", span = { GridItemSpan(maxLineSpan) }) {
                        HomeGridFeedback(
                            if (selectedTab == AnimeStatusTab.ALL && query.isBlank()) "暂无番剧" else "没有符合条件的番剧"
                        )
                    }
                } else {
                    // Grid 渲染两种 item；真实 ID + 类型前缀保证键稳定。
                    items(result.items, key = { it.key }) { item ->
                        when (item) {
                            is HomeListItem.Anime -> AnimeCard(
                                title = item.anime.title,
                                stableKey = item.anime.id,
                                sub = item.anime.currentStatus.toZhStatus(),
                                onClick = { onAnimeClick(item.anime.id) },
                                context = context
                            )
                            is HomeListItem.Series -> SeriesCard(
                                title = item.seriesName,
                                stableKey = item.seriesId,
                                sub = "共 ${item.count} 部",
                                onClick = { onSeriesClick(item.seriesId) },
                                context = context
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 正式页面与 F/G-R1 Preview 共用的滚动及卡片渲染。
 * Compose 2024.04.01 的 LazyColumn 支持 stickyHeader；不依赖较新 LazyGrid stickyHeader API。
 * 自适应网格由等宽行组成，每行只组合可见单元；List 模式一行一个作品。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeLibraryFeed(
    result: HomeGridResult,
    state: LazyListState,
    displayMode: HomeLibraryDisplayMode,
    selectedTab: AnimeStatusTab,
    query: String,
    onAnimeClick: (String) -> Unit,
    onSeriesClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(bottom = 12.dp),
    gridSpacing: androidx.compose.ui.unit.Dp = 10.dp,
    scrollableHeader: (@Composable () -> Unit)? = null,
    pinnedControls: (@Composable () -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    categoryBrowseState: HomeCategoryBrowseState? = null,
    browseCriteria: HomeBrowseCriteria? = null,
    searchPresentation: HomeSearchPresentation? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceAtLeast(1f)
    val layoutDirection = LocalLayoutDirection.current
    val spacing = gridSpacing.coerceAtLeast(0.dp)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val innerWidth = (maxWidth - contentPadding.calculateLeftPadding(layoutDirection) -
            contentPadding.calculateRightPadding(layoutDirection)).coerceAtLeast(0.dp)
        val minCellWidth = 156.dp * fontScale
        val columns = if (displayMode == HomeLibraryDisplayMode.List) 1 else
            ((innerWidth + spacing) / (minCellWidth + spacing)).toInt().coerceAtLeast(1)
        // 极矮窗口至少留出一小段正文；仅在物理空间不足时允许吸顶区内部滚动。
        val controlsMaxHeight = (maxHeight - minOf(48.dp, maxHeight / 3f)).coerceAtLeast(0.dp)
        val controlsScroll = rememberScrollState()
        // OTK-09 E/G：新搜索直接使用轻量卡片数据；旧 Preview 和调用方仍兼容原实体。
        val searchResult = searchPresentation?.displayed
        val cards = remember(result, searchResult) {
            if (searchResult != null) searchResult.items.map { item ->
                when (item) {
                    is HomeSearchItem.Anime -> HomeFeedCard(item.key, item.record.id, item.displayTitle,
                        item.record.currentStatus.toZhStatus(), false, item.highlightRanges)
                    is HomeSearchItem.Series -> HomeFeedCard(item.key, item.seriesId, item.displayTitle,
                        "共 ${item.count} 部", true, item.highlightRanges)
                }
            } else (result as? HomeGridResult.Content)?.items.orEmpty().map { item ->
                when (item) {
                    is HomeListItem.Anime -> HomeFeedCard(item.key, item.anime.id, item.displayTitle,
                        item.anime.currentStatus.toZhStatus(), false)
                    is HomeListItem.Series -> HomeFeedCard(item.key, item.seriesId, item.displayTitle,
                        "共 ${item.count} 部", true)
                }
            }
        }
        val rows = remember(cards, columns) { cards.chunked(columns) }
        val currentContent = result is HomeGridResult.Content && (searchPresentation?.ready != false)
        val pinnedKey = "home_library_controls"
        val managed = categoryBrowseState != null && browseCriteria != null &&
            scrollableHeader != null && pinnedControls != null
        val rowKeys = remember(rows) { rows.map { row -> row.map { it.key } } }
        val feedState = if (managed) {
            rememberHomeCategoryFeedState(categoryBrowseState!!, HomeBrowseKey(selectedTab, displayMode),
                browseCriteria!!, rowKeys, columns, result is HomeGridResult.Content,
                if (result == HomeGridResult.Error) "home_error" else "home_loading",
                captureAnchors = currentContent)
        } else state

        // OTK-08 D：仅在分类取得新内容后轻量淡入；输入框、头部、工具及列表容器不参与。
        // 同分类搜索、排序、刷新不触发分类切换动画。
        val bodyAlpha = remember { Animatable(1f) }
        var lastShownTab by remember { mutableStateOf(selectedTab) }
        LaunchedEffect(managed, selectedTab, currentContent) {
            bodyAlpha.snapTo(1f)
            if (managed && currentContent && lastShownTab != selectedTab) {
                lastShownTab = selectedTab
                bodyAlpha.snapTo(.65f)
                bodyAlpha.animateTo(1f, tween(150))
            }
        }
        val bodyFade = if (managed) Modifier.graphicsLayer { alpha = bodyAlpha.value } else Modifier
        val cardFade = if (searchPresentation?.stale == true && (searchPresentation.showProgress || searchPresentation.failed))
            Modifier.graphicsLayer { alpha = .55f } else Modifier
        // 条件变化时保留已吸顶状态；不让短 Loading 项把搜索栏跳回头部下面。
        // 不复用其他查询条件的数据；切换网格/列表使用各自滚动控制器。
        // OTK-09 例外：明确标注的旧结果只用于暂时显示，不允许点击或记录正文锚点。
        val pinIndex = if (scrollableHeader == null) 0 else 1
        val pinWhenLoading = remember(feedState, result is HomeGridResult.Loading) {
            !managed && result is HomeGridResult.Loading && pinnedControls != null && feedState.firstVisibleItemIndex >= pinIndex
        }
        // 短列表/空列表也能滚到搜索栏吸顶，不必人为追加整屏空白。
        // 只计算共享头部之后的内容高度；实际测量后用尾部 Spacer 补足最小滚动范围。
        val enableTail = scrollableHeader != null && pinnedControls != null
        val bodyKeys = remember(result, rowKeys, columns, displayMode, pinnedControls != null) {
            buildList<String> {
                if (pinnedControls != null) add(pinnedKey)
                when (result) {
                    HomeGridResult.Loading -> add("home_loading")
                    HomeGridResult.Error -> add("home_error")
                    is HomeGridResult.Content -> {
                        add("home_counts")
                        if (rows.isEmpty()) add("home_empty")
                        else rows.forEach { add("${displayMode.name}_row_${it.first().key}") }
                    }
                }
            }
        }
        val bodyTarget = with(density) {
            (maxHeight.roundToPx() - contentPadding.calculateBottomPadding().roundToPx()).coerceAtLeast(0)
        }
        // 先给予足够滚动范围，再根据可见项实测精确收回多余空间。
        // 条件变化时不让短反馈把已吸顶的工具栏强行拉回顶部卡片下方。
        var tailHeight by remember(feedState, bodyKeys, bodyTarget, enableTail, result, innerWidth, fontScale, spacing,
            searchPresentation?.showProgress, searchPresentation?.failed, searchPresentation?.stale) {
            mutableIntStateOf(if (enableTail) bodyTarget else 0)
        }
        LaunchedEffect(feedState, bodyKeys, bodyTarget, enableTail, result, innerWidth, fontScale, spacing,
            searchPresentation?.showProgress, searchPresentation?.failed, searchPresentation?.stale) {
            if (!enableTail) return@LaunchedEffect
            val keys = bodyKeys.toHashSet()
            val measured = HashMap<Any, Int>()
            var enough = false
            snapshotFlow { feedState.layoutInfo.visibleItemsInfo.map { it.key to it.size } }.collect { visible ->
                if (!enough) {
                    visible.forEach { (key, size) -> if (key in keys) measured[key] = size }
                    val knownHeight = measured.values.sumOf { it.toLong() }
                    if (knownHeight >= bodyTarget.toLong()) {
                        tailHeight = 0
                        enough = true // 长列表无需继续为每个作品累计尺寸。
                        measured.clear()
                    } else if (measured.size == keys.size) {
                        tailHeight = (bodyTarget.toLong() - knownHeight).coerceAtLeast(0L).toInt()
                    }
                }
            }
        }
        LazyColumn(state = feedState, modifier = Modifier.fillMaxSize().testTag("home_library_feed"),
            contentPadding = contentPadding) {
            if (scrollableHeader != null) item(key = "home_header", contentType = "header") { scrollableHeader() }
            if (pinnedControls != null) stickyHeader(key = pinnedKey, contentType = "controls") {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                    .testTag("home_pinned_controls").heightIn(max = controlsMaxHeight)
                    .verticalScroll(controlsScroll).padding(bottom = spacing / 2f)) {
                    pinnedControls()
                }
            }
            when (result) {
                HomeGridResult.Loading -> item(key = "home_loading") {
                    HomeGridFeedback(if (searchPresentation?.request?.keyword?.isNotEmpty() == true) "正在搜索…" else "加载中…", loading = true)
                }
                HomeGridResult.Error -> item(key = "home_error") {
                    HomeGridFeedback(searchPresentation?.errorMessage ?: "加载失败，请重试", onRetry = onRetry)
                }
                is HomeGridResult.Content -> {
                    // 顶部数量统计，跟随列表滚动。分组数不是实际系列总数。
                    item(key = "home_counts", contentType = "counts") {
                        Column(bodyFade.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(searchPresentation?.countsText ?: "番剧 ${result.animeCount} 部 · 分组 ${result.groupCount} 个",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (searchPresentation?.failed == true) {
                                Text(searchPresentation.errorMessage, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error)
                                if (onRetry != null) TextButton(onClick = onRetry) { Text("重试") }
                            } else if (searchPresentation?.stale == true && searchPresentation.showProgress) {
                                Text(searchPresentation.progressMessage, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (result.refreshFailed) {
                                Text("刷新失败，当前显示上次查询结果", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error)
                                if (onRetry != null) TextButton(onClick = onRetry) { Text("重试") }
                            }
                            if (result.isRefreshing) Text("正在刷新…", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (rows.isEmpty()) item(key = "home_empty") {
                        Box(bodyFade.fillMaxWidth()) {
                            HomeGridFeedback(searchPresentation?.emptyMessage ?: if (selectedTab == AnimeStatusTab.ALL && query.isBlank()) "暂无番剧" else "没有符合条件的番剧")
                        }
                    } else {
                        lazyListItems(rows, key = { row -> "${displayMode.name}_row_${row.first().key}" },
                            contentType = { displayMode.name }) { row ->
                            Row(bodyFade.then(cardFade).fillMaxWidth().padding(bottom = spacing), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                row.forEach { item ->
                                    // 行的首项作为稳定 key；内部按真实作品 ID 保持封面及点击对象稳定。
                                    androidx.compose.runtime.key(item.key) {
                                        Box(Modifier.weight(1f)) {
                                            HomeTextCard(item.title, item.id, item.sub, item.isSeries,
                                                { if (item.isSeries) onSeriesClick(item.id) else onAnimeClick(item.id) },
                                                context, displayMode, item.highlights, enabled = currentContent)
                                        }
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            if (enableTail) item(key = "home_minimum_scroll_tail", contentType = "tail") {
                Spacer(Modifier.height(with(density) { tailHeight.toDp() }))
            }
        }
        // 深处浏览时数量行可能已滚出，慢刷新/失败仍需有可见的反馈和重试入口。
        // 仅在旧结果暂留且数量行不可见时显示临时浮层，不占布局高度，不移动共享头部。
        if (searchPresentation?.stale == true && (searchPresentation.showProgress || searchPresentation.failed)) {
            val countsVisible by remember(feedState) {
                derivedStateOf {
                    val info = feedState.layoutInfo
                    val controlsBottom = info.visibleItemsInfo.firstOrNull { it.key == pinnedKey }
                        ?.let { it.offset + it.size } ?: info.viewportStartOffset
                    info.visibleItemsInfo.any { it.key == "home_counts" &&
                        it.offset + it.size > maxOf(controlsBottom, info.viewportStartOffset) &&
                        it.offset < info.viewportEndOffset }
                }
            }
            if (!countsVisible) Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).testTag("home_search_transient_feedback"),
                shape = RoundedCornerShape(16.dp), tonalElevation = 3.dp
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (searchPresentation.failed) searchPresentation.errorMessage else searchPresentation.progressMessage,
                        modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall,
                        color = if (searchPresentation.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    if (searchPresentation.failed && onRetry != null) TextButton(onClick = onRetry) { Text("重试") }
                }
            }
        }
        LaunchedEffect(feedState, result is HomeGridResult.Loading, pinWhenLoading) {
            if (pinWhenLoading) feedState.scrollToItem(pinIndex)
        }
    }
}

/** 正式搜索及旧实体列表共享的卡片显示字段，不含数据库实体。 */
private data class HomeFeedCard(val key: String, val id: String, val title: String, val sub: String,
                                val isSeries: Boolean, val highlights: List<SearchRange> = emptyList())

/** 查询结果不可拆分发布；取消不是错误。 */
sealed interface HomeGridResult {
    object Loading : HomeGridResult
    object Error : HomeGridResult
    data class Content(
        val items: List<HomeListItem>,
        val animeCount: Int,
        val groupCount: Int,
        val isRefreshing: Boolean = false,
        val refreshFailed: Boolean = false
    ) : HomeGridResult
}

@Composable
private fun HomeGridFeedback(message: String, loading: Boolean = false, onRetry: (() -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (loading) CircularProgressIndicator(modifier = Modifier.size(28.dp))
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onRetry != null) TextButton(onClick = onRetry) { Text("重试") }
    }
}

/** ---------- UI 卡片 ---------- */

@Composable
private fun AnimeCard(
    title: String,
    stableKey: String,
    sub: String,
    onClick: () -> Unit,
    context: Context,
    displayMode: HomeLibraryDisplayMode = HomeLibraryDisplayMode.Grid
) {
    HomeTextCard(title, stableKey, sub, false, onClick, context, displayMode)
}

@Composable
private fun SeriesCard(
    title: String,
    stableKey: String,
    sub: String,
    onClick: () -> Unit,
    context: Context,
    displayMode: HomeLibraryDisplayMode = HomeLibraryDisplayMode.Grid
) {
    HomeTextCard(title, stableKey, sub, true, onClick, context, displayMode)
}

/**
 * 同一网格内统一两行标题与一行状态空间，不按原始标题长度增高。
 * 通过 minLines 预留实际字体行高，避免固定海报比例裁切大字体。
 * 长按仍复制完整标题；省略仅影响显示。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeTextCard(
    title: String,
    stableKey: String,
    sub: String,
    isSeries: Boolean,
    onClick: () -> Unit,
    context: Context,
    displayMode: HomeLibraryDisplayMode = HomeLibraryDisplayMode.Grid,
    highlights: List<SearchRange> = emptyList(),
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    ElevatedCard(
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier.fillMaxWidth()
            .testTag("home_item_${if (isSeries) "series" else "anime"}_$stableKey")
            // 原方案：.clickable { onClick() }；保留 combinedClickable 以支持长按复制。
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onLongClick = { if (title.isNotBlank()) copyTextToClipboard(context, title) },
                onClick = onClick
            )
    ) {
        if (displayMode == HomeLibraryDisplayMode.List) {
            // G-R1：垂直列表每行一项，左侧 3:4 封面，右侧两行标题及状态；极窄时缩小装饰封面。
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val coverWidth = minOf(64.dp, maxWidth * .30f)
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OtakuAnimeCover(title = title, stableKey = stableKey,
                        format = OtakuCoverFormat.Portrait,
                        coverType = if (isSeries) OtakuCoverType.Series else OtakuCoverType.Anime,
                        modifier = Modifier.width(coverWidth), shape = RoundedCornerShape(10.dp))
                    HomeCardInformation(title, sub, isSeries, Modifier.weight(1f), compact = true, highlights = highlights)
                }
            }
        } else {
            // 顶部封面：统一 16:9 比例，使用作品 ID 保持渐变配色稳定。
            // 首字符由公共组件提取；不依赖网络图片，也不修改原始名称。
            OtakuAnimeCover(
                title = title,
                stableKey = stableKey,
                format = OtakuCoverFormat.Landscape,
                coverType = if (isSeries) OtakuCoverType.Series else OtakuCoverType.Anime,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(
                    topStart = 15.dp,
                    topEnd = 15.dp,
                    bottomStart = 0.dp,
                    bottomEnd = 0.dp
                )
            )
            HomeCardInformation(title, sub, isSeries, Modifier.fillMaxWidth(), highlights = highlights)
        }
    }
}

@Composable
private fun HomeCardInformation(title: String, sub: String, isSeries: Boolean,
                                modifier: Modifier = Modifier, compact: Boolean = false,
                                highlights: List<SearchRange> = emptyList()) {
    // 封面与信息区独立布局，长标题不会挤压封面。
    Column(
        modifier = modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 10.dp)
    ) {
        if (highlights.isNotEmpty()) HomeSearchHighlightedText(title, highlights)
        else Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isSeries) {
                androidx.compose.foundation.layout.Spacer(Modifier.width(4.dp))
                Icon(painter = painterResource(id = R.drawable.ic_series), contentDescription = "系列",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
            }
        }
    }
}


/** ---------- Tab -> AnimeStatus ---------- */
private fun AnimeStatusTab.toAnimeStatus(): AnimeStatus {
    return when (this) {
        AnimeStatusTab.ALL -> error("ALL 不应转换为 AnimeStatus（scope=ALL 时 status 必须为 null）")
        AnimeStatusTab.PLAN -> AnimeStatus.PLAN
        AnimeStatusTab.WATCHING -> AnimeStatus.WATCHING
        AnimeStatusTab.COMPLETED -> AnimeStatus.COMPLETED
        AnimeStatusTab.DROPPED -> AnimeStatus.DROPPED
    }
}

private fun String.toZhStatus(): String = when (this) {
    "plan" -> "想看"
    "watching" -> "在看"
    "completed" -> "看完"
    "dropped" -> "弃番"
    else -> this
}
