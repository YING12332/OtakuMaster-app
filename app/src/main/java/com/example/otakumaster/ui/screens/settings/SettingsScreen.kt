package com.example.otakumaster.ui.screens.settings

import androidx.compose.foundation.background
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
import com.example.otakumaster.ui.glass.OtakuGlassSurface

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
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) CustomGlassDialog(appearance.tuning, onDismiss = { editing = false }) {
        settings.applyCustom(it)
        editing = false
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
                    AppearanceBanner(Modifier.height(if (wide) 120.dp else 156.dp)) {
                        OtakuGlassSurface(Modifier.align(Alignment.Center).padding(12.dp), shape = CircleShape) {
                            Row(Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Outlined.WaterDrop, null)
                                Text("液态玻璃 · ${appearance.quality.label}",
                                    style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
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
                        SettingsGroup("液态玻璃渲染质量", Modifier.weight(1f)) {
                            GlassQuality.entries.forEach { quality ->
                                val (icon, hint) = when (quality) {
                                    GlassQuality.Off -> Icons.Outlined.BlurOff to "使用不透明背景"
                                    GlassQuality.Standard -> Icons.Outlined.Layers to "柔和模糊与边缘折射"
                                    GlassQuality.Full -> Icons.Outlined.AutoAwesome to "增强折射、色散与高光"
                                    GlassQuality.Custom -> Icons.Outlined.Tune to "调节折射、色散、光影并实时预览"
                                }
                                Choice(icon, quality.label, appearance.quality == quality, hint) {
                                    if (quality == GlassQuality.Custom) editing = true
                                    else settings.setQuality(quality)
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
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.selectableGroup(), content = content)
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
