package com.example.otakumaster.ui.screens.detail

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.query.AnimeQueryParams
import com.example.otakumaster.data.query.AnimeScope
import com.example.otakumaster.ui.components.SeriesQueryCard
import com.example.otakumaster.ui.theme.OtakuPrimary
import com.example.otakumaster.utils.CopyToClipboard.copyTextToClipboard
import com.example.otakumaster.utils.TimeUtils.formatDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AnimeDetailScreen：番剧详情页
 * - 顶部：状态下拉菜单（移动到 想看/在看/看完/弃番）
 * - 顶部：编辑↔保存；保存成功后退出编辑模式
 * - 编辑模式下：底部提供删除（软删除 + 二次确认）和取消（回滚未保存内容）
 * - 信息顺序：标题、标签、简介、添加时间、系列
 *   - 无系列：显示“添加到系列”按钮（不需要编辑模式）
 *   - 有系列：显示系列名；要修改系列必须进入编辑模式
 */
@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun AnimeDetailScreen(
    navController: NavHostController,
    animeId: String
) {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val animeRepo = app.animeRepository
    val seriesRepo = app.animeSeriesRepository
    val statusEventRepo = remember(app) { app.animeStatusEventRepository }
    val scope = rememberCoroutineScope()

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    // ---------- Load states ----------
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var anime by remember { mutableStateOf<AnimeEntity?>(null) }
    var seriesName by remember { mutableStateOf<String?>(null) }
    var seriesId by remember { mutableStateOf<String?>(null) }

    // ---------- Edit states ----------
    var isEditing by remember { mutableStateOf(false) }
    var editTitle by remember { mutableStateOf("") }
    var editDesc by remember { mutableStateOf("") }
    var editTags by remember { mutableStateOf(setOf<String>()) }

    // dialogs
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var newTagInput by remember { mutableStateOf("") }

    // series picker dialog
    var showSeriesPicker by remember { mutableStateOf(false) }

    // status menu
    var statusMenuExpanded by remember { mutableStateOf(false) }

    // saving flags
    var isSaving by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var isChangingStatus by remember { mutableStateOf(false) }

    var showTraceCard by remember { mutableStateOf(false) }

    suspend fun reload() {
        isLoading = true
        loadError = null
        try {
            // 临时单条读取：repo.list(ALL) 再 find
            val a = withContext(Dispatchers.IO) {
                animeRepo.list(AnimeQueryParams(scope = AnimeScope.ALL))
                    .firstOrNull { it.id == animeId }
            }
            anime = a
            if (a != null) {
                editTitle = a.title
                editDesc = a.description
                editTags = a.tags.toSet()

                seriesName = withContext(Dispatchers.IO) {
                    a.seriesId?.let { sid -> seriesRepo.getActiveById(sid)?.name }
                }
                seriesId = a.seriesId
            } else {
                seriesName = null
            }
        } catch (e: Exception) {
            loadError = e.message ?: "加载失败"
            anime = null
            seriesName = null
        } finally {
            isLoading = false
        }
    }

    fun cancelEdit() {
        isEditing = false
        anime?.let {
            editTitle = it.title
            editDesc = it.description
            editTags = it.tags.toSet()
        }
    }

    // 保存标题、简介和标签；失败时保留编辑模式和输入内容，便于重试。
    fun saveEdit() {
        val current = anime ?: return
        if (!isEditing || isLoading || isSaving || isDeleting || isChangingStatus) return
        val newTitle = editTitle.trim()
        if (newTitle.isEmpty()) {
            toast("标题不能为空")
            return
        }
        // 在启动后台写入前固定本次提交的数据，避免异步读取可变的编辑状态。
        val updated = current.copy(
            title = newTitle,
            description = editDesc.trim(),
            tags = editTags.toList()
        )
        isSaving = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    animeRepo.updateAnime(updated)
                }
                toast("已保存")
                isEditing = false
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast("保存失败：${e.message ?: "未知错误"}")
            } finally {
                isSaving = false
            }
        }
    }

    // ✅ 必须在 TopAppBar 使用之前定义
    fun changeStatus(a: AnimeEntity?, to: String) {
        val current = a ?: return
        if (current.currentStatus == to) return
        if (isChangingStatus) return

        isChangingStatus = true
        scope.launch {
            try {
                val now = System.currentTimeMillis()
                withContext(Dispatchers.IO) {
                    animeRepo.changeStatus(current.id, to, now)
                }
                toast("已移动到：${to.toZhStatus()}")
                reload()
            } catch (e: Exception) {
                toast("修改状态失败：${e.message ?: "未知错误"}")
            } finally {
                isChangingStatus = false
            }
        }
    }

    LaunchedEffect(animeId) { reload() }

    // ---------- UI ----------
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("番剧详情") },
                navigationIcon = {
                    IconButton(
                        enabled = !isSaving && !isDeleting && !isChangingStatus,
                        onClick = { navController.popBackStack() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBackIosNew,
                            contentDescription = null
//                            tint = OtakuPrimary
                        )
                    }
                },
                actions = {
                    // ① 状态下拉（放顶部）
                    TextButton(
                        enabled = anime != null && !isSaving && !isDeleting && !isChangingStatus,
                        onClick = { statusMenuExpanded = true }
                    ) {
                        Text(
                            text = anime?.currentStatus?.toZhStatus() ?: "状态",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    DropdownMenu(
                        expanded = statusMenuExpanded,
                        onDismissRequest = { statusMenuExpanded = false }
                    ) {
                        StatusMenuItem("移动到想看", enabled = anime?.currentStatus != "plan") {
                            statusMenuExpanded = false
                            changeStatus(anime, "plan")
                        }
                        StatusMenuItem("移动到在看", enabled = anime?.currentStatus != "watching") {
                            statusMenuExpanded = false
                            changeStatus(anime, "watching")
                        }
                        StatusMenuItem(
                            "移动到看完",
                            enabled = anime?.currentStatus != "completed"
                        ) {
                            statusMenuExpanded = false
                            changeStatus(anime, "completed")
                        }
                        StatusMenuItem("移动到弃番", enabled = anime?.currentStatus != "dropped") {
                            statusMenuExpanded = false
                            changeStatus(anime, "dropped")
                        }
                    }

                    // 查看当前番剧的全部状态历史，状态写入完成后才允许打开。
                    IconButton(
                        enabled = anime != null && !isLoading && !isDeleting && !isChangingStatus,
                        onClick = { showTraceCard = true }
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = "查看状态历史",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .width(35.dp)
                                .height(35.dp)
                                .padding(5.dp)
                        )
                    }

                    // 顶部负责进入编辑和保存；取消操作移至底部。
                    TextButton(
                        enabled = anime != null && !isLoading && !isSaving && !isDeleting &&
                            !isChangingStatus && (!isEditing || editTitle.trim().isNotEmpty()),
                        onClick = {
                            if (!isEditing) isEditing = true else saveEdit()
                        }
                    ) {
                        Text(if (isSaving) "保存中…" else if (isEditing) "保存" else "编辑")
                    }
                },
                windowInsets = WindowInsets(0)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                isLoading -> {
                    Text("加载中…", color = MaterialTheme.colorScheme.onBackground)
                }

                loadError != null -> {
                    Text("加载失败：$loadError", color = MaterialTheme.colorScheme.error)
                }

                anime == null -> {
                    Text("番剧不存在或已删除", color = MaterialTheme.colorScheme.onBackground)
                }

                else -> {
                    val a = anime!!

                    ElevatedCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // 1) 标题
                            if (!isEditing) {
                                Text(
                                    text = a.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.combinedClickable(onLongClick = {
                                        copyTextToClipboard(
                                            context,
                                            a.title.ifBlank { "" })
                                    }, onClick = {})
                                )
                            } else {
                                OutlinedTextField(
                                    value = editTitle,
                                    onValueChange = { editTitle = it },
                                    label = { Text("标题") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !isSaving
                                )
                            }

                            Divider()

                            // 2) 标签
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("标签", style = MaterialTheme.typography.titleSmall)
                                if (isEditing) {
                                    TextButton(
                                        enabled = !isSaving,
                                        onClick = {
                                            newTagInput = ""
                                            showTagDialog = true
                                        }
                                    ) { Text("添加标签") }
                                }
                            }

                            if (editTags.isEmpty()) {
                                Text(
                                    "暂无标签",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    editTags.forEach { tag ->
                                        FilterChip(
                                            selected = true,
                                            onClick = {
                                                if (isEditing && !isSaving) {
                                                    editTags = editTags - tag
                                                }
                                            },
                                            label = { Text(tag) }
                                        )
                                    }
                                }
                                if (isEditing) {
                                    Text(
                                        "提示：编辑模式下点击标签可移除",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Divider()

                            // 3) 简介
                            if (!isEditing) {
                                Text("简介", style = MaterialTheme.typography.titleSmall)
                                val displayDesc = a.description.ifBlank { "目前没有简介哦" }
                                Text(
                                    text = displayDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.combinedClickable(onLongClick = {
                                        copyTextToClipboard(
                                            context,
                                            a.description.ifBlank { "" })
                                    }, onClick = {})
                                )
                            } else {
                                OutlinedTextField(
                                    value = editDesc,
                                    onValueChange = { editDesc = it },
                                    label = { Text("简介") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !isSaving
                                )
                            }

                            Divider()

                            // 4) 添加时间
                            Text("添加时间", style = MaterialTheme.typography.titleSmall)
                            Text(
                                formatDate(a.createdAt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Divider()

                            // 5) 系列
                            Text("系列", style = MaterialTheme.typography.titleSmall)

                            val hasSeries = !a.seriesId.isNullOrBlank()
                            if (hasSeries) {
                                Text(seriesName ?: "未命名系列")

                                if (isEditing) {
                                    TextButton(
                                        enabled = !isSaving,
                                        onClick = { showSeriesPicker = true }
                                    ) { Text("修改系列") }
                                }
                            } else {
                                Text(
                                    "当前未加入系列",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    enabled = !isSaving,
                                    onClick = { showSeriesPicker = true }
                                ) { Text("添加到系列") }
                            }

                            // 编辑模式操作区：删除 + 取消；保存由顶部按钮执行。
                            if (isEditing) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        enabled = !isSaving,
                                        onClick = { showDeleteDialog = true }
                                    ) { Text("删除", color = MaterialTheme.colorScheme.error) }

                                    TextButton(
                                        enabled = !isSaving && !isDeleting && !isChangingStatus,
                                        // 复用原顶部取消行为，退出编辑并恢复未保存的字段。
                                        onClick = { cancelEdit() }
                                    ) { Text("取消") }
                                }
                            }
                        }
                    }
                    AnimeTextDetail(animeId, true)
                }
            }
        }
    }

    // ---------- 删除确认 ----------
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteDialog = false },
            title = { Text("删除番剧") },
            text = { Text("确定要删除该番剧吗？\n删除后将不会在列表中显示。") },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        val a = anime ?: return@TextButton
                        isDeleting = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    animeRepo.softDeleteAnime(a.id)
                                }
                                toast("已删除")
                                showDeleteDialog = false
                                navController.popBackStack()
                            } catch (e: Exception) {
                                toast("删除失败：${e.message ?: "未知错误"}")
                                isDeleting = false
                            }
                        }
                    }
                ) {
                    Text(
                        if (isDeleting) "删除中…" else "确认删除",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { showDeleteDialog = false }
                ) { Text("取消") }
            }
        )
    }

    // ---------- 系列卡片 ----------
    SeriesQueryCard(
        visible = showSeriesPicker,
        repo = seriesRepo,
        nowSeriesId = seriesId,
        onDismiss = { showSeriesPicker = false },
        onConfirm = { seriesEntity ->
            scope.launch {
                try {
                    if (seriesEntity == null) {
                        animeRepo.updateAnime(anime?.copy(seriesId = null) ?: return@launch)
                    } else {
                        animeRepo.updateAnime(
                            anime?.copy(seriesId = seriesEntity.id) ?: return@launch
                        )
                    }
                } catch (e: Exception) {
                    toast("保存系列失败")
                }
                reload()
            }
            showSeriesPicker = false
        }
    )

    // ---------- 添加标签弹窗 ----------
    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("添加标签") },
            text = {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it },
                    singleLine = true,
                    label = { Text("标签名称") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = newTagInput.trim()
                    if (t.isNotEmpty()) editTags = editTags + t
                    showTagDialog = false
                }) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) { Text("取消") }
            }
        )
    }

    // ---------- 状态历史时间轴（最新记录在最上方） ----------
    if (showTraceCard) {
        // 状态限定在弹窗内，每次重新打开都会查询，避免展示上次的旧记录。
        var events by remember(animeId) { mutableStateOf(emptyList<AnimeStatusEventEntity>()) }
        var traceLoading by remember(animeId) { mutableStateOf(true) }
        var traceError by remember(animeId) { mutableStateOf<String?>(null) }
        var retryCount by remember(animeId) { mutableStateOf(0) }
        val latestColor = MaterialTheme.colorScheme.primary
        val nodeColor = MaterialTheme.colorScheme.outline
        val lineColor = MaterialTheme.colorScheme.outlineVariant

        LaunchedEffect(animeId, retryCount) {
            traceLoading = true
            traceError = null
            try {
                // 仓库已按 changedAt 倒序返回，不去重、不截断历史记录。
                events = withContext(Dispatchers.IO) {
                    statusEventRepo.timelineDesc(animeId)
                }
            } catch (e: CancellationException) {
                // 关闭弹窗或切换番剧时正常取消，不当作加载失败。
                throw e
            } catch (e: Exception) {
                traceError = "加载状态历史失败，请重试"
            } finally {
                traceLoading = false
            }
        }

        AlertDialog(
            onDismissRequest = { showTraceCard = false },
            // 固定宽度，避免加载提示和时间轴列表的宽度不同。
            modifier = Modifier.width(320.dp),
            title = {  },
            text = {
                // 所有状态共用固定高度；窄屏或横屏时仍遵守父布局约束。
                Box(
                    modifier = Modifier.fillMaxWidth().height(400.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        traceLoading -> Text("正在加载状态历史…")
                        traceError != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(traceError.orEmpty(), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { retryCount++ }) { Text("重试") }
                        }
                        events.isEmpty() -> Text("暂无状态变化记录")
                        else -> LazyColumn(
                            // 列表填满预留区域，记录增多时只滚动，不改变弹窗大小。
                            modifier = Modifier.fillMaxSize()
                        ) {
                        itemsIndexed(events, key = { _, event -> event.id }) { index, event ->
                            val isLatest = index == 0
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        // 竖线连接各节点，首尾收口；节点高度随文字区域自适应。
                                        val x = 6.dp.toPx()
                                        val y = 10.dp.toPx()
                                        val startY = if (isLatest) y else 0f
                                        val endY = if (index == events.lastIndex) y else size.height
                                        if (endY > startY) {
                                            drawLine(
                                                color = lineColor,
                                                start = Offset(x, startY),
                                                end = Offset(x, endY),
                                                strokeWidth = 2.dp.toPx()
                                            )
                                        }
                                        drawCircle(
                                            color = if (isLatest) latestColor else nodeColor,
                                            radius = 4.dp.toPx(),
                                            center = Offset(x, y)
                                        )
                                    }
                                    .padding(start = 24.dp, bottom = 20.dp)
                            ) {
                                Text(
                                    text = event.status.toZhStatus() + if (isLatest) "（最新）" else "",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isLatest) latestColor else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatDate(event.changedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        }
                    }
                }
            },
            confirmButton = {
//                TextButton(onClick = { showTraceCard = false }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun StatusMenuItem(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        onClick = onClick
    )
}

private fun String.toZhStatus(): String = when (this) {
    "plan" -> "想看"
    "watching" -> "在看"
    "completed" -> "看完"
    "dropped" -> "弃番"
    else -> this
}