package com.example.otakumaster.ui.screens.detail

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.ui.theme.NeutralDialogElevation
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.ui.theme.otakuDialogPalette

/** OTK-23：同一个 Dialog、同一个输入组件与会话草稿；全屏切换不新建编辑窗口。 */
@Composable
internal fun AnimeTraceEditor(
    draft: AnimeTraceDraft,
    busy: Boolean,
    canAct: Boolean,
    refreshFailed: Boolean,
    onText: (String) -> Unit,
    onToggleFullscreen: () -> Unit,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    saveAllowed: Boolean = true,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val palette = otakuDialogPalette()
    val primary = MaterialTheme.colorScheme.primary
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp.coerceAtLeast(1.dp)
    val screenHeight = configuration.screenHeightDp.dp.coerceAtLeast(1.dp)
    val normalWidth = minOf(340.dp, (screenWidth - 24.dp).coerceAtLeast(1.dp))
    val normalHeight = minOf(350.dp, (screenHeight - 24.dp).coerceAtLeast(1.dp))
    val width by animateDpAsState(if (draft.fullscreen) screenWidth else normalWidth,
        tween(OtakuMotion.ExpandCollapse), label = "trace_editor_width")
    val height by animateDpAsState(if (draft.fullscreen) screenHeight else normalHeight,
        tween(OtakuMotion.ExpandCollapse), label = "trace_editor_height")
    val corner by animateDpAsState(if (draft.fullscreen) 0.dp else 20.dp,
        tween(OtakuMotion.ExpandCollapse), label = "trace_editor_corner")
    val adding = draft.original == null
    val saveEnabled = canAct && !busy && draft.canSave && saveAllowed
    var focused by remember { mutableStateOf(false) }
    // 只有真正结束本次编辑才需要确认；旋转屏幕时保留确认状态。
    var showDiscardConfirmation by rememberSaveable { mutableStateOf(false) }

    fun requestClose(close: () -> Unit) {
        if (busy || showDiscardConfirmation) return
        if (draft.hasUnsavedChanges) showDiscardConfirmation = true
        else close()
    }

    Dialog(onDismissRequest = {
        if (!busy && !showDiscardConfirmation) {
            // 全屏下返回只收起编辑器，不关闭、不丢草稿。
            if (draft.fullscreen) onDismiss() else requestClose(onDismiss)
        }
    },
        properties = DialogProperties(usePlatformDefaultWidth = false,
            dismissOnBackPress = !busy, dismissOnClickOutside = !busy && !draft.fullscreen)) {
        NeutralDialogElevation {
            // 固定首选尺寸由窗口约束收缩（横屏/IME/分屏），不由文字行数决定。
            Surface(Modifier.size(width, height).testTag("detail_trace_editor"),
                shape = RoundedCornerShape(corner), color = palette.container,
                contentColor = palette.title, tonalElevation = 0.dp,
                shadowElevation = if (draft.fullscreen) 0.dp else 6.dp) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val compact = maxHeight < 260.dp || maxWidth < 300.dp
                    val padding = if (compact) 8.dp else if (draft.fullscreen) 16.dp else 20.dp
                    val gap = if (compact) 4.dp else 10.dp
                    // 横屏键盘占用较大时，将操作并入标题行，为正文保留可编辑空间。
                    val inlineActions = maxHeight < 180.dp && maxWidth >= 300.dp
                    val actions: @Composable () -> Unit = {
                        TextButton(onClick = { requestClose(onCancel) }, enabled = !busy,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("detail_trace_cancel"),
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.title,
                                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .38f))) { Text("取消") }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onSave, enabled = saveEnabled,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("detail_trace_save"),
                            colors = ButtonDefaults.textButtonColors(contentColor = primary,
                                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .38f))) {
                            Text(if (busy) "保存中…" else if (adding) "添加" else "保存")
                        }
                    }
                    Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(gap)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (adding) "添加痕迹" else "编辑痕迹", Modifier.weight(1f),
                                style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (inlineActions) actions()
                            IconButton(onClick = onToggleFullscreen, enabled = !busy,
                                modifier = Modifier.size(48.dp).testTag("detail_trace_fullscreen")) {
                                Icon(if (draft.fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = if (draft.fullscreen) "退出全屏" else "全屏编辑",
                                    modifier = Modifier.size(22.dp), tint = if (busy) palette.secondary.copy(alpha = .38f) else palette.secondary)
                            }
                        }
                        // OTK-26：系列新增痕迹需要选择所属番剧；其它详情编辑器不传此插槽，原布局不变。
                        extraContent?.invoke(this)
                        // BasicTextField 自身处理多行滚动、光标跟随及选择；不套第二个垂直滚动容器。
                        val shape = RoundedCornerShape(14.dp)
                        BasicTextField(value = draft.text, onValueChange = onText, enabled = !busy,
                            singleLine = false, maxLines = Int.MAX_VALUE,
                            modifier = Modifier.weight(1f).fillMaxWidth().testTag("detail_trace_input")
                                .onFocusChanged { focused = it.isFocused }
                                .semantics { contentDescription = "痕迹正文" },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.title, lineHeight = 26.sp),
                            cursorBrush = SolidColor(primary), decorationBox = { inner ->
                                Box(Modifier.fillMaxSize().background(palette.input, shape)
                                    .border(1.dp, if (focused && !busy) primary else palette.border, shape)
                                    .padding(if (compact) 8.dp else 14.dp)) {
                                    if (draft.text.isEmpty()) Text("写下想留下的文字……", color = palette.secondary,
                                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp))
                                    inner()
                                }
                            })
                        if (refreshFailed) Text("资料刷新失败，请关闭弹窗后重试。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (!inlineActions) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically) { actions() }
                    }
                }
            }
        }
    }

    // 复用现有中性弹窗风格；继续编辑、返回或外部点击只关闭确认弹窗。
    // 真正放弃才调用 onCancel，避免全屏 onDismiss 仅收起而不关闭。
    if (showDiscardConfirmation) {
        OtakuNeutralAlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            title = { Text("放弃未保存的修改？") },
            text = { Text("当前痕迹尚未保存，放弃后本次修改将丢失。") },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirmation = false },
                    modifier = Modifier.testTag("detail_trace_keep_editing")) {
                    Text("继续编辑", color = palette.title)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    showDiscardConfirmation = false
                    if (!busy) onCancel()
                }, modifier = Modifier.testTag("detail_trace_discard_confirm")) {
                    Text("放弃修改", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

/** 番剧与痕迹删除确认复用同一份布局、文字颜色、按钮与禁用规则。 */
@Composable
internal fun DetailDeleteConfirmation(subject: String, tagPrefix: String, busy: Boolean, canConfirm: Boolean,
                                      onCancel: () -> Unit, onConfirm: () -> Unit) {
    OtakuNeutralAlertDialog(onDismissRequest = { if (!busy) onCancel() },
        title = { Text("确认删除${subject}？") },
        text = { Text("确定要删除该${subject}吗？\n删除后将不会在正常列表中显示。") },
        dismissButton = { TextButton(enabled = !busy, onClick = onCancel, modifier = Modifier.testTag("${tagPrefix}_cancel")) {
            Text("取消", color = if (busy) MaterialTheme.colorScheme.onSurface.copy(alpha = .38f) else otakuDialogPalette().title)
        } },
        confirmButton = { TextButton(enabled = !busy && canConfirm, onClick = onConfirm, modifier = Modifier.testTag("${tagPrefix}_confirm")) {
            Text(if (busy) "删除中…" else "确认删除", color = MaterialTheme.colorScheme.error)
        } })
}
