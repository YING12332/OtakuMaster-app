package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 首页布局模式。
 *
 * 首页布局模式根据页面实际获得的可用空间进行选择，
 * 而不是直接根据手机、平板等设备类型进行判断。
 *
 * 同一台设备在以下情况下可能使用不同的首页布局：
 *
 * 1. 横竖屏切换；
 * 2. 分屏模式；
 * 3. 自由窗口模式；
 * 4. 系统字体缩放变化；
 * 5. 底部导航与侧边导航切换；
 * 6. 软件键盘显示与隐藏。
 */
enum class HomeLayoutMode {

    /**
     * 标准首页布局。
     *
     * 主要用于高度较为充足的普通窗口。
     *
     * 可以显示完整的页面标题、搜索区域、
     * 状态分类区域以及后续扩展工具区域。
     */
    Standard,

    /**
     * 紧凑高度布局。
     *
     * 主要用于手机横屏、较矮的分屏窗口，
     * 或其他垂直空间不足的使用环境。
     *
     * 该布局允许隐藏非必要的标题及辅助信息，
     * 但不能移除实际可用的业务功能。
     */
    CompactHeight,

    /**
     * 宽屏首页布局。
     *
     * 主要用于具有充足宽度和高度的窗口。
     *
     * 可以使用更加充分的横向空间，
     * 并为后续搜索、工具栏及内容展示提供扩展能力。
     *
     * 宽屏布局不代表必须启用列表详情双栏。
     */
    Expanded
}

/**
 * 首页头部区域的放置方式。
 *
 * 头部放置方式与首页布局模式独立，
 * 避免因为滚动策略不同而产生大量重复的布局模式。
 */
enum class HomeHeaderPlacement {

    /**
     * 固定头部。
     *
     * 头部保持可见，
     * 下方内容区域在有限高度内独立滚动。
     */
    Fixed,

    /**
     * 滚动头部。
     *
     * 头部作为内容滚动容器的一部分，
     * 避免在极矮窗口中占用全部可用高度。
     *
     * 后续正式实现时，应使用 LazyVerticalGrid
     * 的全宽项目承载滚动头部。
     *
     * 不应在普通 verticalScroll 容器中
     * 直接嵌套无限高度的 LazyVerticalGrid。
     */
    Scrollable
}

/**
 * 首页功能区域排列方式。
 *
 * 该枚举描述布局组织形式，
 * 不负责具体业务组件的绘制。
 */
enum class HomeControlArrangement {

    /**
     * 纵向排列。
     *
     * 搜索、分类及工具区域按照各自的层级
     * 从上到下进行组织。
     *
     * 适用于普通手机和横向空间不足的窗口。
     */
    Stacked,

    /**
     * 横向组合排列。
     *
     * 当实际宽度足够时，
     * 允许部分相互独立的功能区域共享同一行。
     *
     * 具体组合方式由首页布局组件决定。
     *
     * 如果组件实际测量后发现空间不足，
     * 仍然需要允许回退至纵向排列。
     */
    Inline
}

/**
 * OtakuMaster 首页布局配置。
 *
 * 该配置只负责首页业务区域的布局策略。
 *
 * 不负责：
 *
 * 1. 全局窗口尺寸分类；
 * 2. 底部导航及侧边导航布局；
 * 3. 系统状态栏及导航栏 Insets；
 * 4. 番剧数据库查询；
 * 5. 番剧展示卡片具体尺寸；
 * 6. 搜索及状态分类的业务逻辑。
 *
 * 所有尺寸参数均以首页实际可用空间为基础。
 */
@Immutable
data class HomeLayoutConfig(

    /**
     * 紧凑高度布局的基础判断阈值。
     *
     * 当首页实际高度小于该值时，
     * 优先使用 CompactHeight。
     *
     * 字体缩放较大时，
     * 实际判断阈值会适当增加。
     */
    val compactHeightBreakpoint: Dp = 480.dp,

    /**
     * 宽屏首页布局所需的最小宽度。
     *
     * 注意：
     * 该宽度是扣除侧边导航等区域之后，
     * 首页自身实际获得的宽度。
     */
    val expandedWidthBreakpoint: Dp = 840.dp,

    /**
     * 功能区域允许横向组合排列的基础最小宽度。
     *
     * 当字体缩放增加时，
     * 实际所需宽度也会适当增加。
     */
    val inlineControlsMinWidth: Dp = 640.dp,

    /**
     * 首页内容区域的最大推荐宽度。
     *
     * 在超宽窗口中避免所有内容无限拉伸。
     *
     * 该限制只约束首页内部内容，
     * 不限制应用窗口或一级导航的宽度。
     */
    val maxContentWidth: Dp = 1200.dp,

    /**
     * 标准布局下的预计头部高度。
     *
     * 用于初步判断固定头部是否会
     * 占用过多的垂直空间。
     *
     * 这是预算估算值，不是强制布局高度。
     */
    val standardHeaderEstimatedHeight: Dp = 184.dp,

    /**
     * 紧凑布局下的预计头部高度。
     *
     * 紧凑模式可以省略非必要标题及辅助信息，
     * 因此预计头部高度通常更小。
     *
     * 这是预算估算值，不是强制布局高度。
     */
    val compactHeaderEstimatedHeight: Dp = 112.dp,

    /**
     * 宽屏布局下的预计头部高度。
     *
     * 部分功能区域可以横向组合，
     * 因此不一定需要比标准布局更高的头部。
     */
    val expandedHeaderEstimatedHeight: Dp = 160.dp,

    /**
     * 内容区域建议保留的最小高度。
     *
     * 如果固定头部之后无法保留足够的内容空间，
     * 布局策略应优先选择滚动头部。
     *
     * 该值不是内容容器的强制最小高度。
     */
    val minContentHeight: Dp = 180.dp,

    /**
     * 固定头部最多允许占用可用高度的比例。
     *
     * 默认允许头部占用不超过 45% 的高度。
     *
     * 即使剩余高度满足最小内容高度，
     * 如果头部比例过高，
     * 仍然可以选择滚动头部。
     */
    val maxFixedHeaderFraction: Float = 0.45f,

    /**
     * 标准布局的基础水平边距。
     */
    val standardHorizontalPadding: Dp = 16.dp,

    /**
     * 紧凑高度布局的基础水平边距。
     */
    val compactHorizontalPadding: Dp = 12.dp,

    /**
     * 宽屏布局的基础水平边距。
     */
    val expandedHorizontalPadding: Dp = 24.dp,

    /**
     * 标准布局的功能区域间距。
     */
    val standardSectionSpacing: Dp = 12.dp,

    /**
     * 紧凑高度布局的功能区域间距。
     */
    val compactSectionSpacing: Dp = 6.dp,

    /**
     * 宽屏布局的功能区域间距。
     */
    val expandedSectionSpacing: Dp = 16.dp,

    /**
     * 标准布局的网格间距。
     *
     * 这里只定义首页推荐间距，
     * 实际列数仍由 OTK-05 自适应网格体系计算。
     */
    val standardGridSpacing: Dp = 12.dp,

    /**
     * 紧凑布局的网格间距。
     */
    val compactGridSpacing: Dp = 8.dp,

    /**
     * 宽屏布局的网格间距。
     */
    val expandedGridSpacing: Dp = 16.dp,

    /**
     * 字体缩放对高度判断的影响程度。
     *
     * 例如：
     *
     * fontScale = 2.0
     * heightFontScaleInfluence = 0.5
     *
     * 则高度需求放大为：
     *
     * 1 + (2.0 - 1) × 0.5 = 1.5
     *
     * 这样可以增加大字体环境下的布局安全性，
     * 同时避免直接按照字体缩放比例
     * 无限放大整个布局。
     */
    val heightFontScaleInfluence: Float = 0.5f,

    /**
     * 字体缩放对横向组合宽度的影响程度。
     */
    val widthFontScaleInfluence: Float = 0.6f,

    /**
     * 极窄窗口下允许使用的最小水平边距。
     */
    val minHorizontalPadding: Dp = 8.dp,

    /**
     * 开始缩减水平边距的宽度阈值。
     */
    val narrowWidthBreakpoint: Dp = 360.dp

) {

    init {

        // ---------- 尺寸断点检查 ----------

        requirePositiveDp(
            compactHeightBreakpoint,
            "compactHeightBreakpoint"
        )

        requirePositiveDp(
            expandedWidthBreakpoint,
            "expandedWidthBreakpoint"
        )

        requirePositiveDp(
            inlineControlsMinWidth,
            "inlineControlsMinWidth"
        )

        requirePositiveDp(
            maxContentWidth,
            "maxContentWidth"
        )

        requirePositiveDp(
            narrowWidthBreakpoint,
            "narrowWidthBreakpoint"
        )

        require(
            maxContentWidth >= expandedWidthBreakpoint
        ) {
            "maxContentWidth 不能小于 expandedWidthBreakpoint"
        }

        require(
            maxContentWidth >= inlineControlsMinWidth
        ) {
            "maxContentWidth 不能小于 inlineControlsMinWidth"
        }

        // ---------- 头部空间检查 ----------

        requirePositiveDp(
            standardHeaderEstimatedHeight,
            "standardHeaderEstimatedHeight"
        )

        requirePositiveDp(
            compactHeaderEstimatedHeight,
            "compactHeaderEstimatedHeight"
        )

        requirePositiveDp(
            expandedHeaderEstimatedHeight,
            "expandedHeaderEstimatedHeight"
        )

        requirePositiveDp(
            minContentHeight,
            "minContentHeight"
        )

        require(
            compactHeaderEstimatedHeight <=
                    standardHeaderEstimatedHeight
        ) {
            "紧凑布局的预计头部高度不能大于标准布局"
        }

        require(
            maxFixedHeaderFraction.isFinite() &&
                    maxFixedHeaderFraction > 0f &&
                    maxFixedHeaderFraction < 1f
        ) {
            "maxFixedHeaderFraction 必须位于 0 到 1 之间"
        }

        // ---------- 页面边距检查 ----------

        requireNonNegativeDp(
            standardHorizontalPadding,
            "standardHorizontalPadding"
        )

        requireNonNegativeDp(
            compactHorizontalPadding,
            "compactHorizontalPadding"
        )

        requireNonNegativeDp(
            expandedHorizontalPadding,
            "expandedHorizontalPadding"
        )

        requireNonNegativeDp(
            minHorizontalPadding,
            "minHorizontalPadding"
        )

        require(
            minHorizontalPadding <= standardHorizontalPadding &&
                    minHorizontalPadding <= compactHorizontalPadding &&
                    minHorizontalPadding <= expandedHorizontalPadding
        ) {
            "minHorizontalPadding 不能大于各布局的基础水平边距"
        }

        // ---------- 功能区域间距检查 ----------

        requireNonNegativeDp(
            standardSectionSpacing,
            "standardSectionSpacing"
        )

        requireNonNegativeDp(
            compactSectionSpacing,
            "compactSectionSpacing"
        )

        requireNonNegativeDp(
            expandedSectionSpacing,
            "expandedSectionSpacing"
        )

        // ---------- 网格间距检查 ----------

        requireNonNegativeDp(
            standardGridSpacing,
            "standardGridSpacing"
        )

        requireNonNegativeDp(
            compactGridSpacing,
            "compactGridSpacing"
        )

        requireNonNegativeDp(
            expandedGridSpacing,
            "expandedGridSpacing"
        )

        // ---------- 字体缩放影响检查 ----------

        require(
            heightFontScaleInfluence.isFinite() &&
                    heightFontScaleInfluence in 0f..1f
        ) {
            "heightFontScaleInfluence 必须位于 0 到 1 之间"
        }

        require(
            widthFontScaleInfluence.isFinite() &&
                    widthFontScaleInfluence in 0f..1f
        ) {
            "widthFontScaleInfluence 必须位于 0 到 1 之间"
        }
    }
}

/**
 * 检查尺寸是否为有限正数。
 *
 * 避免负数、零、Dp.Unspecified 或无限尺寸
 * 进入首页布局计算。
 */
private fun requirePositiveDp(
    value: Dp,
    name: String
) {

    require(
        value.value.isFinite() &&
                value.value > 0f
    ) {
        "$name 必须是有限正数"
    }
}

/**
 * 检查尺寸是否为有限非负数。
 *
 * 允许使用 0.dp 表示无边距或无间距。
 */
private fun requireNonNegativeDp(
    value: Dp,
    name: String
) {

    require(
        value.value.isFinite() &&
                value.value >= 0f
    ) {
        "$name 必须是有限非负数"
    }
}