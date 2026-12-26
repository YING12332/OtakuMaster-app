package com.example.otakumaster.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.semantics.Role
import com.example.otakumaster.ui.glass.FrostedPanel
import androidx.compose.material.icons.outlined.History
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.otakumaster.ui.glass.PanelBackdrop
import androidx.compose.ui.draw.clip
import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaper
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaperLayer
import kotlin.math.roundToInt

@Composable
internal fun WallpaperState.asHomeWallpaper(alpha: Int = scrim, blurLevel: Int = blur): HomeWallpaper? {
    val image = bitmap ?: return null
    val painter = remember(image) { BitmapPainter(image.asImageBitmap()) }
    return HomeWallpaper(painter, scrimAlpha = alpha / 100f, blurPercent = blurLevel)
}

@Composable
internal fun WallpaperSettings(settings: AppearanceViewModel, wide: Boolean) {
    val state by settings.wallpaper.collectAsStateWithLifecycle()
    val busy by settings.wallpaperBusy.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) settings.changeWallpaper(uri)
    }
    val name = state.current?.name
    var scrim by remember(name, state.scrim) { mutableIntStateOf(state.scrim) }
    var blur by remember(name, state.blur) { mutableIntStateOf(state.blur) }
    var history by rememberSaveable { mutableStateOf(false) }
    var showPickerButton by rememberSaveable { mutableStateOf(false) }
    if (history) WallpaperHistoryDialog(settings, state, onDismiss = { history = false })
    val background = state.asHomeWallpaper(scrim, blur)
    val configured = background != null || state.missing
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(if (wide) 128.dp else 138.dp).clip(RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center) {
            // 显隐只由预览图的空白区域切换，中心按钮与图片是独立的点击目标。
            val preview = Modifier.matchParentSize().clickable(
                role = Role.Button,
                onClickLabel = if (showPickerButton) "隐藏更换图片按钮" else "显示更换图片按钮"
            ) { showPickerButton = !showPickerButton }
                .semantics { contentDescription = "首页背景预览" }
            if (background == null) {
                PanelBackdrop(preview, quality = GlassQuality.Off) {}
            } else {
                HomeWallpaperLayer(background, MaterialTheme.colorScheme.background, preview)
            }
            if (showPickerButton) {
                FilledIconButton(enabled = !busy, modifier = Modifier.size(56.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
                        contentColor = MaterialTheme.colorScheme.onSurface),
                    onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Outlined.AddPhotoAlternate, "更换图片", Modifier.size(26.dp))
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 4.dp)) {
                    Text("首页背景", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(when {
                        state.missing -> "图片不可用，点击预览图重新选择。"
                        background == null -> "当前使用默认渐变，点击预览图选择图片。"
                        else -> "图片居中裁剪，遮罩颜色随深浅模式切换。"
                    }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(enabled = !busy, onClick = { history = true }) {
                    Icon(Icons.Outlined.History, "最近使用")
                }
                IconButton(enabled = configured && !busy, onClick = { settings.changeWallpaper(null) }) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, "恢复默认")
                }
            }
            if (background != null && name != null) {
                val save = { settings.saveWallpaperLevels(name, scrim, blur) }
                WallpaperSlider("遮罩浓度", scrim, !busy, { scrim = it }, save)
                WallpaperSlider("模糊度", blur, !busy, { blur = it }, save)
            }
        }
    }
}

@Composable
private fun WallpaperSlider(label: String, value: Int, enabled: Boolean, change: (Int) -> Unit, save: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text("$value%", style = MaterialTheme.typography.labelLarge)
    }
    Slider(value = value.toFloat(), onValueChange = { change(it.roundToInt()) },
        valueRange = 0f..100f, enabled = enabled, onValueChangeFinished = save,
        modifier = Modifier.semantics { contentDescription = "首页背景$label" })
}

@Composable
private fun WallpaperHistoryDialog(settings: AppearanceViewModel, state: WallpaperState, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        FrostedPanel(Modifier.widthIn(max = 500.dp).fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("最近使用的背景", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (state.recent.isEmpty()) "还没有使用过背景图片。" else "保留最近 5 张图片，点击即可恢复图片及其设置。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.recent.forEachIndexed { index, item ->
                    key(item.name) {
                        var loaded by remember { mutableStateOf(false) }
                        val image by produceState<android.graphics.Bitmap?>(null, item.name) {
                            value = settings.thumbnail(item.name)
                            loaded = true
                        }
                        val thumbnail = WallpaperState(image, item).asHomeWallpaper()
                        val selected = item.name == state.current?.name
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = thumbnail != null, role = Role.Button) {
                                if (!selected) settings.restoreWallpaper(item.name)
                                onDismiss()
                            }.padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val preview = Modifier.size(84.dp, 64.dp).clip(RoundedCornerShape(12.dp))
                            if (thumbnail != null) HomeWallpaperLayer(thumbnail, MaterialTheme.colorScheme.background, preview)
                            else Box(preview, contentAlignment = Alignment.Center) {
                                if (!loaded) CircularProgressIndicator(Modifier.size(22.dp))
                                else Text("不可用", style = MaterialTheme.typography.bodySmall)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(if (selected) "正在使用" else "背景 ${index + 1}",
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("遮罩 ${item.scrim}% · 模糊 ${item.blur}%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("关闭") }
            }
        }
    }
}
