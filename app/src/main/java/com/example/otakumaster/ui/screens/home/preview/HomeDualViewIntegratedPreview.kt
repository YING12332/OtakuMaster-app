package com.example.otakumaster.ui.screens.home.preview

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.query.LibraryStatistics
import com.example.otakumaster.ui.screens.home.layout.HomeDualViewLayout
import com.example.otakumaster.ui.screens.home.components.*
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import com.example.otakumaster.ui.theme.OtakuTheme

/** F/G-R1：完整双视图交互预览。示例内容不进入正式应用、不调用 Repository。 */
@Composable
private fun IntegratedSample(dark: Boolean = false, initialView: HomeView = HomeView.Library,
                             memoriesAvailable: Boolean = true, initialMode: HomeLibraryDisplayMode = HomeLibraryDisplayMode.Grid) {
    OtakuMasterTheme(darkTheme = dark) {
        val state = rememberHomeDualViewState(initialLibraryState = HomeUiState(displayMode = initialMode),
            initialView = initialView, memoriesAvailable = memoriesAvailable)
        val library = state.library
        val titles = remember { listOf("葬送的芙莉莲", "CLANNAD", "けいおん！", "Fate/Zero", "【我推的孩子】", "转生之后的漫长异世界冒险故事".repeat(15), "Fate/stay night", "夏目友人帐") }
        val seriesNames = remember { mutableStateMapOf("fate" to "Fate 系列", "sample" to "示例系列", "empty" to "尚未收录作品的空系列") }
        val anime = remember {
            mutableStateListOf<AnimeEntity>().apply {
                repeat(48) { i ->
                    val title = titles[i % titles.size] + if (i >= titles.size) " · ${i + 1}" else ""
                    add(AnimeEntity(id = "preview-$i", title = title,
                        currentStatus = listOf("plan", "watching", "completed", "dropped")[i % 4],
                        seriesId = if (i % titles.size == 3 || i % titles.size == 6) "fate" else if (i % 7 == 0) "sample" else null,
                        createdAt = i.toLong()))
                }
            }
        }
        var dialogTitle by remember { mutableStateOf<String?>(null) }
        var lastRandom by remember { mutableStateOf<String?>(null) }
        val fullSnapshot = anime.toList()
        val statistics = HomeStatisticsState.Ready(LibraryStatistics(fullSnapshot.size.toLong(),
            fullSnapshot.count { it.currentStatus == "watching" }.toLong(), seriesNames.size.toLong(),
            fullSnapshot.count { it.currentStatus == "plan" }.toLong()))
        // 本地预览使用等价的基础筛选及排序；真实数据查询仍走正式 Repository（含状态事件排序）。
        val matching = remember(fullSnapshot, library.query, library.selectedTab, library.sortMode) {
            val status = when (library.selectedTab) {
                AnimeStatusTab.ALL -> null
                AnimeStatusTab.PLAN -> "plan"
                AnimeStatusTab.WATCHING -> "watching"
                AnimeStatusTab.COMPLETED -> "completed"
                AnimeStatusTab.DROPPED -> "dropped"
            }
            val filtered = fullSnapshot.filter { (status == null || it.currentStatus == status) &&
                it.title.contains(library.query.trim(), ignoreCase = true) }
            when (library.sortMode) {
                HomeLibrarySort.Recent -> filtered.sortedByDescending { it.createdAt }
                HomeLibrarySort.Oldest -> filtered.sortedBy { it.createdAt }
                HomeLibrarySort.NameAscending -> filtered.sortedBy { homeTitleSortKey(it.title) }
                HomeLibrarySort.NameDescending -> filtered.sortedByDescending { homeTitleSortKey(it.title) }
            }
        }
        val names = seriesNames.toMap()
        val groups = matching.mapNotNull { it.seriesId }.distinct().size + matching.count { it.seriesId.isNullOrBlank() }
        val sort = library.sortMode
        val folded = library.folded
        // 非折叠首次渲染直接提供样本，Android Studio 静态 Preview 也有实际列表。
        val result = remember(matching, folded, sort, names) {
            mutableStateOf<HomeGridResult>(HomeGridResult.Content(matching.map { HomeListItem.Anime(it) }, matching.size, groups))
        }
        LaunchedEffect(result) {
            result.value = HomeGridResult.Content(buildHomeListItems(matching, folded, sort) { names[it] }, matching.size, groups)
        }
        fun pickRandom() {
            val candidates = anime.filter { it.currentStatus == "plan" }
            val item = (if (candidates.size > 1) candidates.filter { it.id != lastRandom } else candidates).randomOrNull()
            lastRandom = item?.id
            dialogTitle = item?.let { "随机想看（示例）：${it.title}" } ?: "想看列表为空（示例）"
        }
        HomeDualViewLayout(
            selectedView = state.selectedView, statistics = statistics, onViewChange = state::selectView,
            modifier = Modifier.fillMaxSize(),
            headerAction = { IconButton(onClick = { pickRandom() }) {
                Icon(Icons.Default.Shuffle, "随机想看番剧", tint = OtakuTheme.primaryForeground)
            } },
            libraryControls = { HomeLibraryControls(library,
                onAddAnimeClick = {
                    val i = anime.size
                    anime.add(AnimeEntity(id = "preview-added-$i", title = "新增示例番剧 $i", currentStatus = "plan", createdAt = i.toLong()))
                    dialogTitle = "已增加一部示例想看番剧"
                },
                onAddSeriesClick = { val i = seriesNames.size; seriesNames["preview-added-series-$i"] = "新增示例系列 $i"; dialogTitle = "已增加一个示例系列" }) },
            libraryContent = { info, header, controls ->
                HomeLibraryFeed(result.value, if (library.displayMode == HomeLibraryDisplayMode.Grid) state.libraryGridRowsState else state.libraryListState,
                    library.displayMode, library.selectedTab, library.query,
                    onAnimeClick = { id -> dialogTitle = anime.firstOrNull { it.id == id }?.title },
                    onSeriesClick = { id -> dialogTitle = seriesNames[id] ?: "示例系列" },
                    gridSpacing = info.gridSpacing, scrollableHeader = header, pinnedControls = controls,
                    categoryBrowseState = state.categoryBrowseState,
                    browseCriteria = HomeBrowseCriteria(library.query.trim(), library.folded, library.sortMode))
            },
            memoriesContent = if (memoriesAvailable) { info, header ->
                LazyColumn(state = state.memoriesListState, modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(info.sectionSpacing)) {
                    if (header != null) item(key = "preview_header") { header() }
                    item { Text("我的回忆 · 设计预览（非真实记录）", style = MaterialTheme.typography.titleMedium) }
                    items(listOf("最近痕迹", "那年的今天", "随机回忆", "观看热度")) { label ->
                        ElevatedCard(Modifier.fillMaxWidth()) { Text("$label · 后续任务", Modifier.padding(20.dp)) }
                    }
                }
            } else null
        )
        dialogTitle?.let { title -> AlertDialog(onDismissRequest = { dialogTitle = null }, title = { Text("交互预览") },
            text = { Text(title) }, confirmButton = { TextButton(onClick = { dialogTitle = null }) { Text("关闭") } }) }
    }
}
@Preview(name = "Integrated library · switch enabled", widthDp = 390, heightDp = 850, showBackground = true)
@Composable private fun IntegratedLibrary() = IntegratedSample()
@Preview(name = "Integrated library · production header budget", widthDp = 390, heightDp = 850, showBackground = true)
@Composable private fun IntegratedWithoutMemories() = IntegratedSample(memoriesAvailable = false)
@Preview(name = "Integrated vertical list", widthDp = 390, heightDp = 850, showBackground = true)
@Composable private fun IntegratedList() = IntegratedSample(initialMode = HomeLibraryDisplayMode.List)
@Preview(name = "Integrated memories", widthDp = 390, heightDp = 850, showBackground = true)
@Composable private fun IntegratedMemories() = IntegratedSample(initialView = HomeView.Memories)
@Preview(name = "Integrated dark", widthDp = 390, heightDp = 850, showBackground = true)
@Composable private fun IntegratedDark() = IntegratedSample(dark = true)
@Preview(name = "Integrated landscape", widthDp = 760, heightDp = 360, showBackground = true)
@Composable private fun IntegratedLandscape() = IntegratedSample()
@Preview(name = "Integrated large font", widthDp = 390, heightDp = 850, fontScale = 2f, showBackground = true)
@Composable private fun IntegratedLarge() = IntegratedSample()

@Preview(name = "Interactive slider", widthDp = 390, heightDp = 160, showBackground = true)
@Composable private fun InteractiveSlider() {
    OtakuMasterTheme {
        val state = rememberHomeDualViewState(memoriesAvailable = true)
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeViewSwitcher(state.selectedView, state::selectView)
            Text(if (state.selectedView == HomeView.Library) "番剧库" else "我的回忆")
        }
    }
}
