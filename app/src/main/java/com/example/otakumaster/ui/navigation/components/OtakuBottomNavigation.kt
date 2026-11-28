package com.example.otakumaster.ui.navigation.components

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
 * OtakuMaster 底部滑块导航栏。
 *
 * 继承原有 SlidingBottomBar 的特色交互：
 * 1. 点击导航项目切换页面；
 * 2. 直接拖动滑块；
 * 3. 滑块实时跟随手指；
 * 4. 松手后吸附至目标入口；
 * 5. 保留原有弹簧回弹动画；
 * 6. 支持动画中断及快速连续操作。
 *
 * 保留原有视觉比例：
 * 设计稿基准：430 × 70
 * 导航栏基础高度：55dp
 * 滑块宽度比例：110 / 430
 * 滑块高度比例：60 / 70
 * 滑块圆角：15dp
 * 滑块透明度：10%
 *
 * 本组件不直接持有 NavController。
 * navigationState：外部实际导航状态。
 * onDestinationSelected：用户请求切换导航入口时调用。
 * sliderState：可由外部提供的滑块状态控制器，
 * 便于在横向及纵向导航之间共享状态。
 * manageSliderLifecycle：独立使用时为 true；框架统一管理时为 false。
 *
 * 本组件不自行处理系统导航栏 Insets，
 * 安全区域由 OtakuNavigationScaffold 统一处理。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OtakuBottomNavigation(
    navigationState: OtakuNavigationState,
    onDestinationSelected: (OtakuTopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    visualConfig: OtakuNavigationSliderVisualConfig = OtakuNavigationSliderVisualConfig(),
    physicsConfig: OtakuNavigationSliderPhysicsConfig = OtakuNavigationSliderPhysicsConfig(),
    sliderState: OtakuNavigationSliderState = rememberOtakuNavigationSliderState(
        initialSelectedIndex = navigationState.selectedDestination.ordinal,
        itemCount = OtakuTopLevelDestination.values().size
    ),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    sliderColor: Color = OtakuTheme.primaryForeground,
    // 底部导航继续使用原有统一品牌色设计。
    // 滑块负责表达选中状态，不强制改变导航图标及文字的颜色。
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

    // 使用最新回调及配置，避免手势协程持有过期的导航操作。
    val latestOnDestinationSelected by rememberUpdatedState(onDestinationSelected)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestPhysicsConfig by rememberUpdatedState(physicsConfig)

    // ========================================================
    // 外部导航状态同步
    // ========================================================

    // 实际页面发生变化时，由滑块状态控制器负责同步。
    // 如果当前动画已经指向同一入口，不会重复启动吸附动画。
    // 导航隐藏或禁用时，不再保留未完成的临时拖动状态。
    // 独立使用时由组件管理；框架共享状态时只由框架执行同步，
    // 避免两个 LaunchedEffect 同时控制同一个滑块。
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

    // 导航栏离开 Composition 时，不保留未完成的临时拖动状态。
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
    // 自适应导航栏高度
    // ========================================================

    // 图标尺寸继续参考原有设计比例。
    // 不随着窗口宽度无限放大，避免平板或横屏下图标尺寸异常。
    val iconSize = (visualConfig.baseBarHeight * visualConfig.iconFraction)
        .coerceAtLeast(20.dp)
    val labelStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp
    )

    // 根据实际字体缩放估算单行文字高度。
    // 使用 Density 的 sp 转 dp 转换，不直接假设字体缩放为线性计算。
    val labelHeight = with(density) { labelStyle.lineHeight.toDp() }
    val iconLabelGap = 2.dp

    // 保留原有上下留白比例，同时允许大字体环境下导航栏增长。
    val contentVerticalPadding = visualConfig.baseBarHeight * visualConfig.sliderTopFraction
    val requiredContentHeight = iconSize + iconLabelGap + labelHeight + contentVerticalPadding * 2
    val barHeight = maxOf(visualConfig.baseBarHeight, visualConfig.minTouchTarget, requiredContentHeight)

    // ========================================================
    // 导航栏主体
    // ========================================================

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(containerColor)
            .clipToBounds()
            .selectableGroup()
    ) {
        // 必须使用实际导航栏可用宽度，而不是直接使用整个设备屏幕宽度。
        val trackWidthPx = with(density) { maxWidth.toPx() }

        // 保存当前导航栏实际测量约束的高度。
        // 后续进入内层 BoxScope 时，不再直接访问外层
        // BoxWithConstraintsScope 的 maxHeight，避免 Compose 布局作用域访问冲突。
        val actualBarHeight = maxHeight

        val geometry = remember(trackWidthPx, destinations.size, visualConfig) {
            calculateNavigationSliderGeometry(
                trackLengthPx = trackWidthPx,
                itemCount = destinations.size,
                visualConfig = visualConfig
            )
        }
        val sliderWidth = with(density) { geometry.sliderLengthPx.toDp() }
        val sliderHeight = actualBarHeight * visualConfig.sliderCrossAxisFraction
        val sliderTop = actualBarHeight * visualConfig.sliderTopFraction
        val sliderTopPx = with(density) { sliderTop.toPx() }
        val sliderHeightPx = with(density) { sliderHeight.toPx() }

        // ====================================================
        // 点击区域尺寸
        // ====================================================

        // 图标中心继续由原有滑块停靠位置确定。
        // 所有导航入口采用一致的触控区域，触控范围可以大于原有 44dp。
        // 极端狭窄窗口下，必须防止相邻触控区域相互重叠。
        val desiredItemWidthPx = maxOf(
            geometry.sliderLengthPx,
            with(density) { visualConfig.minTouchTarget.toPx() }
        )
        val edgeItemLimitPx = minOf(
            geometry.itemCenterPx(0) * 2f,
            (trackWidthPx - geometry.itemCenterPx(destinations.lastIndex)) * 2f
        )
        val intervalLimitPx = if (destinations.size > 1) {
            geometry.stopIntervalPx
        } else {
            trackWidthPx
        }
        val itemWidthPx = minOf(desiredItemWidthPx, edgeItemLimitPx, intervalLimitPx)
            .coerceAtLeast(0f)
        val itemWidth = with(density) { itemWidthPx.toDp() }

        // ====================================================
        // 滑块手势处理
        // ====================================================

        // 横向与纵向导航使用同一套手势处理机制。
        // 保留直接拖动、实时跟随、松手吸附、弹簧回弹及快速操作中断能力。
        // 手势生命周期由独立会话标识保护，避免旧手势影响新的导航操作。
        val gestureModifier = Modifier.navigationSliderGesture(
            scope = scope,
            sliderState = sliderState,
            geometry = geometry,
            orientation = Orientation.Horizontal,
            crossAxisStartPx = sliderTopPx,
            crossAxisLengthPx = sliderHeightPx,
            selectedIndex = selectedIndex,
            enabled = enabled,
            physicsConfig = { latestPhysicsConfig },
            onTargetSelected = { targetIndex ->
                // 只有最终目标发生改变时才发送实际导航请求。
                // 不在滑块经过中间入口时重复触发页面切换。
                if (targetIndex != latestSelectedIndex) {
                    latestOnDestinationSelected(destinations[targetIndex])
                }
            }
        )

        Box(modifier = Modifier.fillMaxSize().then(gestureModifier)) {
            // ================================================
            // 滑块背景
            // ================================================

            // 滑块作为视觉层，不覆盖导航项目本身的点击语义。
            // 通过父布局统一处理滑块拖动，避免高层级透明组件拦截普通点击。
            Box(
                modifier = Modifier
                    .absoluteOffset {
                        IntOffset(
                            x = sliderState.offsetPx(geometry).roundToInt(),
                            y = sliderTopPx.roundToInt()
                        )
                    }
                    .size(width = sliderWidth, height = sliderHeight)
                    .background(
                        color = sliderColor.copy(alpha = visualConfig.sliderAlpha),
                        shape = RoundedCornerShape(visualConfig.sliderCornerRadius)
                    )
            )

            // ================================================
            // 导航入口
            // ================================================

            destinations.forEachIndexed { index, destination ->
                val itemLeftPx = (geometry.itemCenterPx(index) - itemWidthPx / 2f)
                    .coerceAtLeast(0f)
                val itemLeft = with(density) { itemLeftPx.toDp() }

                OtakuNavigationItem(
                    destination = destination,
                    selected = selectedIndex == index,
                    proximity = sliderState.proximityTo(index),
                    enabled = enabled,
                    selectedColor = selectedContentColor,
                    unselectedColor = unselectedContentColor,
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelStyle = labelStyle,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .absoluteOffset(x = itemLeft, y = 0.dp)
                        .size(width = itemWidth, height = actualBarHeight),
                    onClick = {
                        // 先启动滑块动画，使点击获得即时视觉反馈。
                        sliderState.animateToIndex(
                            scope = scope,
                            index = index,
                            physicsConfig = latestPhysicsConfig
                        )
                        // 点击当前入口时，只恢复滑块位置，不重复创建导航返回栈。
                        if (index != latestSelectedIndex) {
                            latestOnDestinationSelected(destination)
                        }
                    }
                )
            }
        }
    }
}
