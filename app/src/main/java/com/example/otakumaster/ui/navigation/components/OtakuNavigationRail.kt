package com.example.otakumaster.ui.navigation.components

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.otakumaster.ui.navigation.model.OtakuNavigationState
import com.example.otakumaster.ui.navigation.model.OtakuTopLevelDestination
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderPhysicsConfig
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderState
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderVisualConfig
import com.example.otakumaster.ui.navigation.slider.calculateNavigationSliderGeometry
import com.example.otakumaster.ui.navigation.slider.navigationSliderGesture
import com.example.otakumaster.ui.navigation.slider.rememberOtakuNavigationSliderState
import com.example.otakumaster.ui.theme.OtakuTheme
import kotlin.math.roundToInt

/**
 * OtakuMaster 纵向滑块导航配置。
 * baseWidth：侧边导航默认基础宽度。
 * preferredTrackHeight：正常宽屏环境下滑块轨道的目标高度。
 * maxWidth：侧边导航允许使用的最大宽度，避免大字体环境下过度挤占页面内容。
 * showLabels：是否显示导航入口文字。
 */
@Immutable
data class OtakuNavigationRailConfig(
    val baseWidth: Dp = 80.dp,
    val preferredTrackHeight: Dp = 320.dp,
    val maxWidth: Dp = 128.dp,
    val showLabels: Boolean = true
) {
    init {
        require(baseWidth.value.isFinite() && baseWidth.value > 0f)
        require(preferredTrackHeight.value.isFinite() && preferredTrackHeight.value > 0f)
        require(maxWidth.value.isFinite() && maxWidth >= baseWidth)
    }
}

/**
 * OtakuMaster 纵向滑块侧边导航。
 * 将原有 SlidingBottomBar 的交互方式延伸至平板及宽屏窗口。
 *
 * 支持：
 * 1. 点击导航入口；
 * 2. 上下直接拖动滑块；
 * 3. 滑块实时跟随；
 * 4. 最近停靠点吸附；
 * 5. 原有弹簧回弹；
 * 6. 可选速度预测；
 * 7. 动画中断；
 * 8. 外部导航状态同步。
 *
 * 使用与底部导航相同的入口模型、滑块状态及物理计算体系。
 * 不直接持有 NavController。
 * 不自行处理系统 Insets，由外部自适应导航框架统一处理。
 * manageSliderLifecycle：独立使用时为 true；框架统一管理时为 false。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OtakuNavigationRail(
    navigationState: OtakuNavigationState,
    onDestinationSelected: (OtakuTopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    railConfig: OtakuNavigationRailConfig = OtakuNavigationRailConfig(),
    visualConfig: OtakuNavigationSliderVisualConfig = OtakuNavigationSliderVisualConfig(),
    physicsConfig: OtakuNavigationSliderPhysicsConfig = OtakuNavigationSliderPhysicsConfig(),
    sliderState: OtakuNavigationSliderState = rememberOtakuNavigationSliderState(
        initialSelectedIndex = navigationState.selectedDestination.ordinal,
        itemCount = OtakuTopLevelDestination.values().size
    ),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    sliderColor: Color = OtakuTheme.primaryForeground,
    // 侧边导航与底部导航保持统一的品牌色设计。
    // 所有导航入口默认使用主题主色，通过纵向滑块表达当前选中状态。
    selectedContentColor: Color = OtakuTheme.primaryForeground,
    unselectedContentColor: Color = OtakuTheme.primaryForeground,
    manageSliderLifecycle: Boolean = true
) {
    val destinations = remember { OtakuTopLevelDestination.values().toList() }
    require(sliderState.itemCount == destinations.size) {
        "Slider state item count does not match navigation destinations."
    }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val selectedIndex = navigationState.selectedDestination.ordinal
    val enabled = navigationState.navigationEnabled

    // 手势始终使用最新的导航回调及物理配置。
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestOnDestinationSelected by rememberUpdatedState(onDestinationSelected)
    val latestPhysicsConfig by rememberUpdatedState(physicsConfig)

    // ========================================================
    // 导航状态同步
    // ========================================================

    // 实际页面发生变化时，由滑块状态控制器负责同步。
    // 如果当前动画已经指向同一入口，不会重复启动吸附动画。
    // 导航隐藏或禁用时，不再保留未完成的临时拖动状态。
    // 独立使用时由组件管理；框架共享状态时只由框架执行同步。
    if (manageSliderLifecycle) {
        LaunchedEffect(sliderState, selectedIndex, enabled, navigationState.showPrimaryNavigation) {
            sliderState.synchronizeSelection(
                scope = scope,
                index = selectedIndex,
                physicsConfig = latestPhysicsConfig,
                animate = enabled && navigationState.showPrimaryNavigation
            )
        }
    }

    // 当侧边导航离开 Composition 时，清除未完成的临时滑块交互。
    // 独立使用导航组件时，由组件自身清理临时滑块状态。
    // 由自适应导航框架共享状态时，则交给外部框架统一管理。
    DisposableEffect(sliderState, manageSliderLifecycle) {
        onDispose {
            if (manageSliderLifecycle) {
                sliderState.resetToSelection()
            }
        }
    }

    if (!navigationState.showPrimaryNavigation) return

    // ========================================================
    // 自适应尺寸
    // ========================================================

    val labelStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
    val iconSize = (visualConfig.baseBarHeight * visualConfig.iconFraction)
        .coerceAtLeast(20.dp)
    val iconLabelGap = 2.dp
    val labelHeight = if (railConfig.showLabels) {
        with(density) { labelStyle.lineHeight.toDp() }
    } else {
        0.dp
    }
    val labelWidthEstimate = if (railConfig.showLabels) {
        with(density) { (labelStyle.fontSize * 4).toDp() }
    } else {
        0.dp
    }

    // 侧边导航宽度允许随字体增长，但不会无限挤占页面内容。
    val railWidth = maxOf(
        railConfig.baseWidth,
        visualConfig.minTouchTarget,
        iconSize + 16.dp,
        labelWidthEstimate + 16.dp
    ).coerceAtMost(railConfig.maxWidth)

    // 所有导航入口使用相同的内容高度，保证三个入口严格对齐。
    val requiredItemHeight = maxOf(
        visualConfig.minTouchTarget,
        iconSize + labelHeight + if (railConfig.showLabels) {
            iconLabelGap + 12.dp
        } else {
            12.dp
        }
    )

    // ========================================================
    // 侧边导航外层容器
    // ========================================================

    BoxWithConstraints(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(containerColor)
            .clipToBounds(),
        // 侧边导航轨道从左侧区域顶部开始排列。
        // 在横屏及平板等具有足够高度的环境中，
        // 不再将整个滑块轨道垂直居中。
        // 轨道内部仍然保留原有停靠点比例，不影响滑块拖动及弹簧吸附逻辑。
        contentAlignment = Alignment.TopCenter
    ) {
        // 保存外层实际约束。
        // 避免进入内层 BoxScope 后通过隐式接收器访问 maxHeight/maxWidth。
        val availableRailHeight = maxHeight

        // 基础轨道长度参考原有滑块比例。
        // 字体变大时，允许轨道整体增长，保证各个入口拥有一致的空间。
        val requiredTrackHeight = requiredItemHeight / visualConfig.sliderFraction
        val trackHeight = maxOf(railConfig.preferredTrackHeight, requiredTrackHeight)
            .coerceAtMost(availableRailHeight)

        // ====================================================
        // 纵向滑块轨道
        // ====================================================

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clipToBounds()
                .selectableGroup()
        ) {
            val actualTrackHeight = maxHeight
            val actualTrackWidth = maxWidth
            val trackHeightPx = with(density) { actualTrackHeight.toPx() }
            val geometry = remember(trackHeightPx, destinations.size, visualConfig) {
                calculateNavigationSliderGeometry(
                    trackLengthPx = trackHeightPx,
                    itemCount = destinations.size,
                    visualConfig = visualConfig
                )
            }
            val sliderHeight = with(density) { geometry.sliderLengthPx.toDp() }

            // 将原有横向滑块的交叉轴比例应用于纵向滑块宽度。
            val sliderWidth = actualTrackWidth * visualConfig.sliderCrossAxisFraction
            val sliderLeft = (actualTrackWidth - sliderWidth) / 2
            val sliderLeftPx = with(density) { sliderLeft.toPx() }
            val sliderWidthPx = with(density) { sliderWidth.toPx() }

            // ================================================
            // 统一导航项目尺寸
            // ================================================

            val desiredItemHeightPx = maxOf(
                geometry.sliderLengthPx,
                with(density) { requiredItemHeight.toPx() }
            )
            val edgeItemLimitPx = minOf(
                geometry.itemCenterPx(0) * 2f,
                (trackHeightPx - geometry.itemCenterPx(destinations.lastIndex)) * 2f
            )
            val intervalLimitPx = if (destinations.size > 1) {
                geometry.stopIntervalPx
            } else {
                trackHeightPx
            }

            // 保证所有导航项目使用相同高度，并防止相邻触控区域重叠。
            val itemHeightPx = minOf(desiredItemHeightPx, edgeItemLimitPx, intervalLimitPx)
                .coerceAtLeast(0f)
            val itemHeight = with(density) { itemHeightPx.toDp() }

            // 空间极度不足时隐藏文字，优先保证图标及导航操作可访问。
            // 此处为组件自身的安全保护，正常情况下由自适应导航策略提前回退到底部导航。
            val resolvedShowLabels = railConfig.showLabels && itemHeight >= requiredItemHeight

            // ================================================
            // 统一纵向手势处理
            // ================================================

            val gestureModifier = Modifier.navigationSliderGesture(
                scope = scope,
                sliderState = sliderState,
                geometry = geometry,
                orientation = Orientation.Vertical,
                crossAxisStartPx = sliderLeftPx,
                crossAxisLengthPx = sliderWidthPx,
                selectedIndex = selectedIndex,
                enabled = enabled,
                physicsConfig = { latestPhysicsConfig },
                onTargetSelected = { targetIndex ->
                    if (targetIndex != latestSelectedIndex) {
                        latestOnDestinationSelected(destinations[targetIndex])
                    }
                }
            )

            Box(modifier = Modifier.fillMaxSize().then(gestureModifier)) {
                // ============================================
                // 半透明滑块
                // ============================================

                Box(
                    modifier = Modifier
                        .absoluteOffset {
                            IntOffset(
                                x = sliderLeftPx.roundToInt(),
                                y = sliderState.offsetPx(geometry).roundToInt()
                            )
                        }
                        .size(width = sliderWidth, height = sliderHeight)
                        .background(
                            color = sliderColor.copy(alpha = visualConfig.sliderAlpha),
                            shape = RoundedCornerShape(visualConfig.sliderCornerRadius)
                        )
                )

                // ============================================
                // 导航入口
                // ============================================

                destinations.forEachIndexed { index, destination ->
                    val itemTopPx = (geometry.itemCenterPx(index) - itemHeightPx / 2f)
                        .coerceAtLeast(0f)
                    val itemTop = with(density) { itemTopPx.toDp() }
                    OtakuNavigationItem(
                        destination = destination,
                        selected = selectedIndex == index,
                        proximity = sliderState.proximityTo(index),
                        enabled = enabled,
                        selectedColor = selectedContentColor,
                        unselectedColor = unselectedContentColor,
                        iconSize = iconSize,
                        iconLabelGap = iconLabelGap,
                        showLabel = resolvedShowLabels,
                        labelStyle = labelStyle,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .absoluteOffset(x = 0.dp, y = itemTop)
                            .size(width = actualTrackWidth, height = itemHeight),
                        onClick = {
                            sliderState.animateToIndex(
                                scope = scope,
                                index = index,
                                physicsConfig = latestPhysicsConfig
                            )
                            if (index != latestSelectedIndex) {
                                latestOnDestinationSelected(destination)
                            }
                        }
                    )
                }
            }
        }
    }
}
