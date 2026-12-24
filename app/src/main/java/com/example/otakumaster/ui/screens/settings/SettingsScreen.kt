package com.example.otakumaster.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.window.Dialog
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.core.GlassSettings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.core.ThemeMode

private val ThemeMode.label get() = when (this) {
    ThemeMode.System -> "跟随系统"
    ThemeMode.Light -> "浅色"
    ThemeMode.Dark -> "深色"
}

private val GlassQuality.label get() = when (this) {
    GlassQuality.Off -> "关闭"
    GlassQuality.Standard -> "标准"
    GlassQuality.Full -> "完整"
    GlassQuality.Custom -> "自定义"
}

@Composable
fun SettingsScreen(settings: AppearanceViewModel, onBack: () -> Unit) {
    val saved by settings.appearance.collectAsStateWithLifecycle()
    val appearance = saved ?: return
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    var custom by rememberSaveable { mutableStateOf(false) }
    if (target != null) {
        val location = GlassLocation.entries.firstOrNull { it.key == target }
        if (custom) {
            CustomGlassDialog(appearance.glass.tuning(location), onDismiss = { custom = false },
                target = location.title, wallpaper = settings.wallpaper.collectAsStateWithLifecycle().value.asHomeWallpaper()) {
                settings.applyCustom(it, location)
                custom = false
                target = null
            }
        } else {
            QualityDialog(location, appearance.glass, onDismiss = { target = null }) { choice ->
                if (choice == GlassQuality.Custom) custom = true
                else {
                    if (choice != null) settings.setQuality(choice, location)
                    else if (location != null) settings.inherit(location)
                    target = null
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.widthIn(max = 920.dp).fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回")
                }
                Text("设置", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val wide = maxWidth >= 720.dp
                Column(Modifier.widthIn(max = if (wide) 920.dp else 560.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    WallpaperSettings(settings, appearance.glass.global.quality.label, wide)
                    FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = if (wide) 2 else 1,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        SettingsGroup("主题模式", Modifier.weight(1f)) {
                            ThemeMode.entries.forEach { mode ->
                                val icon = when (mode) {
                                    ThemeMode.System -> Icons.Outlined.BrightnessAuto
                                    ThemeMode.Light -> Icons.Outlined.LightMode
                                    ThemeMode.Dark -> Icons.Outlined.DarkMode
                                }
                                Choice(icon, mode.label, appearance.mode == mode) { settings.setMode(mode) }
                            }
                        }
                        SettingsGroup("液态玻璃 · 按位置设置", Modifier.weight(1f)) {
                            (listOf(null) + GlassLocation.entries).forEach { location ->
                                val current = appearance.glass.resolve(location).quality.label
                                val inherited = location != null && location !in appearance.glass.overrides
                                val subtitle = if (inherited) "跟随全局 · $current" else current
                                LocationRow(location, subtitle) { target = location?.key ?: "global" }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        Text(title, Modifier.padding(start = 6.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(content = content)
        }
    }
}

@Composable
private fun Choice(
    icon: ImageVector, label: String, selected: Boolean, hint: String? = null, onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp)
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).background(
            if (selected) colors.primaryContainer else colors.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp),
                tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            if (hint != null) Text(hint, color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
        RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(
            selectedColor = colors.onPrimaryContainer
        ))
    }
}

private val GlassLocation?.title: String get() = when (this) {
    null -> "全局默认"
    GlassLocation.Navigation -> "导航栏"
    GlassLocation.Header -> "首页顶部卡片"
    GlassLocation.Controls -> "搜索与状态栏"
    GlassLocation.Cards -> "番剧与系列卡片"
    GlassLocation.AnimeDetail -> "番剧详情"
    GlassLocation.SeriesDetail -> "系列详情"
    GlassLocation.Profile -> "我的 · 设置入口"
}

@Composable
private fun LocationRow(location: GlassLocation?, summary: String, onClick: () -> Unit) {
    val icon = when (location) {
        null -> Icons.Outlined.WaterDrop
        GlassLocation.Navigation -> Icons.Outlined.Navigation
        GlassLocation.Header -> Icons.Outlined.Landscape
        GlassLocation.Controls -> Icons.Outlined.Search
        GlassLocation.Cards -> Icons.Outlined.GridView
        GlassLocation.AnimeDetail -> Icons.Outlined.Movie
        GlassLocation.SeriesDetail -> Icons.Outlined.CollectionsBookmark
        GlassLocation.Profile -> Icons.Outlined.Person
    }
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(if (location == null) colors.primaryContainer
            else colors.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = if (location == null) colors.onPrimaryContainer
                else colors.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(location.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(Icons.Outlined.Tune, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun QualityDialog(
    location: GlassLocation?, glass: GlassSettings,
    onDismiss: () -> Unit, onChoice: (GlassQuality?) -> Unit
) {
    val selected = if (location == null) glass.global.quality else glass.overrides[location]
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 10.dp)) {
                Text(location.title, Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Column(Modifier.selectableGroup()) {
                    if (location != null) {
                        Choice(Icons.Outlined.Link, "跟随全局", selected == null,
                            "当前为${glass.global.quality.label}") { onChoice(null) }
                    } else {
                        Text("仅影响跟随全局的位置。", Modifier.padding(horizontal = 20.dp),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GlassQuality.entries.forEach { quality ->
                        val (icon, hint) = when (quality) {
                            GlassQuality.Off -> Icons.Outlined.BlurOff to "使用不透明背景"
                            GlassQuality.Standard -> Icons.Outlined.Layers to "柔和模糊与边缘折射"
                            GlassQuality.Full -> Icons.Outlined.AutoAwesome to "增强折射、色散与高光"
                            GlassQuality.Custom -> Icons.Outlined.Tune to "调节参数并实时预览"
                        }
                        Choice(icon, quality.label, selected == quality, hint) { onChoice(quality) }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).padding(end = 12.dp)) {
                    Text("取消")
                }
            }
        }
    }
}
