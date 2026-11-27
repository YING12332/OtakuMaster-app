package com.example.otakumaster.ui.adaptive

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 自适应布局间距。
 *
 * 根据当前可用窗口的宽度及高度，
 * 为页面级布局提供不同的间距。
 *
 * 此间距体系与固定 UI 间距体系相互补充。
 *
 * 固定间距主要用于组件内部，
 * 自适应间距主要用于页面及内容区域之间。
 *
 * pageHorizontal：页面水平边距。
 * pageVertical：页面垂直边距。
 * sectionGap：页面内容区块之间的间距。
 * listItemGap：列表项目之间的间距。
 * gridItemGap：网格项目之间的间距。
 * paneGap：单栏或双栏布局中的区域间距。
 */
@Immutable
data class OtakuAdaptiveSpacing(
    val pageHorizontal: Dp,
    val pageVertical: Dp,
    val sectionGap: Dp,
    val listItemGap: Dp,
    val gridItemGap: Dp,
    val paneGap: Dp
) {

    /**
     * 页面默认内容边距。
     *
     * 可直接用于 Modifier.padding，
     * 也可以作为 LazyColumn 等组件的 contentPadding。
     *
     * 不包含系统状态栏、导航栏或输入法 Insets。
     */
    val pagePadding: PaddingValues
        get() = PaddingValues(
            horizontal = pageHorizontal,
            vertical = pageVertical
        )
}

/**
 * 根据指定窗口信息计算自适应布局间距。
 *
 * 水平相关间距主要由宽度等级决定；
 * 垂直相关间距主要由高度等级决定。
 *
 * 此方法不依赖 Compose Composition，
 * 可以用于普通 Kotlin 逻辑及单元测试。
 */
fun calculateAdaptiveSpacing(
    windowInfo: OtakuWindowInfo
): OtakuAdaptiveSpacing {

    // ========================================================
    // 水平空间相关间距
    // ========================================================

    val pageHorizontal = when (windowInfo.widthClass) {
        OtakuWindowWidthClass.Compact -> 16.dp
        OtakuWindowWidthClass.Medium -> 24.dp
        OtakuWindowWidthClass.Expanded -> 32.dp
    }

    val gridItemGap = when (windowInfo.widthClass) {
        OtakuWindowWidthClass.Compact -> 12.dp
        OtakuWindowWidthClass.Medium -> 16.dp
        OtakuWindowWidthClass.Expanded -> 20.dp
    }

    val paneGap = when (windowInfo.widthClass) {
        OtakuWindowWidthClass.Compact -> 16.dp
        OtakuWindowWidthClass.Medium -> 20.dp
        OtakuWindowWidthClass.Expanded -> 24.dp
    }

    // ========================================================
    // 垂直空间相关间距
    // ========================================================

    val pageVertical = when (windowInfo.heightClass) {
        OtakuWindowHeightClass.Compact -> 8.dp
        OtakuWindowHeightClass.Medium -> 16.dp
        OtakuWindowHeightClass.Expanded -> 24.dp
    }

    val sectionGap = when (windowInfo.heightClass) {
        OtakuWindowHeightClass.Compact -> 16.dp
        OtakuWindowHeightClass.Medium -> 24.dp
        OtakuWindowHeightClass.Expanded -> 32.dp
    }

    val listItemGap = when (windowInfo.heightClass) {
        OtakuWindowHeightClass.Compact -> 8.dp
        OtakuWindowHeightClass.Medium -> 8.dp
        OtakuWindowHeightClass.Expanded -> 12.dp
    }

    return OtakuAdaptiveSpacing(
        pageHorizontal = pageHorizontal,
        pageVertical = pageVertical,
        sectionGap = sectionGap,
        listItemGap = listItemGap,
        gridItemGap = gridItemGap,
        paneGap = paneGap
    )
}

/**
 * 获取当前布局环境对应的自适应间距。
 *
 * 优先使用 OtakuAdaptiveLayout 提供的窗口信息。
 *
 * 尚未接入 OtakuAdaptiveLayout 时，
 * 使用 currentOtakuWindowInfo 的基础回退机制。
 *
 * 仅当窗口尺寸等级发生变化时，
 * 重新计算对应的间距集合。
 */
@Composable
fun currentAdaptiveSpacing(): OtakuAdaptiveSpacing {

    val windowInfo = currentOtakuWindowInfo()

    return remember(
        windowInfo.widthClass,
        windowInfo.heightClass
    ) {
        calculateAdaptiveSpacing(
            windowInfo = windowInfo
        )
    }
}