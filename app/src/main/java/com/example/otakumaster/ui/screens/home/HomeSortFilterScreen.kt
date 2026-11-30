package com.example.otakumaster.ui.screens.home

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavBackStackEntry
import com.example.otakumaster.ui.screens.home.search.HomeSearchSession
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.preferences.HomePreferences
import com.example.otakumaster.data.query.SortDirection
import com.example.otakumaster.data.repository.HomeSearchRepository
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.core.search.SearchNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal const val HOME_SORT_FILTER_APPLIED = "home_sort_filter_applied"

/** OTK-12：真正的二级导航页面；仅应用才写入偏好并通知首页。 */
@SuppressLint("UnrememberedGetBackStackEntry")
@Composable
fun HomeSortFilterScreen(
    navController: NavHostController,
    filterEntry: NavBackStackEntry
) {
    val app = LocalContext.current.applicationContext as OtakuMasterApp
    val preferences = remember(app) { HomePreferences(app) }
    val repository = remember(app) { HomeSearchRepository(app.database) }
    val initial = remember(preferences) { preferences.readSortFilter() }
// OTK-12 R2：以当前二级页面返回栈对象作为 remember 的键，
// 确保获取正确的首页返回栈及其生命周期。
    val homeEntry = remember(filterEntry) {
        navController.getBackStackEntry(AppRoute.Home.route)
    }
    val searchSession = remember(homeEntry) { ViewModelProvider(homeEntry)[HomeSearchSession::class.java] }
    var options by remember { mutableStateOf<List<HomeTagOption>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var leaving by remember { mutableStateOf(false) }
    // 优先复用首页成功快照；尚未加载或主动重试时只读一次轻量投影。
    // 选择标签、排序、搜索候选均不触发查询。
    LaunchedEffect(repository, retry) {
        failed = false
        try {
            options = withContext(Dispatchers.Default) {
                val context = coroutineContext
                val records = if (retry == 0) searchSession.snapshot()?.entries?.map { it.record } else null
                homeTagOptions((records ?: repository.getRecords()).map { it.tags }) { context.ensureActive() }
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { failed = true }
    }
    HomeSortFilterContent(initial, options, failed, { retry++ },
        onBack = { if (!leaving) { leaving = true; navController.popBackStack() } },
        onApply = { settings ->
            if (!leaving) {
                leaving = true
                preferences.saveSortFilter(settings)
                homeEntry.savedStateHandle[HOME_SORT_FILTER_APPLIED] = true
                navController.popBackStack()
            }
        })
}

private val draftSaver = listSaver<HomeSortFilterSettings, Any>(
    save = { listOf(it.sort.name, it.filter.mode.name, ArrayList(it.filter.tags)) },
    restore = { saved -> HomeSortFilterSettings(
        HomeLibrarySort.entries.firstOrNull { it.name == saved.getOrNull(0) } ?: HomeLibrarySort.Recent,
        HomeTagFilter.restore(saved.getOrNull(2), saved.getOrNull(1))) }
)

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun HomeSortFilterContent(
    initial: HomeSortFilterSettings,
    options: List<HomeTagOption>?,
    failed: Boolean = false,
    onRetry: () -> Unit = {},
    onBack: () -> Unit,
    onApply: (HomeSortFilterSettings) -> Unit
) {
    var draft by rememberSaveable(stateSaver = draftSaver) { mutableStateOf(initial) }
    var search by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    // OTK-12 R1：排序与筛选页面统一使用主要品牌色系。
    val scheme = MaterialTheme.colorScheme

// 排序依据、排序方向、匹配方式及候选标签的统一配色。
    val selectionChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = scheme.primary,
        selectedLabelColor = scheme.onPrimary
    )

// 已选标签胶囊配色，与其他选择按钮保持一致。
    val selectedTagChipColors = InputChipDefaults.inputChipColors(
        selectedContainerColor = scheme.primary,
        selectedLabelColor = scheme.onPrimary
    )
    val available = remember(options) { options.orEmpty().associateBy { it.label } }
    val normalizedOptions = remember(options) { options.orEmpty().map { it to SearchNormalizer.normalize(it.label) } }
    val visibleOptions = remember(normalizedOptions, search, draft.filter.tags) {
        val query = SearchNormalizer.normalize(search)
        normalizedOptions.filter { query.isEmpty() || it.second.contains(query) }
            .map { it.first }.sortedByDescending { it.label in draft.filter.tags }
    }
    val selected = draft.filter.tags.sorted()
    fun toggle(tag: String) { draft = draft.copy(filter = draft.filter.toggle(tag)) }
    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("home_sort_filter_page"),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(title = { Text("排序与筛选") }, navigationIcon = {
                IconButton(onClick = { focus.clearFocus(); onBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                }
            }, windowInsets = WindowInsets(0, 0, 0, 0))
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { draft = HomeSortFilterSettings(); search = ""; focus.clearFocus() },
                        modifier = Modifier.weight(1f).testTag("sort_filter_reset")) { Text("重置") }
                    Button(
                        onClick = {
                            focus.clearFocus()
                            onApply(draft)
                        },
                        modifier = Modifier
                            .weight(2f)
                            .testTag("sort_filter_apply"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "应用",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("sort_filter_content"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("sort_basis") {
                Text("排序", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Text("排序依据", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth >= 300.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)) 2 else 1
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeSortBasis.entries.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { basis ->
                                    FilterChip(
                                        selected = draft.sort.basis == basis,
                                        onClick = {
                                            draft = draft.copy(
                                                sort = HomeLibrarySort.of(basis, draft.sort.direction)
                                            )
                                        },
                                        label = { Text(basis.label) },
                                        colors = selectionChipColors,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("sort_basis_${basis.name}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item("sort_direction") {
                Text("排序方向", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                val title = draft.sort.basis == HomeSortBasis.Title
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val directions = if (title) listOf(SortDirection.ASC, SortDirection.DESC) else listOf(SortDirection.DESC, SortDirection.ASC)
                    directions.forEach { direction ->
                        val label = if (title) {
                            if (direction == SortDirection.ASC) "A–Z" else "Z–A"
                        } else if (direction == SortDirection.DESC) "最近优先" else "最早优先"
                        FilterChip(
                            selected = draft.sort.direction == direction,
                            onClick = {
                                draft = draft.copy(
                                    sort = HomeLibrarySort.of(draft.sort.basis, direction)
                                )
                            },
                            label = { Text(label) },
                            colors = selectionChipColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sort_direction_${direction.name}")
                        )
                    }
                }
                if (draft.sort.basis == HomeSortBasis.Trace) Text("没有痕迹的番剧始终置底", style = MaterialTheme.typography.bodySmall)
                if (title) Text("中文逐字取拼音首字母，与英文混合排序；同键英文优先", style = MaterialTheme.typography.bodySmall)
            }
            item("filter_mode") {
                Divider()
                Spacer(Modifier.height(12.dp))
                Text("标签筛选", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Text("标签匹配方式", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeTagMatchMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draft.filter.mode == mode,
                            onClick = {
                                draft = draft.copy(
                                    filter = draft.filter.withMode(mode)
                                )
                            },
                            label = { Text(mode.label) },
                            colors = selectionChipColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tag_mode_${mode.name}")
                        )
                    }
                }
            }
            item("selected_header") { Text("已选标签 · ${selected.size}个", style = MaterialTheme.typography.titleSmall) }
            if (selected.isEmpty()) item("selected_empty") { Text("未选择标签，不限制查询结果", style = MaterialTheme.typography.bodySmall) }
            items(selected.chunked(32)) { chunk ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chunk.forEach { tag ->
                        val absent = options != null && tag !in available
                        InputChip(
                            selected = true,
                            onClick = { toggle(tag) },
                            label = {
                                Text(
                                    if (absent) "$tag（已不存在） ×" else "$tag ×"
                                )
                            },
                            colors = selectedTagChipColors,
                            modifier = Modifier.testTag("selected_tag_$tag")
                        )
                    }
                }
            }
            item("all_tags") {
                Text("全部标签", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(value = search, onValueChange = { search = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tag_search"), label = { Text("搜索标签") },
                    shape = RoundedCornerShape(14.dp), trailingIcon = {
                        if (search.isNotEmpty()) TextButton(onClick = { search = "" }) { Text("清除") }
                    })
            }
            if (options == null) item("tag_loading") {
                if (failed) { Text("标签加载失败，已选条件仍可编辑"); TextButton(onClick = onRetry) { Text("重试") } }
                else CircularProgressIndicator(Modifier.size(24.dp))
            } else if (visibleOptions.isEmpty()) item("no_tags") { Text(if (search.isBlank()) "暂无标签" else "没有匹配的标签") }
            // 分块惰性组合，避免一次创建全库所有标签；块内仍按文字宽度自动换行。
            items(visibleOptions.chunked(32)) { chunk ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chunk.forEach { option ->
                        val chosen = option.label in draft.filter.tags
                        FilterChip(
                            selected = chosen,
                            onClick = { toggle(option.label) },
                            label = {
                                Text(
                                    "${if (chosen) "✓ " else ""}${option.label} ${option.count}"
                                )
                            },
                            colors = selectionChipColors,
                            modifier = Modifier.testTag("tag_option_${option.label}")
                        )
                    }
                }
            }
        }
    }
}
