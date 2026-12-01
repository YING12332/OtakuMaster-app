package com.example.otakumaster.ui.screens.add

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.ui.theme.NeutralDialogElevation
import com.example.otakumaster.ui.theme.OtakuDialogShape
import com.example.otakumaster.ui.theme.otakuDialogPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** 固定窗口尺寸，候选区独立滚动；IME 和窗口变化可重新约束，不根据结果数量测量。 */
@Composable
internal fun AddFormDialog(
    title: String, tag: String, onDismiss: () -> Unit, onConfirm: () -> Unit,
    confirmEnabled: Boolean = true, busy: Boolean = false, preferredHeight: Dp = 460.dp,
    preferredWidth: Dp = 340.dp, extraFooter: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val configuration = LocalConfiguration.current
    val palette = otakuDialogPalette()
    val width = minOf(preferredWidth, (configuration.screenWidthDp.dp - 24.dp).coerceAtLeast(1.dp))
    val height = minOf(preferredHeight, (configuration.screenHeightDp.dp - 24.dp).coerceAtLeast(1.dp))
    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false,
        dismissOnBackPress = !busy, dismissOnClickOutside = !busy)) {
        // OTK-17：中性色卡片，关闭色调高程但保留自然阴影。
        NeutralDialogElevation {
            Surface(Modifier.size(width, height).testTag(tag), shape = OtakuDialogShape,
                color = palette.container, contentColor = palette.title,
                tonalElevation = 0.dp, shadowElevation = 6.dp) {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = onDismiss, enabled = !busy) { Icon(Icons.Default.Close, contentDescription = "关闭") }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth(), content = content)
                    extraFooter?.invoke()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.title),
                            border = BorderStroke(1.dp, palette.border)) { Text("取消") }
                        Button(onClick = onConfirm, enabled = confirmEnabled && !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
                            Text("确定", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddSelectedTags(tags: List<String>, enabled: Boolean = true, onRemove: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        tags.forEach { tag ->
            InputChip(selected = true, onClick = { onRemove(tag) }, enabled = enabled,
                label = { Text("$tag ×", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = InputChipDefaults.inputChipColors(selectedContainerColor = scheme.primary, selectedLabelColor = scheme.onPrimary))
        }
    }
}

/** 仅添加番剧使用。旧 SeriesQueryCard 不改；OTK-18 可再统一调用者。 */
@Composable
internal fun AddAnimeSeriesDialog(initialId: String?, initialName: String,
    search: suspend (String) -> List<AnimeSeriesEntity>, createSeries: suspend (String) -> AnimeSeriesEntity?,
    activeSeries: suspend (String) -> AnimeSeriesEntity?, onDismiss: () -> Unit, onConfirm: (AnimeSeriesEntity) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf(initialId) }
    var selectedName by rememberSaveable { mutableStateOf(initialName) }
    var reload by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf(emptyList<AnimeSeriesEntity>()) }
    var loading by remember { mutableStateOf(true) }
    var loadedQuery by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val trimmed = query.trim()
    // 查询刷新不重置已选项，取消过期查询，确保不会显示旧结果。
    LaunchedEffect(trimmed, reload) {
        loading = true; error = null; list = emptyList(); loadedQuery = null
        try {
            val results = withContext(Dispatchers.IO) { search(trimmed) }
            coroutineContext.ensureActive()
            list = results; loadedQuery = trimmed
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { coroutineContext.ensureActive(); error = "系列加载失败" }
        finally { if (coroutineContext[kotlinx.coroutines.Job]?.isActive == true) loading = false }
    }
    fun create() {
        if (busy || loading || trimmed.isEmpty() || loadedQuery != trimmed) return
        busy = true; error = null
        scope.launch {
            try {
                val created = withContext(Dispatchers.IO) { createSeries(trimmed) }
                if (created != null) { selectedId = created.id; selectedName = created.name; query = ""; reload++ }
                else error = "系列创建失败，请重试"
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = "系列创建失败，请重试" }
            finally { busy = false }
        }
    }
    fun confirm() {
        val id = selectedId ?: return
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                val current = withContext(Dispatchers.IO) { activeSeries(id) }
                if (current != null) onConfirm(current)
                else { selectedId = null; selectedName = ""; error = "所选系列已不存在，请重新选择" }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = "系列读取失败，请重试" }
            finally { busy = false }
        }
    }
    AddFormDialog("选择系列", "add_series_dialog", onDismiss, { confirm() }, confirmEnabled = selectedId != null, busy = busy) {
        // 整个候选区可滚动，短横屏及 IME 下搜索框也可随内容滚动，底部保持固定。
        LazyColumn(Modifier.fillMaxSize().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                AddDialogSearchField(query = query,
                    onQuery = { if (it.trim() != query.trim()) { loading = true; loadedQuery = null }; query = it },
                    placeholder = "搜索系列", fieldTag = "add_series_search",
                    modifier = Modifier.fillMaxWidth(), enabled = !busy)
            }
            if (selectedId != null) item {
                Text("已选：$selectedName", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (error != null) item { TextButton(onClick = { reload++ }, enabled = !busy) { Text("$error · 重试") } }
            if (loading || busy || loadedQuery != trimmed && error == null) item { Text("正在读取…", Modifier.padding(8.dp)) }
            else {
                if (list.isEmpty()) item { Text("没有匹配的系列", Modifier.padding(8.dp)) }
                items(list, key = { it.id }) { item ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = item.id == selectedId,
                        enabled = !busy, role = Role.RadioButton, onClick = { selectedId = item.id; selectedName = item.name })
                        .padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(item.name, Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        RadioButton(selected = item.id == selectedId, onClick = null, enabled = !busy)
                    }
                    Divider()
                }
                if (trimmed.isNotEmpty() && loadedQuery == trimmed && list.none { it.name == trimmed }) item {
                    TextButton(onClick = { create() }, enabled = !busy) { Text("创建系列：$trimmed", maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Text("创建的系列会立即保存；取消番剧表单不会删除系列。", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddAnimeDateDialog(initial: Long?, onDismiss: () -> Unit, onConfirm: (Long?) -> Unit) {
    val config = LocalConfiguration.current
    val scale = LocalDensity.current.fontScale
    val picker = rememberDatePickerState(initialSelectedDateMillis = initial ?: java.time.LocalDate.now().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
        initialDisplayMode = if (config.screenHeightDp < 480 * scale || config.screenWidthDp < 360 * scale) DisplayMode.Input else DisplayMode.Picker)
    AddFormDialog("添加时间", "add_date_dialog", onDismiss, { onConfirm(picker.selectedDateMillis) },
        confirmEnabled = picker.selectedDateMillis != null, preferredHeight = 600.dp, preferredWidth = 380.dp,
        extraFooter = { TextButton(onClick = { onConfirm(null) }) { Text("恢复当前时间") } }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // 日期选择器的内部容器同样明确使用中性色，避免外白内绿。
            DatePicker(state = picker, colors = DatePickerDefaults.colors(containerColor = otakuDialogPalette().container))
        }
    }
}
