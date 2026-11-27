package com.example.otakumaster.ui.navigation.slider

import androidx.compose.animation.core.Spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 导航滑块吸附策略。
 */
enum class OtakuSliderSnapMode {

    /**
     * 原有 SlidingBottomBar 的吸附方式。
     *
     * 根据滑块当前位置，
     * 选择距离最近的停靠位置。
     */
    Nearest,

    /**
     * 考虑松手速度的吸附方式。
     *
     * 根据当前位置及松手速度预测目标，
     * 增强快速滑动时的惯性感。
     */
    VelocityAware
}

/**
 * OtakuMaster 导航滑块视觉配置。
 *
 * 默认参数继承原有 SlidingBottomBar 的设计稿比例，
 * 避免导航重构时丢失原有视觉特征。
 *
 * 横向布局及纵向布局可以共用核心比例，
 * 并根据实际可用空间调整具体尺寸。
 */
@Immutable
data class OtakuNavigationSliderVisualConfig(

    // ========================================================
    // 原有设计稿尺寸
    // ========================================================

    val designWidth: Float = 430f,

    val designHeight: Float = 70f,

    // ========================================================
    // 原有导航栏尺寸
    // ========================================================

    /**
     * 原有导航栏实际高度为 55dp。
     *
     * 新版将其作为基础最小高度，
     * 而不是无法增长的固定高度。
     */
    val baseBarHeight: Dp = 55.dp,

    /**
     * 原有滑块设计稿宽度。
     */
    val sliderDesignWidth: Float = 110f,

    /**
     * 原有滑块设计稿高度。
     */
    val sliderDesignHeight: Float = 60f,

    /**
     * 原有滑块距离轨道两端的设计稿边距。
     */
    val edgeDesignPadding: Float = 20f,

    /**
     * 原有滑块顶部设计稿边距。
     */
    val sliderTopDesignPadding: Float = 5f,

    /**
     * 保留原有滑块圆角。
     */
    val sliderCornerRadius: Dp = 15.dp,

    /**
     * 保留原有半透明滑块效果。
     */
    val sliderAlpha: Float = 0.10f,

    /**
     * 原有导航图标设计稿尺寸。
     */
    val iconDesignSize: Float = 28f,

    /**
     * 导航项目最小触控尺寸。
     *
     * 原有实现使用 44dp，
     * 新版提高至 48dp。
     */
    val minTouchTarget: Dp = 48.dp

) {

    init {

        require(
            designWidth.isFinite() &&
                    designWidth > 0f
        )

        require(
            designHeight.isFinite() &&
                    designHeight > 0f
        )

        require(
            baseBarHeight.value.isFinite() &&
                    baseBarHeight.value > 0f
        )

        require(
            sliderDesignWidth.isFinite() &&
                    sliderDesignWidth > 0f
        )

        require(
            sliderDesignHeight.isFinite() &&
                    sliderDesignHeight > 0f
        )

        require(
            edgeDesignPadding.isFinite() &&
                    edgeDesignPadding >= 0f
        )

        require(
            sliderTopDesignPadding.isFinite() &&
                    sliderTopDesignPadding >= 0f
        )

        require(
            sliderCornerRadius.value.isFinite() &&
                    sliderCornerRadius.value >= 0f
        )

        require(
            sliderAlpha.isFinite() &&
                    sliderAlpha in 0f..1f
        )

        require(
            iconDesignSize.isFinite() &&
                    iconDesignSize > 0f
        )

        require(
            minTouchTarget.value.isFinite() &&
                    minTouchTarget.value > 0f
        )

        // 滑块及左右边距不能超过设计轨道宽度。
        require(
            sliderDesignWidth.toDouble() +
                    edgeDesignPadding.toDouble() * 2.0 <=
                    designWidth.toDouble()
        )

        // 滑块高度及顶部边距不能超出设计轨道。
        require(
            sliderDesignHeight.toDouble() +
                    sliderTopDesignPadding.toDouble() <=
                    designHeight.toDouble()
        )
    }

    /**
     * 滑块相对于主轴轨道长度的默认比例。
     */
    val sliderFraction: Float
        get() = sliderDesignWidth / designWidth

    /**
     * 滑块相对于交叉轴空间的默认比例。
     */
    val sliderCrossAxisFraction: Float
        get() = sliderDesignHeight / designHeight

    /**
     * 轨道两端边距比例。
     */
    val edgePaddingFraction: Float
        get() = edgeDesignPadding / designWidth

    /**
     * 滑块顶部边距比例。
     */
    val sliderTopFraction: Float
        get() = sliderTopDesignPadding / designHeight

    /**
     * 原有图标尺寸相对于导航栏高度的比例。
     */
    val iconFraction: Float
        get() = iconDesignSize / designHeight
}

/**
 * OtakuMaster 导航滑块物理动画配置。
 *
 * 默认弹簧参数直接继承原有 SlidingBottomBar，
 * 保留原有的弹性回弹及吸附手感。
 *
 * 速度预测属于可选增强功能，
 * 不改变默认的最近停靠点吸附策略。
 */
@Immutable
data class OtakuNavigationSliderPhysicsConfig(

    /**
     * 原有弹簧刚度。
     */
    val stiffness: Float =
        Spring.StiffnessMediumLow,

    /**
     * 原有弹簧阻尼比。
     */
    val dampingRatio: Float =
        Spring.DampingRatioMediumBouncy,

    /**
     * 默认保留原有最近位置吸附方式。
     */
    val snapMode: OtakuSliderSnapMode =
        OtakuSliderSnapMode.Nearest,

    /**
     * 速度预测时间窗口，单位为秒。
     *
     * 仅在 VelocityAware 模式中使用。
     *
     * 这是用于目标选择的预测参数，
     * 不代表动画实际播放时长。
     */
    val velocityProjectionSeconds: Float =
        0.12f,

    /**
     * 允许预测移动的最大停靠区间数量。
     *
     * 用于避免过高的松手速度
     * 产生不合理的目标位置。
     */
    val maxProjectedIntervals: Float =
        1f

) {

    init {

        require(
            stiffness.isFinite() &&
                    stiffness > 0f
        )

        require(
            dampingRatio.isFinite() &&
                    dampingRatio > 0f
        )

        require(
            velocityProjectionSeconds.isFinite() &&
                    velocityProjectionSeconds >= 0f
        )

        require(
            maxProjectedIntervals.isFinite() &&
                    maxProjectedIntervals >= 0f
        )
    }
}