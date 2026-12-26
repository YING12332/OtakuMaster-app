package com.example.otakumaster.ui.screens.settings

import com.example.otakumaster.ui.glass.*

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.rotate
import com.example.otakumaster.data.repository.PagePreferences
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
    onCheckVersion: () -> Unit, glassPage: Boolean = false,
    openGlass: () -> Unit = {}, onBack: () -> Unit) {
    val saved by settings.appearance.collectAsStateWithLifecycle()
    val appearance = saved ?: return
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    var themePicker by rememberSaveable { mutableStateOf(false) }
    var preferences by rememberSaveable { mutableStateOf(false) }
    if (preferences) PagePicker(appearance.pages, { preferences = false }) {
        settings.changePages(it)
    }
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
            GlassPageBar(if (glassPage) "液态玻璃" else "设置", onBack, modifier = Modifier.widthIn(max = 920.dp),
                compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val wide = maxWidth >= 720.dp
                Column(Modifier.widthIn(max = if (wide) 920.dp else 560.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    if (glassPage) {
                        SettingsGroup("渲染质量", Modifier.fillMaxWidth()) {
                            SettingLink(Icons.Outlined.WaterDrop, "全局默认", appearance.glass.global.quality.label) {
                                target = "global"
                            }
                        }
                        SettingsGroup("按位置设置", Modifier.fillMaxWidth()) {
                            GlassLocation.entries.forEach { location ->
                                val current = appearance.glass.resolve(location).quality.label
                                val summary = if (location !in appearance.glass.overrides) "跟随全局 · $current" else current
                                LocationRow(location, summary) { target = location.key }
                            }
                        }
                    } else FlowRow(Modifier.fillMaxWidth(), maxItemsInEachRow = if (wide) 2 else 1,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        SettingsGroup("外观与体验", Modifier.weight(1f), collapsible = true) {
                            SettingLink(Icons.Outlined.Palette, "主题模式", appearance.mode.label) { themePicker = true }
                            SettingLink(Icons.Outlined.WaterDrop, "液态玻璃", appearance.glass.global.quality.label, openGlass)
                            val pages = appearance.pages
                            SettingLink(Icons.Outlined.Tune, "页面偏好",
                                startLabels.getValue(pages.start) + " · " + if (pages.memories) "回忆" else "计划") {
                                preferences = true
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            PreferenceToggle(Icons.Outlined.Animation, "动画效果", appearance.animations, settings::changeAnimations)
                            PreferenceToggle(Icons.Outlined.Vibration, "触觉反馈", appearance.haptics, settings::changeHaptics)
                        }
                        Column(Modifier.weight(1f)) {
                            SettingsGroup("背景主题", Modifier.fillMaxWidth(), collapsible = true) {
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
private fun SettingsGroup(title: String, modifier: Modifier, collapsible: Boolean = false,
    content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(!collapsible) }
    val motion = LocalAnimations.current
    val feedback = rememberTapFeedback()
    Column(modifier.padding(top = 14.dp).softPanel()) {
        Row(Modifier.fillMaxWidth().clickable(enabled = collapsible) {
            feedback()
            expanded = !expanded
        }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (collapsible) {
                val target = if (expanded) 180f else 0f
                val angle = if (motion) animateFloatAsState(target).value else target
                Icon(Icons.Outlined.ExpandMore, if (expanded) "收起" else "展开", Modifier.rotate(angle))
            }
        }
        if (motion && collapsible) {
            AnimatedVisibility(visible = expanded) { Column(content = content) }
        } else if (expanded) Column(content = content)
    }
}

private val startLabels = linkedMapOf("home" to "首页", "plan" to "计划", "profile" to "我的")

@Composable
private fun PagePicker(initial: PagePreferences, close: () -> Unit, save: (PagePreferences) -> Unit) {
    var start by rememberSaveable { mutableStateOf(initial.start) }
    var memories by rememberSaveable { mutableStateOf(initial.memories) }
    Dialog(onDismissRequest = close) {
        FrostedPanel {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("页面偏好", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("启动页面")
                GlassSegments(startLabels.keys.toList(), start, { startLabels.getValue(it) }, { "start_$it" }, ripple = false) {
                    start = it
                    save(PagePreferences(start, memories))
                }
                Text("计划页面默认视图")
                GlassSegments(listOf(false, true), memories, { if (it) "回忆" else "计划" }, { "view_$it" }, ripple = false) {
                    memories = it
                    save(PagePreferences(start, memories))
                }
            }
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
    GlassLocation.Memories -> "回忆"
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
        GlassLocation.Memories -> Icons.Outlined.History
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
            }
        }
    }
}
