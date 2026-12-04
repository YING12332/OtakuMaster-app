package com.example.otakumaster.ui.screens.add

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavHostController
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.repository.AddAnimeRepository
import com.example.otakumaster.data.repository.AnimeTagRepository
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.ui.theme.otakuDialogPalette
import com.example.otakumaster.ui.components.cover.OtakuAnimeCover
import com.example.otakumaster.ui.components.cover.OtakuCoverFormat
import com.example.otakumaster.ui.components.cover.OtakuCoverType
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.screens.home.components.HomeStatusCapsule
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAnimeScreen(navController: NavHostController) {
    // -----------------------------
    // 0) 拿到 Repository（通过 Application 单例）
    // -----------------------------
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    // 事务由 AddAnimeRepository 负责；每次访问取得当前数据库实例。
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val session = remember(owner) { ViewModelProvider(owner)[AddAnimeSession::class.java] }
    val controller = remember(session, app) { session.controller(app) }
    val ui by controller.state.collectAsState()
    val draft = ui.draft
    val focus = LocalFocusManager.current
    // -----------------------------
    // 1) UI 状态
    // -----------------------------
    // 加入系列
    var showSeriesCard by rememberSaveable { mutableStateOf(false) }
    // 自定义时间
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    // 自定义标签弹窗
    var showAddTagDialog by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    // 表单校验与保存状态：状态与任务由返回栈 ViewModel 持有，旋转不取消保存。
    val entry = owner as? androidx.navigation.NavBackStackEntry
    var resumed by remember(entry) { mutableStateOf(entry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true) }
    DisposableEffect(entry, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { resumed = true; controller.refreshCheck() }
            if (event == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        entry?.lifecycle?.addObserver(observer)
        onDispose { entry?.lifecycle?.removeObserver(observer) }
    }
    // ---- 保存逻辑（完整）---- 已迁至控制器和 Repository。
    // 清掉旧错误；计算 createdAt；开始保存：禁用按钮。
    // 1) 插入番剧（拿到 id）；2) 插入状态事件：用户选择的状态 + 时间=createdAt。
    // 历史说明：旧示例 status="plan" 的注释保留，不应额外插入第二条事件。
    // 2) 插入状态事件：想看 + 时间=createdAt（原注释；实际使用用户选择的状态）
//                                            statusRepo.addEvent(
//                                                animeId = anime.id,
//                                                status = "plan",
//                                                changedAt = createdAt
//                                            )
    // 旧 createAnime 参数：currentStatus = event, // 状态
    // 旧 createAnime 参数：now = createdAt // createdAt
    LaunchedEffect(ui.saved, resumed) {
        if (ui.saved && resumed && navController.currentDestination?.route == AppRoute.AddAnime.route) {
            Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
            navController.popBackStack()
        }
    }
    fun leave() {
        if (ui.saving || ui.saved) return
        focus.clearFocus()
        if (draft.dirty) discard = true else navController.popBackStack()
    }
    BackHandler { leave() }
    // Snackbar（主流 App 常用反馈）：此页保存失败采用固定按钮上方的错误文字，避免遮挡输入。
    // -----------------------------
    // 2) Scaffold
    // -----------------------------
    Scaffold(contentWindowInsets = WindowInsets(0), topBar = {
        val compactHeader = LocalConfiguration.current.screenHeightDp < 480 * LocalDensity.current.fontScale
        val headerTouch = Modifier.pointerInput(focus, controller) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                focus.clearFocus(); controller.commitPreview()
            }
        }
        val back: @Composable () -> Unit = {
            IconButton(onClick = { leave() }, enabled = !ui.saving && !ui.saved) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
            }
        }
        if (compactHeader) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = headerTouch.fillMaxWidth()) {
                Row(Modifier.heightIn(min = 48.dp).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    back(); Text("添加番剧", style = MaterialTheme.typography.titleLarge)
                }
            }
        } else TopAppBar(title = { Text("添加番剧") }, navigationIcon = back, modifier = headerTouch, windowInsets = WindowInsets(0))
    }) { innerPadding ->
        AddAnimeForm(ui, modifier = Modifier.padding(innerPadding),
            update = controller::update, onTitle = controller::setTitle,
            onPreview = controller::commitPreview, onRetry = controller::refreshCheck,
            onDuplicate = { id ->
                focus.clearFocus()
                if (resumed && navController.currentDestination?.route == AppRoute.AddAnime.route) {
                    navController.navigate(AppRoute.AnimeDetail.create(id))
                }
            },
            onSeries = { showSeriesCard = true }, onTags = { showAddTagDialog = true },
            onDate = { showDatePicker = true }, onSave = controller::save)
    }
    // -----------------------------
    // 自定义标签弹窗
    // -----------------------------
    if (showAddTagDialog) AddAnimeTagDialog(draft.tags, onDismiss = { showAddTagDialog = false },
        loadRows = { AnimeTagRepository(app.database).loadRows() }) { tags ->
        controller.update { it.copy(tags = tags) }; showAddTagDialog = false
    }
    // 加入系列：使用本任务的固定尺寸选择器，旧 SeriesQueryCard 调用者不变。
    if (showSeriesCard) AddAnimeSeriesDialog(draft.seriesId, draft.seriesName,
        search = { AddAnimeRepository(app.database).searchSeries(it) },
        createSeries = { AddAnimeRepository(app.database).createSeries(it) },
        activeSeries = { AddAnimeRepository(app.database).activeSeries(it) },
        onDismiss = { showSeriesCard = false }) { series ->
        controller.update { it.copy(seriesId = series.id, seriesName = series.name) }; showSeriesCard = false
    }
    // -----------------------------
    // 日期选择弹窗（浮层，不影响布局）
    // -----------------------------
    if (showDatePicker) AddAnimeDateDialog(draft.createdAt, { showDatePicker = false }) { date ->
        controller.update { it.copy(createdAt = date) }; showDatePicker = false
    }
    if (discard) OtakuNeutralAlertDialog(onDismissRequest = { discard = false }, title = { Text("放弃本次添加？") },
        text = { Text("当前填写的内容尚未保存。") },
        confirmButton = { TextButton(onClick = { discard = false; navController.popBackStack() }) { Text("放弃") } },
        dismissButton = { TextButton(onClick = { discard = false },
            colors = ButtonDefaults.textButtonColors(contentColor = otakuDialogPalette().title)) { Text("继续编辑") } })
}

/** 正式表单与测试使用同一内容组件。双列与单列共用数据、焦点和滚动容器。
 * OTK-16：添加和编辑复用内容组件，但各自拥有独立会话和事务；编辑仅显示四项可修改资料。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
internal fun AddAnimeForm(
    ui: AddAnimeUi, update: ((AddAnimeDraft) -> AddAnimeDraft) -> Unit,
    onTitle: (String) -> Unit, onPreview: () -> Unit, onRetry: () -> Unit,
    onDuplicate: (String) -> Unit, onSeries: () -> Unit, onTags: () -> Unit,
    onDate: () -> Unit, onSave: () -> Unit, modifier: Modifier = Modifier,
    editMode: Boolean = false, hasChanges: Boolean = true
) {
    val draft = ui.draft
    val enabled = !ui.saving && !ui.saved
    val focus = LocalFocusManager.current
    var titleFocused by remember { mutableStateOf(false) }
    var titleBounds by remember { mutableStateOf(Rect.Zero) }
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    val latestFocused by rememberUpdatedState(titleFocused)
    val latestBounds by rememberUpdatedState(titleBounds)
    val latestOffset by rememberUpdatedState(rootOffset)
    val latestPreview by rememberUpdatedState(onPreview)
    val clearTitleFocus = { if (titleFocused) { focus.clearFocus(); latestPreview() } }
    val scale = LocalDensity.current.fontScale
    // 3) 表单内容（保持美观）；不消费点击事件，允许其继续交给按钮/滑块。
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { rootOffset = it.positionInRoot() }
        .pointerInput(focus) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (latestFocused && !latestBounds.contains(down.position + latestOffset)) {
                    focus.clearFocus(); latestPreview()
                }
            }
        }) {
        // F-R1：提前捕获外层约束，避免 RowScope 隐式接收者冲突。
        val availableWidth = maxWidth
        val wide = addAnimeTwoColumns(availableWidth.value, scale)
        val compact = maxHeight < 400.dp * scale
        val horizontal = if (wide) 20.dp else 16.dp
        val basic: @Composable () -> Unit = {
            // ===== 卡片 1：基本信息（标题 + 标签 + 简介）===== 历史分区；OTK-15 标签/简介移至详情。
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top) {
                    val coverWidth = (availableWidth * (if (wide) .12f else .26f)).coerceIn(72.dp, 112.dp)
                    Column(Modifier.width(coverWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (draft.previewTitle.isBlank()) Surface(Modifier.fillMaxWidth().aspectRatio(.75f).testTag("add_cover_empty"),
                            shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Box(contentAlignment = Alignment.Center) { Text("◇", style = MaterialTheme.typography.headlineMedium) }
                        } else OtakuAnimeCover(title = draft.previewTitle, stableKey = draft.id,
                            format = OtakuCoverFormat.Portrait, coverType = OtakuCoverType.Anime,
                            modifier = Modifier.fillMaxWidth().testTag("add_cover_preview"), shape = RoundedCornerShape(12.dp))
                        Text("封面预览", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("番剧名称 *", style = MaterialTheme.typography.titleSmall)
                        // 用户一改标题，就先清掉错误提示（体验更像主流 App）；过期检查由控制器丢弃。
                        OutlinedTextField(value = draft.title, onValueChange = onTitle,
                            enabled = enabled, singleLine = false, minLines = 1, maxLines = 6,
                            placeholder = { Text("请输入番剧名称") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); onPreview() }),
                            isError = ui.check == TitleCheck.Duplicate || ui.check == TitleCheck.Failed,
                            modifier = Modifier.fillMaxWidth().onGloballyPositioned { titleBounds = it.boundsInRoot() }
                                .onFocusChanged { state ->
                                    if (titleFocused && !state.isFocused) onPreview()
                                    titleFocused = state.isFocused
                                }.testTag("add_anime_title"))
                        when (ui.check) {
                            TitleCheck.Checking -> Text("正在检查…", style = MaterialTheme.typography.bodySmall)
                            TitleCheck.Duplicate -> {
                                Text(if (editMode) "该名称已被其他番剧使用。" else "该番剧已存在，请勿重复添加。", color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { clearTitleFocus(); ui.duplicateId?.let(onDuplicate) }, enabled = enabled) { Text("查看已有番剧") }
                            }
                            TitleCheck.Failed -> TextButton(onClick = onRetry) { Text("检查失败，重试", color = MaterialTheme.colorScheme.error) }
                            else -> Unit
                        }
                    }
                }
                // 编辑仅包含可编辑资料，不显示观看状态。
                if (!editMode) {
                    //                            Text("选择状态", style = MaterialTheme.typography.bodyLarge)
                    Text("观看状态", style = MaterialTheme.typography.titleSmall)
                    HomeStatusCapsule(selectedTab = AnimeStatusTab.entries.firstOrNull { it.name.lowercase(Locale.ROOT) == draft.status } ?: AnimeStatusTab.PLAN,
                        onTabChange = { tab -> clearTitleFocus(); update { it.copy(status = tab.name.lowercase(Locale.ROOT)) } },
                        includeAll = false, enabled = enabled)
                }
            }
        }
        val descriptionField: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("番剧简介", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(value = draft.description, onValueChange = { v -> update { it.copy(description = v) } },
                    placeholder = { Text("请输入番剧简介（选填）") }, minLines = 3, maxLines = 8, enabled = enabled,
                    modifier = Modifier.fillMaxWidth().testTag("add_anime_description"))
            }
        }
        val metadataFields: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 加入系列
                Text("所属系列", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AddSelectionButton(draft.seriesName.ifBlank { "无系列" }, { clearTitleFocus(); focus.clearFocus(); onSeries() }, enabled, Modifier.weight(1f))
                    OutlinedButton(onClick = { update { it.copy(seriesId = null, seriesName = "") } }, enabled = enabled && draft.seriesId != null,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text("清空") }
                }
                // —— 标签：放在简介上面（按你要求）—— 历史顺序；现按用户 R1 顺序放在系列之后。
                Text("标签", style = MaterialTheme.typography.titleSmall)
                AddSelectionButton(if (draft.tags.isEmpty()) "选择标签" else "已选择${draft.tags.size}个标签",
                    { clearTitleFocus(); focus.clearFocus(); onTags() }, enabled)
                AddSelectedTags(draft.tags, enabled) { tag -> update { it.copy(tags = it.tags - tag) } }
            }
        }
        val details: @Composable () -> Unit = {
            // ===== 卡片 2：高级选项 ===== 改为可展开详细信息。
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val angle by animateFloatAsState(if (draft.expanded) 180f else 0f, tween(180), label = "add_details_arrow")
                OutlinedButton(onClick = { clearTitleFocus(); update { it.copy(expanded = !it.expanded) } }, enabled = enabled,
                    modifier = Modifier.fillMaxWidth().testTag("add_anime_expand"), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text("详细信息", style = MaterialTheme.typography.titleSmall)
                        if (!draft.expanded) Text(draft.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = if (draft.expanded) "收起" else "展开", modifier = Modifier.rotate(angle))
                }
                AnimatedVisibility(draft.expanded, enter = expandVertically(tween(240)), exit = shrinkVertically(tween(240))) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        descriptionField()
                        metadataFields()
                        // 自定义时间
                        Text("添加时间", style = MaterialTheme.typography.titleSmall)
                        AddSelectionButton(draft.createdAt?.let(::formatAddDate) ?: "当前时间", { clearTitleFocus(); focus.clearFocus(); onDate() }, enabled)
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f).widthIn(max = 1120.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = horizontal, vertical = if (compact) 8.dp else 16.dp)) {
                if (wide) Row(Modifier.fillMaxWidth().testTag("add_anime_two_columns"), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        basic()
                        if (editMode) descriptionField()
                    }
                    Box(Modifier.weight(1.12f)) { if (editMode) metadataFields() else details() }
                } else Column(Modifier.fillMaxWidth().testTag("add_anime_single_column"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    basic()
                    if (editMode) { descriptionField(); metadataFields() } else details()
                }
            }
            Divider()
            Column(Modifier.widthIn(max = 1120.dp).fillMaxWidth().padding(horizontal = horizontal, vertical = if (compact) 4.dp else 10.dp),
                horizontalAlignment = if (wide) Alignment.End else Alignment.CenterHorizontally) {
                ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(onClick = { focus.clearFocus(); onPreview(); onSave() }, enabled = ui.canSave && hasChanges,
                    modifier = (if (wide) Modifier.widthIn(max = 320.dp).fillMaxWidth() else Modifier.fillMaxWidth()).heightIn(min = 48.dp).testTag("add_anime_save"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
                    Text(if (ui.saving) "保存中…" else if (editMode) "保存修改" else "保存番剧", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun AddSelectionButton(label: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier.fillMaxWidth()) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
        Text(label, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("›")
    }
}

// 保留原日期选择器返回的 UTC 日期时间戳；选中日期按 UTC 格式展示，避免西时区显示前一天。
internal fun formatAddDate(millis: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}.format(Date(millis))

// 原版本注释归档（对应实现已迁移或调整）：
// 计算 createdAt
// 开始保存：禁用按钮
