package com.example.otakumaster.ui.navigation.slider

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/**
 * OtakuMaster 导航滑块轨道几何信息。
 *
 * 所有尺寸均使用像素作为单位。
 *
 * 该模型不区分水平或垂直方向，
 * 因此能够同时用于底部导航和侧边导航。
 *
 * trackLengthPx：轨道主轴长度。
 * sliderLengthPx：滑块主轴长度。
 * edgePaddingPx：轨道两端边距。
 * itemCount：导航入口数量。
 */
@Immutable
data class OtakuNavigationSliderGeometry(

    val trackLengthPx: Float,

    val sliderLengthPx: Float,

    val edgePaddingPx: Float,

    val itemCount: Int

) {

    init {

        require(
            trackLengthPx.isFinite() &&
                    trackLengthPx >= 0f
        ) {
            "Track length must be finite and non-negative."
        }

        require(
            sliderLengthPx.isFinite() &&
                    sliderLengthPx >= 0f
        ) {
            "Slider length must be finite and non-negative."
        }

        require(
            edgePaddingPx.isFinite() &&
                    edgePaddingPx >= 0f
        ) {
            "Edge padding must be finite and non-negative."
        }

        require(itemCount >= 1) {
            "Navigation item count must be at least 1."
        }

        require(
            sliderLengthPx <= trackLengthPx
        ) {
            "Slider length must not exceed track length."
        }

        require(
            edgePaddingPx.toDouble() * 2.0 +
                    sliderLengthPx.toDouble() <=
                    trackLengthPx.toDouble() + 0.001
        ) {
            "Slider and edge padding must fit inside track."
        }
    }

    /**
     * 滑块最小合法偏移量。
     *
     * 多入口时对应第一个停靠位置。
     */
    val minOffsetPx: Float
        get() = if (itemCount == 1) {
            (trackLengthPx - sliderLengthPx) / 2f
        } else {
            edgePaddingPx
        }

    /**
     * 滑块最大合法偏移量。
     *
     * 多入口时对应最后一个停靠位置。
     */
    val maxOffsetPx: Float
        get() = if (itemCount == 1) {
            minOffsetPx
        } else {
            (
                    trackLengthPx -
                            sliderLengthPx -
                            edgePaddingPx
                    ).coerceAtLeast(minOffsetPx)
        }

    /**
     * 滑块完整可移动距离。
     */
    val travelDistancePx: Float
        get() = (
                maxOffsetPx - minOffsetPx
                ).coerceAtLeast(0f)

    /**
     * 相邻停靠位置之间的距离。
     */
    val stopIntervalPx: Float
        get() = if (itemCount <= 1) {
            0f
        } else {
            travelDistancePx / (itemCount - 1)
        }

    /**
     * 获取指定入口对应的滑块停靠偏移量。
     *
     * 当导航入口数量为 3 时，
     * 保持原有左、中、右三个停靠位置。
     */
    fun stopOffsetPx(
        index: Int
    ): Float {

        require(index in 0 until itemCount) {
            "Navigation stop index is out of range."
        }

        if (itemCount == 1) {
            return minOffsetPx
        }

        // 直接返回最后一个停靠点，
        // 避免浮点累积误差超出轨道边界。
        if (index == itemCount - 1) {
            return maxOffsetPx
        }

        return (
                minOffsetPx +
                        stopIntervalPx * index
                ).coerceIn(
                minOffsetPx,
                maxOffsetPx
            )
    }

    /**
     * 获取指定入口的图标中心位置。
     *
     * 图标中心由滑块停靠位置决定，
     * 保证滑块吸附后与对应图标中心对齐。
     */
    fun itemCenterPx(
        index: Int
    ): Float {

        return stopOffsetPx(index) +
                sliderLengthPx / 2f
    }

    /**
     * 将滑块位置限制在合法拖动范围内。
     */
    fun clampOffsetPx(
        offsetPx: Float
    ): Float {

        require(offsetPx.isFinite()) {
            "Slider offset must be finite."
        }

        return offsetPx.coerceIn(
            minOffsetPx,
            maxOffsetPx
        )
    }

    /**
     * 将实际滑块位置转换为归一化位置。
     *
     * 归一化位置范围为 0f..1f。
     *
     * 0f 对应第一个停靠位置；
     * 1f 对应最后一个停靠位置。
     *
     * 使用归一化位置能够降低窗口尺寸变化
     * 对滑块状态造成的影响。
     */
    fun offsetToFraction(
        offsetPx: Float
    ): Float {

        val clampedOffset =
            clampOffsetPx(offsetPx)

        if (travelDistancePx <= 0f) {
            return 0f
        }

        return (
                (
                        clampedOffset - minOffsetPx
                        ) / travelDistancePx
                ).coerceIn(0f, 1f)
    }

    /**
     * 将归一化位置转换为当前轨道中的实际像素位置。
     */
    fun fractionToOffsetPx(
        fraction: Float
    ): Float {

        require(fraction.isFinite()) {
            "Slider fraction must be finite."
        }

        val clampedFraction =
            fraction.coerceIn(0f, 1f)

        return (
                minOffsetPx +
                        travelDistancePx *
                        clampedFraction
                ).coerceIn(
                minOffsetPx,
                maxOffsetPx
            )
    }

    /**
     * 获取指定入口对应的归一化位置。
     */
    fun stopFraction(
        index: Int
    ): Float {

        require(index in 0 until itemCount) {
            "Navigation stop index is out of range."
        }

        if (itemCount <= 1) {
            return 0f
        }

        return index.toFloat() /
                (itemCount - 1).toFloat()
    }
}

/**
 * 根据轨道长度及原有设计比例计算滑块几何信息。
 *
 * 默认继承：
 *
 * 滑块宽度 = 轨道宽度 × 110 / 430
 *
 * 左右边距 = 轨道宽度 × 20 / 430
 *
 * 本方法同样适用于垂直方向。
 */
fun calculateNavigationSliderGeometry(

    trackLengthPx: Float,

    itemCount: Int = 3,

    visualConfig: OtakuNavigationSliderVisualConfig =
        OtakuNavigationSliderVisualConfig(),

    maxSliderLengthPx: Float =
        Float.POSITIVE_INFINITY

): OtakuNavigationSliderGeometry {

    require(
        trackLengthPx.isFinite() &&
                trackLengthPx >= 0f
    )

    require(itemCount >= 1)

    require(
        maxSliderLengthPx > 0f
    )

    // 根据原有设计比例计算滑块长度。
    val sliderLengthPx = (
            trackLengthPx *
                    visualConfig.sliderFraction
            ).coerceAtMost(
            maxSliderLengthPx
        ).coerceIn(
            0f,
            trackLengthPx
        )

    // 根据原有设计比例计算两端边距。
    val targetEdgePadding =
        trackLengthPx *
                visualConfig.edgePaddingFraction

    // 保证滑块及边距始终能够放入轨道。
    val maxEdgePadding =
        (
                trackLengthPx -
                        sliderLengthPx
                ).coerceAtLeast(0f) / 2f

    val edgePaddingPx =
        targetEdgePadding.coerceIn(
            0f,
            maxEdgePadding
        )

    return OtakuNavigationSliderGeometry(
        trackLengthPx = trackLengthPx,
        sliderLengthPx = sliderLengthPx,
        edgePaddingPx = edgePaddingPx,
        itemCount = itemCount
    )
}

/**
 * 查找与当前位置距离最近的导航停靠点。
 *
 * 继承原有 SlidingBottomBar 的吸附逻辑。
 *
 * 当两个停靠点距离完全相同时，
 * 默认选择索引较小的停靠点，
 * 与原有从左到右查找最近位置的行为一致。
 */
fun findNearestNavigationStop(

    geometry: OtakuNavigationSliderGeometry,

    offsetPx: Float

): Int {

    val currentOffset =
        geometry.clampOffsetPx(
            offsetPx
        )

    var nearestIndex = 0

    var nearestDistance =
        Float.POSITIVE_INFINITY

    for (index in 0 until geometry.itemCount) {

        val distance = abs(
            currentOffset -
                    geometry.stopOffsetPx(index)
        )

        if (distance < nearestDistance) {

            nearestDistance = distance

            nearestIndex = index
        }
    }

    return nearestIndex
}

/**
 * 根据滑块位置及松手速度计算目标停靠点。
 *
 * Nearest：
 * 继续使用原有最近位置吸附方式。
 *
 * VelocityAware：
 * 根据松手速度预测短时间内的移动位置，
 * 然后寻找最接近预测位置的停靠点。
 *
 * releaseVelocityPxPerSecond：
 * 松手速度，单位为 px/s。
 *
 * 正速度对应索引增加方向；
 * 负速度对应索引减少方向。
 *
 * 本方法只负责选择目标，
 * 不负责实际播放动画或页面跳转。
 */
fun calculateNavigationSnapTarget(

    geometry: OtakuNavigationSliderGeometry,

    currentOffsetPx: Float,

    releaseVelocityPxPerSecond: Float = 0f,

    physicsConfig: OtakuNavigationSliderPhysicsConfig =
        OtakuNavigationSliderPhysicsConfig()

): Int {

    require(
        releaseVelocityPxPerSecond.isFinite()
    ) {
        "Slider release velocity must be finite."
    }

    val clampedOffset =
        geometry.clampOffsetPx(
            currentOffsetPx
        )

    if (
        physicsConfig.snapMode ==
        OtakuSliderSnapMode.Nearest
    ) {

        // 原有导航栏的吸附方式。
        return findNearestNavigationStop(
            geometry = geometry,
            offsetPx = clampedOffset
        )
    }

    // 根据速度计算预测移动距离。
    // 使用 Double 处理中间计算，
    // 避免极端速度导致 Float 溢出。
    val projectedMovement =
        releaseVelocityPxPerSecond.toDouble() *
                physicsConfig.velocityProjectionSeconds.toDouble()

    // 限制最大预测移动距离。
    val maxProjectedMovement =
        geometry.stopIntervalPx.toDouble() *
                physicsConfig.maxProjectedIntervals.toDouble()

    val boundedMovement =
        projectedMovement.coerceIn(
            -maxProjectedMovement,
            maxProjectedMovement
        )

    // 预测目标始终不能超出轨道范围。
    val projectedOffset = (
            clampedOffset.toDouble() +
                    boundedMovement
            ).coerceIn(
            geometry.minOffsetPx.toDouble(),
            geometry.maxOffsetPx.toDouble()
        ).toFloat()

    return findNearestNavigationStop(
        geometry = geometry,
        offsetPx = projectedOffset
    )
}