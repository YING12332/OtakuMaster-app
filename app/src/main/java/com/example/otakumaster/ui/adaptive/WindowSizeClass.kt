package com.example.otakumaster.ui.adaptive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 窗口宽度等级。
 *
 * 根据当前可用窗口宽度进行分类，
 * 而不是根据手机、平板等物理设备类型分类。
 *
 * Compact：小于 600dp。
 * Medium：大于等于 600dp，小于 840dp。
 * Expanded：大于等于 840dp。
 */
enum class OtakuWindowWidthClass {
    Compact,
    Medium,
    Expanded
}

/**
 * OtakuMaster 窗口高度等级。
 *
 * Compact：小于 480dp。
 * Medium：大于等于 480dp，小于 900dp。
 * Expanded：大于等于 900dp。
 */
enum class OtakuWindowHeightClass {
    Compact,
    Medium,
    Expanded
}

/**
 * OtakuMaster 窗口尺寸分类断点。
 *
 * 所有全局窗口尺寸分类统一使用这里的断点，
 * 避免在不同页面中重复定义相同的判断数值。
 *
 * 页面内部仍然允许根据实际内容需要，
 * 使用独立的局部布局断点。
 */
object OtakuWindowBreakpoints {

    // ========================================================
    // 窗口宽度断点
    // ========================================================

    val MediumWidth = 600.dp

    val ExpandedWidth = 840.dp

    // ========================================================
    // 窗口高度断点
    // ========================================================

    val MediumHeight = 480.dp

    val ExpandedHeight = 900.dp
}

/**
 * 根据当前可用宽度计算窗口宽度等级。
 *
 * 此方法不依赖 Compose Composition，
 * 可以用于普通 Kotlin 逻辑及单元测试。
 */
fun calculateWindowWidthClass(
    width: Dp
): OtakuWindowWidthClass {

    require(
        width.value.isFinite() && width.value >= 0f
    ) {
        "Window width must be finite and non-negative."
    }

    return when {
        width < OtakuWindowBreakpoints.MediumWidth -> {
            OtakuWindowWidthClass.Compact
        }

        width < OtakuWindowBreakpoints.ExpandedWidth -> {
            OtakuWindowWidthClass.Medium
        }

        else -> {
            OtakuWindowWidthClass.Expanded
        }
    }
}

/**
 * 根据当前可用高度计算窗口高度等级。
 *
 * 此方法不依赖 Compose Composition，
 * 可以用于普通 Kotlin 逻辑及单元测试。
 */
fun calculateWindowHeightClass(
    height: Dp
): OtakuWindowHeightClass {

    require(
        height.value.isFinite() && height.value >= 0f
    ) {
        "Window height must be finite and non-negative."
    }

    return when {
        height < OtakuWindowBreakpoints.MediumHeight -> {
            OtakuWindowHeightClass.Compact
        }

        height < OtakuWindowBreakpoints.ExpandedHeight -> {
            OtakuWindowHeightClass.Medium
        }

        else -> {
            OtakuWindowHeightClass.Expanded
        }
    }
}