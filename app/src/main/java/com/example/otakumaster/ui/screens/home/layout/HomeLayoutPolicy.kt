package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * OtakuMaster 首页布局计算结果。
 *
 * 该对象描述当前首页应该使用的布局策略，
 * 不包含具体的 UI 组件或业务状态。
 *
 * 后续 HomeScreenLayout 将根据该结果组织
 * 页面标题、搜索、分类、工具及内容区域。
 */
@Immutable
data class HomeLayoutInfo internal constructor(

    /**
     * 首页当前使用的布局模式。
     */
    val mode: HomeLayoutMode,

    /**
     * 首页头部区域的放置方式。
     */
    val headerPlacement: HomeHeaderPlacement,

    /**
     * 首页功能区域推荐的排列方式。
     */
    val controlArrangement: HomeControlArrangement,

    /**
     * 首页实际可用宽度。
     *
     * 该宽度应当已经扣除一级导航占用的空间。
     */
    val availableWidth: Dp,

    /**
     * 首页实际可用高度。
     */
    val availableHeight: Dp,

    /**
     * 当前字体缩放比例。
     */
    val fontScale: Float,

    /**
     * 首页内部内容推荐使用的最大宽度。
     *
     * 包含首页内部水平边距，
     * 但不包含一级导航所占用的空间。
     */
    val contentWidth: Dp,

    /**
     * 首页内部的单侧水平边距。
     */
    val horizontalPadding: Dp,

    /**
     * 扣除左右水平边距后的有效内容宽度。
     *
     * 后续计算网格列数时，
     * 应根据实际布局约束使用该宽度，
     * 避免重复扣除水平边距。
     */
    val innerContentWidth: Dp,

    /**
     * 首页功能区域之间推荐使用的间距。
     */
    val sectionSpacing: Dp,

    /**
     * 首页网格推荐使用的项目间距。
     */
    val gridSpacing: Dp,

    /**
     * 根据字体缩放调整后的紧凑高度判断阈值。
     *
     * 主要用于调试及 Preview 展示。
     */
    val effectiveCompactHeightBreakpoint: Dp,

    /**
     * 根据字体缩放调整后的横向组合最小宽度。
     */
    val effectiveInlineControlsMinWidth: Dp,

    /**
     * 当前布局下预计的头部高度。
     *
     * 该值仅用于布局策略判断，
     * 不应直接作为头部的固定高度。
     */
    val estimatedHeaderHeight: Dp,

    /**
     * 假设采用固定头部时，
     * 预计可以留给页面内容的高度。
     *
     * 滚动头部模式不使用该值限制实际内容高度。
     */
    val estimatedRemainingContentHeight: Dp,

    /**
     * 固定头部预计占用的高度比例。
     *
     * 允许大于 1，
     * 表示预计头部高度已经超过实际窗口高度。
     */
    val estimatedHeaderFraction: Float,

    /**
     * 是否推荐显示首页标题。
     *
     * 紧凑高度模式默认不显示额外的页面标题，
     * 从而优先保证实际业务区域的可用空间。
     */
    val showPageTitle: Boolean,

    /**
     * 是否推荐显示非必要的辅助头部信息。
     *
     * 该属性不应用于隐藏业务数据或实际操作入口。
     */
    val showSupportingHeader: Boolean

) {

    /**
     * 当前是否为标准首页布局。
     */
    val isStandard: Boolean
        get() = mode == HomeLayoutMode.Standard

    /**
     * 当前是否为紧凑高度布局。
     */
    val isCompactHeight: Boolean
        get() = mode == HomeLayoutMode.CompactHeight

    /**
     * 当前是否为宽屏首页布局。
     */
    val isExpanded: Boolean
        get() = mode == HomeLayoutMode.Expanded

    /**
     * 当前是否使用固定头部。
     */
    val hasFixedHeader: Boolean
        get() = headerPlacement == HomeHeaderPlacement.Fixed

    /**
     * 当前是否使用滚动头部。
     */
    val hasScrollableHeader: Boolean
        get() = headerPlacement == HomeHeaderPlacement.Scrollable

    /**
     * 当前是否推荐横向组合排列功能区域。
     */
    val usesInlineControls: Boolean
        get() = controlArrangement == HomeControlArrangement.Inline

    /**
     * 当前是否使用较大的系统字体。
     *
     * 与此前通用自适应布局体系的
     * 大字体判断标准保持一致。
     */
    val isLargeFont: Boolean
        get() = fontScale >= 1.5f
}

/**
 * 计算 OtakuMaster 首页布局策略。
 *
 * 计算依据：
 *
 * 1. 首页实际可用宽度；
 * 2. 首页实际可用高度；
 * 3. 当前系统字体缩放比例；
 * 4. 首页布局配置；
 * 5. 可选的实际头部高度。
 *
 * 本函数为纯布局计算函数。
 *
 * 不依赖：
 *
 * - Android Context；
 * - LocalConfiguration；
 * - NavController；
 * - ViewModel；
 * - Repository；
 * - Compose Composition。
 *
 * 因此可以直接在 JVM 单元测试中调用。
 *
 * 注意：
 *
 * availableWidth 和 availableHeight
 * 应当来自首页实际获得的布局约束。
 *
 * 不应该直接使用设备物理屏幕尺寸，
 * 也不应该在这里再次扣除底部导航高度。
 *
 * measuredHeaderHeight 为可选参数。
 *
 * 如果后续已经获得当前布局头部的可靠测量结果，
 * 可以使用该结果代替预计头部高度。
 *
 * 如果尚未测量，则使用配置中的预算估算值。
 *
 * 实际头部高度必须与当前布局模式、
 * 当前宽度及字体缩放条件相匹配。
 *
 * OTK-08 C-R1：modeReferenceHeight 只用于选择视觉布局模式。
 * 输入法临时占用高度时，可传入键盘出现前的高度，
 * 实际内容高度、头部可用空间及滚动判断仍使用 availableHeight。
 */
fun calculateHomeLayout(

    availableWidth: Dp,

    availableHeight: Dp,

    fontScale: Float = 1f,

    config: HomeLayoutConfig = HomeLayoutConfig(),

    measuredHeaderHeight: Dp? = null,

    modeReferenceHeight: Dp = availableHeight

): HomeLayoutInfo {

    // ---------- 1. 检查输入参数 ----------

    require(
        availableWidth.value.isFinite() &&
                availableWidth.value >= 0f
    ) {
        "availableWidth 必须是有限非负数"
    }

    require(
        availableHeight.value.isFinite() &&
                availableHeight.value >= 0f
    ) {
        "availableHeight 必须是有限非负数"
    }

    require(
        fontScale.isFinite() &&
                fontScale > 0f
    ) {
        "fontScale 必须是有限正数"
    }

    require(
        measuredHeaderHeight == null ||
                (
                        measuredHeaderHeight.value.isFinite() &&
                                measuredHeaderHeight.value >= 0f
                        )
    ) {
        "measuredHeaderHeight 必须为空或有限非负数"
    }

    require(modeReferenceHeight.value.isFinite() && modeReferenceHeight.value >= 0f) {
        "modeReferenceHeight 必须是有限非负数"
    }

    // ---------- 2. 计算字体缩放影响 ----------

    val heightScale = calculateHomeFontScaleFactor(
        fontScale = fontScale,
        influence = config.heightFontScaleInfluence
    )

    val widthScale = calculateHomeFontScaleFactor(
        fontScale = fontScale,
        influence = config.widthFontScaleInfluence
    )

    // 小字体不会让布局安全阈值低于默认值。

    val effectiveCompactHeightBreakpoint =
        scaleHomeDp(
            value = config.compactHeightBreakpoint,
            factor = heightScale
        )

    val effectiveInlineControlsMinWidth =
        scaleHomeDp(
            value = config.inlineControlsMinWidth,
            factor = widthScale
        )

    // ---------- 3. 判断首页布局模式 ----------

    // 紧凑高度优先于宽屏判断。
    //
    // 即使窗口很宽，
    // 只要垂直空间不足，
    // 就应该优先使用紧凑高度布局。

    val mode = when {

        // 输入法只缩短可视内容区，不主动切换页面的视觉模式。
        modeReferenceHeight < effectiveCompactHeightBreakpoint -> {

            HomeLayoutMode.CompactHeight
        }

        availableWidth >= config.expandedWidthBreakpoint -> {

            HomeLayoutMode.Expanded
        }

        else -> {

            HomeLayoutMode.Standard
        }
    }

    // ---------- 4. 计算内容宽度 ----------

    // 超宽窗口下限制首页内部内容的最大宽度。
    //
    // 这里不会修改外层窗口的实际宽度，
    // 只是为后续内容居中及宽度限制提供计算结果。

    val contentWidth = minOf(
        availableWidth,
        config.maxContentWidth
    )

    // ---------- 5. 选择布局基础边距 ----------

    val baseHorizontalPadding = when (mode) {

        HomeLayoutMode.Standard -> {

            config.standardHorizontalPadding
        }

        HomeLayoutMode.CompactHeight -> {

            config.compactHorizontalPadding
        }

        HomeLayoutMode.Expanded -> {

            config.expandedHorizontalPadding
        }
    }

    // ---------- 6. 计算实际水平边距 ----------

    val horizontalPadding = calculateHomeHorizontalPadding(
        contentWidth = contentWidth,
        basePadding = baseHorizontalPadding,
        config = config
    )

    // 使用 Double 进行中间计算，
    // 防止极端浮点参数导致不必要的溢出。

    val innerContentWidth = finiteNonNegativeDp(
        contentWidth.value.toDouble() -
                horizontalPadding.value.toDouble() * 2.0
    )

    // ---------- 7. 判断功能区域排列方式 ----------

    // 使用扣除边距之后的内部宽度，
    // 而不是使用设备整体窗口宽度。
    //
    // 标准布局也可以在实际宽度足够时
    // 使用横向组合排列。
    //
    // 大字体环境会提高横向组合的最小宽度要求。

    val controlArrangement = if (
        innerContentWidth >= effectiveInlineControlsMinWidth
    ) {

        HomeControlArrangement.Inline

    } else {

        HomeControlArrangement.Stacked
    }

    // ---------- 8. 选择功能区域间距 ----------

    val sectionSpacing = when (mode) {

        HomeLayoutMode.Standard -> {

            config.standardSectionSpacing
        }

        HomeLayoutMode.CompactHeight -> {

            config.compactSectionSpacing
        }

        HomeLayoutMode.Expanded -> {

            config.expandedSectionSpacing
        }
    }

    // ---------- 9. 选择网格间距 ----------

    val gridSpacing = when (mode) {

        HomeLayoutMode.Standard -> {

            config.standardGridSpacing
        }

        HomeLayoutMode.CompactHeight -> {

            config.compactGridSpacing
        }

        HomeLayoutMode.Expanded -> {

            config.expandedGridSpacing
        }
    }

    // ---------- 10. 计算预计头部高度 ----------

    val baseHeaderHeight = when (mode) {

        HomeLayoutMode.Standard -> {

            config.standardHeaderEstimatedHeight
        }

        HomeLayoutMode.CompactHeight -> {

            config.compactHeaderEstimatedHeight
        }

        HomeLayoutMode.Expanded -> {

            config.expandedHeaderEstimatedHeight
        }
    }

    // 如果已经存在可靠的实际测量高度，
    // 则优先使用真实测量结果。
    //
    // 实际测量高度已经包含字体缩放影响，
    // 因此不再重复乘以字体缩放系数。

    val estimatedHeaderHeight =
        measuredHeaderHeight ?: scaleHomeDp(
            value = baseHeaderHeight,
            factor = heightScale
        )

    // ---------- 11. 计算预计剩余内容高度 ----------

    val estimatedRemainingContentHeight =
        finiteNonNegativeDp(
            availableHeight.value.toDouble() -
                    estimatedHeaderHeight.value.toDouble()
        )

    // ---------- 12. 计算头部占用比例 ----------

    val estimatedHeaderFraction = if (
        availableHeight.value > 0f
    ) {

        (
                estimatedHeaderHeight.value.toDouble() /
                        availableHeight.value.toDouble()
                )
            .coerceIn(
                minimumValue = 0.0,
                maximumValue = Float.MAX_VALUE.toDouble()
            )
            .toFloat()

    } else {

        // 零高度窗口不存在可供固定头部使用的空间。
        //
        // 使用有限最大值作为不可用状态的表示，
        // 避免产生 NaN 或 Infinity。

        Float.MAX_VALUE
    }

    // ---------- 13. 判断是否允许固定头部 ----------

    val hasEnoughRemainingContentHeight =
        estimatedRemainingContentHeight >=
                config.minContentHeight

    val headerFractionIsAcceptable =
        estimatedHeaderFraction <=
                config.maxFixedHeaderFraction

    val headerPlacement = if (

        availableHeight.value > 0f &&
        hasEnoughRemainingContentHeight &&
        headerFractionIsAcceptable

    ) {

        HomeHeaderPlacement.Fixed

    } else {

        HomeHeaderPlacement.Scrollable
    }

    // ---------- 14. 决定非必要头部信息 ----------

    // 紧凑高度布局优先保留实际操作能力。
    //
    // 页面标题及辅助说明属于可以调整的视觉信息，
    // 搜索、状态分类、添加、随机番剧和系列折叠
    // 等业务功能不得依据这里的布尔值被隐藏。

    val showPageTitle =
        mode != HomeLayoutMode.CompactHeight

    val showSupportingHeader =
        mode != HomeLayoutMode.CompactHeight

    // ---------- 15. 返回完整布局结果 ----------

    return HomeLayoutInfo(

        mode = mode,

        headerPlacement = headerPlacement,

        controlArrangement = controlArrangement,

        availableWidth = availableWidth,

        availableHeight = availableHeight,

        fontScale = fontScale,

        contentWidth = contentWidth,

        horizontalPadding = horizontalPadding,

        innerContentWidth = innerContentWidth,

        sectionSpacing = sectionSpacing,

        gridSpacing = gridSpacing,

        effectiveCompactHeightBreakpoint =
            effectiveCompactHeightBreakpoint,

        effectiveInlineControlsMinWidth =
            effectiveInlineControlsMinWidth,

        estimatedHeaderHeight =
            estimatedHeaderHeight,

        estimatedRemainingContentHeight =
            estimatedRemainingContentHeight,

        estimatedHeaderFraction =
            estimatedHeaderFraction,

        showPageTitle = showPageTitle,

        showSupportingHeader = showSupportingHeader
    )
}

/**
 * 计算字体缩放对布局尺寸的影响系数。
 *
 * 默认字体大小：
 *
 * fontScale = 1.0
 * result = 1.0
 *
 * 150% 字体：
 *
 * fontScale = 1.5
 * influence = 0.5
 * result = 1.25
 *
 * 200% 字体：
 *
 * fontScale = 2.0
 * influence = 0.5
 * result = 1.5
 *
 * 当字体缩放小于 1 时，
 * 不主动缩减布局的基础安全尺寸。
 */
private fun calculateHomeFontScaleFactor(

    fontScale: Float,

    influence: Float

): Double {

    val effectiveFontScale = max(
        fontScale.toDouble(),
        1.0
    )

    return 1.0 +
            (effectiveFontScale - 1.0) *
            influence.toDouble()
}

/**
 * 根据字体缩放系数调整布局尺寸。
 *
 * 使用 Double 进行中间计算，
 * 并将最终结果限制在有限 Float 范围内。
 */
private fun scaleHomeDp(

    value: Dp,

    factor: Double

): Dp {

    return finiteNonNegativeDp(
        value.value.toDouble() * factor
    )
}

/**
 * 计算首页实际水平边距。
 *
 * 主要目标：
 *
 * 1. 普通窗口使用对应布局的基础边距；
 * 2. 窄窗口适当缩减边距；
 * 3. 极端小尺寸下避免边距占满全部空间；
 * 4. 不产生负数或无限尺寸。
 *
 * 注意：
 *
 * minHorizontalPadding 是普通窄屏环境的推荐值，
 * 不代表极端零宽度环境下的强制最小边距。
 */
private fun calculateHomeHorizontalPadding(

    contentWidth: Dp,

    basePadding: Dp,

    config: HomeLayoutConfig

): Dp {

    if (contentWidth.value <= 0f) {

        return 0.dp
    }

    // 当宽度小于窄屏阈值时，
    // 根据宽度比例逐步缩减基础水平边距。

    val widthFraction = (
            contentWidth.value.toDouble() /
                    config.narrowWidthBreakpoint.value.toDouble()
            ).coerceIn(
            minimumValue = 0.0,
            maximumValue = 1.0
        )

    val minimumPadding =
        config.minHorizontalPadding.value.toDouble()

    val normalPadding =
        basePadding.value.toDouble()

    val preferredPadding =
        minimumPadding +
                (normalPadding - minimumPadding) *
                widthFraction

    // 极端窄屏保护。
    //
    // 单侧边距最多占用内部总宽度的 25%，
    // 从而为实际内容至少保留一半宽度。
    //
    // 在正常手机窗口下，
    // 通常不会触发这一限制。

    val maximumSafePadding =
        contentWidth.value.toDouble() * 0.25

    return finiteNonNegativeDp(

        minOf(
            preferredPadding,
            maximumSafePadding
        )
    )
}

/**
 * 将 Double 尺寸安全转换为有限非负 Dp。
 *
 * 此函数用于布局中间计算结果，
 * 避免极端输入造成：
 *
 * 1. 负数尺寸；
 * 2. Float 溢出；
 * 3. 无限尺寸进入 Compose 布局。
 */
private fun finiteNonNegativeDp(
    value: Double
): Dp {

    require(value.isFinite()) {
        "布局计算结果必须是有限数值"
    }

    return value.coerceIn(

        minimumValue = 0.0,

        maximumValue = Float.MAX_VALUE.toDouble()

    ).toFloat().dp
}
