package com.example.otakumaster.ui.screens.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
import com.example.otakumaster.utils.CopyToClipboard.copyTextToClipboard
import com.example.otakumaster.utils.TimeUtils.formatDate

/** OTK-20：痕迹区由详情的 LazyColumn 管理（宽屏独立列表），数据与弹窗草稿由详情会话持有。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnimeTraceHeader(count: Int, enabled: Boolean, onAdd: () -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.heightIn(min = 48.dp)) {
            Text("痕迹", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("$count 条记录", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = onAdd, enabled = enabled, shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("detail_add_trace"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Text("添加痕迹", fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AnimeTraceCard(item: AnimeTextEntryEntity, source: String, enabled: Boolean,
                            onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var menu by remember(item.id) { mutableStateOf(false) }
    val copy = { copyTextToClipboard(context, if (source.isNotBlank()) "${item.content}   ——$source" else item.content) }
    // 恢复旧痕迹卡片：原 Card 形状、surface、20/10dp 内边距、18sp 正文/来源和 12sp 时间。
    // 单击复制原格式，长按才弹出编辑/删除菜单；无显式更多按钮或水波纹。
    Box {
        Card(modifier = Modifier.fillMaxWidth().testTag("detail_trace_card_${item.id}")
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClick = { copy() }, onLongClick = { if (enabled) menu = true }),
            colors = CardDefaults.cardColors(containerColor = scheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp, start = 20.dp, end = 20.dp)) {
                Text(item.content, fontSize = 18.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (source.isNotBlank()) Text("——$source", fontSize = 18.sp)
                }
                // 实际数据库没有痕迹类型字段；只展示真实时间与编辑标记，不虚构观看记录类型。
                Text((if (item.isEdited == 1) "编辑于" else "") + formatDate(item.timeAt),
                    fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
        }
        DetailDropdownMenu(expanded = menu && enabled, onDismissRequest = { menu = false }, modifier = Modifier.width(88.dp)) {
            DropdownMenuItem(text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("编辑", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            } }, contentPadding = PaddingValues(horizontal = 4.dp), onClick = { menu = false; onEdit() })
            DropdownMenuItem(text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("删除", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            } }, contentPadding = PaddingValues(horizontal = 4.dp), onClick = { menu = false; onDelete() })
        }
    }
    LaunchedEffect(enabled) { if (!enabled) menu = false }
}

/** 延续原痕迹新增、编辑和删除弹窗；失败不清空草稿，保存中禁用重复操作。 */
@Composable
internal fun AnimeTraceDialogs(session: AnimeDetailSession, onSave: () -> Unit, onDelete: () -> Unit) {
    val draft = session.traceDraft
    if (draft != null) {
        val adding = draft.original == null
        val title = if (adding) "添加痕迹" else "编辑痕迹"
        OtakuNeutralAlertDialog(onDismissRequest = session::closeTrace,
            title = { Text(title) }, text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = draft.text, onValueChange = session::updateTrace, label = { Text(title) },
                        enabled = !session.busy, modifier = Modifier.fillMaxWidth().testTag("detail_trace_input"),
                        minLines = 3, maxLines = 8)
                    if (session.error != null) Text("资料刷新失败，请关闭弹窗后重试。", color = MaterialTheme.colorScheme.error)
                }
            }, confirmButton = {
                TextButton(onClick = onSave, enabled = session.canAct && draft.text.isNotBlank()) {
                    Text(if (session.busy) "保存中…" else if (adding) "添加" else "保存", color = if (session.canAct && draft.text.isNotBlank()) detailPrimaryForeground() else LocalContentColor.current)
                }
            }, dismissButton = { TextButton(onClick = session::closeTrace, enabled = !session.busy) { Text("取消") } })
    }
    if (session.traceToDelete != null) {
        OtakuNeutralAlertDialog(onDismissRequest = session::closeTraceDelete, title = { Text("删除痕迹？") },
            text = { Text("是否删除？删除后将不再显示此条痕迹。") },
            confirmButton = { TextButton(onClick = onDelete, enabled = session.canAct) {
                Text(if (session.busy) "删除中…" else "确定", color = MaterialTheme.colorScheme.error)
            } }, dismissButton = { TextButton(onClick = session::closeTraceDelete, enabled = !session.busy) { Text("取消") } })
    }
}
