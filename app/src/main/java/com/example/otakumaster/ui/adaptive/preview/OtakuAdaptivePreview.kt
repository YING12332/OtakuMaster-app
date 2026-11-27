package com.example.otakumaster.ui.adaptive.preview

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.adaptive.OtakuAdaptiveColumn
import com.example.otakumaster.ui.adaptive.OtakuAdaptiveContent
import com.example.otakumaster.ui.adaptive.OtakuAdaptiveGrid
import com.example.otakumaster.ui.adaptive.OtakuAdaptiveLayout
import com.example.otakumaster.ui.adaptive.OtakuAdaptivePaneLayout
import com.example.otakumaster.ui.adaptive.OtakuContentWidth
import com.example.otakumaster.ui.adaptive.OtakuGridDensity
import com.example.otakumaster.ui.adaptive.OtakuPaneLayoutConfig
import com.example.otakumaster.ui.adaptive.OtakuPaneLayoutMode
import com.example.otakumaster.ui.adaptive.OtakuSinglePaneStrategy
import com.example.otakumaster.ui.adaptive.OtakuWindowInfo
import com.example.otakumaster.ui.adaptive.calculateAdaptiveGridLayout
import com.example.otakumaster.ui.adaptive.calculateAdaptivePaneLayout
import com.example.otakumaster.ui.adaptive.currentAdaptiveSpacing
import com.example.otakumaster.ui.adaptive.currentOtakuWindowInfo
import com.example.otakumaster.ui.theme.OtakuMasterTheme

/**
 * OtakuMaster 自适应布局测试预览。
 *
 * 用于验证窗口分类、自适应间距、最大内容宽度、
 * 网格列数、单栏及双栏布局和可保存状态恢复。
 *
 * 不接入正式应用导航。
 * 不操作数据库。
 * 不依赖 Repository 或 ViewModel。
 *
 * 测试内容使用 Material 3 原生组件，
 * 避免对 OTK-04 公共组件形成强制依赖。
 */

// ============================================================
// 测试数据
// ============================================================

private val sampleAnimeTitles = listOf(
    "葬送的芙莉莲",
    "Frieren: Beyond Journey's End",
    "Re:ゼロから始める異世界生活",
    "Fate/stay night [Unlimited Blade Works]",
    "BanG Dream! It's MyGO!!!!!",
    "Fate/Zero",
    "86－エイティシックス－",
    "Violet Evergarden",
    "ぼっち・ざ・ろっく！",
    "CLANNAD AFTER STORY",
    "STEINS;GATE",
    "夏目友人帳",
    // 超长中文番剧名称压力测试。
    "关于我在一个原本以为十分普通的世界中醒来之后发现自己不仅失去了过去的全部记忆而且还必须和来自不同世界的伙伴们一起踏上寻找失落文明与古老秘密的旅程并在漫长冒险中逐渐理解友情梦想责任以及生命真正意义的故事与那些在旅途中相遇又离别的人们共同编织出的跨越时间与空间的回忆",

    // 超长英文番剧名称压力测试。
    "The Extraordinary Story of an Ordinary Adventurer Who Accidentally Discovered a Forgotten World Beyond the Mountains and Began an Unexpected Journey Across Countless Kingdoms in Search of Lost Memories, Unfinished Dreams, and the True Meaning of Friendship",

    // 超长日文番剧名称压力测试。
    "異世界に転生したと思ったら実は失われた記憶を取り戻すために仲間たちと一緒に世界中を旅しながら古代文明の謎を解き明かして新しい未来を切り開くことになった私たちの長くて不思議な冒険物語",

    // 中英日混合超长名称压力测试。
    "葬送のフリーレン - Frieren: Beyond Journey's End - 关于勇者一行人的旅程结束之后重新踏上冒险并寻找过去回忆的故事 - Memories of the Endless Journey - 未来への旅路",

    // 连续无空格字符压力测试。
    "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".repeat(10),

    // 500字超长名称压力测试。
    "超长番剧名称测试".repeat(63),

    // 特殊符号及 Emoji 混合压力测试。
    "Re:ゼロから始める異世界生活【特别篇】《Another Story》★☆♪「記憶」－Episode 01－🌸✨🎵"
)

// ============================================================
// 不同窗口环境预览
// ============================================================

@Preview(
    name = "Phone Portrait",
    group = "01 Window Layout",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PhonePortraitPreview() {
    AdaptivePreviewTheme {
        AdaptiveOverview()
    }
}

@Preview(
    name = "Phone Landscape",
    group = "01 Window Layout",
    widthDp = 852,
    heightDp = 393,
    showBackground = true
)
@Composable
private fun PhoneLandscapePreview() {
    AdaptivePreviewTheme {
        AdaptiveOverview()
    }
}

@Preview(
    name = "Tablet Portrait",
    group = "01 Window Layout",
    widthDp = 900,
    heightDp = 1200,
    showBackground = true
)
@Composable
private fun TabletPortraitPreview() {
    AdaptivePreviewTheme {
        AdaptiveOverview()
    }
}

@Preview(
    name = "Tablet Landscape",
    group = "01 Window Layout",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun TabletLandscapePreview() {
    AdaptivePreviewTheme {
        AdaptiveOverview()
    }
}

@Preview(
    name = "Narrow Window",
    group = "02 Special Conditions",
    widthDp = 280,
    heightDp = 700,
    showBackground = true
)
@Composable
private fun NarrowWindowPreview() {
    AdaptivePreviewTheme {
        AdaptiveOverview()
    }
}

@Preview(
    name = "Large Font",
    group = "02 Special Conditions",
    widthDp = 393,
    heightDp = 852,
    fontScale = 1.5f,
    showBackground = true
)
@Composable
private fun LargeFontPreview() {
    AdaptivePreviewTheme {
        AdaptiveOverview()
    }
}

@Preview(
    name = "Dark Tablet",
    group = "02 Special Conditions",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun DarkTabletPreview() {
    AdaptivePreviewTheme(
        darkTheme = true
    ) {
        AdaptiveOverview()
    }
}

// ============================================================
// 独立功能测试预览
// ============================================================

@Preview(
    name = "Content Width",
    group = "03 Layout Components",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun ContentWidthPreview() {
    AdaptivePreviewTheme {
        ContentWidthSamples()
    }
}

@Preview(
    name = "Grid Playground",
    group = "03 Layout Components",
    widthDp = 840,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun GridPlaygroundPreview() {
    AdaptivePreviewTheme {
        GridPlayground()
    }
}

@Preview(
    name = "Pane Playground",
    group = "03 Layout Components",
    widthDp = 1000,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun PanePlaygroundPreview() {
    AdaptivePreviewTheme {
        PanePlayground()
    }
}

@Preview(
    name = "Breakpoint Playground",
    group = "04 Boundary Tests",
    widthDp = 1000,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun BreakpointPlaygroundPreview() {
    AdaptivePreviewTheme {
        BreakpointPlayground()
    }
}

// ============================================================
// 统一预览环境
// ============================================================

/**
 * 为自适应布局预览提供统一主题及窗口信息。
 *
 * 仅用于 Preview，不接入正式应用根布局。
 */
@Composable
private fun AdaptivePreviewTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    OtakuMasterTheme(
        darkTheme = darkTheme,
        dynamicColor = false
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            OtakuAdaptiveLayout(
                modifier = Modifier.fillMaxSize()
            ) {
                content()
            }
        }
    }
}

// ============================================================
// 自适应布局总览
// ============================================================

@Composable
private fun AdaptiveOverview() {
    val spacing = currentAdaptiveSpacing()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.pagePadding),
        verticalArrangement = Arrangement.spacedBy(
            spacing.sectionGap
        )
    ) {
        PreviewHeading(
            title = "OtakuMaster",
            description = "Adaptive Layout · 自适应布局"
        )

        WindowInfoCard()

        SpacingInfoCard()

        HorizontalDivider()

        PreviewHeading(
            title = "单栏与双栏",
            description = "Adaptive Pane Layout"
        )

        OtakuAdaptivePaneLayout(
            primaryContent = {
                SamplePaneCard(
                    title = "番剧信息",
                    description = "Anime Information",
                    containerColor =
                        MaterialTheme.colorScheme.primaryContainer,
                    contentColor =
                        MaterialTheme.colorScheme.onPrimaryContainer
                )
            },
            secondaryContent = {
                SamplePaneCard(
                    title = "我的痕迹",
                    description = "Personal Memories",
                    containerColor =
                        MaterialTheme.colorScheme.secondaryContainer,
                    contentColor =
                        MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        )

        HorizontalDivider()

        PreviewHeading(
            title = "自适应网格",
            description = "Adaptive Grid"
        )

        // 外层页面可以纵向滚动，
        // 因此为内部惰性网格提供明确的有限高度。
        OtakuAdaptiveGrid(
            modifier = Modifier.height(360.dp),
            density = OtakuGridDensity.Standard,
            contentPadding = PaddingValues(0.dp)
        ) {
            items(sampleAnimeTitles) { title ->
                AnimeSampleCard(title)
            }
        }

        HorizontalDivider()

        PreviewHeading(
            title = "多语言阅读区域",
            description = "Reading Width"
        )

        OtakuAdaptiveColumn(
            contentWidth = OtakuContentWidth.Reading,
            contentPadding = PaddingValues(0.dp)
        ) {
            Text(
                text = "葬送的芙莉莲",
                style = MaterialTheme.typography.headlineMedium
            )

            Text(
                text = "Frieren: Beyond Journey's End",
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = "葬送のフリーレン",
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = "今天重新观看了这部番剧。即使已经知道故事的发展，仍然会因为角色之间细微的情感变化而产生新的感受。这里用于测试不同窗口宽度下的中文长文本阅读体验。",
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = "The journey continues beyond the end of the adventure. This paragraph demonstrates how English text wraps inside a constrained reading area on both phones and tablets.",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

// ============================================================
// 窗口信息
// ============================================================

@Composable
private fun WindowInfoCard() {
    val windowInfo = currentOtakuWindowInfo()

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "当前窗口信息",
                style = MaterialTheme.typography.titleLarge
            )

            InfoLine(
                label = "Width",
                value = "${windowInfo.width.value.toInt()} dp"
            )

            InfoLine(
                label = "Height",
                value = "${windowInfo.height.value.toInt()} dp"
            )

            InfoLine(
                label = "Width Class",
                value = windowInfo.widthClass.name
            )

            InfoLine(
                label = "Height Class",
                value = windowInfo.heightClass.name
            )

            InfoLine(
                label = "Font Scale",
                value = "${windowInfo.fontScale}"
            )

            InfoLine(
                label = "Window Shape",
                value = when {
                    windowInfo.isPortrait -> "Portrait"
                    windowInfo.isLandscape -> "Landscape"
                    else -> "Square"
                }
            )

            InfoLine(
                label = "Large Font",
                value = windowInfo.isLargeFont.toString()
            )
        }
    }
}

// ============================================================
// 自适应间距
// ============================================================

@Composable
private fun SpacingInfoCard() {
    val spacing = currentAdaptiveSpacing()

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "自适应间距",
                style = MaterialTheme.typography.titleLarge
            )

            InfoLine(
                label = "Horizontal",
                value = "${spacing.pageHorizontal.value.toInt()} dp"
            )

            InfoLine(
                label = "Vertical",
                value = "${spacing.pageVertical.value.toInt()} dp"
            )

            InfoLine(
                label = "Section Gap",
                value = "${spacing.sectionGap.value.toInt()} dp"
            )

            InfoLine(
                label = "List Gap",
                value = "${spacing.listItemGap.value.toInt()} dp"
            )

            InfoLine(
                label = "Grid Gap",
                value = "${spacing.gridItemGap.value.toInt()} dp"
            )

            InfoLine(
                label = "Pane Gap",
                value = "${spacing.paneGap.value.toInt()} dp"
            )
        }
    }
}

// ============================================================
// 内容最大宽度测试
// ============================================================

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun ContentWidthSamples() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            PreviewHeading(
                title = "内容最大宽度",
                description = "Content Width Constraints"
            )

            Text(
                text = "比较不同内容宽度类型的实际布局表现。",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        OtakuContentWidth.values().forEach { widthType ->

            OtakuAdaptiveContent(
                contentWidth = widthType,
                contentPadding = PaddingValues(
                    horizontal = 16.dp
                )
            ) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val actualWidth = maxWidth

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.primaryContainer,
                            contentColor =
                                MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = widthType.name,
                                style = MaterialTheme.typography.titleLarge
                            )

                            Text(
                                text = "Maximum: ${
                                    if (widthType == OtakuContentWidth.Full) {
                                        "Unlimited"
                                    } else {
                                        "${widthType.maxWidth.value.toInt()} dp"
                                    }
                                }"
                            )

                            Text(
                                text = "Actual: ${actualWidth.value.toInt()} dp"
                            )

                            Text(
                                text = "Fate/stay night [Unlimited Blade Works]",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// 自适应网格交互测试
// ============================================================

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GridPlayground() {
    var density by rememberSaveable {
        mutableStateOf(OtakuGridDensity.Standard)
    }

    val spacing = currentAdaptiveSpacing()

    val fontScale = LocalDensity.current.fontScale

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(spacing.pagePadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PreviewHeading(
            title = "网格交互测试",
            description = "Grid Density Playground"
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OtakuGridDensity.values().forEach { option ->
                FilterChip(
                    selected = density == option,
                    onClick = {
                        density = option
                    },
                    label = {
                        Text(option.name)
                    }
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
        ) {
            val layoutInfo = calculateAdaptiveGridLayout(
                availableWidth = maxWidth,
                density = density,
                horizontalGap = spacing.gridItemGap,
                fontScale = fontScale
            )

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(4.dp)
                ) {
                    InfoLine(
                        label = "Columns",
                        value = layoutInfo.columns.toString()
                    )

                    InfoLine(
                        label = "Item Width",
                        value = "${layoutInfo.itemWidth.value.toInt()} dp"
                    )

                    InfoLine(
                        label = "Minimum Width",
                        value = "${layoutInfo.minItemWidth.value.toInt()} dp"
                    )
                }
            }
        }

        // 根据网格展示密度决定标题允许占用的行数。
// 紧凑模式优先考虑信息展示密度；
// 标准模式兼顾阅读及空间利用；
// 舒适模式允许展示更多标题内容。
        val titleMaxLines = when (density) {
            OtakuGridDensity.Compact -> 2
            OtakuGridDensity.Standard -> 3
            OtakuGridDensity.Comfortable -> 4
        }

// 使用 weight 为惰性网格分配剩余的有限高度。
// 不在网格外部添加同方向无限高度滚动。
        OtakuAdaptiveGrid(
            modifier = Modifier.weight(1f),
            density = density,
            contentPadding = PaddingValues(0.dp)
        ) {
            items(
                items = sampleAnimeTitles,
                key = { it }
            ) { title ->
                AnimeSampleCard(
                    title = title,
                    titleMaxLines = titleMaxLines
                )
            }
        }
    }
}

// ============================================================
// 单栏及双栏交互测试
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanePlayground() {
    var mode by rememberSaveable {
        mutableStateOf(OtakuPaneLayoutMode.Auto)
    }

    var singlePaneStrategy by rememberSaveable {
        mutableStateOf(OtakuSinglePaneStrategy.Stacked)
    }

    var useEqualWidth by rememberSaveable {
        mutableStateOf(false)
    }

    val spacing = currentAdaptiveSpacing()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(spacing.pagePadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PreviewHeading(
            title = "分栏交互测试",
            description = "Pane Layout & State Restoration"
        )

        Text(
            text = "布局模式",
            style = MaterialTheme.typography.titleMedium
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OtakuPaneLayoutMode.values().forEach { option ->
                FilterChip(
                    selected = mode == option,
                    onClick = {
                        mode = option
                    },
                    label = {
                        Text(option.name)
                    }
                )
            }
        }

        Text(
            text = "单栏内容策略",
            style = MaterialTheme.typography.titleMedium
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OtakuSinglePaneStrategy.values().forEach { option ->
                FilterChip(
                    selected = singlePaneStrategy == option,
                    onClick = {
                        singlePaneStrategy = option
                    },
                    label = {
                        Text(option.name)
                    }
                )
            }
        }

        OutlinedButton(
            onClick = {
                useEqualWidth = !useEqualWidth
            }
        ) {
            Text(
                if (useEqualWidth) {
                    "当前比例 50:50"
                } else {
                    "当前比例 40:60"
                }
            )
        }

        Text(
            text = "分别在两个区域中输入文字或增加计数，再切换布局，检查可保存状态是否恢复。",
            style = MaterialTheme.typography.bodySmall
        )

        // 为测试区域保留独立滚动能力。
        // 两栏内容均为普通布局，不包含惰性列表。
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            OtakuAdaptivePaneLayout(
                mode = mode,
                singlePaneStrategy = singlePaneStrategy,
                config = OtakuPaneLayoutConfig(
                    primaryFraction = if (useEqualWidth) {
                        0.5f
                    } else {
                        0.4f
                    }
                ),
                primaryContent = {
                    StatefulPaneSample(
                        title = "Primary Pane",
                        isPrimary = true
                    )
                },
                secondaryContent = {
                    StatefulPaneSample(
                        title = "Secondary Pane",
                        isPrimary = false
                    )
                }
            )
        }
    }
}

/**
 * 分栏内部状态测试。
 *
 * 输入内容及计数使用 rememberSaveable，
 * 用于验证分栏组件的 SaveableStateHolder。
 *
 * 此处故意不将状态提升到外部，
 * 以便直接测试分栏内部的状态恢复能力。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun StatefulPaneSample(
    title: String,
    isPrimary: Boolean
) {
    var draft by rememberSaveable {
        mutableStateOf("")
    }

    var count by rememberSaveable {
        mutableIntStateOf(0)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isPrimary) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = if (isPrimary) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Available Width: ${maxWidth.value.toInt()} dp"
                )
            }

            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it
                },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text("测试草稿 Draft")
                }
            )

            Text(
                text = "Count: $count",
                style = MaterialTheme.typography.titleMedium
            )

            Button(
                onClick = {
                    count += 1
                }
            ) {
                Text("+1")
            }
        }
    }
}

// ============================================================
// 窗口断点测试
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BreakpointPlayground() {
    var selectedWidth by rememberSaveable {
        mutableIntStateOf(600)
    }

    var selectedHeight by rememberSaveable {
        mutableIntStateOf(800)
    }

    val fontScale = LocalDensity.current.fontScale

    val simulatedWindow = OtakuWindowInfo(
        width = selectedWidth.dp,
        height = selectedHeight.dp,
        fontScale = fontScale
    )

    val paneInfo = calculateAdaptivePaneLayout(
        availableWidth = simulatedWindow.width,
        availableHeight = simulatedWindow.height,
        fontScale = fontScale
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PreviewHeading(
            title = "窗口断点测试",
            description = "Window Breakpoints"
        )

        Text(
            text = "模拟窗口宽度",
            style = MaterialTheme.typography.titleMedium
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                280,
                393,
                599,
                600,
                839,
                840,
                1000,
                1280
            ).forEach { width ->
                FilterChip(
                    selected = selectedWidth == width,
                    onClick = {
                        selectedWidth = width
                    },
                    label = {
                        Text("$width dp")
                    }
                )
            }
        }

        Text(
            text = "模拟窗口高度",
            style = MaterialTheme.typography.titleMedium
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                320,
                479,
                480,
                800,
                899,
                900
            ).forEach { height ->
                FilterChip(
                    selected = selectedHeight == height,
                    onClick = {
                        selectedHeight = height
                    },
                    label = {
                        Text("$height dp")
                    }
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoLine(
                    label = "Simulated Width",
                    value = "$selectedWidth dp"
                )

                InfoLine(
                    label = "Simulated Height",
                    value = "$selectedHeight dp"
                )

                InfoLine(
                    label = "Width Class",
                    value = simulatedWindow.widthClass.name
                )

                InfoLine(
                    label = "Height Class",
                    value = simulatedWindow.heightClass.name
                )

                InfoLine(
                    label = "Pane Layout",
                    value = paneInfo.layout.name
                )

                InfoLine(
                    label = "Primary Width",
                    value = "${paneInfo.primaryWidth.value.toInt()} dp"
                )

                InfoLine(
                    label = "Secondary Width",
                    value = "${paneInfo.secondaryWidth.value.toInt()} dp"
                )
            }
        }

        Text(
            text = "以下区域测试真实的局部宽度约束。若模拟宽度大于预览窗口，实际宽度仍受父布局限制。",
            style = MaterialTheme.typography.bodySmall
        )

        // 此处使用真实布局约束测试嵌套窗口信息。
        // 模拟尺寸计算与实际布局测量是两个不同的概念。
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            OtakuAdaptiveLayout(
                modifier = Modifier
                    .widthIn(max = selectedWidth.dp)
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(
                        MaterialTheme.colorScheme.tertiaryContainer
                    )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Local Layout Constraints",
                        style = MaterialTheme.typography.titleMedium,
                        color =
                            MaterialTheme.colorScheme.onTertiaryContainer
                    )

                    WindowInfoCard()
                }
            }
        }
    }
}

// ============================================================
// Preview 辅助组件
// ============================================================

/**
 * Preview 专用标题。
 *
 * 不作为正式公共组件使用。
 */
@Composable
private fun PreviewHeading(
    title: String,
    description: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall
        )

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Preview 专用信息行。
 *
 * 使用纵向排列，避免窄屏及大字体环境下
 * 标签与数值之间相互挤压。
 */
@Composable
private fun InfoLine(
    label: String,
    value: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

/**
 * Preview 专用番剧网格卡片。
 *
 * 不限制固定高度，
 * 允许长英文及日文标题自然换行。
 *
 * 通过最大标题行数限制，
 * 防止超长番剧名称无限撑高卡片，
 * 避免影响同一行及后续网格项目的布局。
 *
 * 标题采用布局层面的省略处理，
 * 不截断、不修改原始番剧名称。
 *
 * 同一网格展示密度下，
 * 所有卡片使用相同的标题区域行数，
 * 保证卡片宽度、高度及内部内容位置一致。
 *
 * 不直接使用固定 dp 高度限制卡片，
 * 使卡片能够随系统字体缩放统一调整高度。
 *
 * title：完整的原始番剧名称。
 * titleMaxLines：标题区域统一占用的行数。
 *
 * 不是 OTK-10 的正式番剧展示组件。
 */
@Composable
private fun AnimeSampleCard(
    title: String,
    titleMaxLines: Int = 3
) {

    require(titleMaxLines >= 1) {
        "Title maximum lines must be at least 1."
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 100.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            // 标题使用有限的可用宽度。
            //
            // 保留完整原始字符串，
            // 仅在界面显示时限制最大行数。
            //
            // 超出允许行数时显示省略号，
            // 防止超长名称无限撑高卡片。
            //
            // 最小行数与最大行数保持一致，
            // 短标题也会预留完整的标题区域，
            // 从而保证同一网格中的卡片高度一致。
            Text(
                text = title,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                minLines = titleMaxLines,
                maxLines = titleMaxLines,
                softWrap = true,
                overflow = TextOverflow.Ellipsis
            )

            // 底部信息使用统一的单行显示区域，
            // 避免其换行影响卡片高度及对齐效果。
            Text(
                text = "Anime Collection",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 1,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Preview 专用分栏内容卡片。
 */
@Composable
private fun SamplePaneCard(
    title: String,
    description: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = "Re:ゼロから始める異世界生活",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}