package com.example.otakumaster.ui.screens.add

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.ripple.LocalRippleTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material.ripple.RippleTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import com.example.otakumaster.ui.theme.otakuDialogPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

// 适配项目现有 Material3 1.2.x 的 Chip 内置 ripple；只用于标签弹窗中的标签项。
// 保留原生 Chip 的尺寸、语义、触区与选中颜色，不修改全局主题。
private object TagSelectionNoRippleTheme : RippleTheme {
    @Composable
    override fun defaultColor(): Color = Color.Transparent

    @Composable
    override fun rippleAlpha(): RippleAlpha = RippleAlpha(0f, 0f, 0f, 0f)
}

private data class SessionCatalog(val base: AnimeTagCatalog, val sessionTags: List<String>, val catalog: AnimeTagCatalog)
private data class CatalogSearch(val catalog: AnimeTagCatalog, val query: String, val results: TagSearchResults)

/** OTK-17：一次数据库快照，后台构建索引；同一弹窗中选中/取消不重新统计或排列。 */
@Composable
internal fun AddAnimeTagDialog(initial: List<String>, onDismiss: () -> Unit,
    loadRows: suspend () -> List<List<String>>, onConfirm: (List<String>) -> Unit) {
    var draft by rememberSaveable { mutableStateOf(ArrayList(initial)) }
    var sessionTags by rememberSaveable { mutableStateOf(ArrayList(initial)) }
    var query by rememberSaveable { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var base by remember { mutableStateOf<AnimeTagCatalog?>(null) }
    var indexed by remember { mutableStateOf<SessionCatalog?>(null) }
    var matched by remember { mutableStateOf<CatalogSearch?>(null) }
    var failed by remember { mutableStateOf(false) }
    val latestLoader by rememberUpdatedState(loadRows)
    val builder = remember { SearchDocumentBuilder(AndroidIcuPinyinProvider()) }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val configuration = LocalConfiguration.current
    val preferWide = addAnimeTwoColumns(configuration.screenWidthDp.toFloat(), scale)
    val currentQuery = query.trim()

    LaunchedEffect(reload) {
        failed = false; base = null
        try {
            val rows = withContext(Dispatchers.IO) { latestLoader() }
            val catalog = withContext(Dispatchers.Default) { AnimeTagCatalog.build(rows, builder) { ensureActive() } }
            ensureActive(); base = catalog
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ensureActive(); failed = true }
    }
    // 新增会话标签时只更新内存索引，选中/移除普通候选不触发这一步。
    LaunchedEffect(base, sessionTags, reload) {
        val snapshot = base ?: return@LaunchedEffect
        val extras = sessionTags.toList()
        try {
            val catalog = withContext(Dispatchers.Default) { snapshot.withSessionTags(extras) { ensureActive() } }
            ensureActive(); indexed = SessionCatalog(snapshot, extras, catalog)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ensureActive(); failed = true }
    }
    val catalog = indexed?.takeIf { !failed && it.base === base && it.sessionTags == sessionTags }?.catalog
    LaunchedEffect(catalog, currentQuery, reload) {
        val current = catalog ?: return@LaunchedEffect
        try {
            val result = withContext(Dispatchers.Default) { current.search(currentQuery) { ensureActive() } }
            ensureActive(); matched = CatalogSearch(current, currentQuery, result)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ensureActive(); failed = true }
    }
    // 只有索引、会话候选及搜索词均匹配时才展示结果，过期协程不能恢复旧候选。
    val results = matched?.takeIf { !failed && catalog != null && it.catalog === catalog && it.query == currentQuery }?.results
    val canAdd = catalog != null && currentQuery.isNotBlank() && currentQuery !in draft
    fun add() {
        val ready = catalog ?: return
        if (!canAdd) return
        val selection = TagSelection(draft, sessionTags).add(query, ready)
        draft = ArrayList(selection.selected); sessionTags = ArrayList(selection.sessionTags); query = ""
    }
    fun retry() { failed = false; base = null; indexed = null; matched = null; reload++ }

    AddFormDialog("选择标签", "add_tag_dialog", onDismiss, { onConfirm(draft.toList()) },
        preferredHeight = 480.dp,
        preferredWidth = if (preferWide) (640f + 280f * (scale - 1f)).dp else 340.dp) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // 依据弹窗实际可用空间，而非设备型号；大字体或 IME 压缩时可回退。
            val wide = preferWide && maxWidth.value >= 540f + 280f * (scale - 1f)
            val short = maxHeight < (if (wide) 180.dp else 290.dp) * scale
            val search: @Composable () -> Unit = {
                TagSearchInput(query, { query = it }, canAdd,
                    if (catalog?.contains(currentQuery) == true) "选择同名标签" else "添加自定义标签", { add() })
            }
            val selected: @Composable (Modifier) -> Unit = { modifier ->
                TagSelectedArea(draft, modifier) { name ->
                    draft = ArrayList(TagSelection(draft, sessionTags).remove(name).selected)
                }
            }
            val candidates: @Composable (Modifier) -> Unit = { modifier ->
                TagCandidateArea(currentQuery, results, failed, draft, modifier, onRetry = { retry() }) { name ->
                    draft = ArrayList(TagSelection(draft, sessionTags).toggle(name).selected)
                }
            }
            val notice: @Composable () -> Unit = {
                val message = when {
                    failed -> "标签库读取失败，已选标签仍可保留"
                    catalog == null -> "正在读取标签…"
                    currentQuery.isNotEmpty() -> when {
                        currentQuery in draft -> "该标签已选中"
                        catalog.contains(currentQuery) -> "＋ 选择该同名标签"
                        else -> "＋ 创建并选择当前输入的标签"
                    }
                    results?.hasMore == true -> "显示常用的30个标签，搜索可查找更多"
                    else -> ""
                }
                Text(message, color = otakuDialogPalette().secondary, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (short) {
                // 短横屏/大字体/键盘：整个内容可滚动，区域有确定高度，底部操作仍由外层固定。
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    search()
                    if (wide) Row(Modifier.fillMaxWidth().height(180.dp * scale), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        selected(Modifier.weight(1f).fillMaxHeight())
                        candidates(Modifier.weight(1.6f).fillMaxHeight())
                    } else {
                        selected(Modifier.fillMaxWidth().height(110.dp * scale))
                        candidates(Modifier.fillMaxWidth().height(160.dp * scale))
                    }
                    notice()
                }
            } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                search()
                if (wide) Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    selected(Modifier.weight(1f).fillMaxHeight())
                    candidates(Modifier.weight(1.6f).fillMaxHeight())
                } else {
                    selected(Modifier.fillMaxWidth().height(100.dp * scale))
                    Divider(color = otakuDialogPalette().border)
                    candidates(Modifier.fillMaxWidth().weight(1f))
                }
                notice()
            }
        }
    }
}

// 标签的创建按钮保持独立；系列与标签共用同一个胶囊输入框。
@Composable
private fun TagSearchInput(query: String, onQuery: (String) -> Unit, canAdd: Boolean,
    addDescription: String, onAdd: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AddDialogSearchField(query, onQuery, placeholder = "搜索或添加标签", fieldTag = "add_tag_search",
            modifier = Modifier.weight(1f), keyboardActions = KeyboardActions(onDone = { if (canAdd) onAdd() }))
        IconButton(onClick = onAdd, enabled = canAdd, modifier = Modifier.size(48.dp).testTag("add_tag_create")) {
            Icon(Icons.Default.Add, contentDescription = addDescription, modifier = Modifier.size(26.dp),
                tint = if (canAdd) primary else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f))
        }
    }
}

@Composable
private fun TagSelectedArea(draft: List<String>, modifier: Modifier, onRemove: (String) -> Unit) {
    Column(modifier) {
        Text("已选标签 · ${draft.size}个", style = MaterialTheme.typography.titleSmall)
        Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).testTag("add_tag_selected")) {
            if (draft.isEmpty()) Text("尚未选择", color = otakuDialogPalette().secondary, style = MaterialTheme.typography.bodySmall)
            else CompositionLocalProvider(LocalRippleTheme provides TagSelectionNoRippleTheme) {
                AddSelectedTags(draft, onRemove = onRemove)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagCandidateArea(query: String, results: TagSearchResults?, failed: Boolean, draft: List<String>,
    modifier: Modifier, onRetry: () -> Unit, onToggle: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val palette = otakuDialogPalette()
    Column(modifier) {
        Text(if (query.isEmpty()) "可选标签" else "搜索结果", style = MaterialTheme.typography.titleSmall)
        val scroll = rememberScrollState()
        LaunchedEffect(query) { scroll.scrollTo(0) }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll).testTag("add_tag_candidates")) {
            when {
                failed -> TextButton(onClick = onRetry) { Text("读取失败 · 重试") }
                results == null -> Text("正在读取…", color = palette.secondary, style = MaterialTheme.typography.bodySmall)
                results.names.isEmpty() -> Text("没有匹配的标签", color = palette.secondary, style = MaterialTheme.typography.bodySmall)
                else -> FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    results.names.forEach { tag ->
                        // 选中不增加图标、不改字体/边距；仅颜色和 selected 语义变化。
                        CompositionLocalProvider(LocalRippleTheme provides TagSelectionNoRippleTheme) {
                            FilterChip(selected = tag in draft, onClick = { onToggle(tag) },
                                label = { Text(tag, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("add_preset_$tag"),
                                colors = FilterChipDefaults.filterChipColors(containerColor = palette.container, labelColor = palette.title,
                                    selectedContainerColor = scheme.primary, selectedLabelColor = scheme.onPrimary))
                        }
                    }
                }
            }
        }
    }
}
