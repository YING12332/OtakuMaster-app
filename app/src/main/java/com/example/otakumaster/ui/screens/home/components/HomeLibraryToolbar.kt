package com.example.otakumaster.ui.screens.home.components

import android.annotation.SuppressLint
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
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
    listState: LazyListState? = null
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
        library.updateDisplayMode(if (fromGrid) HomeLibraryDisplayMode.List else HomeLibraryDisplayMode.Grid)
        if (keepPinned && target != null) scope.launch { target.scrollToItem(1) }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HomeSearchRow(library.query, library::updateQuery, onAddAnimeClick, onAddSeriesClick)
        HomeLibraryToolbar(library.selectedTab, library::updateSelectedTab, library.folded,
            library::toggleFolded, library.sortMode, library::updateSortMode,
            library.displayMode, { toggleDisplayMode() })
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
    modifier: Modifier = Modifier
) {
    val tabsScroll = rememberScrollState()
    val toolsScroll = rememberScrollState()
    var sortExpanded by remember { mutableStateOf(false) }
    val foreground = OtakuTheme.primaryForeground
    val tabs: @Composable (Modifier) -> Unit = { tabsModifier ->
        Row(tabsModifier.selectableGroup().horizontalScroll(tabsScroll),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            AnimeStatusTab.entries.forEach { tab ->
                val active = tab == selectedTab
                Box(Modifier.heightIn(min = 48.dp).selectable(selected = active,
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    role = Role.Tab, onClick = { onTabChange(tab) }).padding(horizontal = 7.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center) {
                    Text(tab.label, color = if (active) foreground else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, softWrap = false)
                }
            }
        }
    }
    val tools: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onFoldChange, modifier = Modifier.size(48.dp).semantics { selected = folded }) {
                Icon(painterResource(R.drawable.ic_fold), if (folded) "系列聚合：已开启" else "系列聚合：已关闭",
                    tint = if (folded) foreground else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp))
            }
            Box {
                IconButton(onClick = { sortExpanded = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Sort
                        , "排序：${sortMode.label}", tint = foreground, modifier = Modifier.size(22.dp))
                }
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    HomeLibrarySort.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.label,
                            fontWeight = if (option == sortMode) FontWeight.Bold else FontWeight.Normal) },
                            onClick = { sortExpanded = false; onSortChange(option) },
                            modifier = Modifier.semantics { selected = option == sortMode })
                    }
                }
            }
            IconButton(onClick = onDisplayModeChange, modifier = Modifier.size(48.dp)) {
                val grid = displayMode == HomeLibraryDisplayMode.Grid
                Icon(if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    if (grid) "切换为垂直列表" else "切换为网格", tint = foreground, modifier = Modifier.size(22.dp))
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val inline = maxWidth >= 148.dp + 88.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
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
