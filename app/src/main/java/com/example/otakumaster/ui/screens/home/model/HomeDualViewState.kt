package com.example.otakumaster.ui.screens.home.model

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** 首页内部内容视图，不是一级导航路由，也不是番剧展示方式。 */
enum class HomeView {
    Library,
    Memories
}

/** 番剧库内部展示方式。G-R1 提前实现基础 List；OTK-10 继续完善持久化与卡片。 */
enum class HomeLibraryDisplayMode {
    Grid,
    List
}

/** 独立管理首页视图选择；切换时不触碰番剧库状态。 */
@Stable
class HomeViewSelection internal constructor(initialView: HomeView) {
    var selectedView by mutableStateOf(initialView)
        private set

    fun select(view: HomeView) {
        if (selectedView != view) selectedView = view
    }

    companion object {
        /** 使用稳定枚举名称保存；未知值安全回退到番剧库。 */
        val Saver: Saver<HomeViewSelection, String> = Saver(
            save = { it.selectedView.name },
            restore = { name ->
                HomeViewSelection(
                    HomeView.entries.firstOrNull { it.name == name } ?: HomeView.Library
                )
            }
        )
    }
}

/**
 * 首页双视图状态聚合器。
 *
 * library 复用 C2 的 HomeState，而不是重新持有搜索与分类。
 * 三个滚动控制器分别服务于网格、垂直番剧列表、回忆列表。
 * G-R1 的网格改用 LazyColumn 行状态；原 LazyGridState 仅保留给旧独立组件。
 * 不保存数据库实体、不持有 Context，也不执行查询或导航。
 */
@Stable
class HomeDualViewState internal constructor(
    private val selection: HomeViewSelection,
    val library: HomeState,
    val libraryGridState: LazyGridState,
    val libraryListState: LazyListState,
    val memoriesListState: LazyListState,
    private val memoriesAvailable: Boolean,
    // G-R1：Compose 1.6 的 LazyColumn stickyHeader 承载网格行。保留旧 gridState 兼容旧组件。
    val libraryGridRowsState: LazyListState = LazyListState(),
    // OTK-08 D：正式首页共享头部及十组分类浏览锚点；旧控制器继续兼容旧调用。
    val categoryBrowseState: HomeCategoryBrowseState = HomeCategoryBrowseState()
) {
    val selectedView: HomeView
        get() = if (memoriesAvailable) selection.selectedView else HomeView.Library

    fun selectView(view: HomeView) {
        if (view == HomeView.Library || memoriesAvailable) selection.select(view)
    }
}

/**
 * 在 HomeScreen 顶层无条件调用，不要放入 AnimatedContent 或 when 分支。
 * 每个子状态使用自己的 Saver，聚合器只负责提供统一访问入口。
 *
 * memoriesAvailable 表示正式回忆业务是否可用，而不是当前是否显示回忆。
 * 当前生产接入前保持 false，Preview 或未来真实回忆接入时可设为 true。
 * 不可用时暂时屏蔽已恢复的回忆选择，但不清除番剧库条件。
 */
@Composable
fun rememberHomeDualViewState(
    initialLibraryState: HomeUiState = HomeUiState(),
    initialView: HomeView = HomeView.Library,
    memoriesAvailable: Boolean = false
): HomeDualViewState {
    val selection = rememberSaveable(saver = HomeViewSelection.Saver) {
        HomeViewSelection(initialView)
    }
    val library = rememberHomeState(initialLibraryState)
    val libraryGridState = rememberLazyGridState()
    val libraryGridRowsState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val memoriesListState = rememberLazyListState()
    val categoryBrowseState = rememberHomeCategoryBrowseState()

    return remember(selection, library, libraryGridState, libraryListState, memoriesListState, memoriesAvailable, libraryGridRowsState, categoryBrowseState) {
        HomeDualViewState(
            selection = selection,
            library = library,
            libraryGridState = libraryGridState,
            libraryListState = libraryListState,
            memoriesListState = memoriesListState,
            memoriesAvailable = memoriesAvailable,
            libraryGridRowsState = libraryGridRowsState,
            categoryBrowseState = categoryBrowseState
        )
    }
}
