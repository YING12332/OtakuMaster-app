package com.example.otakumaster.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.ui.screens.add.AddDialogSearchField
import com.example.otakumaster.ui.screens.add.AddFormDialog
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme
import com.example.otakumaster.ui.theme.otakuDialogPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SeriesMatches(val catalog: SeriesSearchCatalog, val query: String,
    val rows: List<AnimeSeriesEntity>)

/** OTK-18 B-R1：普通选择只改草稿，绝不置顶、刷新候选或重置滚动。 */
@Composable
internal fun SeriesSelectorDialog(initialId: String?, initialName: String,
    loadSeries: suspend () -> List<AnimeSeriesEntity>, createSeries: suspend (String) -> AnimeSeriesEntity?,
    activeSeries: suspend (String) -> AnimeSeriesEntity?, onDismiss: () -> Unit,
    onConfirm: (AnimeSeriesEntity?) -> Unit, allowNone: Boolean = false) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf(initialId) }
    var selectedName by rememberSaveable { mutableStateOf(initialName) }
    var reload by remember { mutableIntStateOf(0) }
    var catalog by remember { mutableStateOf<SeriesSearchCatalog?>(null) }
    var matched by remember { mutableStateOf<SeriesMatches?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var operationMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val loader by rememberUpdatedState(loadSeries)
    val creator by rememberUpdatedState(createSeries)
    val validator by rememberUpdatedState(activeSeries)
    val confirmCallback by rememberUpdatedState(onConfirm)
    val scope = rememberCoroutineScope()
    val builder = remember { SearchDocumentBuilder(AndroidIcuPinyinProvider()) }
    val trimmed = query.trim()
    // OTK-18 G-R1：搜索词变化时声明式创建列表状态，不主动同步触发重新测量。
    // 普通选择、加载失败及同词重试不改变这个 key，继续保留浏览位置。
    val listState = key(trimmed) { rememberLazyListState() }

    // 只在进入、主动重试、创建成功或发现失效时加载全库，普通选中及搜索不读库。
    LaunchedEffect(reload) {
        catalog = null; matched = null; failed = false
        try {
            val rows = withContext(Dispatchers.IO) { loader() }
            val indexed = withContext(Dispatchers.Default) { SeriesSearchCatalog.build(rows, builder) { ensureActive() } }
            ensureActive()
            indexed.active(selectedId)?.let { selectedName = it.name }
            catalog = indexed
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ensureActive(); failed = true }
    }
    // 查询版本与快照身份同时匹配才允许展示结果；取消旧任务，避免快速输入回闪。
    LaunchedEffect(catalog, trimmed) {
        val snapshot = catalog ?: return@LaunchedEffect
        try {
            val rows = withContext(Dispatchers.Default) { snapshot.search(trimmed) { ensureActive() } }
            ensureActive()
            matched = SeriesMatches(snapshot, trimmed, rows)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ensureActive(); failed = true }
    }
    val ready = catalog?.takeUnless { failed }
    val results = matched?.takeIf { ready != null && it.catalog === ready && it.query == trimmed }?.rows
    val canCreate = !busy && ready?.canCreate(trimmed) == true
    val canConfirm = !busy && ready != null && (ready.active(selectedId) != null || allowNone && selectedId == null)
    val sameName = ready?.containsExact(trimmed) == true
    val invalidSelection = selectedId != null && ready != null && ready.active(selectedId) == null

    fun retry() {
        if (busy) return
        catalog = null; matched = null; failed = false; operationMessage = null; reload++
    }
    fun create() {
        if (busy || failed || catalog?.canCreate(query) != true) return
        val name = query.trim()
        busy = true; operationMessage = null
        scope.launch {
            try {
                val created = withContext(Dispatchers.IO) { creator(name) }
                ensureActive()
                if (created == null) operationMessage = "系列创建失败，请重试"
                else {
                    selectedId = created.id; selectedName = created.name; query = ""
                    catalog = null; matched = null; reload++
                    operationMessage = "系列已保存，点击确定才更新番剧关联。"
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { operationMessage = "系列创建失败，请重试" }
            finally { busy = false }
        }
    }
    fun confirm() {
        if (busy || failed || catalog == null) return
        val id = selectedId
        if (id == null) { if (allowNone) confirmCallback(null); return }
        if (catalog?.active(id) == null) return
        busy = true; operationMessage = null
        scope.launch {
            try {
                val current = withContext(Dispatchers.IO) { validator(id) }
                ensureActive()
                if (current != null && !current.isDeleted) confirmCallback(current)
                else {
                    // 保留失效选择提示；不自动改为无系列，也不写入表单。
                    catalog = null; matched = null; reload++
                    operationMessage = "所选系列已不存在，请重新选择"
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { operationMessage = "系列读取失败，请重试确认" }
            finally { busy = false }
        }
    }

    val palette = otakuDialogPalette()
    val scheme = MaterialTheme.colorScheme
    val selectedBackground = if (isOtakuInDarkTheme()) Color(0xFF24433F) else Color(0xFFDFF5F2)
    val configuration = LocalConfiguration.current
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val preferredWidth = if (configuration.screenWidthDp >= 600f + 280f * (scale - 1f)) 460.dp else 340.dp
    val notice = when {
        operationMessage != null -> operationMessage.orEmpty()
        busy -> "正在处理…"
        failed -> "系列库读取失败，请重试。"
        invalidSelection -> "所选系列已不存在，请重新选择。"
        ready == null -> "正在读取系列…"
        sameName -> "已存在同名系列，请在列表中选择。"
        else -> "新建系列会立即保存，取消表单不会删除。"
    }
    val summary = when {
        selectedId == null -> "尚未选择系列"
        selectedName.isEmpty() -> "正在读取…"
        else -> selectedName
    }
    val header: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AddDialogSearchField(query, { query = it; operationMessage = null },
                placeholder = "搜索或创建系列", fieldTag = "add_series_search",
                modifier = Modifier.weight(1f), enabled = !busy,
                keyboardActions = KeyboardActions(onDone = { create() }))
            IconButton(onClick = { create() }, enabled = canCreate,
                modifier = Modifier.size(48.dp).testTag("add_series_create")) {
                Icon(Icons.Default.Add, contentDescription = "创建系列", modifier = Modifier.size(26.dp),
                    tint = if (canCreate) scheme.primary else scheme.onSurface.copy(alpha = .38f))
            }
        }
        // 固定一行摘要与两行提示，长名称/选中变化不会挤压候选区或改变滚动偏移。
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("已选：$summary", Modifier.weight(1f).padding(vertical = 4.dp).testTag("series_selected_summary"),
                color = palette.secondary, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (allowNone) TextButton(onClick = { selectedId = null; selectedName = ""; operationMessage = null },
                enabled = !busy && selectedId != null) { Text("无系列") }
        }
        Text(notice, Modifier.fillMaxWidth().padding(vertical = 4.dp), color = palette.secondary,
            style = MaterialTheme.typography.bodySmall, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Divider(color = palette.border)
    }
    AddFormDialog("选择系列", "add_series_dialog", onDismiss, { confirm() },
        confirmEnabled = canConfirm, busy = busy, preferredWidth = preferredWidth) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val short = maxHeight < 245.dp * scale
            Column(Modifier.fillMaxSize()) {
                // 正常尺寸固定搜索区；短横屏或大字体用同一个 LazyColumn 滚动头部，底部固定。
                if (!short) header()
                LazyColumn(state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f).selectableGroup().testTag("series_candidate_list"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (short) item(key = "header") { Column { header() } }
                    when {
                        failed -> item(key = "error") { TextButton(onClick = { retry() }) { Text("系列读取失败 · 重试") } }
                        results == null -> item(key = "loading") { Text("正在读取…", Modifier.padding(8.dp)) }
                        results.isEmpty() -> item(key = "empty") {
                            Text(if (trimmed.isEmpty()) "暂无系列，可通过加号创建" else "没有匹配的系列",
                                Modifier.padding(8.dp), color = palette.secondary)
                        }
                        else -> items(results, key = { "series:${it.id}" }) { item ->
                            val selected = item.id == selectedId
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .background(if (selected) selectedBackground else Color.Transparent, RoundedCornerShape(10.dp))
                                // 只保留选中背景和勾选反馈，取消灰色按压水波纹；保留单选语义。
                                .selectable(selected = selected, enabled = !busy, role = Role.RadioButton,
                                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                                    onClick = { selectedId = item.id; selectedName = item.name; operationMessage = null })
                                .testTag("series_option_${item.id}").padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(item.name, Modifier.weight(1f), color = palette.title, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                // 始终预留图标位置，仅选中颜色及语义改变；不重排或滚动列表。
                                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                    if (selected) Icon(Icons.Default.Check, contentDescription = null,
                                        tint = scheme.primary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
