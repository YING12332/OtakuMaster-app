package com.example.otakumaster.ui.screens.detail

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.example.otakumaster.data.repository.EditAnimeRepository
import com.example.otakumaster.ui.navigation.AppRoute
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AlertDialog
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.ui.theme.otakuDialogPalette
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.room.withTransaction
import com.example.otakumaster.data.repository.AnimeRepository
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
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
 * - 顶部：编辑↔保存；保存成功后退出编辑模式（旧版，现独立编辑路由）
 * - 编辑模式下：底部提供删除（软删除 + 二次确认）和取消（回滚未保存内容）（旧版；删除迁至详情更多菜单）
 * - 信息顺序：标题、标签、简介、添加时间、系列
 *   - 无系列：显示“添加到系列”按钮（现进入编辑页，保存才写入）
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
    val seriesRepo = app.animeSeriesRepository
    val statusEventRepo = remember(app) { app.animeStatusEventRepository }
    val scope = rememberCoroutineScope()

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    // ---------- Load states ----------
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var anime by remember { mutableStateOf<AnimeEntity?>(null) }
    var seriesName by remember { mutableStateOf<String?>(null) }

    // OTK-16：独立编辑页面持有草稿；详情不再保存资料字段。
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }
    // status menu
    var statusMenuExpanded by remember { mutableStateOf(false) }

    // saving flags
    var isDeleting by remember { mutableStateOf(false) }
    var isChangingStatus by remember { mutableStateOf(false) }

    var showTraceCard by remember { mutableStateOf(false) }

    suspend fun reload() {
        isLoading = true
        loadError = null
        try {
            // 临时单条读取：repo.list(ALL) 再 find（旧方案）；现在按 ID 读取活动记录。
            val a = withContext(Dispatchers.IO) { app.database.animeDao().getActiveById(animeId) }
            anime = a
            if (a != null) {
                seriesName = withContext(Dispatchers.IO) {
                    a.seriesId?.let { sid -> seriesRepo.getActiveById(sid)?.name }
                }
            } else {
                seriesName = null
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            loadError = e.message ?: "加载失败"
            anime = null
            seriesName = null
        } finally {
            isLoading = false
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
                val changed = withContext(Dispatchers.IO) {
                    // 保留现有状态操作规则；从事务内开始读取，避免本详情页的旧实体覆盖编辑资料。
                    val db = app.database
                    db.withTransaction { AnimeRepository(db).changeStatus(current.id, to, now) }
                }
                toast(if (changed) "已移动到：${to.toZhStatus()}" else "番剧已删除或不存在")
                reload()
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                toast("修改状态失败：${e.message ?: "未知错误"}")
            } finally {
                isChangingStatus = false
            }
        }
    }

    // 返回详情时重新读取（包括编辑、重复详情返回、删除后状态）。
    val entry = LocalViewModelStoreOwner.current as? androidx.navigation.NavBackStackEntry
    var resumeCount by remember(entry) { mutableStateOf(0) }
    DisposableEffect(entry) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeCount++
        }
        entry?.lifecycle?.addObserver(observer)
        onDispose { entry?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(animeId, resumeCount) { reload() }
    BackHandler(enabled = isDeleting || isChangingStatus) { /* 等待当前写入完成 */ }
    fun openEdit() {
        if (anime != null && !isLoading && !isDeleting && !isChangingStatus) {
            navController.navigate(AppRoute.EditAnime.create(animeId)) { launchSingleTop = true }
        }
    }

    // ---------- UI ----------
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("番剧详情") },
                navigationIcon = {
                    IconButton(
                        enabled = !isDeleting && !isChangingStatus,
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
                        enabled = anime != null && !isLoading && !isDeleting && !isChangingStatus,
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
                            tint = OtakuPrimary,
                            modifier = Modifier
                                .width(35.dp)
                                .height(35.dp)
                                .padding(5.dp)
                        )
                    }

                    // 顶部负责进入编辑和保存；取消操作移至底部（旧行为，现进入独立编辑页）。
                    // 窄屏和大字体将编辑入口也放进更多菜单，避免挤压标题与状态历史入口。
                    val compactActions = LocalConfiguration.current.screenWidthDp < 380 * LocalDensity.current.fontScale
                    if (!compactActions) TextButton(enabled = anime != null && !isLoading && !isDeleting && !isChangingStatus,
                        onClick = { openEdit() }) { Text("编辑") }
                    Box {
                        IconButton(enabled = anime != null && !isLoading && !isDeleting && !isChangingStatus,
                            onClick = { moreExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
                        }
                        DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                            if (compactActions) DropdownMenuItem(text = { Text("编辑番剧") },
                                onClick = { moreExpanded = false; openEdit() })
                            DropdownMenuItem(text = { Text("删除番剧", color = MaterialTheme.colorScheme.error) },
                                onClick = { moreExpanded = false; showDeleteDialog = true })
                        }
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
                            Text(text = a.title, style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.combinedClickable(onLongClick = {
                                    copyTextToClipboard(context, a.title.ifBlank { "" })
                                }, onClick = {}))
                            Divider()
                            // 2) 标签
                            Text("标签", style = MaterialTheme.typography.titleSmall)
                            if (a.tags.isEmpty()) {
                                Text("暂无标签", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                a.tags.forEach { tag -> FilterChip(selected = true, onClick = {}, label = { Text(tag) }) }
                            }
                            Divider()
                            // 3) 简介
                            Text("简介", style = MaterialTheme.typography.titleSmall)
                            val displayDesc = a.description.ifBlank { "目前没有简介哦" }
                            Text(displayDesc, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.combinedClickable(onLongClick = {
                                    copyTextToClipboard(context, a.description.ifBlank { "" })
                                }, onClick = {}))
                            Divider()
                            // 4) 添加时间
                            Text("添加时间", style = MaterialTheme.typography.titleSmall)
                            Text(formatDate(a.createdAt), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Divider()
                            // 5) 系列
                            Text("系列", style = MaterialTheme.typography.titleSmall)
                            if (!a.seriesId.isNullOrBlank()) Text(seriesName ?: "未命名系列")
                            else {
                                Text("当前未加入系列", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                // 原“添加到系列”入口保留，改为进入编辑草稿，避免取消后仍写库。
                                TextButton(enabled = !isDeleting && !isChangingStatus, onClick = { openEdit() }) { Text("添加到系列") }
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
        AnimeDeleteConfirmation(busy = isDeleting, canConfirm = anime != null && !isLoading && !isChangingStatus,
            onCancel = { if (!isDeleting) showDeleteDialog = false }, onConfirm = confirm@{
                if (isDeleting || isLoading || isChangingStatus) return@confirm
                val a = anime ?: return@confirm
                isDeleting = true
                scope.launch {
                    try {
                        val deleted = withContext(Dispatchers.IO) { EditAnimeRepository(app.database).delete(a.id) }
                        toast(if (deleted) "已删除" else "番剧已删除或不存在")
                        showDeleteDialog = false
                        if (navController.currentBackStackEntry == entry) navController.popBackStack()
                    } catch (e: CancellationException) { throw e } catch (e: Exception) {
                        toast("删除失败：${e.message ?: "未知错误"}")
                    } finally { isDeleting = false }
                }
            })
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

/** 选择菜单不会写库；只有确认按钮才触发软删除。 */
@Composable
internal fun AnimeDeleteConfirmation(busy: Boolean, canConfirm: Boolean, onCancel: () -> Unit, onConfirm: () -> Unit) {
    OtakuNeutralAlertDialog(onDismissRequest = { if (!busy) onCancel() },
        title = { Text("确认删除番剧？") },
        text = { Text("确定要删除该番剧吗？\n删除后将不会在正常列表中显示。") },
        dismissButton = { TextButton(enabled = !busy, onClick = onCancel, modifier = Modifier.testTag("edit_delete_cancel")) { Text("取消", color = if (busy) MaterialTheme.colorScheme.onSurface.copy(alpha = .38f) else otakuDialogPalette().title) } },
        confirmButton = { TextButton(enabled = !busy && canConfirm, onClick = onConfirm, modifier = Modifier.testTag("edit_delete_confirm")) {
            Text(if (busy) "删除中…" else "确认删除", color = MaterialTheme.colorScheme.error)
        } })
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

// OTK-16 原内联编辑注释归档（已迁移至独立编辑页，不再执行旧写入逻辑）。
// ---------- Edit states ----------
// dialogs
// series picker dialog
// 保存标题、简介和标签；失败时保留编辑模式和输入内容，便于重试。
// 在启动后台写入前固定本次提交的数据，避免异步读取可变的编辑状态。
// 顶部负责进入编辑和保存；取消操作移至底部。
// 编辑模式操作区：删除 + 取消；保存由顶部按钮执行。
// 复用原顶部取消行为，退出编辑并恢复未保存的字段。
// ---------- 系列卡片 ----------
// ---------- 添加标签弹窗 ----------
