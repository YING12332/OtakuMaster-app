package com.example.otakumaster.ui.adaptive

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 自适应分栏布局策略。
 *
 * Auto：
 * 根据实际宽度、高度及内容最小尺寸自动选择布局。
 *
 * SinglePane：
 * 始终使用单栏布局。
 *
 * DualPane：
 * 优先使用双栏布局。
 * 如果实际空间无法满足最小尺寸要求，
 * 则自动回退到单栏布局。
 */
enum class OtakuPaneLayoutMode {
    Auto,
    SinglePane,
    DualPane
}

/**
 * OtakuMaster 单栏模式下的内容展示策略。
 *
 * Stacked：
 * 主栏与次栏纵向排列。
 *
 * PrimaryOnly：
 * 仅显示主栏内容。
 *
 * SecondaryOnly：
 * 仅显示次栏内容。
 *
 * 具体策略由调用方根据页面业务状态决定。
 */
enum class OtakuSinglePaneStrategy {
    Stacked,
    PrimaryOnly,
    SecondaryOnly
}

/**
 * OtakuMaster 实际分栏布局类型。
 *
 * 与 OtakuPaneLayoutMode 不同，
 * 此枚举表示经过尺寸计算后的最终布局结果。
 */
enum class OtakuResolvedPaneLayout {
    SinglePane,
    DualPane
}

/**
 * OtakuMaster 自适应分栏布局配置。
 *
 * autoDualPaneMinWidth：
 * 自动模式下允许进入双栏布局的最小宽度。
 *
 * minDualPaneHeight：
 * 双栏布局所需的最小高度。
 *
 * primaryMinWidth：
 * 主栏基础最小宽度。
 *
 * secondaryMinWidth：
 * 次栏基础最小宽度。
 *
 * primaryFraction：
 * 主栏占可分配宽度的目标比例。
 *
 * fontScaleInfluence：
 * 系统字体缩放对两栏最小宽度的影响系数。
 */
@Immutable
data class OtakuPaneLayoutConfig(
    val autoDualPaneMinWidth: Dp =
        OtakuWindowBreakpoints.ExpandedWidth,

    val minDualPaneHeight: Dp =
        OtakuWindowBreakpoints.MediumHeight,

    val primaryMinWidth: Dp = 280.dp,

    val secondaryMinWidth: Dp = 320.dp,

    val primaryFraction: Float = 0.4f,

    val fontScaleInfluence: Float = 0.4f
) {

    init {

        require(
            autoDualPaneMinWidth.value.isFinite() &&
                    autoDualPaneMinWidth.value >= 0f
        ) {
            "Automatic dual pane width must be finite and non-negative."
        }

        require(
            minDualPaneHeight.value.isFinite() &&
                    minDualPaneHeight.value >= 0f
        ) {
            "Minimum dual pane height must be finite and non-negative."
        }

        require(
            primaryMinWidth.value.isFinite() &&
                    primaryMinWidth.value > 0f
        ) {
            "Primary pane width must be finite and positive."
        }

        require(
            secondaryMinWidth.value.isFinite() &&
                    secondaryMinWidth.value > 0f
        ) {
            "Secondary pane width must be finite and positive."
        }

        require(
            primaryFraction.isFinite() &&
                    primaryFraction > 0f &&
                    primaryFraction < 1f
        ) {
            "Primary pane fraction must be between 0 and 1."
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
 * OtakuMaster 自适应分栏计算结果。
 *
 * layout：实际采用的布局类型。
 *
 * availableWidth：当前可用宽度。
 *
 * availableHeight：当前可用高度。
 *
 * primaryWidth：
 * 双栏模式下主栏的实际目标宽度。
 * 单栏模式下表示主栏可以使用的完整宽度。
 *
 * secondaryWidth：
 * 双栏模式下次栏的实际目标宽度。
 * 单栏模式下表示次栏可以使用的完整宽度。
 *
 * paneGap：
 * 双栏模式下两栏之间的水平间距。
 * 单栏模式下为 0dp。
 */
@Immutable
data class OtakuPaneLayoutInfo(
    val layout: OtakuResolvedPaneLayout,
    val availableWidth: Dp,
    val availableHeight: Dp,
    val primaryWidth: Dp,
    val secondaryWidth: Dp,
    val paneGap: Dp
) {

    /**
     * 当前是否采用双栏布局。
     */
    val isDualPane: Boolean
        get() = layout ==
                OtakuResolvedPaneLayout.DualPane

    /**
     * 当前是否采用单栏布局。
     */
    val isSinglePane: Boolean
        get() = layout ==
                OtakuResolvedPaneLayout.SinglePane
}

/**
 * 根据实际可用空间计算最终分栏布局。
 *
 * 此方法不依赖 Compose Composition，
 * 可以用于普通 Kotlin 逻辑及单元测试。
 *
 * 计算时同时考虑：
 *
 * 1. 当前实际可用宽度。
 * 2. 当前实际可用高度。
 * 3. 调用方指定的布局策略。
 * 4. 主栏和次栏的最小宽度。
 * 5. 两栏之间的间距。
 * 6. 系统字体缩放比例。
 */
fun calculateAdaptivePaneLayout(
    availableWidth: Dp,
    availableHeight: Dp,
    mode: OtakuPaneLayoutMode =
        OtakuPaneLayoutMode.Auto,
    config: OtakuPaneLayoutConfig =
        OtakuPaneLayoutConfig(),
    paneGap: Dp = 24.dp,
    fontScale: Float = 1f
): OtakuPaneLayoutInfo {

    require(
        availableWidth.value.isFinite() &&
                availableWidth.value >= 0f
    ) {
        "Available pane width must be finite and non-negative."
    }

    require(
        availableHeight.value.isFinite() &&
                availableHeight.value >= 0f
    ) {
        "Available pane height must be finite and non-negative."
    }

    require(
        paneGap.value.isFinite() &&
                paneGap.value >= 0f
    ) {
        "Pane spacing must be finite and non-negative."
    }

    require(
        fontScale.isFinite() &&
                fontScale > 0f
    ) {
        "Font scale must be finite and positive."
    }

    // 单栏布局时，每个可见区域都可以使用完整宽度。
    val singlePaneInfo = OtakuPaneLayoutInfo(
        layout = OtakuResolvedPaneLayout.SinglePane,
        availableWidth = availableWidth,
        availableHeight = availableHeight,
        primaryWidth = availableWidth,
        secondaryWidth = availableWidth,
        paneGap = 0.dp
    )

    // 调用方明确要求单栏时，不再进行双栏计算。
    if (mode == OtakuPaneLayoutMode.SinglePane) {
        return singlePaneInfo
    }

    // 双栏布局仍然需要足够的垂直空间。
    if (availableHeight < config.minDualPaneHeight) {
        return singlePaneInfo
    }

    // 自动模式需要满足额外的宽度断点要求。
    //
    // DualPane 模式可以跳过自动断点，
    // 但仍然必须满足实际最小尺寸约束。
    if (
        mode == OtakuPaneLayoutMode.Auto &&
        availableWidth < config.autoDualPaneMinWidth
    ) {
        return singlePaneInfo
    }

    // 字体缩小时不降低两栏基础最小宽度。
    val effectiveFontScale =
        fontScale.coerceAtLeast(1f).toDouble()

    val widthMultiplier =
        1.0 + (effectiveFontScale - 1.0) *
                config.fontScaleInfluence.toDouble()

    // 使用 Double 完成中间尺寸计算，
    // 避免极端输入导致 Float 中间结果溢出。
    val primaryMinWidth =
        config.primaryMinWidth.value.toDouble() *
                widthMultiplier

    val secondaryMinWidth =
        config.secondaryMinWidth.value.toDouble() *
                widthMultiplier

    // 扣除两栏之间的间距。
    val distributableWidth =
        availableWidth.value.toDouble() -
                paneGap.value.toDouble()

    // 空间不足时自动回退到单栏布局。
    if (
        distributableWidth <
        primaryMinWidth + secondaryMinWidth
    ) {
        return singlePaneInfo
    }

    // 根据目标比例计算主栏宽度。
    val targetPrimaryWidth =
        distributableWidth *
                config.primaryFraction.toDouble()

    // 主栏不能小于自己的最小宽度，
    // 同时必须为次栏保留足够空间。
    val actualPrimaryWidth =
        targetPrimaryWidth.coerceIn(
            minimumValue = primaryMinWidth,
            maximumValue =
                distributableWidth - secondaryMinWidth
        )

    // 次栏使用剩余空间。
    val actualSecondaryWidth =
        distributableWidth - actualPrimaryWidth

    return OtakuPaneLayoutInfo(
        layout = OtakuResolvedPaneLayout.DualPane,
        availableWidth = availableWidth,
        availableHeight = availableHeight,
        primaryWidth = actualPrimaryWidth
            .toFloat()
            .dp,
        secondaryWidth = actualSecondaryWidth
            .toFloat()
            .dp,
        paneGap = paneGap
    )
}

/**
 * OtakuMaster 自适应单栏及双栏布局。
 *
 * 根据父布局提供的实际宽度和高度，
 * 自动选择符合当前环境的布局方式。
 *
 * 单栏模式支持：
 *
 * 1. 主栏与次栏纵向排列。
 * 2. 仅显示主栏。
 * 3. 仅显示次栏。
 *
 * 双栏模式根据配置计算主栏及次栏宽度，
 * 并在两栏之间保留指定间距。
 *
 * 使用 SaveableStateHolder 为两个内容区域
 * 分别保存可保存的 Compose UI 状态。
 *
 * 注意：
 *
 * 1. 本组件不自动提供滚动行为。
 * 2. 本组件不负责数据库操作及导航。
 * 3. 重要业务状态仍应由调用方保存。
 * 4. 普通 remember 状态不保证跨布局结构保留。
 * 5. 本组件不自动创建页面边距或处理系统 Insets。
 * 6. 双栏判断基于当前布局可用空间，
 *    而不是物理设备类型。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OtakuAdaptivePaneLayout(
    modifier: Modifier = Modifier,

    mode: OtakuPaneLayoutMode =
        OtakuPaneLayoutMode.Auto,

    singlePaneStrategy: OtakuSinglePaneStrategy =
        OtakuSinglePaneStrategy.Stacked,

    config: OtakuPaneLayoutConfig =
        OtakuPaneLayoutConfig(),

    paneGap: Dp =
        currentAdaptiveSpacing().paneGap,

    stackedGap: Dp =
        currentAdaptiveSpacing().sectionGap,

    primaryContent: @Composable BoxScope.() -> Unit,

    secondaryContent: @Composable BoxScope.() -> Unit
) {

    val fallbackWindowInfo =
        currentOtakuWindowInfo()

    val fontScale =
        LocalDensity.current.fontScale

    // 分别保存主栏及次栏内部可保存的 UI 状态。
    //
    // 当某一栏暂时离开 Composition 时，
    // 其 rememberSaveable 状态仍可在重新显示时恢复。
    val stateHolder =
        rememberSaveableStateHolder()

    require(
        stackedGap.value.isFinite() &&
                stackedGap.value >= 0f
    ) {
        "Stacked pane spacing must be finite and non-negative."
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {

        // 有限宽度优先采用父布局实际约束。
        val availableWidth =
            if (constraints.hasBoundedWidth) {
                maxWidth
            } else {
                fallbackWindowInfo.width
            }

        // 纵向滚动布局可能提供无限高度。
        // 此时使用上层窗口高度作为布局判断参考。
        val availableHeight =
            if (constraints.hasBoundedHeight) {
                maxHeight
            } else {
                fallbackWindowInfo.height
            }

        val layoutInfo =
            calculateAdaptivePaneLayout(
                availableWidth = availableWidth,
                availableHeight = availableHeight,
                mode = mode,
                config = config,
                paneGap = paneGap,
                fontScale = fontScale
            )

        if (layoutInfo.isDualPane) {

            // =================================================
            // 双栏布局
            // =================================================

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(
                        layoutInfo.paneGap
                    ),
                verticalAlignment =
                    Alignment.Top
            ) {

                key("primaryPane") {
                    stateHolder.SaveableStateProvider(
                        key = "primaryPane"
                    ) {
                        Box(
                            modifier = Modifier.width(
                                layoutInfo.primaryWidth
                            ),
                            content = primaryContent
                        )
                    }
                }

                key("secondaryPane") {
                    stateHolder.SaveableStateProvider(
                        key = "secondaryPane"
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            content = secondaryContent
                        )
                    }
                }
            }

        } else {

            // =================================================
            // 单栏布局
            // =================================================

            when (singlePaneStrategy) {

                OtakuSinglePaneStrategy.Stacked -> {

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement =
                            Arrangement.spacedBy(
                                stackedGap
                            )
                    ) {

                        key("primaryPane") {
                            stateHolder.SaveableStateProvider(
                                key = "primaryPane"
                            ) {
                                Box(
                                    modifier =
                                        Modifier.fillMaxWidth(),
                                    content = primaryContent
                                )
                            }
                        }

                        key("secondaryPane") {
                            stateHolder.SaveableStateProvider(
                                key = "secondaryPane"
                            ) {
                                Box(
                                    modifier =
                                        Modifier.fillMaxWidth(),
                                    content = secondaryContent
                                )
                            }
                        }
                    }
                }

                OtakuSinglePaneStrategy.PrimaryOnly -> {

                    key("primaryPane") {
                        stateHolder.SaveableStateProvider(
                            key = "primaryPane"
                        ) {
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth(),
                                content = primaryContent
                            )
                        }
                    }
                }

                OtakuSinglePaneStrategy.SecondaryOnly -> {

                    key("secondaryPane") {
                        stateHolder.SaveableStateProvider(
                            key = "secondaryPane"
                        ) {
                            Box(
                                modifier =
                                    Modifier.fillMaxWidth(),
                                content = secondaryContent
                            )
                        }
                    }
                }
            }
        }
    }
}