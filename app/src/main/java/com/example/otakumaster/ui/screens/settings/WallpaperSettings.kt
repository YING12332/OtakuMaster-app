package com.example.otakumaster.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.WaterDrop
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
import com.example.otakumaster.ui.glass.OtakuGlassSurface
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaper
import kotlin.math.roundToInt

@Composable
internal fun WallpaperState.asHomeWallpaper(alpha: Int = scrim): HomeWallpaper? {
    val image = bitmap ?: return null
    val painter = remember(image) { BitmapPainter(image.asImageBitmap()) }
    return HomeWallpaper(painter, scrimAlpha = alpha / 100f)
}

@Composable
internal fun WallpaperSettings(settings: AppearanceViewModel, quality: String, wide: Boolean) {
    val state by settings.wallpaper.collectAsStateWithLifecycle()
    val busy by settings.wallpaperBusy.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) settings.changeWallpaper(uri)
    }
    var scrim by remember(state.scrim, state.bitmap) { mutableIntStateOf(state.scrim) }
    val background = state.asHomeWallpaper(scrim)
    val configured = background != null || state.missing
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column {
            AppearanceBanner(Modifier.height(if (wide) 144.dp else 166.dp), wallpaper = background) {
                OtakuGlassSurface(Modifier.align(Alignment.Center).padding(12.dp), shape = CircleShape) {
                    Row(Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.WaterDrop, null)
                        Text("全局玻璃 · $quality", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text("首页背景", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(when {
                    state.missing -> "背景图片不可用，已显示默认背景。请重新选择图片。"
                    background == null -> "当前使用主题底色。选择图片后会在本机保存副本。"
                    else -> "图片居中裁剪，遮罩颜色随深浅模式切换。"
                }, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (background != null) {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("遮罩浓度", style = MaterialTheme.typography.labelLarge)
                        Text("$scrim%", style = MaterialTheme.typography.labelLarge)
                    }
                    Slider(value = scrim.toFloat(), onValueChange = { scrim = it.roundToInt() },
                        valueRange = 0f..100f, enabled = !busy,
                        onValueChangeFinished = { settings.saveScrim(scrim) },
                        modifier = Modifier.semantics { contentDescription = "首页背景遮罩浓度" })
                }
                FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(enabled = !busy, onClick = {
                        picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Outlined.AddPhotoAlternate, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (configured) "更换图片" else "选择图片")
                    }
                    if (configured) TextButton(enabled = !busy, onClick = { settings.changeWallpaper(null) }) {
                        Text("恢复默认")
                    }
                }
            }
        }
    }
}
