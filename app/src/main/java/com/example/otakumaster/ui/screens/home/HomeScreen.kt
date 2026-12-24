package com.example.otakumaster.ui.screens.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.screens.home.components.HomeSearchLibraryFeed
import com.example.otakumaster.data.preferences.HomePreferences
import com.example.otakumaster.ui.screens.home.model.HomeUiState
import com.example.otakumaster.ui.screens.home.model.HomeSortFilterSettings
import com.example.otakumaster.ui.screens.home.model.HomeTagFilter
import com.example.otakumaster.data.repository.HomeSearchRepository
import com.example.otakumaster.ui.screens.home.search.HomeSearchSession
import androidx.lifecycle.ViewModelProvider
import com.example.otakumaster.ui.screens.home.search.HomeSearchRequest
import com.example.otakumaster.ui.screens.home.search.homeSearchPresentation
import com.example.otakumaster.ui.screens.home.search.rememberHomeSearchController
import com.example.otakumaster.ui.screens.home.components.HomeLibraryControls
import com.example.otakumaster.ui.screens.home.components.HomeRandomAnimeAction
import com.example.otakumaster.ui.screens.home.components.HomeRandomAnimeDialog
import com.example.otakumaster.ui.screens.home.model.HomeRandomSession
import com.example.otakumaster.ui.screens.home.layout.HomeDualViewLayout
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaper
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.screens.home.model.rememberHomeDualViewState
import com.example.otakumaster.ui.screens.home.model.rememberHomeStatisticsState

@Composable
fun HomeScreen(
    navController: NavHostController,
    homeEntry: NavBackStackEntry,
    wallpaper: HomeWallpaper? = null
) {
    val app = LocalContext.current.applicationContext as OtakuMasterApp
    // 保持 Repository 实例稳定，避免 Compose 重组时
// 重新创建统计状态及重复启动 Room Flow 查询。
    val repo = remember(app) {
        app.animeRepository
    }
    // 保存列表的滚动位置，必须提升到 HomeScreen 的级别
    // 搜索框的输入内容、状态按钮的状态、折叠按钮状态均由 C2/D4 统一持有。
    // 排序按钮状态：原计划 OTK-12；G-R1 提前接入基础排序，OTK-12 仍负责高级筛选。
    // 原有固定 55dp / 45dp 容器已取消，由实际内容测量。
    // OTK-10：仅在首次创建且无 Saver 恢复值时使用长期展示偏好。
    val preferences = remember(app) { HomePreferences(app) }
    val initialLibrary = remember(preferences) {
        val settings = preferences.readSortFilter()
        HomeUiState(displayMode = preferences.readDisplayMode(), folded = preferences.readFolded(),
            sortMode = settings.sort, tagFilter = settings.filter)
    }
    val homeState = rememberHomeDualViewState(initialLibraryState = initialLibrary, memoriesAvailable = false)
    val library = homeState.library
    val applied by homeEntry.savedStateHandle.getStateFlow(HOME_SORT_FILTER_APPLIED, false).collectAsState()
    val appliedSettings = if (applied) preferences.readSortFilter() else HomeSortFilterSettings(library.sortMode, library.tagFilter)
    LaunchedEffect(applied) {
        if (applied) {
            library.applySortFilter(preferences.readSortFilter())
            homeEntry.savedStateHandle[HOME_SORT_FILTER_APPLIED] = false
        }
    }
    fun applyTags(filter: HomeTagFilter) {
        val settings = HomeSortFilterSettings(library.sortMode, filter)
        library.applySortFilter(settings)
        preferences.saveSortFilter(settings)
    }
    var statisticsRetry by remember { mutableStateOf(0) }
    val statistics by rememberHomeStatisticsState(repo, statisticsRetry)
    // OTK-09 G：搜索源独立于原有统计；关键词、展示方式、主题和 IME 不重建观察。
    val searchRepo = remember(app) { HomeSearchRepository(app.database) }
    val observe = remember(searchRepo) { searchRepo::observeRecords }
    // OTK-12：导航到排序筛选页再返回时，复用同一首页返回栈内的成功标题快照。
    val searchSession = remember(homeEntry) { ViewModelProvider(homeEntry)[HomeSearchSession::class.java] }
    val prepareRecords = remember(searchSession) { searchSession::prepare }
    val request = remember(library.query, library.selectedTab, library.folded, appliedSettings) {
        HomeSearchRequest.fromRaw(library.query, library.selectedTab, library.folded, appliedSettings.sort, appliedSettings.filter)
    }
    val searchController = rememberHomeSearchController(observe, searchSession.index, request, prepareRecords)
    val presentation = homeSearchPresentation(searchController, request)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, searchController) {
        // 组合首次进入本身会查询；只有后续 resume 才额外刷新（详情返回、前后台切换）。
        var hasResumed = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (hasResumed) {
                    // Room 已自动监听三张表；恢复页面时保留显式刷新兜底，不由搜索输入触发。
                    // OTK-12：现同时观察第四张痕迹表。
                    searchController?.refresh()
                    statisticsRetry++
                }
                hasResumed = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // OTK-14：会话不属于可能被 LazyColumn 回收的头部按钮。
    val randomSession = remember(homeEntry) { ViewModelProvider(homeEntry)[HomeRandomSession::class.java] }
    val randomController = remember(randomSession, repo) { randomSession.controller(repo) }
    val randomState by randomController.state.collectAsState()
    var homeResumed by remember(homeEntry) { mutableStateOf(homeEntry.lifecycle.currentState == Lifecycle.State.RESUMED) }
    DisposableEffect(homeEntry, randomController) {
        val observer = LifecycleEventObserver { _, _ ->
            homeResumed = homeEntry.lifecycle.currentState == Lifecycle.State.RESUMED
            if (homeResumed) randomController.resume()
        }
        homeEntry.lifecycle.addObserver(observer)
        onDispose { homeEntry.lifecycle.removeObserver(observer) }
    }

    HomeDualViewLayout(
        wallpaper = wallpaper,
        selectedView = homeState.selectedView,
        statistics = statistics,
        onViewChange = homeState::selectView,
        modifier = Modifier.fillMaxSize(),
        onRetryStatistics = { statisticsRetry++ },
        libraryControls = { _ ->
            // 原有背景调试代码保留为注释：
            // .background(Color.LightGray)
            // .background(Color.Gray)
            //                sortLabel = sortLabel,
            //                sortOptions = listOf("最近更新", "最近观看", "名称 A-Z"),
            //                onSortSelected = { sortLabel = it }
            HomeLibraryControls(library,
                onAddAnimeClick = { navController.navigate(AppRoute.AddAnime.route) },
                onAddSeriesClick = { navController.navigate(AppRoute.AddSeries.route) },
                onDisplayModeChanged = preferences::saveDisplayMode,
                onFoldedChanged = preferences::saveFolded,
                onOpenSortFilter = {
                    navController.navigate(AppRoute.HomeSortFilter.route) { launchSingleTop = true }
                })
            // OTK-08 D：正式列表由 categoryBrowseState 协调；不再让工具栏异步滚动旧控制器。
        },
        headerAction = { HomeRandomAnimeAction(onClick = randomController::open) },
        libraryContent = { info, header, controls ->
            HomeSearchLibraryFeed(
                presentation = presentation,
                state = if (library.displayMode == HomeLibraryDisplayMode.Grid)
                    homeState.libraryGridRowsState else homeState.libraryListState,
                displayMode = library.displayMode,
                browseState = homeState.categoryBrowseState,
                onAnimeClick = { animeId -> navController.navigate(AppRoute.AnimeDetail.create(animeId)) },
                onSeriesClick = { seriesId -> navController.navigate(AppRoute.SeriesDetail.create(seriesId)) },
                // 边距由列表与浮层共享，二者使用同一套布局宽度。
                gridSpacing = info.gridSpacing,
                scrollableHeader = header,
                pinnedControls = controls,
                onRetry = { searchController?.retry() },
                onRemoveTag = { applyTags(library.tagFilter.remove(it)) },
                onClearTags = { applyTags(HomeTagFilter.of(mode = library.tagFilter.mode)) }
            )
        }
        // OTK-37 完成真实回忆内容后再传入 memoriesContent 并启用 memoriesAvailable。
    )
    // 弹窗在头部和列表之外；只有首页 RESUMED 且会话未暂时隐藏时才显示。
    randomState?.takeIf { homeResumed && !it.hidden }?.let { state ->
        HomeRandomAnimeDialog(state, onClose = randomController::close,
            onNext = randomController::nextOrRetry,
            onDetail = {
                randomController.openDetail { id ->
                    navController.navigate(AppRoute.AnimeDetail.create(id)) { launchSingleTop = true }
                }
            })
    }
}
