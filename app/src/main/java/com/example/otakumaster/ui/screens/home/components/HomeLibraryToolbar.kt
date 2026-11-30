package com.example.otakumaster.ui.screens.home.components

import android.annotation.SuppressLint
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.otakumaster.R
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.ui.theme.OtakuTheme
import kotlinx.coroutines.launch

/** 正式页面与交互 Preview 共用搜索、分类及工具栏。 */
@Composable
fun HomeLibraryControls(
    library: HomeState,
    onAddAnimeClick: () -> Unit,
    onAddSeriesClick: () -> Unit,
    modifier: Modifier = Modifier,
    gridRowsState: LazyListState? = null,
    listState: LazyListState? = null,
    onDisplayModeChanged: (HomeLibraryDisplayMode) -> Unit = {},
    onOpenSortFilter: (() -> Unit)? = null,
    onFoldedChanged: (Boolean) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    fun toggleDisplayMode() {
        val fromGrid = library.displayMode == HomeLibraryDisplayMode.Grid
        val current = if (fromGrid) gridRowsState else listState
        val target = if (fromGrid) listState else gridRowsState
        // 第一次切换另一种展示方式时，若当前已经吸顶，则不要让顶部卡片突然弹回。
        // 已经浏览过的目标模式仍恢复其独立位置，不覆盖其滚动锚点。
        val keepPinned = current != null && target != null && current.firstVisibleItemIndex >= 1 &&
            target.firstVisibleItemIndex == 0 && target.firstVisibleItemScrollOffset == 0
        val mode = if (fromGrid) HomeLibraryDisplayMode.List else HomeLibraryDisplayMode.Grid
        library.updateDisplayMode(mode)
        // OTK-10：只有明确点击展示按钮时才保存长期偏好；不从 Preview 或重组写入。
        onDisplayModeChanged(mode)
        if (keepPinned && target != null) scope.launch { target.scrollToItem(1) }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HomeSearchRow(library.query, library::updateQuery, onAddAnimeClick, onAddSeriesClick)
        HomeLibraryToolbar(library.selectedTab, library::updateSelectedTab, library.folded,
            { library.toggleFolded(); onFoldedChanged(library.folded) }, library.sortMode, library::updateSortMode,
            library.displayMode, { toggleDisplayMode() }, onOpenSortFilter = onOpenSortFilter,
            filterActive = library.tagFilter.active)
    }
}

/** 左侧分类可横滑，右侧固定系列/排序/网格列表三个操作。窄屏允许工具另起一行。 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun HomeLibraryToolbar(
    selectedTab: AnimeStatusTab,
    onTabChange: (AnimeStatusTab) -> Unit,
    folded: Boolean,
    onFoldChange: () -> Unit,
    sortMode: HomeLibrarySort,
    onSortChange: (HomeLibrarySort) -> Unit,
    displayMode: HomeLibraryDisplayMode,
    onDisplayModeChange: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSortFilter: (() -> Unit)? = null,
    filterActive: Boolean = false
) {
    val toolsScroll = rememberScrollState()
    var sortExpanded by remember { mutableStateOf(false) }
    val foreground = OtakuTheme.primaryForeground
    val tabs: @Composable (Modifier) -> Unit = { tabsModifier ->
        HomeStatusCapsule(
            selectedTab = selectedTab,
            onTabChange = onTabChange,
            modifier = tabsModifier
        )
    }
    val tools: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onFoldChange, modifier = Modifier.size(32.dp).semantics { selected = folded }) {
                Icon(painterResource(R.drawable.ic_fold), if (folded) "系列聚合：已开启" else "系列聚合：已关闭",
                    tint = if (folded) foreground else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp))
            }
            Box {
                IconButton(onClick = { if (onOpenSortFilter != null) onOpenSortFilter() else sortExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Sort
                        , if (onOpenSortFilter != null) "排序与筛选：${sortMode.label}${if (filterActive) "，筛选已启用" else ""}" else "排序：${legacySortLabel(sortMode)}", tint = foreground, modifier = Modifier.size(16.dp))
                }
                if (onOpenSortFilter != null && filterActive) {
                    Box(Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp)
                        .size(6.dp).background(foreground, androidx.compose.foundation.shape.CircleShape))
                }
                DropdownMenu(expanded = onOpenSortFilter == null && sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    HomeLibrarySort.entries.take(4).forEach { option ->
                        DropdownMenuItem(text = { Text(legacySortLabel(option),
                            fontWeight = if (option == sortMode) FontWeight.Bold else FontWeight.Normal) },
                            onClick = { sortExpanded = false; onSortChange(option) },
                            modifier = Modifier.semantics { selected = option == sortMode })
                    }
                }
            }
            IconButton(onClick = onDisplayModeChange, modifier = Modifier.size(32.dp)) {
                val grid = displayMode == HomeLibraryDisplayMode.Grid
                Icon(if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    if (grid) "切换为垂直列表" else "切换为网格", tint = foreground, modifier = Modifier.size(16.dp))
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // OTK-08：保留用户确认的 32dp 工具按钮及 16dp 图标。
        // 工具区域声明宽度为 96dp，另留 4dp 间隔；极窄或大字体环境再另起一行。
        val inline = maxWidth >= 100.dp + 88.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (inline) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                tabs(Modifier.weight(1f))
                Spacer(Modifier.width(4.dp))
                tools()
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                tabs(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().horizontalScroll(toolsScroll), horizontalArrangement = Arrangement.End) { tools() }
            }
        }
    }
}

// 旧 Preview/兼容工具栏维持四种旧排序菜单及语义描述，正式首页走新页面。
private fun legacySortLabel(sort: HomeLibrarySort): String = when (sort) {
    HomeLibrarySort.Recent -> "最近更新"
    HomeLibrarySort.Oldest -> "最早更新"
    else -> sort.label
}
