package com.example.otakumaster.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 当前可用窗口信息。
 *
 * 由 OtakuAdaptiveLayout 向内部组件提供。
 *
 * 默认值为 null，使尚未接入全局自适应布局的页面
 * 仍然可以通过回退机制正常使用窗口信息。
 */
private val LocalOtakuWindowInfo =
    staticCompositionLocalOf<OtakuWindowInfo?> {
        null
    }

/**
 * 获取当前 OtakuMaster 窗口信息。
 *
 * 优先读取 OtakuAdaptiveLayout 提供的实际布局尺寸。
 *
 * 如果当前组件尚未处于 OtakuAdaptiveLayout 内部，
 * 则使用 LocalConfiguration 提供的窗口配置尺寸
 * 作为基础回退方案。
 *
 * 回退尺寸不一定等于组件实际可用空间，
 * 对空间要求较高的页面应使用局部布局约束。
 */
@Composable
fun currentOtakuWindowInfo(): OtakuWindowInfo {

    val providedWindowInfo =
        LocalOtakuWindowInfo.current

    if (providedWindowInfo != null) {
        return providedWindowInfo
    }

    // 尚未接入全局自适应布局时，
    // 使用当前配置提供的基础窗口尺寸。
    val configuration = LocalConfiguration.current

    val fontScale = LocalDensity.current.fontScale

    val width = configuration.screenWidthDp
        .coerceAtLeast(0)
        .dp

    val height = configuration.screenHeightDp
        .coerceAtLeast(0)
        .dp

    return remember(
        width,
        height,
        fontScale
    ) {
        OtakuWindowInfo(
            width = width,
            height = height,
            fontScale = fontScale
        )
    }
}

/**
 * OtakuMaster 自适应布局容器。
 *
 * 使用父布局提供的实际约束计算当前可用空间，
 * 并通过 CompositionLocal 将窗口信息传递给子组件。
 *
 * 当窗口尺寸变化、屏幕旋转或分屏状态改变时，
 * 内部组件可以重新读取新的窗口信息。
 *
 * 该容器只负责提供窗口信息，
 * 不负责决定导航方式、页面分栏或具体业务布局。
 *
 * modifier：外部布局修饰。
 * contentAlignment：内部内容对齐方式。
 * content：内部页面内容。
 */
@Composable
fun OtakuAdaptiveLayout(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {

    val fallbackWindowInfo = currentOtakuWindowInfo()

    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = contentAlignment
    ) {

        // 优先使用父布局提供的有限尺寸约束。
        //
        // 如果某个方向没有有限的最大尺寸，
        // 使用上层窗口信息作为回退，
        // 避免将无限尺寸错误分类为 Expanded。
        val availableWidth =
            if (constraints.hasBoundedWidth) {
                maxWidth
            } else {
                fallbackWindowInfo.width
            }

        val availableHeight =
            if (constraints.hasBoundedHeight) {
                maxHeight
            } else {
                fallbackWindowInfo.height
            }

        val windowInfo = remember(
            availableWidth,
            availableHeight,
            fontScale
        ) {
            OtakuWindowInfo(
                width = availableWidth,
                height = availableHeight,
                fontScale = fontScale
            )
        }

        CompositionLocalProvider(
            LocalOtakuWindowInfo provides windowInfo
        ) {
            Box(
                contentAlignment = contentAlignment,
                content = content
            )
        }
    }
}