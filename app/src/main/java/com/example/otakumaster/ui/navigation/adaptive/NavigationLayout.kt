package com.example.otakumaster.ui.navigation.adaptive

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 导航栏展示形式。
 *
 * Bottom：
 * 在页面底部显示一级导航入口。
 *
 * Rail：
 * 在页面侧边显示纵向一级导航入口。
 *
 * Hidden：
 * 当前页面不显示全局一级导航栏。
 */
enum class OtakuNavigationLayout {

    Bottom,

    Rail,

    Hidden
}

/**
 * OtakuMaster 自适应导航布局策略。
 *
 * Auto：
 * 根据当前实际可用窗口空间自动选择导航形式。
 *
 * Bottom：
 * 优先使用底部导航。
 *
 * Rail：
 * 优先使用侧边导航，
 * 空间不足时回退到底部导航。
 */
enum class OtakuNavigationLayoutMode {

    Auto,

    Bottom,

    Rail
}

/**
 * OtakuMaster 自适应导航布局配置。
 *
 * mediumWidth：
 * 可以考虑采用侧边导航的中等宽度断点。
 *
 * expandedWidth：
 * 自动使用侧边导航的宽屏断点。
 *
 * compactHeight：
 * 需要优先节省垂直空间的高度断点。
 *
 * minRailWidth：
 * 使用侧边导航所需的最低窗口宽度。
 *
 * minRailHeight：
 * 使用侧边导航所需的最低窗口高度。
 *
 * fontScaleInfluence：
 * 字体缩放对侧边导航最低高度的影响系数。
 */
@Immutable
data class OtakuNavigationLayoutConfig(

    val mediumWidth: Dp = 600.dp,

    val expandedWidth: Dp = 840.dp,

    val compactHeight: Dp = 480.dp,

    val minRailWidth: Dp = 600.dp,

    val minRailHeight: Dp = 280.dp,

    val fontScaleInfluence: Float = 0.5f

) {

    init {

        require(
            mediumWidth.value.isFinite() &&
                    mediumWidth.value > 0f
        ) {
            "Medium navigation width must be finite and positive."
        }

        require(
            expandedWidth.value.isFinite() &&
                    expandedWidth >= mediumWidth
        ) {
            "Expanded navigation width must not be smaller than medium width."
        }

        require(
            compactHeight.value.isFinite() &&
                    compactHeight.value > 0f
        ) {
            "Compact navigation height must be finite and positive."
        }

        require(
            minRailWidth.value.isFinite() &&
                    minRailWidth.value > 0f
        ) {
            "Minimum rail width must be finite and positive."
        }

        require(
            minRailHeight.value.isFinite() &&
                    minRailHeight.value > 0f
        ) {
            "Minimum rail height must be finite and positive."
        }

        require(
            fontScaleInfluence.isFinite() &&
                    fontScaleInfluence in 0f..1f
        ) {
            "Font scale influence must be between 0 and 1."
        }
    }
}

/**
 * 根据当前实际可用空间计算导航栏展示形式。
 *
 * 此方法不依赖 Compose Composition，
 * 可以用于普通 Kotlin 逻辑及单元测试。
 *
 * 本方法不负责系统 Insets、
 * 页面测量或 NavController 操作。
 */
fun calculateNavigationLayout(

    availableWidth: Dp,

    availableHeight: Dp,

    showPrimaryNavigation: Boolean = true,

    mode: OtakuNavigationLayoutMode =
        OtakuNavigationLayoutMode.Auto,

    fontScale: Float = 1f,

    config: OtakuNavigationLayoutConfig =
        OtakuNavigationLayoutConfig()

): OtakuNavigationLayout {

    require(
        availableWidth.value.isFinite() &&
                availableWidth.value >= 0f
    ) {
        "Available navigation width must be finite and non-negative."
    }

    require(
        availableHeight.value.isFinite() &&
                availableHeight.value >= 0f
    ) {
        "Available navigation height must be finite and non-negative."
    }

    require(
        fontScale.isFinite() &&
                fontScale > 0f
    ) {
        "Font scale must be finite and positive."
    }

    // 当前页面不需要全局导航栏时，
    // 直接返回隐藏状态。
    if (!showPrimaryNavigation) {
        return OtakuNavigationLayout.Hidden
    }

    // 调用方明确指定底部导航时，
    // 不再执行自动侧边导航判断。
    if (mode == OtakuNavigationLayoutMode.Bottom) {
        return OtakuNavigationLayout.Bottom
    }

    // 字体缩小时不降低侧边导航基础高度。
    val effectiveFontScale =
        fontScale.coerceAtLeast(1f).toDouble()

    // 根据字体缩放调整侧边导航最低高度。
    //
    // 该系数用于布局空间估算，
    // 不代表 Android 实际字体缩放算法。
    val heightMultiplier =
        1.0 + (
                effectiveFontScale - 1.0
                ) * config.fontScaleInfluence.toDouble()

    val requiredRailHeight =
        config.minRailHeight.value.toDouble() *
                heightMultiplier

    // 侧边导航需要同时满足最低宽度和高度。
    val canUseRail =
        availableWidth >= config.minRailWidth &&
                availableHeight.value.toDouble() >=
                requiredRailHeight

    // 空间不足时优先保证导航入口可访问，
    // 自动回退到底部导航。
    if (!canUseRail) {
        return OtakuNavigationLayout.Bottom
    }

    // 调用方优先使用侧边导航，
    // 且当前空间已经满足最低要求。
    if (mode == OtakuNavigationLayoutMode.Rail) {
        return OtakuNavigationLayout.Rail
    }

    // 宽屏环境优先使用侧边导航。
    if (availableWidth >= config.expandedWidth) {
        return OtakuNavigationLayout.Rail
    }

    // 中等宽度且高度较小的环境，
    // 例如部分手机横屏，
    // 使用侧边导航以节省垂直空间。
    if (
        availableWidth >= config.mediumWidth &&
        availableHeight < config.compactHeight
    ) {
        return OtakuNavigationLayout.Rail
    }

    // 其他环境默认使用底部导航。
    return OtakuNavigationLayout.Bottom
}