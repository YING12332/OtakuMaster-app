package com.example.otakumaster.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.core.GlassParameter
import com.example.otakumaster.core.GlassParameter.*
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.ui.glass.LocalGlassQuality
import com.example.otakumaster.ui.glass.FrostedPanel
import com.example.otakumaster.ui.glass.GlassAction
import com.example.otakumaster.ui.glass.LocalGlassTuning
import com.example.otakumaster.ui.glass.OtakuGlassSurface
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaper
import kotlin.math.roundToInt

internal val glassTuningSaver = Saver<GlassTuning, IntArray>(
    save = { tuning -> GlassParameter.entries.map { tuning[it] }.toIntArray() },
    restore = { values -> GlassTuning.from { values.getOrNull(it.ordinal) } }
)

private val sections = listOf(
    "折射与色彩" to listOf(Refraction to "折射强度", LensHeight to "折射范围",
        Dispersion to "色散", Depth to "景深", Blur to "模糊半径",
        Saturation to "增艳强度", Transparency to "透光度"),
    "高光与反射" to listOf(Highlight to "边缘高光", EdgeWidth to "高光宽度",
        EdgeSoftness to "高光柔化", Reflection to "表面反光"),
    "外阴影" to listOf(Shadow to "外阴影浓度", ShadowRadius to "外阴影半径", ShadowOffset to "外阴影偏移"),
    "内阴影" to listOf(InnerShadow to "内阴影浓度", InnerRadius to "内阴影半径", InnerOffset to "内阴影偏移")
)

@Composable
internal fun CustomGlassDialog(
    initial: GlassTuning,
    onDismiss: () -> Unit,
    target: String = "全局默认",
    wallpaper: HomeWallpaper? = null,
    onApply: (GlassTuning) -> Unit
) {
    var draft by rememberSaveable(stateSaver = glassTuningSaver) { mutableStateOf(initial) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp),
            contentAlignment = Alignment.Center) {
            val wide = maxWidth >= 600.dp || (maxWidth >= 460.dp && maxHeight < 420.dp)
            val compact = maxHeight < 500.dp
            val preview: @Composable (Modifier) -> Unit = { modifier ->
                CompositionLocalProvider(
                    LocalGlassTuning provides draft,
                    LocalGlassQuality provides draft.quality
                ) {
                    AppearanceBanner(modifier, wallpaper) {
                        OtakuGlassSurface(Modifier.align(Alignment.Center).padding(10.dp), shape = CircleShape) {
                            Row(Modifier.padding(horizontal = 24.dp, vertical = if (compact) 12.dp else 22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.WaterDrop, null)
                                Text(if (draft == GlassTuning.Zero) "已关闭" else "液态玻璃",
                                    style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
            val controls: @Composable (Modifier) -> Unit = { modifier ->
                LazyColumn(modifier, contentPadding = PaddingValues(bottom = 8.dp)) {
                    item {
                        Text("100% 对应完整档。折射强度和范围均大于零时，色散与景深生效。",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { draft = GlassTuning.Zero }) { Text("全部归零") }
                            TextButton(onClick = { draft = GlassTuning.Full }) { Text("恢复完整档") }
                        }
                    }
                    sections.forEach { (title, options) ->
                        item(key = title) {
                            Text(title, Modifier.padding(vertical = 10.dp).semantics { heading() },
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        items(options, key = { it.first.key }) { (parameter, label) ->
                            val level = draft[parameter]
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                                Text("$level%", style = MaterialTheme.typography.labelLarge)
                            }
                            Slider(
                                value = level.toFloat(), valueRange = 0f..GlassTuning.MAX.toFloat(),
                                onValueChange = { draft = draft.withLevel(parameter, it.roundToInt()) },
                                modifier = Modifier.semantics {
                                    contentDescription = label
                                    stateDescription = "$level%"
                                }
                            )
                        }
                    }
                }
            }
            FrostedPanel(Modifier.widthIn(max = if (wide) 860.dp else 520.dp).fillMaxWidth()
                .heightIn(max = 780.dp).fillMaxHeight(), shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text("自定义 · $target", Modifier.padding(vertical = if (compact) 6.dp else 14.dp),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (wide) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            preview(Modifier.weight(.85f).fillMaxHeight())
                            controls(Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        preview(Modifier.height(if (compact) 84.dp else 146.dp))
                        Spacer(Modifier.height(12.dp))
                        controls(Modifier.weight(1f).fillMaxWidth())
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = if (compact) 2.dp else 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                        GlassAction(onClick = onDismiss, quiet = true) { Text("取消") }
                        GlassAction(onClick = { onApply(draft) }) { Text("应用") }
                    }
                }
            }
        }
    }
}
