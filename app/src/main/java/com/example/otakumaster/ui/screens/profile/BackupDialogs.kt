package com.example.otakumaster.ui.screens.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.otakumaster.core.AppInfo
import com.example.otakumaster.data.backup.*
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.screens.home.components.LibrarySearchField
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.utils.TimeUtils

@Composable
private fun NameField(value: String, label: String, hint: String, enabled: Boolean, change: (String) -> Unit) {
    val invalid = value.isNotBlank() && BackupPaths.title(value) == null
    Column {
        OutlinedTextField(value, change, Modifier.fillMaxWidth().testTag("backup_title"), singleLine = true,
            label = { Text(label) }, placeholder = { Text(hint, maxLines = 1) },
            enabled = enabled, shape = RoundedCornerShape(18.dp), colors = glassFieldColors(), isError = invalid,
            trailingIcon = if (value.isEmpty()) null else ({
                IconButton({ change("") }, enabled = enabled) { Icon(Icons.Outlined.Close, "清空名称", Modifier.size(18.dp)) }
            }))
        if (invalid) Text("请缩短名称或去掉特殊符号", Modifier.padding(top = 5.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun PrimaryAction(label: String, enabled: Boolean, busy: String?, click: () -> Unit) {
    GlassAction(click, Modifier.fillMaxWidth(), enabled = enabled && busy == null) {
        Text(busy ?: label, color = if (enabled) Color.White else LocalContentColor.current,
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

private val BackupType.icon get() = if (this == BackupType.FULL) Icons.Outlined.Inventory2 else Icons.Outlined.ListAlt

@Composable
internal fun ExportArchiveDialog(model: BackupViewModel) {
    var type by rememberSaveable { mutableStateOf(BackupType.FULL) }
    var name by rememberSaveable { mutableStateOf("") }
    val time = rememberSaveable { System.currentTimeMillis() }
    val colors = MaterialTheme.colorScheme
    val enabled = model.busy == null
    OtakuNeutralAlertDialog(model::dismiss, title = { Text("导出存档", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BackupType.entries.forEach { choice ->
                    val active = choice == type
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(if (active) colors.primaryContainer else colors.surface.copy(alpha = .58f))
                        .clickable(enabled = enabled) { type = choice }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(choice.icon, null, tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(choice.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(if (choice == BackupType.FULL) "含进度、评价、历史和设置" else "仅番剧、系列和标签",
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        RadioButton(active, null, Modifier.size(20.dp))
                    }
                }
                NameField(name, "存档名称", BackupPaths.defaultTitle(time, type), enabled) { name = it }
                if (name.isBlank()) Text("默认名称  ${BackupPaths.defaultTitle(time, type)}", color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
        }, confirmButton = {
            PrimaryAction("导出", name.isBlank() || BackupPaths.title(name) != null, model.busy) {
                model.export(type, name.takeIf { it.isNotBlank() })
            }
        })
}

@Composable
internal fun FindArchiveDialog(model: BackupViewModel, pick: () -> Unit) {
    val enabled = model.busy == null
    val colors = MaterialTheme.colorScheme
    val result = model.result
    var name by rememberSaveable(result?.sha256) { mutableStateOf("") }
    val locked by model.locked.collectAsStateWithLifecycle()
    val synced = result?.sha256 in locked
    OtakuNeutralAlertDialog(model::dismiss, title = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("导入存档", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            IconButton(pick, enabled = enabled) { Icon(Icons.Outlined.FolderOpen, "从本地文件导入") }
        }
    }, text = {
        val focus = LocalFocusManager.current
        val ready = enabled && model.query.isNotBlank()
        val search = { if (ready) { focus.clearFocus(); model.search() } }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibrarySearchField(model.query, model::changeQuery, Modifier.weight(1f), "分享 ID", "share_search",
                    enabled, search)
                FilledIconButton(search, enabled = ready, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Outlined.Search, "搜索", tint = if (ready) Color.White else colors.onSurfaceVariant)
                }
            }
            model.searchError?.let {
                Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
            if (result == null) model.busy?.let { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (result != null) {
                val type = if (result.backupType == "FULL") BackupType.FULL else BackupType.ANIME_LIST
                ArchiveSummary(type, result.backupTime, result.animeCount, result.seriesCount, result.sizeBytes)
                if (!synced) NameField(name, "本地名称（可选）", "留空保留原名", enabled) { name = it }
                else Text("此存档已同步到云端", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }, confirmButton = {
        if (result != null) PrimaryAction("下载", synced || name.isBlank() || BackupPaths.title(name) != null, model.busy) {
            model.download(name.takeIf { !synced && it.isNotBlank() })
        }
    })
}

@Composable
private fun ArchiveSummary(type: BackupType, time: Long, anime: Long?, series: Long?, size: Long) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(colors.primaryContainer.copy(alpha = .76f)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(42.dp).background(colors.surface.copy(alpha = .72f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(type.icon, null, tint = colors.onPrimaryContainer)
            }
            Column {
                Text(type.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(remember(time) { TimeUtils.formatDate(time) }, style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = colors.onPrimaryContainer.copy(alpha = .12f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            @Composable fun metric(label: String, value: String) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
            metric("番剧", anime?.toString() ?: "—")
            metric("系列", series?.toString() ?: "—")
            metric("大小", Formatter.formatShortFileSize(context, size))
        }
    }
}

@Composable
private fun DetailLine(icon: ImageVector, label: String, value: String) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(18.dp), tint = secondary)
        Text(label, color = secondary, style = MaterialTheme.typography.bodySmall)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun ArchiveDetailsDialog(model: BackupViewModel, row: ArchiveRow) {
    val meta = row.local?.manifest
    val cloud = row.cloud
    val locked by model.locked.collectAsStateWithLifecycle()
    val enabled = model.busy == null
    val editable = cloud == null && meta != null && row.hash !in locked
    if (model.dialog == BackupDialog.Rename && editable) {
        var name by rememberSaveable(row.hash) { mutableStateOf(row.name) }
        OtakuNeutralAlertDialog(model::dismiss, title = { Text("重命名") }, text = {
            NameField(name, "本地名称", row.name, enabled) { name = it }
        }, confirmButton = {
            PrimaryAction("保存", BackupPaths.title(name)?.let { it != row.name } == true, model.busy) {
                model.rename(row, name)
            }
        })
        return
    }
    val context = LocalContext.current
    OtakuNeutralAlertDialog(model::dismiss, title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.name, Modifier.weight(1f), fontWeight = FontWeight.Bold,
                style = if (row.name.length > 15) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
            if (editable) IconButton({ model.open(BackupDialog.Rename, row) }, enabled = enabled) {
                Icon(Icons.Outlined.Edit, "重命名", Modifier.size(20.dp))
            }
        }
    }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
            ArchiveSummary(row.type, row.time, meta?.statistics?.animeCount ?: cloud?.statistics?.animeCount,
                meta?.statistics?.seriesCount ?: cloud?.statistics?.seriesCount,
                cloud?.sizeBytes ?: remember(row.local) { requireNotNull(row.local).file.length() })
            row.author?.let { DetailLine(Icons.Outlined.PersonOutline, "来源", it) }
            DetailLine(Icons.Outlined.FolderOpen, "保存位置", when {
                cloud == null -> "本机"
                row.local == null -> "云端"
                else -> "本机和云端"
            })
            DetailLine(Icons.Outlined.Info, "应用版本",
                AppInfo.displayVersion(meta?.app?.versionName, meta?.app?.versionCode ?: requireNotNull(cloud).versionCode))
            if (!editable && cloud != null) {
                Text("如需改名，请左滑存档，选择“仅删除云端”。", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (cloud?.isShared == true) {
                Row(Modifier.fillMaxWidth().softPanel(15).padding(start = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("分享 ID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SelectionContainer { Text(cloud.shareId, style = MaterialTheme.typography.labelLarge) }
                    }
                    IconButton({
                        val clip = ClipData.newPlainText("分享 ID", cloud.shareId)
                        clip.description.extras = android.os.PersistableBundle().apply {
                            putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                        }
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                    }) { Icon(Icons.Outlined.ContentCopy, "复制分享 ID", Modifier.size(20.dp)) }
                }
            }
        }
    }, confirmButton = { PrimaryAction("导入", true, model.busy) { model.prepare(row) } })
}

@Composable
internal fun ImportComparison(preview: BackupRepository.ImportPreview) {
    val source = preview.backupStatistics
    val current = preview.localStatistics
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().softPanel(16).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        @Composable fun line(label: String, before: String, after: String) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), color = colors.onSurfaceVariant)
                Text(before, Modifier.weight(1f))
                Text(after, Modifier.weight(1f), fontWeight = FontWeight.Bold)
            }
        }
        line("内容", "当前", "存档")
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .5f))
        line("番剧", current.animeCount.toString(), source.animeCount.toString())
        line("系列", current.seriesCount.toString(), source.seriesCount.toString())
        if (preview.type == BackupType.FULL) {
            line("追番记录", current.eventCount.toString(), source.eventCount.toString())
            line("文本记录", current.textEntryCount.toString(), source.textEntryCount.toString())
        }
    }
}
