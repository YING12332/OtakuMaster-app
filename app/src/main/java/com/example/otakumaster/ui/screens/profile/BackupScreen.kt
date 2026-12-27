package com.example.otakumaster.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.example.otakumaster.data.backup.*
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.utils.TimeUtils

@Composable
internal fun BackupScreen(onBack: () -> Unit) {
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val model = remember(owner) { ViewModelProvider(owner)[BackupViewModel::class.java] }
    val context = LocalContext.current
    val user by model.profile.collectAsStateWithLifecycle()
    val local by model.local.collectAsStateWithLifecycle()
    val remote by model.remote.collectAsStateWithLifecycle()
    val account = user?.takeIf { it.mustChangePassword == false }
    val cloud = remote.takeIf { it.uid == account?.uid } ?: RemoteArchives()
    val pins by model.pinChanges.collectAsStateWithLifecycle()
    val rows = remember(local, cloud.items, pins, model.ascending) {
        archiveRows(local, cloud.items, pins, model.ascending)
    }
    val enabled = model.busy == null
    var expanded by remember { mutableStateOf<String?>(null) }
    BackHandler(!enabled || expanded != null) { expanded = null }
    LaunchedEffect(model.restart) { if (model.restart) softRestartToMain(context) }
    LaunchedEffect(account?.uid) { expanded = null }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        GlassPageBar("存档", onBack, enabled = enabled, modifier = Modifier.widthIn(max = 760.dp)) {
            IconButton({ model.open(BackupDialog.Export) }, enabled = enabled) {
                Icon(Icons.Outlined.FileUpload, "导出存档")
            }
            IconButton({ model.open(BackupDialog.Find) }, enabled = enabled) {
                Icon(Icons.Outlined.FileDownload, "导入存档")
            }
        }
        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("共 ${rows.size} 份", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton({ model.ascending = !model.ascending }) {
                    Text(if (model.ascending) "时间升序" else "时间倒序")
                    Icon(if (model.ascending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                        null, Modifier.size(16.dp))
                }
                IconButton(model::refresh, enabled = enabled && !cloud.loading) {
                    Icon(Icons.Outlined.Refresh, "刷新存档")
                }
            }
            if (!enabled || cloud.loading) {
                Text(model.busy ?: "正在同步云端存档", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
            } else if (cloud.error != null) {
                Text("${cloud.error}，点击刷新重试", Modifier.clickable { model.refresh() }.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (rows.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Inventory2, null, Modifier.size(54.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Text("暂无存档", style = MaterialTheme.typography.titleLarge)
                    Text("导出当前番剧库，或从文件与分享 ID 导入", style = MaterialTheme.typography.bodyMedium)
                }
            } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 28.dp)) {
                items(rows, key = { it.hash }) { row ->
                    ArchiveCard(row, account?.username, enabled, expanded == row.hash, model) {
                        expanded = if (it) row.hash else null
                    }
                }
            }
        }
    }
    BackupDialogs(model, rows.firstOrNull { it.hash == model.selected })
}

@Composable
internal fun ArchiveCard(row: ArchiveRow, username: String?, enabled: Boolean, expanded: Boolean,
                        model: BackupViewModel, expand: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val canRemoveCloud = row.cloud != null
    val pinLabel = if (row.pinned) "取消置顶" else "置顶"
    fun pin() { expand(false); model.pin(row) }
    fun delete(onlyCloud: Boolean) {
        expand(false)
        model.open(if (onlyCloud) BackupDialog.DeleteCloud else BackupDialog.Delete, row)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
        val width = minOf(maxWidth * .93f, if (canRemoveCloud) 254.dp else 158.dp)
        val pixels = with(LocalDensity.current) { width.toPx() }
        val fling = with(LocalDensity.current) { 380.dp.toPx() }
        // 同一个位移贯穿拖动与松手。图层内读取，滑动时不重新组合卡片或创建菜单。
        var offset by remember { mutableFloatStateOf(if (expanded) -pixels else 0f) }
        var dragging by remember { mutableStateOf(false) }
        var releaseSpeed by remember { mutableFloatStateOf(0f) }
        var release by remember { mutableIntStateOf(0) }
        val animated = LocalAnimations.current
        LaunchedEffect(expanded, dragging, pixels, release) {
            if (dragging) return@LaunchedEffect
            val end = if (expanded) -pixels else 0f
            val speed = releaseSpeed
            releaseSpeed = 0f
            if (!animated) offset = end
            if (offset != end) animate(offset, end, initialVelocity = speed,
                animationSpec = spring(dampingRatio = 1f, stiffness = 540f, visibilityThreshold = .5f)) { value, _ ->
                if (!dragging) offset = value.coerceIn(-pixels, 0f)
            }
        }
        Box(Modifier.fillMaxWidth()
            .draggable(rememberDraggableState { delta -> offset = (offset + delta).coerceIn(-pixels, 0f) },
                orientation = Orientation.Horizontal, enabled = enabled,
                onDragStarted = {
                    dragging = true
                    if (!expanded) expand(false)
                },
                onDragStopped = { velocity ->
                    releaseSpeed = velocity.coerceIn(-pixels * 8, pixels * 8)
                    expand(velocity < -fling || (velocity <= fling && offset < -pixels * .42f))
                    dragging = false
                    release++
                })
        ) {
            Row(Modifier.matchParentSize().graphicsLayer { translationX = pixels + offset }
                .then(if (expanded) Modifier else Modifier.clearAndSetSemantics { }),
                horizontalArrangement = Arrangement.End) {
                Row(Modifier.width(width).fillMaxHeight()) {
                    @Composable
                    fun action(label: String, weight: Float, icon: androidx.compose.ui.graphics.vector.ImageVector,
                               background: Color, ink: Color, click: () -> Unit) {
                        Column(Modifier.weight(weight).fillMaxHeight().background(background)
                            .clickable(enabled = enabled && expanded, onClick = click),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
                            Icon(icon, null, Modifier.size(21.dp), tint = ink)
                            Text(label, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    action(pinLabel, 1f, Icons.Outlined.PushPin, colors.secondaryContainer, colors.onSecondaryContainer, ::pin)
                    if (canRemoveCloud) action("仅删除云端", 1.45f, Icons.Outlined.CloudOff,
                        colors.tertiaryContainer, colors.onTertiaryContainer) { delete(true) }
                    action("删除", .9f, Icons.Outlined.DeleteOutline, colors.error, colors.onError) { delete(false) }
                }
            }
            Row(Modifier.graphicsLayer { translationX = offset }.fillMaxWidth().softPanel(20)
                .clip(RoundedCornerShape(20.dp)).background(colors.surface)
                .semantics {
                    customActions = buildList {
                        add(CustomAccessibilityAction(pinLabel) { pin(); true })
                        if (canRemoveCloud) add(CustomAccessibilityAction("仅删除云端") { delete(true); true })
                        add(CustomAccessibilityAction("删除") { delete(false); true })
                    }
                }
                .clickable(enabled = enabled) {
                    expand(false)
                    if (!expanded) model.open(BackupDialog.Details, row)
                }.padding(start = 14.dp, end = 10.dp, top = 15.dp, bottom = 15.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(when {
                    row.pinned -> Icons.Outlined.PushPin
                    row.cloud != null -> Icons.Outlined.CloudDone
                    row.type == BackupType.ANIME_LIST -> Icons.Outlined.ListAlt
                    else -> Icons.Outlined.Folder
                }, if (row.pinned) "已置顶" else null, Modifier.size(26.dp), tint = colors.primary)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(row.name, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(remember(row.time, row.type) { "${TimeUtils.formatDate(row.time)} · ${row.type.label}" }, style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                    if (row.author != null && row.author != (username ?: GUEST_AUTHOR)) {
                        Text("来自 ${row.author}", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    }
                    if (row.local == null) Text("仅云端", style = MaterialTheme.typography.labelSmall)
                }
                if (row.ownedBy(username)) {
                    if (row.cloud == null) IconButton({ model.upload(row) }, enabled = enabled) {
                        Icon(Icons.Outlined.CloudUpload, "上传云端", tint = colors.primary)
                    } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Switch(row.cloud.isShared, { state ->
                            if (state) model.open(BackupDialog.Share, row) else model.share(row, false)
                        }, enabled = enabled, modifier = Modifier.semantics { contentDescription = "共享存档" })
                        Text(if (row.cloud.isShared) "已共享" else "私有", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupDialogs(model: BackupViewModel, row: ArchiveRow?) {
    val enabled = model.busy == null
    val picker = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(model::selectFile) }
    val cancel: @Composable () -> Unit = {
        TextButton(model::dismiss, enabled = enabled) { Text("取消") }
    }
    when (model.dialog) {
        BackupDialog.Export -> ExportArchiveDialog(model)
        BackupDialog.Find -> FindArchiveDialog(model) { picker.launch(arrayOf("*/*")) }
        BackupDialog.Details, BackupDialog.Rename -> if (row != null) ArchiveDetailsDialog(model, row)
        BackupDialog.Share -> if (row != null) OtakuNeutralAlertDialog(
            onDismissRequest = model::dismiss, title = { Text("开启共享？") },
            text = { Text((if (row.type == BackupType.FULL) "完整存档包含观看记录、评价和设置。\n\n" else "") +
                "持有分享 ID 的人可以下载存档，并看到存档名称和导出时的用户名。关闭共享后，已下载的副本仍会保留。") },
            confirmButton = { GlassAction({ model.share(row, true) }, enabled = enabled) { Text("开启共享", color = Color.White) } },
            dismissButton = cancel)
        BackupDialog.Delete, BackupDialog.DeleteCloud -> if (row != null) {
            val only = model.dialog == BackupDialog.DeleteCloud
            AlertDialog(onDismissRequest = model::dismiss,
                title = { Text(if (only) "仅删除云端存档？" else "删除存档？") },
                text = { Text(row.name + "\n" + when {
                    only && row.local == null -> "将先下载并校验本地副本。成功后才会删除云端记录，分享 ID 将永久失效。"
                    only -> "将保留本地文件，云端记录和分享 ID 将永久失效。"
                    row.cloud == null -> "将删除本地文件，无法撤销。"
                    row.local == null -> "本机尚无副本。删除后云端存档将无法恢复，分享 ID 将永久失效。"
                    else -> "将删除本地文件和云端记录，分享 ID 将永久失效，无法撤销。"
                }) },
                confirmButton = { TextButton({ model.delete(row, only) }, enabled = enabled) {
                    Text("确认删除", color = MaterialTheme.colorScheme.error)
                } }, dismissButton = cancel)
        }
        BackupDialog.Import -> model.preview?.let { preview ->
            val list = preview.type == BackupType.ANIME_LIST
            var merge by remember(preview) { mutableStateOf(list) }
            OtakuNeutralAlertDialog(onDismissRequest = model::dismiss,
                title = { Text(if (list) "确认导入番剧清单" else "确认导入存档") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(TimeUtils.formatDate(preview.createdAt.timestamp))
                        ImportComparison(preview)
                        if (list) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                listOf(true to "合并",false to "覆盖").forEach { (value,label) ->
                                    Row(Modifier.clickable(enabled = enabled) { merge = value }.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(merge == value, null)
                                        Text(label, Modifier.padding(start = 6.dp))
                                    }
                                }
                            }
                        }
                        Text(when {
                            merge -> "合并会保留已有记录，跳过同名或已匹配的番剧。可能出现重复、遗漏或系列关联异常，请先备份。"
                            list -> "覆盖会清除当前进度、历史、评价和设置，无法撤销。请先备份。"
                            else -> "导入将覆盖当前番剧库、观看记录和设置，无法撤销。请先备份当前存档！"
                        }, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        model.busy?.let { Text(it) }
                    }
                },
                confirmButton = { GlassAction({ model.restore(merge) }, Modifier.fillMaxWidth(), enabled = enabled, destructive = !merge) {
                    Text(if (merge) "确认合并" else "确认覆盖", color = Color.White)
                } })
        }
        null -> Unit
    }
    model.message?.let { message ->
        AlertDialog(onDismissRequest = { model.message = null }, title = { Text("提示") },
            text = { Text(message) }, confirmButton = {
                TextButton({ model.message = null }) { Text("确定") }
            })
    }
}
