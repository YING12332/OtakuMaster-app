package com.example.otakumaster.ui.screens.add

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.ui.components.SeriesSelectorDialog
import com.example.otakumaster.ui.theme.NeutralDialogElevation
import com.example.otakumaster.ui.theme.OtakuDialogShape
import com.example.otakumaster.ui.theme.otakuDialogPalette

/** 固定窗口尺寸，候选区独立滚动；IME 和窗口变化可重新约束，不根据结果数量测量。 */
@Composable
internal fun AddFormDialog(
    title: String, tag: String, onDismiss: () -> Unit, onConfirm: () -> Unit,
    confirmEnabled: Boolean = true, busy: Boolean = false, preferredHeight: Dp = 460.dp,
    preferredWidth: Dp = 340.dp, extraFooter: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val configuration = LocalConfiguration.current
    val palette = otakuDialogPalette()
    val width = minOf(preferredWidth, (configuration.screenWidthDp.dp - 24.dp).coerceAtLeast(1.dp))
    val height = minOf(preferredHeight, (configuration.screenHeightDp.dp - 24.dp).coerceAtLeast(1.dp))
    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false,
        dismissOnBackPress = !busy, dismissOnClickOutside = !busy)) {
        // OTK-17：中性色卡片，关闭色调高程但保留自然阴影。
        NeutralDialogElevation {
            Surface(Modifier.size(width, height).testTag(tag), shape = OtakuDialogShape,
                color = palette.container, contentColor = palette.title,
                tonalElevation = 0.dp, shadowElevation = 6.dp) {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = onDismiss, enabled = !busy) { Icon(Icons.Default.Close, contentDescription = "关闭") }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth(), content = content)
                    extraFooter?.invoke()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.title),
                            border = BorderStroke(1.dp, palette.border)) { Text("取消") }
                        Button(onClick = onConfirm, enabled = confirmEnabled && !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
                            Text("确定", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddSelectedTags(tags: List<String>, enabled: Boolean = true, onRemove: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        tags.forEach { tag ->
            InputChip(selected = true, onClick = { onRemove(tag) }, enabled = enabled,
                label = { Text("$tag ×", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = InputChipDefaults.inputChipColors(selectedContainerColor = scheme.primary, selectedLabelColor = scheme.onPrimary))
        }
    }
}

/** 仅添加番剧使用。旧 SeriesQueryCard 不改；OTK-18 可再统一调用者。 */
// 上方为 OTK-15 的历史说明；OTK-18：添加、编辑及旧入口现共用 SeriesSelectorDialog。
@Composable
internal fun AddAnimeSeriesDialog(initialId: String?, initialName: String,
    search: suspend (String) -> List<AnimeSeriesEntity>, createSeries: suspend (String) -> AnimeSeriesEntity?,
    activeSeries: suspend (String) -> AnimeSeriesEntity?, onDismiss: () -> Unit, onConfirm: (AnimeSeriesEntity) -> Unit) {
    // 查询刷新不重置已选项，取消过期查询，确保不会显示旧结果。
    // 整个候选区可滚动，短横屏及 IME 下搜索框也可随内容滚动，底部保持固定。
    // 兼容原回调：只以空关键词加载全库快照，不再按输入逐次查询数据库。
    SeriesSelectorDialog(initialId, initialName, loadSeries = { search("") },
        createSeries = createSeries, activeSeries = activeSeries, onDismiss = onDismiss,
        onConfirm = { series -> if (series != null) onConfirm(series) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddAnimeDateDialog(initial: Long?, onDismiss: () -> Unit, onConfirm: (Long?) -> Unit) {
    val config = LocalConfiguration.current
    val scale = LocalDensity.current.fontScale
    val picker = rememberDatePickerState(initialSelectedDateMillis = initial ?: java.time.LocalDate.now().atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
        initialDisplayMode = if (config.screenHeightDp < 480 * scale || config.screenWidthDp < 360 * scale) DisplayMode.Input else DisplayMode.Picker)
    AddFormDialog("添加时间", "add_date_dialog", onDismiss, { onConfirm(picker.selectedDateMillis) },
        confirmEnabled = picker.selectedDateMillis != null, preferredHeight = 600.dp, preferredWidth = 380.dp,
        extraFooter = { TextButton(onClick = { onConfirm(null) }) { Text("恢复当前时间") } }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // 日期选择器的内部容器同样明确使用中性色，避免外白内绿。
            DatePicker(state = picker, colors = DatePickerDefaults.colors(containerColor = otakuDialogPalette().container))
        }
    }
}
