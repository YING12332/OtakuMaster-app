package com.example.otakumaster.ui.navigation

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.glass.GlassQuality
import com.example.otakumaster.ui.glass.LocalGlassQuality
import com.example.otakumaster.ui.glass.OtakuGlassHost
import com.example.otakumaster.ui.glass.OtakuGlassSurface
import com.example.otakumaster.ui.navigation.components.LocalBottomNavigationInset
import com.example.otakumaster.ui.navigation.components.bottomBarHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.example.otakumaster.ui.navigation.adaptive.OtakuNavigationLayout
import com.example.otakumaster.ui.navigation.adaptive.OtakuNavigationLayoutConfig
import com.example.otakumaster.ui.navigation.adaptive.OtakuNavigationLayoutMode
import com.example.otakumaster.ui.navigation.adaptive.calculateNavigationLayout
import com.example.otakumaster.ui.navigation.components.OtakuBottomNavigation
import com.example.otakumaster.ui.navigation.components.OtakuNavigationRail
import com.example.otakumaster.ui.navigation.components.OtakuNavigationRailConfig
import com.example.otakumaster.ui.navigation.model.OtakuNavigationState
import com.example.otakumaster.ui.navigation.model.OtakuTopLevelDestination
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderPhysicsConfig
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderState
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderVisualConfig
import com.example.otakumaster.ui.navigation.slider.rememberOtakuNavigationSliderState
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 自适应导航框架布局信息。
 * 用于向实际页面提供当前导航形式及框架可用空间。
 * navigationLayout：当前采用的导航展示形式。
 * availableWidth：导航框架处理系统安全区域后的整体可用宽度。
 * availableHeight：导航框架处理系统安全区域后的整体可用高度。
 * fontScale：当前系统字体缩放比例。
 *
 * 注意：availableWidth 和 availableHeight 表示整个导航框架的可用空间，
 * 而不是扣除导航栏之后的页面实际空间。
 * 页面实际可用尺寸应由页面自身的布局约束获取。
 */
@Immutable
data class OtakuNavigationScaffoldInfo(
    val navigationLayout: OtakuNavigationLayout,
    val availableWidth: Dp,
    val availableHeight: Dp,
    val fontScale: Float
) {
    /** 当前是否使用底部导航。 */
    val isBottomNavigation: Boolean
        get() = navigationLayout == OtakuNavigationLayout.Bottom

    /** 当前是否使用侧边导航。 */
    val isRailNavigation: Boolean
        get() = navigationLayout == OtakuNavigationLayout.Rail

    /** 当前是否隐藏一级导航。 */
    val isNavigationHidden: Boolean
        get() = navigationLayout == OtakuNavigationLayout.Hidden

    /** 当前是否显示一级导航。 */
    val hasPrimaryNavigation: Boolean
        get() = !isNavigationHidden
}

/**
 * OtakuMaster 自适应导航框架。
 * 统一组织：
 * 1. 横向底部滑块导航；
 * 2. 纵向侧边滑块导航；
 * 3. 一级导航显示及隐藏；
 * 4. 页面内容区域；
 * 5. 可选顶部工具栏；
 * 6. 系统安全区域；
 * 7. 共享滑块交互状态。
 *
 * ============================================================
 * 布局设计原则
 * ============================================================
 * 无论采用底部导航、侧边导航还是隐藏导航，
 * 页面内容始终保留在相同的 Composition 调用位置。
 * 不针对不同导航形式分别创建页面内容，减少窗口尺寸变化导致的页面状态重建。
 * 浮动底栏的内容边距由 LocalBottomNavigationInset 提供。
 *
 * ============================================================
 * 状态管理原则
 * ============================================================
 * 本框架不直接持有 NavController。
 * 实际导航状态由外部 navigationState 提供。
 * 用户点击或拖动滑块后，通过 onDestinationSelected 请求实际页面切换。
 * 横向及纵向导航使用同一个滑块状态控制器，
 * 但临时拖动状态不会作为实际导航返回栈的来源。
 * F2.2：共享滑块的外部选中状态同步及生命周期清理由框架统一负责。
 *
 * ============================================================
 * Insets 处理原则
 * ============================================================
 * 系统栏和挖孔参与导航布局，输入法只占用内容区。
 * 当外部布局已经处理系统安全区域时，
 * 可以通过 applyWindowInsets = false 关闭此行为。
 * 首页在测量稳定的窗口宽高后自行避让输入法。
 * 键盘相关布局由实际输入页面结合已消费的 Insets 处理。
 *
 * ============================================================
 * 任务独立性
 * ============================================================
 * 本框架通过 BoxWithConstraints 获取实际可用空间，
 * 不强制依赖 OTK-05 自适应布局基础设施。
 * 也不依赖具体业务页面、数据库、Repository 或 ViewModel。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OtakuNavigationScaffold(
    navigationState: OtakuNavigationState,
    onDestinationSelected: (OtakuTopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    navigationMode: OtakuNavigationLayoutMode = OtakuNavigationLayoutMode.Auto,
    navigationLayoutConfig: OtakuNavigationLayoutConfig = OtakuNavigationLayoutConfig(),
    visualConfig: OtakuNavigationSliderVisualConfig = OtakuNavigationSliderVisualConfig(),
    physicsConfig: OtakuNavigationSliderPhysicsConfig = OtakuNavigationSliderPhysicsConfig(),
    railConfig: OtakuNavigationRailConfig = OtakuNavigationRailConfig(),
    sliderState: OtakuNavigationSliderState = rememberOtakuNavigationSliderState(
        initialSelectedIndex = navigationState.selectedDestination.ordinal,
        itemCount = OtakuTopLevelDestination.values().size
    ),
    applyWindowInsets: Boolean = true,
    contentWindowInsets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        .union(WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom)),
    containerColor: Color = MaterialTheme.colorScheme.background,
    navigationContainerColor: Color = MaterialTheme.colorScheme.surface,
    sliderColor: Color = OtakuTheme.primaryForeground,
    // 统一继承 OtakuMaster 原有滑块导航的品牌色设计。
    // 选中和未选中导航入口默认使用相同的主题主色，
    // 由半透明滑块表达当前实际选中入口。
    // 横向及纵向导航保持一致的视觉表现。
    selectedContentColor: Color = if (LocalGlassQuality.current == GlassQuality.Off)
        OtakuTheme.primaryForeground else MaterialTheme.colorScheme.onPrimaryContainer,
    unselectedContentColor: Color = if (LocalGlassQuality.current == GlassQuality.Off)
        OtakuTheme.primaryForeground else MaterialTheme.colorScheme.onSurfaceVariant,
    topBar: (@Composable () -> Unit)? = null,
    deferTopInset: Boolean = false,
    content: @Composable BoxScope.(OtakuNavigationScaffoldInfo) -> Unit
) {
    require(sliderState.itemCount == OtakuTopLevelDestination.values().size) {
        "Slider state item count does not match navigation destinations."
    }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()


    // 导航框架统一持有共享滑块状态。
    // 当整个框架销毁时，清除未完成的动画及手势会话。
    DisposableEffect(sliderState) {
        onDispose {
            sliderState.resetToSelection()
        }
    }

    // 记录上一次已同步的导航形式，区分普通页面变化与布局方向变化。
    var previousLayout by remember(sliderState) {
        mutableStateOf<OtakuNavigationLayout?>(null)
    }

    // ========================================================
    // 系统安全区域处理
    // ========================================================

    // 背景覆盖整个框架区域，实际导航及页面内容位于安全区域内部。
    // 如果调用方已经处理系统 Insets，则不在此处重复添加安全区域边距。
    // 全屏页面自行在底图之后给正文留出顶部安全区。底部和左右始终在此处避让。
    val drawBehindStatus = applyWindowInsets && deferTopInset && topBar == null
    val top = contentWindowInsets.only(WindowInsetsSides.Top)
    val insetsModifier = if (applyWindowInsets) {
        // 先让出系统栏，再裁剪壁纸、模糊以及转场图层，手势区只保留框架底色。
        Modifier.windowInsetsPadding(if (drawBehindStatus)
            contentWindowInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            else contentWindowInsets).clipToBounds()
    } else {
        Modifier
    }

    // ========================================================
    // 测量导航框架实际可用空间
    // ========================================================

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(containerColor)
            .then(insetsModifier)
    ) {
        // 导航框架需要明确的有限宽度及高度，才能合理分配页面与导航栏的空间。
        // 不应将整个框架放入无限高度的纵向滚动容器，或无限宽度的横向滚动容器。
        require(constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
            "OtakuNavigationScaffold requires bounded width and height."
        }

        // 提前保存外层布局约束。
        // 后续进入 RowScope、ColumnScope 或 BoxScope 后，
        // 不再通过隐式接收器访问外层 maxWidth/maxHeight，避免 Compose 布局作用域冲突。
        val availableWidth = maxWidth
        val availableHeight = if (drawBehindStatus)
            (maxHeight - top.asPaddingValues().calculateTopPadding()).coerceAtLeast(0.dp) else maxHeight
        val fontScale = density.fontScale

        // ====================================================
        // 计算当前导航布局形式
        // ====================================================

        // 根据处理系统安全区域后的实际空间，而不是整个设备的物理屏幕尺寸决定导航形式。
        // 手机竖屏通常采用底部导航；宽屏或部分横屏环境采用侧边导航；
        // 二级页面可以隐藏一级导航。
        // 底栏常驻窗口底部，键盘在应用窗口上方自然遮住它，收起时无需重建玻璃图层。
        val primaryLayout = calculateNavigationLayout(
            availableWidth = availableWidth,
            availableHeight = availableHeight,
            showPrimaryNavigation = true,
            mode = navigationMode,
            fontScale = fontScale,
            config = navigationLayoutConfig
        )
        val navigationLayout = if (navigationState.showPrimaryNavigation) primaryLayout else OtakuNavigationLayout.Hidden
        val scaffoldInfo = OtakuNavigationScaffoldInfo(
            navigationLayout = navigationLayout,
            availableWidth = availableWidth,
            availableHeight = availableHeight,
            fontScale = fontScale
        )

        // ====================================================
        // 共享滑块状态同步
        // ====================================================

        // 导航形式变化、实际页面变化或导航被禁用时，
        // 统一确认滑块状态与实际导航状态一致。
        // 子组件不再执行重复的外部选中状态同步。
        LaunchedEffect(
            sliderState,
            navigationLayout,
            navigationState.selectedDestination,
            navigationState.navigationEnabled
        ) {
            val selectedIndex = navigationState.selectedDestination.ordinal
            val canInteract = navigationState.navigationEnabled &&
                    navigationLayout != OtakuNavigationLayout.Hidden
            val layoutChanged = previousLayout != navigationLayout
            previousLayout = navigationLayout

            // 导航方向或页面发生变化时，不继续保留旧方向上的临时拖动。
            // 导航隐藏、禁用或方向切换时，直接恢复实际选中位置。
            // 普通页面切换时保留正在指向相同目标的弹簧动画。
            sliderState.synchronizeSelection(
                scope = scope,
                index = selectedIndex,
                physicsConfig = physicsConfig,
                animate = canInteract && !layoutChanged && !sliderState.isDragging
            )
        }

        // ====================================================
        // 让 NavHost 始终留在同一个组合位置。仅在底栏浮动时采样页面。
        val quality = LocalGlassQuality.current
        val floating = scaffoldInfo.isBottomNavigation && quality != GlassQuality.Off
        val height = bottomBarHeight(visualConfig)
        val gap = 8.dp
        // 仅一级列表读取此边距。子页转场中底栏先消失，一级页仍会测量并保存滚动锚点。
        // 保留原来被底栏占用的高度，避免滚到末尾时被迫回退一段，返回后被底栏遮挡。
        val listInset = when {
            primaryLayout != OtakuNavigationLayout.Bottom -> 0.dp
            quality != GlassQuality.Off -> height + gap * 2
            navigationLayout == OtakuNavigationLayout.Hidden -> height
            else -> 0.dp
        }
        val reserved = if (scaffoldInfo.isBottomNavigation && !floating) height else 0.dp
        val homeHandlesIme = scaffoldInfo.hasPrimaryNavigation &&
            navigationState.selectedDestination == OtakuTopLevelDestination.Home
        val bodyPadding = PaddingValues(bottom = reserved)
        val pageInsets = when {
            !applyWindowInsets -> Modifier
            homeHandlesIme -> Modifier.consumeWindowInsets(bodyPadding)
            else -> Modifier.consumeWindowInsets(bodyPadding).imePadding()
        }
        val ime = WindowInsets.ime
        OtakuGlassHost(
            modifier = Modifier.fillMaxSize(),
            quality = if (floating) quality else GlassQuality.Off,
            background = {
                Row(Modifier.fillMaxSize().background(containerColor).padding(bodyPadding)) {
                    // ============================================
                    // 纵向侧边导航
                    // ============================================

                    if (scaffoldInfo.isRailNavigation) {
                        OtakuNavigationRail(
                            navigationState = navigationState,
                            onDestinationSelected = onDestinationSelected,
                            modifier = Modifier.fillMaxHeight()
                                .then(if (drawBehindStatus) Modifier.windowInsetsPadding(top) else Modifier),
                            railConfig = railConfig,
                            visualConfig = visualConfig,
                            physicsConfig = physicsConfig,
                            sliderState = sliderState,
                            containerColor = navigationContainerColor,
                            sliderColor = sliderColor,
                            selectedContentColor = selectedContentColor,
                            unselectedContentColor = unselectedContentColor,
                            manageSliderLifecycle = false
                        )
                    }

                    // ============================================
                    // 页面主体区域
                    // ============================================

                    // 使用 weight 占用扣除侧边导航后的剩余可用宽度。
                    // 侧边导航宽度发生变化时，页面会根据新的可用空间重新布局，
                    // 而不需要重新创建页面内容。
                    // 页面转场和壁纸模糊允许向外绘制，裁切到实际分配的内容区域，保护相邻侧栏。
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()
                        .then(if (scaffoldInfo.isRailNavigation) Modifier.clipToBounds() else Modifier)) {
                        // ========================================
                        // 可选顶部工具栏
                        // ========================================

                        // 工具栏属于页面主体区域。
                        // 宽屏模式下，不会覆盖或挤压左侧导航栏。
                        // 不限制工具栏固定高度，支持大字体及多行辅助标题。
                        if (topBar != null) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                topBar()
                            }
                        }

                        // ========================================
                        // 实际业务页面内容
                        // ========================================

                        // 页面内容使用扣除工具栏后的剩余有限宽度和高度。
                        // 本框架不为页面自动添加滚动容器。
                        // 实际页面可根据需求使用：
                        // LazyColumn
                        // LazyVerticalGrid
                        // Column + verticalScroll
                        // 自适应单栏或双栏布局
                        // 避免外部导航框架与内部惰性列表形成同方向无限约束。
                        Box(modifier = Modifier.fillMaxWidth().weight(1f).then(pageInsets)) {
                            // 键盘覆盖的底栏不再计入列表末尾。输入法动画不改变导航方向或页面宽度。
                            val inset by remember(listInset, ime, contentWindowInsets, density, applyWindowInsets) {
                                derivedStateOf {
                                    val covered = if (applyWindowInsets) {
                                        (ime.getBottom(density) - contentWindowInsets.getBottom(density)).coerceAtLeast(0)
                                    } else 0
                                    (listInset - with(density) { covered.toDp() }).coerceAtLeast(0.dp)
                                }
                            }
                            CompositionLocalProvider(LocalBottomNavigationInset provides inset) {
                                content(scaffoldInfo)
                            }
                        }
                    }
                }
            }
        ) {
            if (scaffoldInfo.isBottomNavigation) {
                val bar: @Composable () -> Unit = {
                    OtakuBottomNavigation(
                        navigationState = navigationState,
                        onDestinationSelected = onDestinationSelected,
                        modifier = Modifier.fillMaxWidth(),
                        visualConfig = visualConfig,
                        physicsConfig = physicsConfig,
                        sliderState = sliderState,
                        containerColor = if (floating) navigationContainerColor.copy(alpha = .32f) else navigationContainerColor,
                        sliderColor = sliderColor,
                        selectedContentColor = selectedContentColor,
                        unselectedContentColor = unselectedContentColor,
                        manageSliderLifecycle = false
                    )
                }
                val bottom = Modifier.align(Alignment.BottomCenter)
                if (floating) {
                    OtakuGlassSurface(
                        modifier = bottom.padding(horizontal = 14.dp, vertical = gap)
                            .widthIn(max = 560.dp).fillMaxWidth(),
                        shape = CircleShape,
                        exportSurface = true
                    ) { bar() }
                } else {
                    Box(bottom) { bar() }
                }
            }
        }
    }
}
