package com.example.otakumaster.ui.screens.add

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import com.example.otakumaster.data.query.SeriesManagementRecord
import com.example.otakumaster.data.repository.AnimeSeriesRepository
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.ui.theme.otakuDialogPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 保留 add_series 导航路由及原函数签名；OTK-19 将原单一添加表单升级为管理页。 */
@Composable
fun AddSeriesScreen(navController: NavHostController) {
    // -----------------------------
    // 0) 拿到 Repository（通过 Application 单例）
    // -----------------------------
    val app = LocalContext.current.applicationContext as OtakuMasterApp
    // OTK-19 F-R3：固定本页面的 Repository 实例，防止导航重组导致 Effect 重启。
    // Application 的历史 getter 每次读取可能返回新实例，不能直接作为观察任务的 key。
    val repo = remember(app) { app.animeSeriesRepository }
    ManageSeriesScreen(repo, onBack = { navController.popBackStack() },
        onOpenSeries = { navController.navigate(AppRoute.SeriesDetail.create(it)) })
}

private data class ManagementCriteria(val query: String, val onlyEmpty: Boolean, val sort: SeriesManageSort, val asc: Boolean)

private data class ManagementMatches(val source: List<SeriesManagementRecord>, val criteria: ManagementCriteria,
    val rows: List<SeriesManagementRecord>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManageSeriesScreen(repo: AnimeSeriesRepository, onBack: () -> Unit, onOpenSeries: (String) -> Unit) {
    // -----------------------------
    // 1) UI 状态
    // -----------------------------
    var query by rememberSaveable { mutableStateOf("") }
    var onlyEmpty by rememberSaveable { mutableStateOf(false) }
    var sortName by rememberSaveable { mutableStateOf(SeriesManageSort.Time.name) }
    var asc by rememberSaveable { mutableStateOf(false) }
    val sort = SeriesManageSort.valueOf(sortName)
    var matches by remember { mutableStateOf<ManagementMatches?>(null) }
    var failed by remember { mutableStateOf(false) }
    var indexing by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var dialogBusy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var dialogMode by rememberSaveable { mutableStateOf<String?>(null) }
    var targetId by rememberSaveable { mutableStateOf<String?>(null) }
    var targetName by rememberSaveable { mutableStateOf("") }
    val builder = remember { SearchDocumentBuilder(AndroidIcuPinyinProvider()) }
    // 表单校验与保存状态
    val busy = creating || dialogBusy
    val trimmed = query.trim()
    val criteria = ManagementCriteria(trimmed, onlyEmpty, sort, asc)
    val ready = matches?.takeUnless { failed }
    val duplicate = ready?.source?.any { it.name == trimmed } == true
    val results = ready?.takeIf { it.criteria == criteria && !indexing }?.rows
    val canCreate = !busy && results != null && trimmed.isNotEmpty() && !duplicate
    // 同一查询的旧快照只作为更新期间的静态占位，保留网格锚点；禁止操作过期项。
    val visibleRows = ready?.takeIf { it.criteria == criteria }?.rows
    val rowEnabled = !busy && results != null
    // F-R2：仅通过 adb 显式启用诊断，不记录系列名称、ID 或搜索词。
    val traceEnabled = remember { Log.isLoggable("OtakuSeriesUi", Log.DEBUG) }
    DisposableEffect(traceEnabled) {
        if (traceEnabled) Log.d("OtakuSeriesUi", "management composed")
        onDispose {
            if (traceEnabled) Log.d("OtakuSeriesUi", "management disposed")
        }
    }
    // 快速加载不显示瞬时提示；超过阈值才提示，不延迟数据本身的展示。
    val pending = visibleRows == null && !failed
    LaunchedEffect(traceEnabled, matches, indexing, failed, pending, rowEnabled) {
        if (traceEnabled) Log.d("OtakuSeriesUi",
            "state rows=${visibleRows?.size ?: -1} pending=$pending indexing=$indexing failed=$failed enabled=$rowEnabled")
    }
    var showLoading by remember(pending) { mutableStateOf(false) }
    LaunchedEffect(pending) {
        if (pending) {
            delay(200)
            showLoading = true
        }
    }
    // Snackbar（用于提示错误/提醒：仿 AddAnime）
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = busy) { }

    // OTK-19 F-R1：合并数据及查询条件的处理，一次发布完整列表和统计。
    // 默认时间/数量浏览不需要拼音索引；只有实际搜索或名称排序才构建索引。
    LaunchedEffect(repo, retry) {
        // 仅在真正开始观察或用户重试时进入加载状态；普通重组不会清空快照。
        val attempt = retry
        if (traceEnabled) Log.d("OtakuSeriesUi",
            "collector start repo=${System.identityHashCode(repo)} retry=$attempt")
        failed = false; indexing = true; matches = null
        var cachedSource: List<SeriesManagementRecord>? = null
        var cachedCatalog: SeriesManagementCatalog? = null
        try {
            val criteriaFlow = snapshotFlow {
                ManagementCriteria(query.trim(), onlyEmpty, SeriesManageSort.valueOf(sortName), asc)
            }
            repo.observeManagementRows().combine(criteriaFlow) { rows, current -> rows to current }
                .collectLatest { (source, current) ->
                    indexing = true
                    if (cachedSource != source) {
                        cachedSource = source
                        cachedCatalog = null
                    }
                    val existingCatalog = cachedCatalog
                    val (rows, indexed) = withContext(Dispatchers.Default) {
                        if (current.query.isEmpty() && current.sort != SeriesManageSort.Name) {
                            SeriesManagementCatalog.browse(source, current.onlyEmpty, current.sort, current.asc) { ensureActive() } to existingCatalog
                        } else {
                            val catalog = existingCatalog ?: SeriesManagementCatalog.build(source, builder) { ensureActive() }
                            catalog.search(current.query, current.onlyEmpty, current.sort, current.asc) { ensureActive() } to catalog
                        }
                    }
                    ensureActive()
                    cachedCatalog = indexed
                    matches = ManagementMatches(source, current, rows)
                    indexing = false
                }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { failed = true; indexing = false }
        finally {
            if (traceEnabled) Log.d("OtakuSeriesUi",
                "collector stop repo=${System.identityHashCode(repo)} retry=$attempt")
        }
    }
    fun create() {
        if (!canCreate || creating || dialogBusy) return
        // ---- 保存逻辑（完整）----
        // 清掉旧错误
        message = null
        // 开始保存：禁用按钮
        creating = true
        scope.launch {
            try {
                val created = repo.createManagedSeries(trimmed)
                if (created == null) message = "已存在同名系列"
                else {
                    query = ""
                    scope.launch { snackbarHostState.showSnackbar("系列已创建") }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = "创建失败，请重试" }
            finally { creating = false }
        }
    }
    // -----------------------------
    // 2) Scaffold
    // -----------------------------
    val palette = otakuDialogPalette()
    val gridState = key(trimmed, onlyEmpty, sortName, asc) { rememberLazyGridState() }
    Scaffold(modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }, topBar = {
        CenterAlignedTopAppBar(title = { Text("管理系列") }, navigationIcon = {
            IconButton(onClick = onBack, enabled = !busy) { Icon(Icons.Default.ArrowBack, "返回") }
        }, actions = { Spacer(Modifier.width(48.dp)) }, windowInsets = WindowInsets(0)) // 贴顶：避免 TopAppBar 偏下
    }) { innerPadding ->
        // -----------------------------
        // 3) 表单内容（保持美观：卡片 + 间距）
        // -----------------------------
        Box(Modifier.padding(innerPadding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            BoxWithConstraints(Modifier.widthIn(max = 1120.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                val scale = LocalDensity.current.fontScale
                val availableWidth = maxWidth
                val availableHeight = maxHeight
                val columns = if (availableWidth.value >= 568f + 280f * (scale - 1f).coerceAtLeast(0f)) 2 else 1
                // 短横屏与大字体下，筛选控件可换行；键盘压缩空间时仍可滚动。
                val compact = availableHeight < 280.dp * scale || availableWidth < 300.dp * scale
                LaunchedEffect(traceEnabled, availableWidth, availableHeight, columns, compact) {
                    if (traceEnabled) Log.d("OtakuSeriesUi",
                        "viewport width=$availableWidth height=$availableHeight columns=$columns compact=$compact")
                }
                // 搜索框始终固定；仅在短窗口将次要筛选/统计移入网格，不移动正在输入的文本框。
                val filters: @Composable () -> Unit = {
                    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (availableWidth < 300.dp * scale) {
                            EmptySeriesFilter(onlyEmpty, !busy) { onlyEmpty = it }
                            TextButton(onClick = { dialogMode = "sort" }, enabled = !busy) { Text(sort.label + if (asc) " ↑" else " ↓") }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Box(Modifier.weight(1f)) { EmptySeriesFilter(onlyEmpty, !busy) { onlyEmpty = it } }
                                TextButton(onClick = { dialogMode = "sort" }, enabled = !busy) { Text(sort.label + if (asc) " ↑" else " ↓") }
                            }
                        }
                        Text(if (ready != null && visibleRows != null) "显示 ${visibleRows.size} / ${ready.source.size} 个系列"
                            else if (failed) "系列数量未知" else " ", style = MaterialTheme.typography.bodySmall, color = palette.secondary)
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AddDialogSearchField(query, {
                            query = it
                            // 用户一改就清错误（体验一致）
                            message = null
                        }, "搜索或创建系列", "manage_series_search", Modifier.weight(1f), enabled = !busy,
                            keyboardActions = KeyboardActions(onDone = { create() }))
                        IconButton(onClick = { create() }, enabled = canCreate,
                            modifier = Modifier.size(48.dp).testTag("manage_series_create")) {
                            Icon(Icons.Default.Add, "创建系列", Modifier.size(26.dp),
                                tint = if (canCreate) MaterialTheme.colorScheme.primary else palette.secondary.copy(alpha = .45f))
                        }
                    }
                    Text(message ?: when {
                        failed -> "读取失败，请重试"
                        duplicate -> "已存在同名系列"
                        else -> "输入新名称，点击加号直接创建。"
                    }, style = MaterialTheme.typography.bodySmall,
                        color = if (message != null || failed || duplicate) MaterialTheme.colorScheme.error else palette.secondary)
                    if (!compact) filters()
                    // 首次加载时不测量空网格，避免导航返回时保存的滚动锚点被空数据截断。
                    if (pending) {
                        if (compact) filters()
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (showLoading) Text("加载中…", color = palette.secondary)
                        }
                    } else LazyVerticalGrid(columns = GridCells.Fixed(columns), state = gridState,
                        modifier = Modifier.weight(1f).fillMaxWidth().testTag("manage_series_grid")
                            .then(if (traceEnabled) Modifier.onSizeChanged {
                                Log.d("OtakuSeriesUi", "grid ${it.width}x${it.height}px")
                            } else Modifier),
                        horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                        if (compact) item(key = "controls", span = { GridItemSpan(maxLineSpan) }) { filters() }
                        if (failed || visibleRows == null || visibleRows.isEmpty()) {
                            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(when {
                                        failed -> "系列读取失败"
                                        trimmed.isNotEmpty() -> "没有匹配的系列"
                                        onlyEmpty -> "暂无空系列"
                                        else -> "暂无系列，输入名称即可创建"
                                    }, color = palette.secondary)
                                    if (failed) TextButton(onClick = { retry++ }, enabled = !busy) { Text("重试") }
                                }
                            }
                        } else {
                            // ===== 卡片 1：系列信息 =====
                            // OTK-19：单列或双列按行优先排列，稳定 ID 保护列表锚点。
                            itemsIndexed(visibleRows, key = { _, row -> "series:${row.id}" }) { index, row ->
                                val first = index < columns
                                val last = index + columns >= visibleRows.size
                                val shape = RoundedCornerShape(topStart = if (first) 15.dp else 0.dp,
                                    topEnd = if (first) 15.dp else 0.dp, bottomStart = if (last) 15.dp else 0.dp,
                                    bottomEnd = if (last) 15.dp else 0.dp)
                                ManageSeriesRow(row, shape, last, enabled = rowEnabled, onOpen = { onOpenSeries(row.id) }, onRename = {
                                    targetId = row.id; targetName = row.name; dialogMode = "rename"
                                }, onDelete = {
                                    targetId = row.id; targetName = row.name; dialogMode = "delete"
                                })
                            }
                        }
                    }
                }
            }
        }
    }
    val id = targetId
    when (dialogMode) {
        "sort" -> SeriesSortDialog(sort, asc, onDismiss = { dialogMode = null }) { newSort, newAsc ->
            sortName = newSort.name; asc = newAsc; dialogMode = null
        }
        "rename" -> if (id != null) SeriesManageRenameDialog(repo, id, targetName,
            onDismiss = { dialogMode = null }, onSaved = {
                dialogMode = null; scope.launch { snackbarHostState.showSnackbar("系列名称已修改") }
            }, onBusyChanged = { dialogBusy = it })
        "delete" -> if (id != null) SeriesManageDeleteDialog(repo, id, targetName,
            onDismiss = { dialogMode = null }, onDeleted = { count ->
                dialogMode = null
                scope.launch { snackbarHostState.showSnackbar(if (count > 0) "已删除系列及${count}部番剧" else "系列已删除") }
            }, onBusyChanged = { dialogBusy = it })
    }
}

@Composable
private fun EmptySeriesFilter(checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.heightIn(min = 48.dp).toggleable(value = checked, enabled = enabled,
        role = Role.Checkbox, onValueChange = onChecked).testTag("manage_series_empty_filter"),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(8.dp)); Text("仅显示空系列", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ManageSeriesRow(row: SeriesManagementRecord, shape: RoundedCornerShape, last: Boolean, enabled: Boolean, onOpen: () -> Unit,
    onRename: () -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val palette = otakuDialogPalette()
    Column(Modifier.fillMaxWidth().clip(shape).background(palette.container)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("manage_series_row_${row.id}"), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() },
                indication = null, onClick = onOpen).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center) {
                Text(row.name, style = MaterialTheme.typography.bodyLarge, color = palette.title)
                Text(if (row.animeCount == 0) "暂无番剧" else "${row.animeCount}部番剧",
                    style = MaterialTheme.typography.bodySmall, color = palette.secondary)
            }
            Box {
                IconButton(onClick = { expanded = true }, enabled = enabled,
                    modifier = Modifier.size(48.dp).testTag("manage_series_more_${row.id}")) {
                    Icon(Icons.Default.MoreVert, "${row.name} 更多", tint = palette.secondary)
                }
                DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false },
                    modifier = Modifier.background(palette.container)) {
                    DropdownMenuItem(text = { Text("修改名称") }, onClick = { expanded = false; onRename() })
                    DropdownMenuItem(text = { Text("删除系列", color = MaterialTheme.colorScheme.error) },
                        onClick = { expanded = false; onDelete() })
                }
            }
        }
        if (!last) Divider(color = palette.border)
    }
}

@Composable
private fun SeriesSortDialog(initialSort: SeriesManageSort, initialAsc: Boolean, onDismiss: () -> Unit,
    onApply: (SeriesManageSort, Boolean) -> Unit) {
    var choice by rememberSaveable { mutableStateOf(initialSort.name) }
    var asc by rememberSaveable { mutableStateOf(initialAsc) }
    OtakuNeutralAlertDialog(onDismissRequest = onDismiss, title = { Text("排列方式") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SeriesManageSort.values().forEach { item ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { choice = item.name }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = choice == item.name, onClick = null)
                    Spacer(Modifier.width(8.dp)); Text(item.label)
                }
            }
            // OTK-19 F-R2：排序方向使用当前主题主色，而非 Material3 默认 secondaryContainer。
            val scheme = MaterialTheme.colorScheme
            val palette = otakuDialogPalette()
            val directionColors = FilterChipDefaults.filterChipColors(
                containerColor = palette.container,
                labelColor = palette.title,
                selectedContainerColor = scheme.primary,
                selectedLabelColor = scheme.onPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = asc, onClick = { asc = true }, label = { Text("升序") }, colors = directionColors)
                FilterChip(selected = !asc, onClick = { asc = false }, label = { Text("降序") }, colors = directionColors)
            }
        }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        confirmButton = { TextButton(onClick = { onApply(SeriesManageSort.valueOf(choice), asc) }) { Text("确定") } })
}
