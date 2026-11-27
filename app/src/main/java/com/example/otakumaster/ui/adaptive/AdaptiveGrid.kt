package com.example.otakumaster.ui.adaptive

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor

/**
 * OtakuMaster 自适应网格展示密度。
 *
 * 根据内容的信息量及显示需求，
 * 提供不同的基础最小项目宽度和最大列数。
 *
 * 此枚举仅用于网格布局计算，
 * 不直接决定番剧列表、卡片或页面的展示模式。
 */
enum class OtakuGridDensity(
    val minItemWidth: Dp,
    val maxColumns: Int
) {

    /**
     * 紧凑网格。
     *
     * 适用于信息较少的项目、
     * 简单统计内容及高密度展示场景。
     */
    Compact(
        minItemWidth = 120.dp,
        maxColumns = 8
    ),

    /**
     * 标准网格。
     *
     * 适用于普通番剧展示及系列作品等场景。
     */
    Standard(
        minItemWidth = 156.dp,
        maxColumns = 6
    ),

    /**
     * 舒适网格。
     *
     * 适用于包含较丰富信息、
     * 较长文字或较多操作的卡片。
     */
    Comfortable(
        minItemWidth = 220.dp,
        maxColumns = 4
    )
}

/**
 * OtakuMaster 自适应网格计算结果。
 *
 * columns：最终网格列数。
 * itemWidth：预计单个网格项目的实际宽度。
 * minItemWidth：考虑字体缩放后的目标最小项目宽度。
 * availableWidth：扣除水平边距后的可用内容宽度。
 * horizontalGap：网格项目之间的水平间距。
 *
 * 实际项目宽度可能因 Compose 像素取整而存在细微差异。
 *
 * 在极窄窗口下，即使无法满足最小项目宽度，
 * 也至少保留一列，并遵守实际父布局约束。
 */
@Immutable
data class OtakuGridLayoutInfo(
    val columns: Int,
    val itemWidth: Dp,
    val minItemWidth: Dp,
    val availableWidth: Dp,
    val horizontalGap: Dp
)

/**
 * 根据字体缩放比例调整网格项目的最小宽度。
 *
 * 字体放大时适当增加项目宽度，
 * 避免文字及操作区域被过度压缩。
 *
 * 字体缩小时不降低基础最小宽度，
 * 避免布局因字体较小而变得过于拥挤。
 *
 * fontScaleInfluence：字体缩放对最小项目宽度的影响系数。
 *
 * 0f 表示不根据字体缩放调整宽度；
 * 1f 表示按照字体缩放比例调整基础宽度。
 *
 * 默认使用 0.6f 作为初始布局策略。
 */
fun calculateGridMinItemWidth(
    minItemWidth: Dp,
    fontScale: Float = 1f,
    fontScaleInfluence: Float = 0.6f
): Dp {

    require(
        minItemWidth.value.isFinite() &&
                minItemWidth.value > 0f
    ) {
        "Minimum grid item width must be finite and positive."
    }

    require(
        fontScale.isFinite() &&
                fontScale > 0f
    ) {
        "Font scale must be finite and positive."
    }

    require(
        fontScaleInfluence.isFinite() &&
                fontScaleInfluence in 0f..1f
    ) {
        "Font scale influence must be between 0 and 1."
    }

    // 字体缩小时不主动缩小基础网格项目宽度。
    val effectiveFontScale =
        fontScale.coerceAtLeast(1f)

    // 根据字体缩放比例计算宽度调整系数。
    val widthMultiplier =
        1f + (effectiveFontScale - 1f) *
                fontScaleInfluence

    val adjustedWidth =
        minItemWidth.value * widthMultiplier

    require(adjustedWidth.isFinite()) {
        "Adjusted grid item width must be finite."
    }

    return adjustedWidth.dp
}

/**
 * 根据实际可用内容宽度计算自适应网格信息。
 *
 * availableWidth 应为扣除水平边距后的内容宽度。
 *
 * 网格列数需要同时考虑：
 *
 * 1. 当前实际可用内容宽度。
 * 2. 网格项目的基础最小宽度。
 * 3. 当前字体缩放比例。
 * 4. 网格项目之间的水平间距。
 * 5. 允许使用的最大列数。
 *
 * 此方法不依赖 Compose Composition，
 * 可以用于普通 Kotlin 逻辑及单元测试。
 */
fun calculateAdaptiveGridLayout(
    availableWidth: Dp,
    minItemWidth: Dp =
        OtakuGridDensity.Standard.minItemWidth,
    horizontalGap: Dp = 12.dp,
    maxColumns: Int =
        OtakuGridDensity.Standard.maxColumns,
    fontScale: Float = 1f,
    fontScaleInfluence: Float = 0.6f
): OtakuGridLayoutInfo {

    require(
        availableWidth.value.isFinite() &&
                availableWidth.value >= 0f
    ) {
        "Available grid width must be finite and non-negative."
    }

    require(
        horizontalGap.value.isFinite() &&
                horizontalGap.value >= 0f
    ) {
        "Grid spacing must be finite and non-negative."
    }

    require(maxColumns >= 1) {
        "Maximum grid columns must be at least 1."
    }

    // 根据系统字体缩放调整项目最小宽度。
    val adjustedMinItemWidth =
        calculateGridMinItemWidth(
            minItemWidth = minItemWidth,
            fontScale = fontScale,
            fontScaleInfluence = fontScaleInfluence
        )

    // 网格列数计算公式：
    //
    // columns = floor(
    //     (availableWidth + horizontalGap) /
    //     (minItemWidth + horizontalGap)
    // )
    //
    // 使用 Double 进行中间计算，
    // 减少浮点精度及极端数值带来的影响。
    val calculatedColumns = floor(
        (
                availableWidth.value.toDouble() +
                        horizontalGap.value.toDouble()
                ) /
                (
                        adjustedMinItemWidth.value.toDouble() +
                                horizontalGap.value.toDouble()
                        )
    )

    // 至少保留一列，同时限制最大列数。
    val columns = calculatedColumns
        .coerceIn(
            1.0,
            maxColumns.toDouble()
        )
        .toInt()

    // 计算所有列之间占用的间距。
    val totalGap =
        horizontalGap.value.toDouble() *
                (columns - 1)

    // 先扣除全部列间距，
    // 再平均分配剩余空间。
    val itemWidth = (
            (
                    availableWidth.value.toDouble() -
                            totalGap
                    ) / columns
            ).coerceAtLeast(0.0)
        .toFloat()
        .dp

    return OtakuGridLayoutInfo(
        columns = columns,
        itemWidth = itemWidth,
        minItemWidth = adjustedMinItemWidth,
        availableWidth = availableWidth,
        horizontalGap = horizontalGap
    )
}

/**
 * 根据预设网格展示密度计算网格信息。
 *
 * 此重载适合不需要单独指定最小项目宽度
 * 和最大列数的常见使用场景。
 */
fun calculateAdaptiveGridLayout(
    availableWidth: Dp,
    density: OtakuGridDensity,
    horizontalGap: Dp = 12.dp,
    fontScale: Float = 1f,
    fontScaleInfluence: Float = 0.6f
): OtakuGridLayoutInfo {

    return calculateAdaptiveGridLayout(
        availableWidth = availableWidth,
        minItemWidth = density.minItemWidth,
        horizontalGap = horizontalGap,
        maxColumns = density.maxColumns,
        fontScale = fontScale,
        fontScaleInfluence = fontScaleInfluence
    )
}

/**
 * OtakuMaster 自适应纵向网格布局。
 *
 * 基于 LazyVerticalGrid 实现，
 * 根据父布局实际宽度自动计算网格列数。
 *
 * 不直接根据整个设备或窗口宽度计算列数，
 * 从而支持分栏布局、宽度受限容器及分屏窗口。
 *
 * 网格计算时自动扣除 contentPadding
 * 所占用的左右水平边距。
 *
 * density：预设网格展示密度。
 * state：网格滚动状态。
 * contentPadding：网格内容边距。
 * horizontalGap：项目水平间距。
 * verticalGap：项目垂直间距。
 * minItemWidth：允许覆盖预设最小项目宽度。
 * maxColumns：允许覆盖预设最大列数。
 * fontScaleInfluence：字体缩放影响系数。
 * userScrollEnabled：是否允许用户滚动。
 * content：LazyGridScope 网格内容。
 *
 * 注意：
 *
 * 1. 网格需要父布局提供有限的宽度和高度。
 * 2. 不应直接放入无限高度的同方向滚动容器。
 * 3. 调用方应尽量为网格项目提供稳定且唯一的 Key。
 * 4. 本组件不负责番剧数据、排序、筛选或导航。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OtakuAdaptiveGrid(
    modifier: Modifier = Modifier,
    density: OtakuGridDensity =
        OtakuGridDensity.Standard,
    state: LazyGridState =
        rememberLazyGridState(),
    contentPadding: PaddingValues =
        currentAdaptiveSpacing().pagePadding,
    horizontalGap: Dp =
        currentAdaptiveSpacing().gridItemGap,
    verticalGap: Dp =
        currentAdaptiveSpacing().gridItemGap,
    minItemWidth: Dp = density.minItemWidth,
    maxColumns: Int = density.maxColumns,
    fontScaleInfluence: Float = 0.6f,
    userScrollEnabled: Boolean = true,
    content: LazyGridScope.() -> Unit
) {

    val layoutDirection =
        LocalLayoutDirection.current

    val fontScale =
        LocalDensity.current.fontScale

    require(
        verticalGap.value.isFinite() &&
                verticalGap.value >= 0f
    ) {
        "Vertical grid spacing must be finite and non-negative."
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {

        // LazyVerticalGrid 需要有限的布局约束。
        // 提前检查，避免错误的滚动容器嵌套。
        require(
            constraints.hasBoundedWidth &&
                    constraints.hasBoundedHeight
        ) {
            "OtakuAdaptiveGrid requires bounded width and height."
        }

        // 支持从左到右及从右到左的布局方向。
        val startPadding =
            contentPadding.calculateStartPadding(
                layoutDirection
            )

        val endPadding =
            contentPadding.calculateEndPadding(
                layoutDirection
            )

        // 扣除网格内容的左右边距。
        // 在极窄窗口下至少保留非负的内容宽度。
        val availableContentWidth = (
                maxWidth.value -
                        startPadding.value -
                        endPadding.value
                ).coerceAtLeast(0f)
            .dp

        // 根据实际内容区域计算最终网格列数。
        val gridLayoutInfo =
            calculateAdaptiveGridLayout(
                availableWidth = availableContentWidth,
                minItemWidth = minItemWidth,
                horizontalGap = horizontalGap,
                maxColumns = maxColumns,
                fontScale = fontScale,
                fontScaleInfluence = fontScaleInfluence
            )

        LazyVerticalGrid(
            columns = GridCells.Fixed(
                gridLayoutInfo.columns
            ),
            modifier = Modifier.fillMaxWidth(),
            state = state,
            contentPadding = contentPadding,
            horizontalArrangement =
                Arrangement.spacedBy(horizontalGap),
            verticalArrangement =
                Arrangement.spacedBy(verticalGap),
            userScrollEnabled = userScrollEnabled,
            content = content
        )
    }
}