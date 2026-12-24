package com.example.otakumaster.ui.screens.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.utils.CopyToClipboard.copyTextToClipboard
import com.example.otakumaster.utils.TimeUtils.formatDate
import kotlin.math.roundToInt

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
        Button(onClick = onAdd, enabled = enabled, shape = RoundedCornerShape(if (detailGlass) 26.dp else 12.dp),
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
                            onEdit: () -> Unit, onDelete: () -> Unit, relatedTitle: String? = null) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var menu by remember(item.id) { mutableStateOf(false) }
    var touchOrigin by remember(item.id) { mutableStateOf<Offset?>(null) }
    var cardSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
    var menuAnchor by remember(item.id) { mutableStateOf(IntOffset.Zero) }
    fun openMenu() {
        if (!enabled) return
        // 触摸长按取真实按下点；TalkBack/键盘等无指针操作以卡片中心为备用锚点。
        val point = touchOrigin ?: Offset(cardSize.width / 2f, cardSize.height / 2f)
        menuAnchor = IntOffset(point.x.roundToInt().coerceIn(0, (cardSize.width - 1).coerceAtLeast(0)),
            point.y.roundToInt().coerceIn(0, (cardSize.height - 1).coerceAtLeast(0)))
        menu = true
    }
    val copy = { copyTextToClipboard(context, buildAnimeTraceCopyText(item.content, source)) }
    // 恢复旧痕迹卡片：原 Card 形状、surface、20/10dp 内边距、正文 16sp、来源 14sp、时间 12sp。
    // 单击复制原格式，长按才弹出编辑/删除菜单；无显式更多按钮或水波纹。
    Box(contentAlignment = AbsoluteAlignment.TopLeft) {
        Card(modifier = Modifier.fillMaxWidth().testTag("detail_trace_card_${item.id}")
            .onSizeChanged { cardSize = it }
            // 只观察 Initial 阶段的触摸，不消费事件；原 combinedClickable 继续负责长按、单击及无障碍语义。
            .pointerInput(item.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touchOrigin = down.position
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                        } while (event.changes.any { it.pressed })
                    } finally {
                        touchOrigin = null
                    }
                }
            }
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClick = { copy() }, onLongClick = { openMenu() }),
            shape = if (detailGlass) RoundedCornerShape(20.dp) else CardDefaults.shape,
            border = if (detailGlass) BorderStroke(1.dp, scheme.surface.copy(alpha = .72f)) else null,
            colors = CardDefaults.cardColors(containerColor = detailReadingColor(), contentColor = scheme.onSurface)) {
            Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp, start = 20.dp, end = 20.dp)) {
                Text(item.content, fontSize = 16.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (source.isNotBlank()) Text("——$source", fontSize = 14.sp)
                }
                // 实际数据库没有痕迹类型字段；只展示真实时间与编辑标记，不虚构观看记录类型。
                val timeText = (if (item.isEdited == 1) "编辑于" else "") + formatDate(item.timeAt)
                if (relatedTitle.isNullOrBlank()) {
                    // 普通番剧详情保持 OTK-23 原有时间文字布局。
                    Text(timeText, fontSize = 12.sp, color = scheme.onSurfaceVariant)
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(timeText, modifier = Modifier.weight(1f, fill = false), fontSize = 12.sp,
                            color = scheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text("· $relatedTitle", modifier = Modifier.weight(1f), fontSize = 12.sp,
                            color = scheme.onSurfaceVariant, softWrap = true)
                    }
                }
            }
        }
        // 用 1dp 锚点承载原中性色 DropdownMenu，坐标为卡片局部像素，不受 RTL 或双栏滚动偏移影响。
        // Material3 菜单继续负责窗口边缘定位、返回键和点击外部关闭。
        Box(Modifier.absoluteOffset { menuAnchor }.size(1.dp)
            .testTag("detail_trace_anchor_${item.id}")) {
            DetailDropdownMenu(expanded = menu && enabled, onDismissRequest = { menu = false }, modifier = Modifier.width(88.dp)) {
                DropdownMenuItem(text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("编辑", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                } }, contentPadding = PaddingValues(horizontal = 4.dp), onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("删除", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                } }, contentPadding = PaddingValues(horizontal = 4.dp), onClick = { menu = false; onDelete() })
            }
        }
    }
    LaunchedEffect(enabled) { if (!enabled) menu = false }
}

/** 延续原痕迹新增、编辑和删除弹窗；失败不清空草稿，保存中禁用重复操作。 */
@Composable
internal fun AnimeTraceDialogs(session: AnimeDetailSession, onSave: () -> Unit, onDelete: () -> Unit) {
    val draft = session.traceDraft
    if (draft != null) {
        AnimeTraceEditor(draft = draft, busy = session.busy, canAct = session.canAct,
            refreshFailed = session.error != null, onText = session::updateTrace,
            onToggleFullscreen = session::toggleTraceFullscreen, onDismiss = session::dismissTraceEditor,
            onCancel = session::closeTrace, onSave = onSave)
    }
    if (session.traceToDelete != null) {
        DetailDeleteConfirmation(subject = "痕迹", tagPrefix = "detail_trace_delete", busy = session.busy,
            canConfirm = session.canAct, onCancel = session::closeTraceDelete, onConfirm = onDelete)
    }
}

/** 单击痕迹的统一复制格式；所属番剧标题等辅助元数据不会进入剪贴板。 */
internal fun buildAnimeTraceCopyText(content: String, source: String): String =
    if (source.isNotBlank()) "$content   ——$source" else content
