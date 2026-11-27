package com.example.otakumaster.ui.navigation.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.navigation.OtakuNavigationMotionConfig
import com.example.otakumaster.ui.navigation.OtakuNavigationResult
import com.example.otakumaster.ui.navigation.OtakuNavigationScaffold
import com.example.otakumaster.ui.navigation.OtakuNavigationScaffoldInfo
import com.example.otakumaster.ui.navigation.adaptive.OtakuNavigationLayoutMode
import com.example.otakumaster.ui.navigation.components.OtakuBottomNavigation
import com.example.otakumaster.ui.navigation.components.OtakuNavigationRail
import com.example.otakumaster.ui.navigation.components.OtakuTopAppBar
import com.example.otakumaster.ui.navigation.components.OtakuTopAppBarAction
import com.example.otakumaster.ui.navigation.model.OtakuNavigationState
import com.example.otakumaster.ui.navigation.model.OtakuTopLevelDestination
import com.example.otakumaster.ui.navigation.otakuEnterTransition
import com.example.otakumaster.ui.navigation.otakuExitTransition
import com.example.otakumaster.ui.navigation.otakuPopEnterTransition
import com.example.otakumaster.ui.navigation.otakuPopExitTransition
import com.example.otakumaster.ui.navigation.rememberOtakuNavigationActions
import com.example.otakumaster.ui.navigation.rememberOtakuNavigationState
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderPhysicsConfig
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderState
import com.example.otakumaster.ui.navigation.slider.OtakuSliderSnapMode
import com.example.otakumaster.ui.navigation.slider.rememberOtakuNavigationSliderState
import com.example.otakumaster.ui.navigation.toAppRoute
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import kotlin.math.roundToInt

/**
 * OtakuMaster 导航系统专项 Preview。
 *
 * 用于独立验证：
 *
 * 1. 横向滑块导航；
 * 2. 纵向滑块导航；
 * 3. 点击及拖动手势；
 * 4. 原有弹簧动画；
 * 5. 可选增强惯性；
 * 6. 自适应导航布局；
 * 7. 页面状态保留；
 * 8. 超长标题安全；
 * 9. 深浅色主题；
 * 10. 大字体环境；
 * 11. 实际 NavController 返回栈；
 * 12. 页面过渡动画。
 *
 * 本文件只使用测试数据，
 * 不依赖真实数据库或业务 Repository。
 */

// ============================================================
// 测试数据
// ============================================================

private val previewDestinations =
    OtakuTopLevelDestination.values().toList()

private val longAnimeTitle =
    "关于我转生之后在异世界遇到各种各样的朋友并开始全新冒险生活的故事"
        .repeat(20)

private val mixedLanguageTitle =
    "Fate/stay night — 劇場版「空の境界」— " +
            "The Story of a New World — " +
            longAnimeTitle

private val unbrokenEnglishTitle =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        .repeat(20)

private const val PreviewDetailRoute =
    "preview_detail"

// ============================================================
// 基础主题容器
// ============================================================

/**
 * 统一 Preview 主题。
 *
 * 固定关闭动态取色，
 * 便于验证 OtakuMaster 自身品牌色。
 */
@Composable
private fun NavigationPreviewTheme(

    darkTheme: Boolean = false,

    content: @Composable () -> Unit

) {

    OtakuMasterTheme(

        darkTheme = darkTheme,

        dynamicColor = false

    ) {

        Surface(

            modifier = Modifier.fillMaxSize(),

            color =
                MaterialTheme.colorScheme.background

        ) {

            content()
        }
    }
}

// ============================================================
// 基础测试内容
// ============================================================

/**
 * 显示当前导航框架的实际计算信息。
 */
@Composable
private fun NavigationInfoCard(

    info: OtakuNavigationScaffoldInfo,

    destination: OtakuTopLevelDestination,

    modifier: Modifier = Modifier

) {

    Card(

        modifier = modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(

            containerColor =
                MaterialTheme.colorScheme.surfaceVariant
        )

    ) {

        Column(

            modifier = Modifier.padding(16.dp),

            verticalArrangement =
                Arrangement.spacedBy(6.dp)

        ) {

            Text(

                text = "导航布局信息",

                style =
                    MaterialTheme.typography.titleMedium
            )

            Text(
                text =
                    "当前入口：${destination.label}"
            )

            Text(
                text =
                    "导航形式：${info.navigationLayout}"
            )

            Text(
                text =
                    "可用宽度：${info.availableWidth.value.roundToInt()}dp"
            )

            Text(
                text =
                    "可用高度：${info.availableHeight.value.roundToInt()}dp"
            )

            Text(
                text =
                    "字体缩放：${(info.fontScale * 100).roundToInt()}%"
            )
        }
    }
}

/**
 * 模拟业务页面内容。
 *
 * 每个页面使用可保存的输入状态及计数器，
 * 用于验证导航切换后的状态恢复。
 */
@Composable
private fun NavigationSampleContent(

    destination: OtakuTopLevelDestination,

    modifier: Modifier = Modifier

) {

    var draft by rememberSaveable {

        mutableStateOf("")
    }

    var count by rememberSaveable {

        mutableIntStateOf(0)
    }

    val scrollState =
        rememberScrollState()

    Column(

        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),

        verticalArrangement =
            Arrangement.spacedBy(12.dp)

    ) {

        Text(

            text = destination.label,

            style =
                MaterialTheme.typography.headlineMedium
        )

        Text(

            text =
                "Navigation State Test · ${destination.englishLabel}",

            style =
                MaterialTheme.typography.bodyMedium,

            color =
                MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(

            value = draft,

            onValueChange = {

                draft = it
            },

            modifier =
                Modifier.fillMaxWidth(),

            label = {

                Text("页面独立草稿")
            },

            placeholder = {

                Text("输入 Fate/Zero 或其他测试内容")
            },

            minLines = 2,

            maxLines = 4
        )

        Card(

            modifier =
                Modifier.fillMaxWidth()

        ) {

            Column(

                modifier =
                    Modifier.padding(16.dp),

                verticalArrangement =
                    Arrangement.spacedBy(8.dp)

            ) {

                Text(

                    text = "页面计数器",

                    style =
                        MaterialTheme.typography.titleMedium
                )

                Text(

                    text = count.toString(),

                    style =
                        MaterialTheme.typography.headlineMedium
                )

                Button(

                    onClick = {

                        count += 1
                    }

                ) {

                    Text("计数 +1")
                }
            }
        }

        repeat(12) { index ->

            Card(

                modifier =
                    Modifier.fillMaxWidth()

            ) {

                Column(

                    modifier =
                        Modifier.padding(12.dp)

                ) {

                    Text(

                        text =
                            "${destination.label} · 测试项目 ${index + 1}",

                        style =
                            MaterialTheme.typography.titleMedium,

                        maxLines = 1,

                        overflow =
                            TextOverflow.Ellipsis
                    )

                    Text(

                        text =
                            "用于验证页面滚动位置及导航状态",

                        style =
                            MaterialTheme.typography.bodySmall,

                        color =
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ============================================================
// 基础自适应导航展示
// ============================================================

@Composable
private fun BasicNavigationPreview(

    darkTheme: Boolean = false,

    initialDestination: OtakuTopLevelDestination =
        OtakuTopLevelDestination.Home

) {

    NavigationPreviewTheme(

        darkTheme = darkTheme

    ) {

        var selectedDestination by rememberSaveable {

            mutableStateOf(initialDestination)
        }

        OtakuNavigationScaffold(

            navigationState =
                OtakuNavigationState(

                    selectedDestination =
                        selectedDestination
                ),

            onDestinationSelected = {

                selectedDestination = it
            },

            // Preview 不模拟实际系统状态栏和导航栏，
            // 因此关闭框架 Insets。
            applyWindowInsets = false

        ) { info ->

            Column(

                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(
                        rememberScrollState()
                    )
                    .padding(16.dp),

                verticalArrangement =
                    Arrangement.spacedBy(16.dp)

            ) {

                Text(

                    text = "OtakuMaster",

                    style =
                        MaterialTheme.typography.headlineLarge
                )

                Text(

                    text =
                        "当前页面：${selectedDestination.label}",

                    style =
                        MaterialTheme.typography.titleLarge
                )

                NavigationInfoCard(

                    info = info,

                    destination =
                        selectedDestination
                )

                Card(

                    modifier =
                        Modifier.fillMaxWidth()

                ) {

                    Column(

                        modifier =
                            Modifier.padding(16.dp),

                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)

                    ) {

                        Text(

                            text = "交互测试",

                            style =
                                MaterialTheme.typography.titleMedium
                        )

                        Text(
                            "点击其他入口，或直接拖动半透明滑块。"
                        )

                        Text(
                            "检查滑块跟随、弹簧回弹和最终停靠位置。"
                        )
                    }
                }

                repeat(4) { index ->

                    Card(

                        modifier =
                            Modifier.fillMaxWidth()

                    ) {

                        Text(

                            text =
                                "${selectedDestination.label} · 测试内容 ${index + 1}",

                            modifier =
                                Modifier.padding(16.dp),

                            maxLines = 2,

                            overflow =
                                TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// 自适应导航 Playground
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdaptiveNavigationPlaygroundContent() {

    var selectedDestination by rememberSaveable {

        mutableStateOf(
            OtakuTopLevelDestination.Home
        )
    }

    var mode by rememberSaveable {

        mutableStateOf(
            OtakuNavigationLayoutMode.Auto
        )
    }

    var showNavigation by rememberSaveable {

        mutableStateOf(true)
    }

    var navigationEnabled by rememberSaveable {

        mutableStateOf(true)
    }

    var simulatedWidth by rememberSaveable {

        mutableIntStateOf(1000)
    }

    val stateHolder =
        rememberSaveableStateHolder()

    val sliderState =
        rememberOtakuNavigationSliderState(

            initialSelectedIndex =
                selectedDestination.ordinal,

            itemCount =
                previewDestinations.size
        )

    Column(

        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),

        verticalArrangement =
            Arrangement.spacedBy(8.dp)

    ) {

        Text(

            text = "自适应导航测试",

            style =
                MaterialTheme.typography.titleLarge
        )

        FlowRow(

            horizontalArrangement =
                Arrangement.spacedBy(8.dp),

            verticalArrangement =
                Arrangement.spacedBy(4.dp)

        ) {

            OtakuNavigationLayoutMode
                .values()
                .forEach { item ->

                    FilterChip(

                        selected = mode == item,

                        onClick = {

                            mode = item
                        },

                        label = {

                            Text(item.name)
                        }
                    )
                }
        }

        FlowRow(

            horizontalArrangement =
                Arrangement.spacedBy(8.dp),

            verticalArrangement =
                Arrangement.spacedBy(4.dp)

        ) {

            listOf(
                280,
                393,
                599,
                600,
                839,
                840,
                1000
            ).forEach { width ->

                FilterChip(

                    selected =
                        simulatedWidth == width,

                    onClick = {

                        simulatedWidth = width
                    },

                    label = {

                        Text("${width}dp")
                    }
                )
            }
        }

        Row(

            modifier =
                Modifier.fillMaxWidth(),

            verticalAlignment =
                Alignment.CenterVertically,

            horizontalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            Text(

                text = "显示导航",

                modifier = Modifier.weight(1f)
            )

            Switch(

                checked = showNavigation,

                onCheckedChange = {

                    showNavigation = it
                }
            )
        }

        Row(

            modifier =
                Modifier.fillMaxWidth(),

            verticalAlignment =
                Alignment.CenterVertically,

            horizontalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            Text(

                text = "允许导航",

                modifier = Modifier.weight(1f)
            )

            Switch(

                checked = navigationEnabled,

                onCheckedChange = {

                    navigationEnabled = it
                }
            )
        }

        HorizontalDivider()

        Box(

            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),

            contentAlignment =
                Alignment.TopCenter

        ) {

            Surface(

                modifier = Modifier
                    .widthIn(
                        max = simulatedWidth.dp
                    )
                    .fillMaxSize(),

                shape =
                    MaterialTheme.shapes.medium,

                color =
                    MaterialTheme.colorScheme.background,

                tonalElevation = 2.dp

            ) {

                OtakuNavigationScaffold(

                    navigationState =
                        OtakuNavigationState(

                            selectedDestination =
                                selectedDestination,

                            showPrimaryNavigation =
                                showNavigation,

                            navigationEnabled =
                                navigationEnabled
                        ),

                    onDestinationSelected = {

                        selectedDestination = it
                    },

                    navigationMode = mode,

                    sliderState = sliderState,

                    applyWindowInsets = false,

                    topBar = {

                        OtakuTopAppBar(

                            title =
                                selectedDestination.label,

                            showDivider = true
                        )
                    }

                ) { info ->

                    Column(

                        modifier =
                            Modifier.fillMaxSize()

                    ) {

                        NavigationInfoCard(

                            info = info,

                            destination =
                                selectedDestination,

                            modifier =
                                Modifier.padding(8.dp)
                        )

                        Box(

                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)

                        ) {

                            stateHolder.SaveableStateProvider(

                                key =
                                    selectedDestination.id

                            ) {

                                NavigationSampleContent(

                                    destination =
                                        selectedDestination
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// 滑块物理动画 Playground
// ============================================================

/**
 * 显示滑块状态，方便检查交互生命周期。
 */
@Composable
private fun SliderDebugInfo(

    sliderState: OtakuNavigationSliderState,

    modifier: Modifier = Modifier

) {

    Card(

        modifier =
            modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(

            containerColor =
                MaterialTheme.colorScheme.surfaceVariant
        )

    ) {

        Column(

            modifier =
                Modifier.padding(12.dp),

            verticalArrangement =
                Arrangement.spacedBy(4.dp)

        ) {

            Text(

                text = "滑块调试信息",

                style =
                    MaterialTheme.typography.titleMedium
            )

            Text(
                "实际选中索引：${sliderState.selectedIndex}"
            )

            Text(
                "目标索引：${sliderState.targetIndex}"
            )

            Text(
                "归一化位置：${
                    (
                            sliderState.positionFraction * 1000
                            ).roundToInt() / 1000f
                }"
            )

            Text(
                "交互状态：${sliderState.interaction}"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SliderPhysicsPlaygroundContent() {

    var selectedDestination by rememberSaveable {

        mutableStateOf(
            OtakuTopLevelDestination.Home
        )
    }

    var snapMode by rememberSaveable {

        mutableStateOf(
            OtakuSliderSnapMode.Nearest
        )
    }

    var vertical by rememberSaveable {

        mutableStateOf(false)
    }

    var enabled by rememberSaveable {

        mutableStateOf(true)
    }

    var rejectNavigation by rememberSaveable {

        mutableStateOf(false)
    }

    var navigationRequests by rememberSaveable {

        mutableIntStateOf(0)
    }

    val sliderState =
        rememberOtakuNavigationSliderState(

            initialSelectedIndex =
                selectedDestination.ordinal,

            itemCount =
                previewDestinations.size
        )

    val physicsConfig = remember(snapMode) {

        OtakuNavigationSliderPhysicsConfig(

            snapMode = snapMode
        )
    }

    val navigationState =
        OtakuNavigationState(

            selectedDestination =
                selectedDestination,

            navigationEnabled =
                enabled
        )

    val onDestinationSelected:
                (OtakuTopLevelDestination) -> Unit = { target ->

        navigationRequests += 1

        if (rejectNavigation) {

            // 模拟真实导航拒绝。
            //
            // 由调用方明确恢复实际选中位置，
            // 不让滑块停在未打开的页面。
            sliderState.resetToSelection()

        } else {

            selectedDestination = target
        }
    }

    Column(

        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(12.dp),

        verticalArrangement =
            Arrangement.spacedBy(12.dp)

    ) {

        Text(

            text = "滑块物理动画测试",

            style =
                MaterialTheme.typography.titleLarge
        )

        FlowRow(

            horizontalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            FilterChip(

                selected =
                    snapMode ==
                            OtakuSliderSnapMode.Nearest,

                onClick = {

                    snapMode =
                        OtakuSliderSnapMode.Nearest
                },

                label = {

                    Text("原有吸附")
                }
            )

            FilterChip(

                selected =
                    snapMode ==
                            OtakuSliderSnapMode.VelocityAware,

                onClick = {

                    snapMode =
                        OtakuSliderSnapMode.VelocityAware
                },

                label = {

                    Text("增强惯性")
                }
            )

            FilterChip(

                selected = !vertical,

                onClick = {

                    vertical = false
                },

                label = {

                    Text("横向")
                }
            )

            FilterChip(

                selected = vertical,

                onClick = {

                    vertical = true
                },

                label = {

                    Text("纵向")
                }
            )
        }

        Text(

            text =
                "当前实际页面：${selectedDestination.label}"
        )

        Text(

            text =
                "导航请求次数：$navigationRequests"
        )

        Row(

            modifier =
                Modifier.fillMaxWidth(),

            verticalAlignment =
                Alignment.CenterVertically

        ) {

            Text(

                text = "允许导航",

                modifier = Modifier.weight(1f)
            )

            Switch(

                checked = enabled,

                onCheckedChange = {

                    enabled = it
                }
            )
        }

        Row(

            modifier =
                Modifier.fillMaxWidth(),

            verticalAlignment =
                Alignment.CenterVertically

        ) {

            Text(

                text = "模拟拒绝导航",

                modifier = Modifier.weight(1f)
            )

            Switch(

                checked = rejectNavigation,

                onCheckedChange = {

                    rejectNavigation = it
                }
            )
        }

        Surface(

            modifier = Modifier.fillMaxWidth(),

            shape =
                MaterialTheme.shapes.medium,

            color =
                MaterialTheme.colorScheme.surface,

            tonalElevation = 2.dp

        ) {

            if (vertical) {

                Box(

                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),

                    contentAlignment =
                        Alignment.Center

                ) {

                    OtakuNavigationRail(

                        navigationState =
                            navigationState,

                        onDestinationSelected =
                            onDestinationSelected,

                        sliderState =
                            sliderState,

                        physicsConfig =
                            physicsConfig
                    )
                }

            } else {

                OtakuBottomNavigation(

                    navigationState =
                        navigationState,

                    onDestinationSelected =
                        onDestinationSelected,

                    sliderState =
                        sliderState,

                    physicsConfig =
                        physicsConfig
                )
            }
        }

        SliderDebugInfo(

            sliderState = sliderState
        )

        Text(

            text = "模拟外部页面变化",

            style =
                MaterialTheme.typography.titleMedium
        )

        FlowRow(

            horizontalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            previewDestinations.forEach { destination ->

                OutlinedButton(

                    onClick = {

                        selectedDestination =
                            destination
                    }

                ) {

                    Text(destination.label)
                }
            }
        }

        Button(

            onClick = {

                navigationRequests = 0

                sliderState.resetToSelection()
            }

        ) {

            Text("重置调试状态")
        }
    }
}

// ============================================================
// 页面状态保留 Playground
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NavigationStatePlaygroundContent() {

    var selectedDestination by rememberSaveable {

        mutableStateOf(
            OtakuTopLevelDestination.Home
        )
    }

    var navigationMode by rememberSaveable {

        mutableStateOf(
            OtakuNavigationLayoutMode.Auto
        )
    }

    var showNavigation by rememberSaveable {

        mutableStateOf(true)
    }

    val stateHolder =
        rememberSaveableStateHolder()

    Column(

        modifier = Modifier.fillMaxSize()

    ) {

        Column(

            modifier =
                Modifier.padding(12.dp),

            verticalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            Text(

                text = "页面状态保留测试",

                style =
                    MaterialTheme.typography.titleLarge
            )

            FlowRow(

                horizontalArrangement =
                    Arrangement.spacedBy(8.dp)

            ) {

                OtakuNavigationLayoutMode
                    .values()
                    .forEach { mode ->

                        FilterChip(

                            selected =
                                navigationMode == mode,

                            onClick = {

                                navigationMode = mode
                            },

                            label = {

                                Text(mode.name)
                            }
                        )
                    }
            }

            OutlinedButton(

                onClick = {

                    showNavigation =
                        !showNavigation
                }

            ) {

                Text(

                    if (showNavigation) {

                        "隐藏导航栏"

                    } else {

                        "恢复导航栏"
                    }
                )
            }
        }

        HorizontalDivider()

        Box(

            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)

        ) {

            OtakuNavigationScaffold(

                navigationState =
                    OtakuNavigationState(

                        selectedDestination =
                            selectedDestination,

                        showPrimaryNavigation =
                            showNavigation
                    ),

                onDestinationSelected = {

                    selectedDestination = it
                },

                navigationMode =
                    navigationMode,

                applyWindowInsets = false

            ) {

                stateHolder.SaveableStateProvider(

                    key =
                        selectedDestination.id

                ) {

                    NavigationSampleContent(

                        destination =
                            selectedDestination
                    )
                }
            }
        }
    }
}

// ============================================================
// 超长标题工具栏测试
// ============================================================

@Composable
private fun LongTitleTopAppBarContent() {

    var backCount by rememberSaveable {

        mutableIntStateOf(0)
    }

    var actionCount by rememberSaveable {

        mutableIntStateOf(0)
    }

    val titles = listOf(

        "中文超长标题" to longAnimeTitle,

        "中英日混合标题" to mixedLanguageTitle,

        "无空格英文标题" to unbrokenEnglishTitle,

        "Emoji 与特殊符号" to
                (
                        "🌸✨🎬 Fate/Zero — アニメ — " +
                                longAnimeTitle
                        )
    )

    Column(

        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(12.dp),

        verticalArrangement =
            Arrangement.spacedBy(16.dp)

    ) {

        Text(

            text = "超长标题工具栏测试",

            style =
                MaterialTheme.typography.titleLarge
        )

        Text(

            text = "返回按钮点击次数：$backCount"
        )

        Text(

            text = "更多按钮点击次数：$actionCount"
        )

        titles.forEach { (name, title) ->

            Text(

                text =
                    "$name · ${title.length} 字符",

                style =
                    MaterialTheme.typography.titleMedium
            )

            Surface(

                modifier =
                    Modifier.fillMaxWidth(),

                shape =
                    MaterialTheme.shapes.medium,

                tonalElevation = 2.dp

            ) {

                OtakuTopAppBar(

                    title = title,

                    subtitle = "番剧详情",

                    onBack = {

                        backCount += 1
                    },

                    showDivider = true,

                    actions = {

                        OtakuTopAppBarAction(

                            onClick = {

                                actionCount += 1
                            }

                        ) {

                            Icon(

                                imageVector =
                                    Icons.Default.MoreVert,

                                contentDescription =
                                    "更多操作"
                            )
                        }
                    }
                )
            }
        }

        HorizontalDivider()

        Text(

            text = "完整名称阅读测试",

            style =
                MaterialTheme.typography.titleMedium
        )

        // 完整标题通过正文中的可滚动区域展示。
        //
        // 工具栏的显示省略不会修改原始名称。
        Card(

            modifier =
                Modifier.fillMaxWidth()

        ) {

            Text(

                text = mixedLanguageTitle,

                modifier =
                    Modifier.padding(16.dp),

                style =
                    MaterialTheme.typography.bodyLarge
            )
        }
    }
}

// ============================================================
// 实际 NavController 及页面动画 Playground
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NavigationMotionPlaygroundContent() {

    val navController =
        rememberNavController()

    val navigationActions =
        rememberOtakuNavigationActions(

            navController =
                navController
        )

    val navigationState =
        rememberOtakuNavigationState(

            navController =
                navController
        )

    var animationEnabled by rememberSaveable {

        mutableStateOf(true)
    }

    var slideEnabled by rememberSaveable {

        mutableStateOf(true)
    }

    var lastResult by rememberSaveable {

        mutableStateOf("尚未请求导航")
    }

    val motionConfig = remember(

        animationEnabled,

        slideEnabled

    ) {

        OtakuNavigationMotionConfig(

            enabled = animationEnabled,

            slideEnabled = slideEnabled
        )
    }

    val sliderState =
        rememberOtakuNavigationSliderState(

            initialSelectedIndex =
                navigationState
                    .selectedDestination
                    .ordinal,

            itemCount =
                previewDestinations.size
        )

    Column(

        modifier = Modifier.fillMaxSize()

    ) {

        Column(

            modifier =
                Modifier.padding(12.dp),

            verticalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            Text(

                text = "真实导航与页面动画测试",

                style =
                    MaterialTheme.typography.titleLarge
            )

            FlowRow(

                horizontalArrangement =
                    Arrangement.spacedBy(8.dp)

            ) {

                FilterChip(

                    selected = animationEnabled,

                    onClick = {

                        animationEnabled =
                            !animationEnabled
                    },

                    label = {

                        Text("页面动画")
                    }
                )

                FilterChip(

                    selected = slideEnabled,

                    onClick = {

                        slideEnabled =
                            !slideEnabled
                    },

                    label = {

                        Text("页面位移")
                    }
                )
            }

            Text(

                text = "最近请求结果：$lastResult",

                style =
                    MaterialTheme.typography.bodySmall
            )

            Text(

                text =
                    "当前路由：${
                        navigationActions.currentRoute
                            ?: "初始化中"
                    }",

                style =
                    MaterialTheme.typography.bodySmall
            )
        }

        HorizontalDivider()

        Box(

            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)

        ) {

            OtakuNavigationScaffold(

                navigationState =
                    navigationState,

                onDestinationSelected = { destination ->

                    val result =
                        navigationActions
                            .navigateToTopLevelDestination(

                                destination =
                                    destination
                            )

                    lastResult = result.name

                    if (
                        result ==
                        OtakuNavigationResult.Unavailable ||
                        result ==
                        OtakuNavigationResult.Disabled
                    ) {

                        sliderState.resetToSelection()
                    }
                },

                sliderState =
                    sliderState,

                applyWindowInsets = false

            ) {

                NavHost(

                    navController =
                        navController,

                    startDestination =
                        AppRoute.Home.route,

                    modifier =
                        Modifier.fillMaxSize(),

                    enterTransition = {

                        otakuEnterTransition(
                            config = motionConfig
                        )
                    },

                    exitTransition = {

                        otakuExitTransition(
                            config = motionConfig
                        )
                    },

                    popEnterTransition = {

                        otakuPopEnterTransition(
                            config = motionConfig
                        )
                    },

                    popExitTransition = {

                        otakuPopExitTransition(
                            config = motionConfig
                        )
                    }

                ) {

                    previewDestinations.forEach { destination ->

                        composable(

                            route =
                                destination
                                    .toAppRoute()
                                    .route

                        ) {

                            Column(

                                modifier =
                                    Modifier.fillMaxSize()

                            ) {

                                Button(

                                    onClick = {

                                        navController.navigate(
                                            PreviewDetailRoute
                                        )
                                    },

                                    modifier =
                                        Modifier.padding(12.dp)

                                ) {

                                    Text("进入测试详情")
                                }

                                NavigationSampleContent(

                                    destination =
                                        destination,

                                    modifier =
                                        Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    composable(
                        route = PreviewDetailRoute
                    ) {

                        Column(

                            modifier =
                                Modifier.fillMaxSize()

                        ) {

                            OtakuTopAppBar(

                                title =
                                    mixedLanguageTitle,

                                subtitle =
                                    "测试详情页面",

                                onBack = {

                                    navigationActions
                                        .navigateBack()
                                },

                                showDivider = true
                            )

                            Column(

                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(
                                        rememberScrollState()
                                    )
                                    .padding(16.dp),

                                verticalArrangement =
                                    Arrangement.spacedBy(16.dp)

                            ) {

                                Text(

                                    text = "详情页面",

                                    style =
                                        MaterialTheme
                                            .typography
                                            .headlineMedium
                                )

                                Text(

                                    text =
                                        mixedLanguageTitle
                                )

                                Button(

                                    onClick = {

                                        navigationActions
                                            .navigateBack()
                                    }

                                ) {

                                    Text("返回上一页面")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// Preview 01：手机浅色模式
// ============================================================

@Preview(
    name = "01 · Phone Light",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PhoneLightNavigationPreview() {

    BasicNavigationPreview()
}

// ============================================================
// Preview 02：手机深色模式
// ============================================================

@Preview(
    name = "02 · Phone Dark",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PhoneDarkNavigationPreview() {

    BasicNavigationPreview(

        darkTheme = true,

        initialDestination =
            OtakuTopLevelDestination.Watching
    )
}

// ============================================================
// Preview 03：极窄屏幕
// ============================================================

@Preview(
    name = "03 · Compact Phone",
    widthDp = 280,
    heightDp = 700,
    showBackground = true
)
@Composable
private fun CompactPhoneNavigationPreview() {

    BasicNavigationPreview()
}

// ============================================================
// Preview 04：150% 字体
// ============================================================

@Preview(
    name = "04 · Font Scale 150%",
    widthDp = 393,
    heightDp = 852,
    fontScale = 1.5f,
    showBackground = true
)
@Composable
private fun LargeFontNavigationPreview() {

    BasicNavigationPreview()
}

// ============================================================
// Preview 05：200% 字体
// ============================================================

@Preview(
    name = "05 · Font Scale 200%",
    widthDp = 393,
    heightDp = 852,
    fontScale = 2f,
    showBackground = true
)
@Composable
private fun ExtraLargeFontNavigationPreview() {

    BasicNavigationPreview(

        initialDestination =
            OtakuTopLevelDestination.Profile
    )
}

// ============================================================
// Preview 06：手机横屏
// ============================================================

@Preview(
    name = "06 · Landscape",
    widthDp = 852,
    heightDp = 393,
    showBackground = true
)
@Composable
private fun LandscapeNavigationPreview() {

    BasicNavigationPreview()
}

// ============================================================
// Preview 07：平板竖屏
// ============================================================

@Preview(
    name = "07 · Tablet Portrait",
    widthDp = 900,
    heightDp = 1200,
    showBackground = true
)
@Composable
private fun TabletPortraitNavigationPreview() {

    BasicNavigationPreview(

        initialDestination =
            OtakuTopLevelDestination.Watching
    )
}

// ============================================================
// Preview 08：平板横屏
// ============================================================

@Preview(
    name = "08 · Tablet Landscape",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun TabletLandscapeNavigationPreview() {

    BasicNavigationPreview(

        darkTheme = true,

        initialDestination =
            OtakuTopLevelDestination.Profile
    )
}

// ============================================================
// Preview 09：自适应布局测试
// ============================================================

@Preview(
    name = "09 · Adaptive Playground",
    widthDp = 1100,
    heightDp = 1000,
    showBackground = true
)
@Composable
private fun AdaptiveNavigationPlaygroundPreview() {

    NavigationPreviewTheme {

        AdaptiveNavigationPlaygroundContent()
    }
}

// ============================================================
// Preview 10：滑块物理动画测试
// ============================================================

@Preview(
    name = "10 · Slider Physics",
    widthDp = 393,
    heightDp = 1000,
    showBackground = true
)
@Composable
private fun SliderPhysicsPlaygroundPreview() {

    NavigationPreviewTheme {

        SliderPhysicsPlaygroundContent()
    }
}

// ============================================================
// Preview 11：页面状态保留
// ============================================================

@Preview(
    name = "11 · Navigation State",
    widthDp = 1000,
    heightDp = 900,
    showBackground = true
)
@Composable
private fun NavigationStatePlaygroundPreview() {

    NavigationPreviewTheme {

        NavigationStatePlaygroundContent()
    }
}

// ============================================================
// Preview 12：超长标题
// ============================================================

@Preview(
    name = "12 · Long Title",
    widthDp = 280,
    heightDp = 1000,
    showBackground = true
)
@Composable
private fun LongTitleTopAppBarPreview() {

    NavigationPreviewTheme {

        LongTitleTopAppBarContent()
    }
}

// ============================================================
// Preview 13：深色超长标题及大字体
// ============================================================

@Preview(
    name = "13 · Dark Long Title",
    widthDp = 393,
    heightDp = 1000,
    fontScale = 2f,
    showBackground = true
)
@Composable
private fun DarkLongTitleTopAppBarPreview() {

    NavigationPreviewTheme(

        darkTheme = true

    ) {

        LongTitleTopAppBarContent()
    }
}

// ============================================================
// Preview 14：真实页面导航及动画
// ============================================================

@Preview(
    name = "14 · Navigation Motion",
    widthDp = 393,
    heightDp = 1000,
    showBackground = true
)
@Composable
private fun NavigationMotionPlaygroundPreview() {

    NavigationPreviewTheme {

        NavigationMotionPlaygroundContent()
    }
}