package com.example.otakumaster.ui.adaptive

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp

/**
 * OtakuMaster 当前可用窗口信息。
 *
 * 用于描述当前布局实际可以使用的空间。
 *
 * 窗口信息不代表物理设备类型，
 * 不直接判断当前设备是否为手机、平板或折叠屏。
 *
 * width：当前可用宽度。
 * height：当前可用高度。
 * fontScale：当前系统字体缩放比例。
 */
@Immutable
data class OtakuWindowInfo(
    val width: Dp,
    val height: Dp,
    val fontScale: Float = 1f
) {

    init {
        require(
            width.value.isFinite() && width.value >= 0f
        ) {
            "Window width must be finite and non-negative."
        }

        require(
            height.value.isFinite() && height.value >= 0f
        ) {
            "Window height must be finite and non-negative."
        }

        require(
            fontScale.isFinite() && fontScale > 0f
        ) {
            "Font scale must be finite and positive."
        }
    }

    // ========================================================
    // 窗口尺寸等级
    // ========================================================

    val widthClass: OtakuWindowWidthClass
        get() = calculateWindowWidthClass(width)

    val heightClass: OtakuWindowHeightClass
        get() = calculateWindowHeightClass(height)

    // ========================================================
    // 宽度辅助判断
    // ========================================================

    val isCompactWidth: Boolean
        get() = widthClass ==
                OtakuWindowWidthClass.Compact

    val isMediumWidth: Boolean
        get() = widthClass ==
                OtakuWindowWidthClass.Medium

    val isExpandedWidth: Boolean
        get() = widthClass ==
                OtakuWindowWidthClass.Expanded

    // ========================================================
    // 高度辅助判断
    // ========================================================

    val isCompactHeight: Boolean
        get() = heightClass ==
                OtakuWindowHeightClass.Compact

    val isMediumHeight: Boolean
        get() = heightClass ==
                OtakuWindowHeightClass.Medium

    val isExpandedHeight: Boolean
        get() = heightClass ==
                OtakuWindowHeightClass.Expanded

    // ========================================================
    // 窗口形状
    // ========================================================

    /**
     * 当前窗口是否呈纵向形状。
     *
     * 这里判断的是窗口尺寸比例，
     * 不是物理设备的屏幕旋转方向。
     */
    val isPortrait: Boolean
        get() = height > width

    /**
     * 当前窗口是否呈横向形状。
     */
    val isLandscape: Boolean
        get() = width > height

    /**
     * 当前窗口宽度和高度是否相等。
     */
    val isSquare: Boolean
        get() = width == height

    // ========================================================
    // 字体缩放
    // ========================================================

    /**
     * 是否处于较大的系统字体缩放环境。
     *
     * 该属性仅作为布局辅助判断，
     * 不直接决定文字大小或强制改变页面结构。
     */
    val isLargeFont: Boolean
        get() = fontScale >= 1.5f
}