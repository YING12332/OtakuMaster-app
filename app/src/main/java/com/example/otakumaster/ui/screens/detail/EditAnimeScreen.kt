package com.example.otakumaster.ui.screens.detail

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.repository.AddAnimeRepository
import com.example.otakumaster.data.repository.AnimeTagRepository
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.ui.theme.otakuDialogPalette
import androidx.compose.foundation.BorderStroke
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.screens.add.AddAnimeForm
import com.example.otakumaster.ui.screens.add.AddAnimeSeriesDialog
import com.example.otakumaster.ui.screens.add.AddAnimeTagDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAnimeScreen(navController: NavHostController, animeId: String) {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val session = remember(owner) { ViewModelProvider(owner)[EditAnimeSession::class.java] }
    val controller = remember(session, app, animeId) { session.controller(app, animeId) }
    val ui by controller.state.collectAsState()
    val draft = ui.form.draft
    val focus = LocalFocusManager.current
    var showSeries by rememberSaveable { mutableStateOf(false) }
    var showTags by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var confirmReload by rememberSaveable { mutableStateOf(false) }
    val entry = owner as? NavBackStackEntry
    var resumed by remember(entry) { mutableStateOf(entry?.lifecycle?.currentState == Lifecycle.State.RESUMED) }
    DisposableEffect(entry, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { resumed = true; controller.refreshCheck() }
            if (event == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        entry?.lifecycle?.addObserver(observer)
        onDispose { entry?.lifecycle?.removeObserver(observer) }
    }
    fun pop() { if (navController.currentBackStackEntry == entry) navController.popBackStack() }
    LaunchedEffect(ui.form.saved, resumed) {
        if (ui.form.saved && resumed && navController.currentBackStackEntry == entry) {
            Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show(); pop()
        }
    }
    fun leave() {
        if (ui.form.saving || ui.form.saved) return
        focus.clearFocus()
        if (ui.dirty) discard = true else pop()
    }
    BackHandler { leave() }
    Scaffold(contentWindowInsets = WindowInsets(0), topBar = {
        val compact = LocalConfiguration.current.screenHeightDp < 480 * LocalDensity.current.fontScale
        val headerTouch = Modifier.pointerInput(focus, controller) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                focus.clearFocus(); controller.commitPreview()
            }
        }
        val back: @Composable () -> Unit = {
            IconButton(onClick = { leave() }, enabled = !ui.form.saving && !ui.form.saved) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
            }
        }
        if (compact) Surface(modifier = headerTouch.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.heightIn(min = 48.dp).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                back(); Text("编辑番剧", style = MaterialTheme.typography.titleLarge)
            }
        } else TopAppBar(title = { Text("编辑番剧") }, navigationIcon = back, modifier = headerTouch, windowInsets = WindowInsets(0))
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                ui.loadError != null || ui.missing -> Column(Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(ui.loadError ?: "番剧已删除或不存在")
                    TextButton(onClick = { if (ui.dirty) confirmReload = true else controller.load() }) { Text("重新加载") }
                    TextButton(onClick = { leave() }) { Text("返回") }
                }
                else -> {
                    // 同字段冲突不能直接覆盖；重读需要用户再次确认，避免静默清空草稿。
                    if (ui.conflict) TextButton(onClick = { confirmReload = true }) { Text("重新加载资料") }
                    AddAnimeForm(ui.form, update = controller::update, onTitle = controller::setTitle,
                        onPreview = controller::commitPreview, onRetry = controller::refreshCheck,
                        onDuplicate = { id ->
                            focus.clearFocus()
                            if (resumed && navController.currentBackStackEntry == entry && id != animeId)
                                navController.navigate(AppRoute.AnimeDetail.create(id))
                        },
                        onSeries = { showSeries = true }, onTags = { showTags = true }, onDate = {},
                        onSave = controller::save, modifier = Modifier.weight(1f), editMode = true,
                        hasChanges = ui.canSave)
                }
            }
        }
    }
    if (showTags && !ui.loading && !ui.missing) AddAnimeTagDialog(draft.tags, onDismiss = { showTags = false },
        loadRows = { AnimeTagRepository(app.database).loadRows() }) { tags ->
        controller.update { it.copy(tags = tags) }; showTags = false
    }
    if (showSeries && !ui.loading && !ui.missing) AddAnimeSeriesDialog(draft.seriesId, draft.seriesName,
        search = { AddAnimeRepository(app.database).searchSeries(it) },
        createSeries = { AddAnimeRepository(app.database).createSeries(it) },
        activeSeries = { AddAnimeRepository(app.database).activeSeries(it) },
        onDismiss = { showSeries = false }) { series ->
        controller.update { it.copy(seriesId = series.id, seriesName = series.name) }; showSeries = false
    }
    if (discard) EditDiscardDialog(onContinue = { discard = false }, onDiscard = { discard = false; pop() })
    if (confirmReload) OtakuNeutralAlertDialog(onDismissRequest = { confirmReload = false },
        title = { Text("重新加载资料？") }, text = { Text("当前未保存的修改将被放弃，并读取数据库中的最新资料。") },
        dismissButton = { TextButton(onClick = { confirmReload = false },
            colors = ButtonDefaults.textButtonColors(contentColor = otakuDialogPalette().title)) { Text("取消") } },
        confirmButton = { TextButton(onClick = { confirmReload = false; controller.load() }) { Text("重新加载") } })
}

/** 放弃在左，继续编辑在右；返回键和点击遮罩等同继续编辑。 */
@Composable
internal fun EditDiscardDialog(onContinue: () -> Unit, onDiscard: () -> Unit) {
    OtakuNeutralAlertDialog(onDismissRequest = onContinue, title = { Text("放弃本次修改？") },
        text = { Text("当前修改的内容尚未保存。") },
        // 明确使用一行两个等宽操作，不依赖 AlertDialog 默认按钮的排列或换行规则。
        confirmButton = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("edit_discard"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = otakuDialogPalette().title),
                    border = BorderStroke(1.dp, otakuDialogPalette().border)) { Text("放弃") }
                Button(onClick = onContinue, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("edit_continue"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = androidx.compose.ui.graphics.Color.White)) {
                    Text("继续编辑", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                }
            }
        })
}
