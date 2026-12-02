package com.example.otakumaster.ui.screens.add

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.data.query.SeriesDeletePreview
import com.example.otakumaster.data.query.SeriesDeleteResult
import com.example.otakumaster.data.query.SeriesRenameResult
import com.example.otakumaster.data.repository.AnimeSeriesRepository
import com.example.otakumaster.ui.theme.NeutralDialogElevation
import com.example.otakumaster.ui.theme.OtakuDialogShape
import com.example.otakumaster.ui.theme.otakuDialogPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

/** 管理与详情共用的中性卡片，内容可滚动，底部操作固定。 */
@Composable
private fun SeriesManageDialog(title: String, tag: String, action: String, enabled: Boolean,
    busy: Boolean, destructive: Boolean = false, onDismiss: () -> Unit, onConfirm: () -> Unit,
    body: @Composable ColumnScope.() -> Unit) {
    val palette = otakuDialogPalette()
    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(
        usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = !busy)) {
        NeutralDialogElevation {
            Surface(Modifier.padding(horizontal = 12.dp).widthIn(max = 340.dp).fillMaxWidth().testTag(tag),
                shape = OtakuDialogShape, color = palette.container, contentColor = palette.title,
                tonalElevation = 0.dp, shadowElevation = 6.dp) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = onDismiss, enabled = !busy) { Icon(Icons.Default.Close, "关闭") }
                    }
                    Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, palette.border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.title)) { Text("取消") }
                        Button(onClick = onConfirm, enabled = enabled && !busy, modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                contentColor = if (destructive) MaterialTheme.colorScheme.onError else Color.White)) {
                            Text(if (busy) "处理中…" else action)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeriesManageRenameDialog(repo: AnimeSeriesRepository, id: String, initialName: String,
    onDismiss: () -> Unit, onSaved: (String) -> Unit, onBusyChanged: (Boolean) -> Unit = {}) {
    var input by rememberSaveable(id) { mutableStateOf(initialName) }
    var expectedName by rememberSaveable(id) { mutableStateOf(initialName) }
    var rows by remember { mutableStateOf<List<com.example.otakumaster.data.query.SeriesManagementRecord>?>(null) }
    var readFailed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var message by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(repo, id, retry) {
        readFailed = false
        rows = null
        try { repo.observeManagementRows().collect { rows = it } }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { readFailed = true; rows = null }
    }
    val current = rows?.firstOrNull { it.id == id }
    val name = input.trim()
    val duplicate = rows?.any { it.id != id && it.name == name } == true
    val changedExternally = current != null && current.name != expectedName
    val enabled = rows != null && current != null && !changedExternally && name.isNotEmpty() &&
        name != expectedName.trim() && !duplicate && !readFailed
    SeriesManageDialog("修改系列名称", "manage_series_rename_dialog", "保存", enabled, busy,
        onDismiss = onDismiss, onConfirm = {
            if (enabled && !busy) {
                busy = true; onBusyChanged(true); message = null
                scope.launch {
                    try {
                        when (repo.renameManagedSeries(id, expectedName, name)) {
                            SeriesRenameResult.Applied -> onSaved(name)
                            SeriesRenameResult.Duplicate -> message = "已存在同名系列"
                            SeriesRenameResult.Unchanged -> message = "名称未改变"
                            SeriesRenameResult.Changed -> message = "系列名称已变化，请核对后重试"
                            SeriesRenameResult.Missing -> message = "系列已不存在或已删除"
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { message = "保存失败，请重试" }
                    finally { busy = false; onBusyChanged(false) }
                }
            }
        }) {
        Text("系列名称", style = MaterialTheme.typography.bodyMedium)
        // 与搜索胶囊一致的中性输入底色、圆角及焦点描边；改名不显示搜索图标。
        AddDialogSearchField(input, { input = it; message = null }, "输入系列名称", "manage_series_rename_input",
            Modifier.fillMaxWidth(), enabled = !busy, showSearchIcon = false, clearDescription = "清空名称")
        val feedback = message ?: when {
            readFailed -> "系列读取失败"
            rows == null -> "正在读取系列…"
            current == null -> "系列已不存在或已删除"
            changedExternally -> "系列名称已变化：${current.name}"
            name.isEmpty() -> "请输入系列名称"
            duplicate -> "已存在同名系列"
            name == expectedName.trim() -> "名称未改变"
            else -> "修改名称不会影响系列内的番剧。"
        }
        Text(feedback, style = MaterialTheme.typography.bodySmall,
            color = if (message != null || readFailed || duplicate || changedExternally) MaterialTheme.colorScheme.error else otakuDialogPalette().secondary)
        if (readFailed) TextButton(onClick = { retry++ }, enabled = !busy) { Text("重试") }
        if (changedExternally && current != null) TextButton(onClick = {
            expectedName = current.name; message = null
        }, enabled = !busy) { Text("以当前名称为基准") }
    }
}

/** 每次打开均不勾选；成员集合变化时重新确认，禁止静默扩大删除范围。 */
@Composable
internal fun SeriesManageDeleteDialog(repo: AnimeSeriesRepository, id: String, initialName: String,
    onDismiss: () -> Unit, onDeleted: (Int) -> Unit, onBusyChanged: (Boolean) -> Unit = {}) {
    var preview by remember { mutableStateOf<SeriesDeletePreview?>(null) }
    // 不使用跨会话持久偏好；旋转后重新读取影响范围，默认也恢复为不勾选。
    var sync by remember(id) { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(repo, id, retry) {
        loading = true; failed = false; preview = null; sync = false; message = null
        try { preview = repo.previewManagedDelete(id) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { failed = true }
        finally { loading = false }
    }
    val snapshot = preview
    val count = snapshot?.animeCount ?: 0
    SeriesManageDialog("删除系列", "manage_series_delete_dialog", "删除", snapshot != null && !loading && !failed,
        busy, destructive = true, onDismiss = onDismiss, onConfirm = {
            if (!busy && snapshot != null && !loading && !failed) {
                val deleteAnime = sync && count > 0
                busy = true; onBusyChanged(true); message = null
                scope.launch {
                    try {
                        when (val result = repo.deleteManagedSeries(snapshot, deleteAnime)) {
                            is SeriesDeleteResult.Deleted -> onDeleted(result.animeCount)
                            is SeriesDeleteResult.Changed -> {
                                preview = result.preview; sync = false
                                message = "系列或成员已变化，请重新确认"
                            }
                            SeriesDeleteResult.Missing -> { preview = null; sync = false; message = "系列已不存在或已删除" }
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { message = "删除失败，请重试" }
                    finally { busy = false; onBusyChanged(false) }
                }
            }
        }) {
        Text("确定删除「${snapshot?.name ?: initialName}」吗？")
        if (loading) Text("正在读取系列…")
        else if (failed) TextButton(onClick = { retry++ }) { Text("读取失败，重试") }
        else if (snapshot != null) {
            val canToggle = !busy && count > 0
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = sync,
                enabled = canToggle, role = Role.Checkbox, onValueChange = { sync = it }).testTag("manage_series_delete_members"),
                verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = sync, onCheckedChange = null, enabled = canToggle)
                Spacer(Modifier.width(8.dp))
                Text("同步删除系列中所有番剧", color = if (canToggle || busy) otakuDialogPalette().title else otakuDialogPalette().secondary)
            }
            // 严格使用用户确认的两种提示，不另加长说明。
            Text(if (sync && count > 0) "将同时删除系列中的${count}部番剧" else "所有关联番剧均改为无系列",
                Modifier.testTag("manage_series_delete_hint"), style = MaterialTheme.typography.bodyMedium,
                color = if (sync && count > 0) MaterialTheme.colorScheme.error else otakuDialogPalette().secondary)
        } else if (message == null) Text("系列已不存在或已删除")
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
