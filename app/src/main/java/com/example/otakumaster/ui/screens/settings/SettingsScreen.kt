package com.example.otakumaster.ui.screens.settings

import com.example.otakumaster.ui.glass.*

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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.foundation.selection.toggleable
import com.example.otakumaster.core.AppInfo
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

internal val ThemeMode.label get() = when (this) {
    ThemeMode.System -> "跟随系统"
    ThemeMode.Light -> "浅色"
    ThemeMode.Dark -> "深色"
}

internal val GlassQuality.label get() = when (this) {
    GlassQuality.Off -> "关闭"
    GlassQuality.Standard -> "标准"
    GlassQuality.Full -> "完整"
    GlassQuality.Custom -> "自定义"
}

@Composable
fun SettingsScreen(settings: AppearanceViewModel, checkingVersion: Boolean,
    onCheckVersion: () -> Unit, onBack: () -> Unit) {
    val saved by settings.appearance.collectAsStateWithLifecycle()
    val appearance = saved ?: return
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    var themePicker by rememberSaveable { mutableStateOf(false) }
    var locationsExpanded by rememberSaveable { mutableStateOf(false) }
    if (themePicker) {
        Dialog(onDismissRequest = { themePicker = false }) {
            FrostedPanel {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                    Text("主题模式", Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Column(Modifier.selectableGroup()) {
                        ThemeMode.entries.forEach { mode ->
                            val icon = when (mode) {
                                ThemeMode.System -> Icons.Outlined.BrightnessAuto
                                ThemeMode.Light -> Icons.Outlined.LightMode
                                ThemeMode.Dark -> Icons.Outlined.DarkMode
                            }
                            Choice(icon, mode.label, appearance.mode == mode) {
                                settings.setMode(mode)
                                themePicker = false
                            }
                        }
                    }
                    TextButton(onClick = { themePicker = false }, modifier = Modifier.align(Alignment.End)
                        .padding(end = 12.dp)) { Text("取消") }
                }
            }
        }
    }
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlassPageBar("设置", onBack, modifier = Modifier.widthIn(max = 920.dp),
                compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val wide = maxWidth >= 720.dp
                Column(Modifier.widthIn(max = if (wide) 920.dp else 560.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = if (wide) 2 else 1,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        SettingsGroup("外观与体验", Modifier.weight(1f)) {
                            SettingLink(Icons.Outlined.Palette, "主题模式", appearance.mode.label) { themePicker = true }
                            SettingLink(Icons.Outlined.WaterDrop, "液态玻璃", appearance.glass.global.quality.label) {
                                target = "global"
                            }
                            val count = appearance.glass.overrides.size
                            SettingRow(Icons.Outlined.Tune, "按位置设置", Modifier.clickable(role = Role.Button) {
                                locationsExpanded = !locationsExpanded
                            }, if (count == 0) "全部跟随全局" else "${count} 个位置单独配置") {
                                Icon(if (locationsExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    if (locationsExpanded) "收起" else "展开")
                            }
                            if (locationsExpanded) {
                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                GlassLocation.entries.forEach { location ->
                                    val current = appearance.glass.resolve(location).quality.label
                                    val summary = if (location !in appearance.glass.overrides) "跟随全局 · $current" else current
                                    LocationRow(location, summary) { target = location.key }
                                }
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            PreferenceToggle(Icons.Outlined.Animation, "动画效果", appearance.animations, settings::changeAnimations)
                            PreferenceToggle(Icons.Outlined.Vibration, "触觉反馈", appearance.haptics, settings::changeHaptics)
                        }
                        Column(Modifier.weight(1f)) {
                            SettingsGroup("背景主题", Modifier.fillMaxWidth()) {
                                WallpaperSettings(settings, wide)
                            }
                            SettingsGroup("关于软件", Modifier.fillMaxWidth()) {
                                SettingRow(Icons.Outlined.Info, "OtakuMaster",
                                    modifier = Modifier.clickable(enabled = !checkingVersion, role = Role.Button,
                                        onClickLabel = "检查版本", onClick = onCheckVersion),
                                    subtitle = if (checkingVersion) "正在检查版本…"
                                        else "当前版本  ${AppInfo.VERSION_NAME} (${AppInfo.VERSION_CODE})") {
                                    if (checkingVersion) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
                                }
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
        Box(Modifier.fillMaxWidth().softPanel()) {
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
    GlassLocation.Profile -> "我的与设置"
    GlassLocation.Plan -> "观看计划"
    GlassLocation.Forms -> "添加、编辑与系列管理"
    GlassLocation.Filters -> "排序与筛选"
    GlassLocation.Dialogs -> "弹窗与选择器"
}

@Composable
private fun LocationRow(location: GlassLocation, summary: String, onClick: () -> Unit) {
    val icon = when (location) {
        GlassLocation.Navigation -> Icons.Outlined.Navigation
        GlassLocation.Header -> Icons.Outlined.Landscape
        GlassLocation.Controls -> Icons.Outlined.Search
        GlassLocation.Cards -> Icons.Outlined.GridView
        GlassLocation.AnimeDetail -> Icons.Outlined.Movie
        GlassLocation.SeriesDetail -> Icons.Outlined.CollectionsBookmark
        GlassLocation.Profile -> Icons.Outlined.Person
        GlassLocation.Plan -> Icons.Outlined.Schedule
        GlassLocation.Forms -> Icons.Outlined.Edit
        GlassLocation.Filters -> Icons.Outlined.Tune
        GlassLocation.Dialogs -> Icons.Outlined.Layers
    }
    SettingRow(icon, location.title, Modifier.clickable(role = Role.Button, onClick = onClick), summary) {
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
    }
}

@Composable
private fun SettingLink(icon: ImageVector, label: String, summary: String, onClick: () -> Unit) {
    SettingRow(icon, label, Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
    }
}

@Composable
private fun PreferenceToggle(icon: ImageVector, label: String, checked: Boolean, change: (Boolean) -> Unit) {
    val tap = rememberTapFeedback()
    SettingRow(icon, label, Modifier.toggleable(value = checked, role = Role.Switch,
        onValueChange = { tap(); change(it) })) { LiquidToggle(checked) }
}

@Composable
private fun SettingRow(icon: ImageVector, label: String, modifier: Modifier = Modifier,
    subtitle: String? = null, trailing: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().then(modifier).heightIn(min = 60.dp)
        .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).background(colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun QualityDialog(
    location: GlassLocation?, glass: GlassSettings,
    onDismiss: () -> Unit, onChoice: (GlassQuality?) -> Unit
) {
    val selected = if (location == null) glass.global.quality else glass.overrides[location]
    Dialog(onDismissRequest = onDismiss) {
        FrostedPanel {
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
