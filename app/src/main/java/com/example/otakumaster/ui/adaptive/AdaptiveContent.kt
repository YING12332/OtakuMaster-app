package com.example.otakumaster.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 内容最大宽度规范。
 *
 * 不同类型的内容具有不同的阅读及操作需求，
 * 因此不强制所有页面使用相同的最大宽度。
 *
 * 这些尺寸限制的是内容区域，
 * 而不是整个应用窗口或页面背景。
 */
enum class OtakuContentWidth(
    val maxWidth: Dp
) {

    /**
     * 紧凑内容。
     *
     * 适用于简单表单、少量设置项及紧凑操作区域。
     */
    Narrow(480.dp),

    /**
     * 阅读内容。
     *
     * 适用于番剧简介、痕迹及其他长文本内容。
     */
    Reading(680.dp),

    /**
     * 标准内容。
     *
     * 适用于普通表单、设置及个人页面。
     */
    Standard(840.dp),

    /**
     * 宽幅内容。
     *
     * 适用于番剧列表、网格及数据统计等页面。
     */
    Wide(1200.dp),

    /**
     * 全宽内容。
     *
     * 不额外限制内容的最大宽度，
     * 仍然遵守父布局提供的实际尺寸约束。
     */
    Full(Dp.Infinity)
}

/**
 * 根据指定空间计算实际可使用的内容宽度。
 *
 * availableWidth：父布局提供的可用宽度。
 * horizontalPadding：单侧水平边距。
 * contentWidth：内容最大宽度类型。
 *
 * 计算时先扣除左右边距，
 * 再根据内容类型限制最大宽度。
 *
 * 此方法不依赖 Compose Composition，
 * 可以用于普通 Kotlin 逻辑及单元测试。
 */
fun calculateAdaptiveContentWidth(
    availableWidth: Dp,
    contentWidth: OtakuContentWidth =
        OtakuContentWidth.Standard,
    horizontalPadding: Dp = 0.dp
): Dp {

    require(
        availableWidth.value.isFinite() &&
                availableWidth.value >= 0f
    ) {
        "Available width must be finite and non-negative."
    }

    require(
        horizontalPadding.value.isFinite() &&
                horizontalPadding.value >= 0f
    ) {
        "Horizontal padding must be finite and non-negative."
    }

    // 扣除左右边距。
    // 避免极窄窗口下计算出负数宽度。
    val usableWidth = (
            availableWidth.value -
                    horizontalPadding.value * 2f
            ).coerceAtLeast(0f)

    // Full 类型不额外限制内容宽度。
    val resultWidth = minOf(
        usableWidth,
        contentWidth.maxWidth.value
    )

    return resultWidth.dp
}

/**
 * OtakuMaster 自适应内容容器。
 *
 * 根据内容类型限制内部区域的最大宽度，
 * 并将内部内容放置在父布局的适当位置。
 *
 * 外层容器仍然可以占据完整页面宽度，
 * 使页面背景与内容宽度约束相互独立。
 *
 * modifier：外层布局修饰。
 * contentWidth：内容最大宽度类型。
 * contentPadding：内容区域外部边距。
 * horizontalAlignment：内容区域水平对齐方式。
 * content：内部页面内容。
 *
 * 本组件不负责：
 *
 * 1. 页面滚动。
 * 2. 系统安全区域及 Insets。
 * 3. 导航栏空间预留。
 * 4. 数据加载或状态管理。
 */
@Composable
fun OtakuAdaptiveContent(
    modifier: Modifier = Modifier,
    contentWidth: OtakuContentWidth =
        OtakuContentWidth.Standard,
    contentPadding: PaddingValues =
        currentAdaptiveSpacing().pagePadding,
    horizontalAlignment: Alignment.Horizontal =
        Alignment.CenterHorizontally,
    content: @Composable BoxScope.() -> Unit
) {

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        horizontalAlignment = horizontalAlignment
    ) {

        // 先限制最大宽度，再填充限制后的可用空间。
        // Modifier 的顺序不能随意交换。
        val widthModifier = if (
            contentWidth == OtakuContentWidth.Full
        ) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .widthIn(
                    max = contentWidth.maxWidth
                )
                .fillMaxWidth()
        }

        // 使用 Column 提供的水平对齐能力，
        // 避免直接构造 Alignment 导致 API 兼容性问题。
        Box(
            modifier = widthModifier,
            content = content
        )
    }
}

/**
 * OtakuMaster 自适应纵向内容容器。
 *
 * 用于需要多个内容区块纵向排列的页面。
 *
 * 复用 OtakuAdaptiveContent 的最大宽度约束，
 * 并提供统一的纵向排列及区块间距。
 *
 * 本组件不自动添加滚动行为。
 *
 * 如果需要滚动，应由调用方根据页面性质决定使用
 * verticalScroll、LazyColumn 或其他滚动布局。
 */
@Composable
fun OtakuAdaptiveColumn(
    modifier: Modifier = Modifier,
    contentWidth: OtakuContentWidth =
        OtakuContentWidth.Standard,
    contentPadding: PaddingValues =
        currentAdaptiveSpacing().pagePadding,
    horizontalAlignment: Alignment.Horizontal =
        Alignment.Start,
    sectionGap: Dp =
        currentAdaptiveSpacing().sectionGap,
    content: @Composable ColumnScope.() -> Unit
) {

    OtakuAdaptiveContent(
        modifier = modifier,
        contentWidth = contentWidth,
        contentPadding = contentPadding
    ) {

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = Arrangement.spacedBy(
                sectionGap
            ),
            content = content
        )
    }
}