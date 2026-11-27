package com.example.otakumaster.ui.navigation

import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderGeometry
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderPhysicsConfig
import com.example.otakumaster.ui.navigation.slider.OtakuSliderSnapMode
import com.example.otakumaster.ui.navigation.slider.calculateNavigationSliderGeometry
import com.example.otakumaster.ui.navigation.slider.calculateNavigationSnapTarget
import com.example.otakumaster.ui.navigation.slider.findNearestNavigationStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OtakuMaster 导航滑块物理计算专项测试。
 *
 * 验证：
 *
 * 1. 原有导航栏设计比例；
 * 2. 滑块停靠位置；
 * 3. 导航图标中心对齐；
 * 4. 轨道边界保护；
 * 5. 归一化位置转换；
 * 6. 最近停靠点吸附；
 * 7. 可选速度预测；
 * 8. 极端尺寸及无效参数处理。
 *
 * 本测试不依赖真实设备，
 * 不负责验证实际 Spring 动画播放过程。
 */
class NavigationSliderPhysicsTest {

    private val tolerance = 0.001f

    private fun defaultGeometry(): OtakuNavigationSliderGeometry {
        return calculateNavigationSliderGeometry(
            trackLengthPx = 430f,
            itemCount = 3
        )
    }

    /**
     * 保留原有 430 × 70 设计稿中的滑块长度比例。
     */
    @Test
    fun originalSliderLengthIsPreserved() {

        val geometry = defaultGeometry()

        assertEquals(
            110f,
            geometry.sliderLengthPx,
            tolerance
        )
    }

    /**
     * 保留原有轨道两端留白。
     */
    @Test
    fun originalEdgePaddingIsPreserved() {

        val geometry = defaultGeometry()

        assertEquals(
            20f,
            geometry.edgePaddingPx,
            tolerance
        )
    }

    /**
     * 验证原有三个停靠位置。
     */
    @Test
    fun originalStopOffsetsArePreserved() {

        val geometry = defaultGeometry()

        assertEquals(20f, geometry.stopOffsetPx(0), tolerance)

        assertEquals(160f, geometry.stopOffsetPx(1), tolerance)

        assertEquals(300f, geometry.stopOffsetPx(2), tolerance)
    }

    /**
     * 导航图标中心必须与滑块停靠中心一致。
     */
    @Test
    fun originalItemCentersArePreserved() {

        val geometry = defaultGeometry()

        assertEquals(75f, geometry.itemCenterPx(0), tolerance)

        assertEquals(215f, geometry.itemCenterPx(1), tolerance)

        assertEquals(355f, geometry.itemCenterPx(2), tolerance)
    }

    /**
     * 验证滑块完整可移动距离。
     */
    @Test
    fun travelDistanceIsCorrect() {

        val geometry = defaultGeometry()

        assertEquals(
            280f,
            geometry.travelDistancePx,
            tolerance
        )
    }

    /**
     * 三个入口之间的停靠间距一致。
     */
    @Test
    fun stopIntervalsAreEqual() {

        val geometry = defaultGeometry()

        assertEquals(
            140f,
            geometry.stopIntervalPx,
            tolerance
        )
    }

    /**
     * 滑块不能越过轨道起始边界。
     */
    @Test
    fun offsetCannotMoveBelowMinimum() {

        val geometry = defaultGeometry()

        assertEquals(
            geometry.minOffsetPx,
            geometry.clampOffsetPx(-10000f),
            tolerance
        )
    }

    /**
     * 滑块不能越过轨道结束边界。
     */
    @Test
    fun offsetCannotMoveAboveMaximum() {

        val geometry = defaultGeometry()

        assertEquals(
            geometry.maxOffsetPx,
            geometry.clampOffsetPx(10000f),
            tolerance
        )
    }

    /**
     * 轨道长度变化后，
     * 归一化位置仍然对应相同导航入口。
     */
    @Test
    fun normalizedPositionSurvivesTrackResize() {

        val trackLengths = listOf(
            280f,
            393f,
            430f,
            600f,
            840f,
            1280f
        )

        trackLengths.forEach { trackLength ->

            val geometry =
                calculateNavigationSliderGeometry(
                    trackLengthPx = trackLength
                )

            assertEquals(
                geometry.stopOffsetPx(0),
                geometry.fractionToOffsetPx(0f),
                tolerance
            )

            assertEquals(
                geometry.stopOffsetPx(1),
                geometry.fractionToOffsetPx(0.5f),
                tolerance
            )

            assertEquals(
                geometry.stopOffsetPx(2),
                geometry.fractionToOffsetPx(1f),
                tolerance
            )
        }
    }

    /**
     * 像素位置与归一化位置可以正确往返转换。
     */
    @Test
    fun normalizedOffsetRoundTripIsCorrect() {

        val geometry = defaultGeometry()

        val fractions = listOf(
            0f,
            0.1f,
            0.25f,
            0.5f,
            0.75f,
            0.9f,
            1f
        )

        fractions.forEach { fraction ->

            val offset =
                geometry.fractionToOffsetPx(fraction)

            assertEquals(
                fraction,
                geometry.offsetToFraction(offset),
                tolerance
            )
        }
    }

    /**
     * 归一化位置同样受到边界保护。
     */
    @Test
    fun normalizedPositionIsClamped() {

        val geometry = defaultGeometry()

        assertEquals(
            geometry.minOffsetPx,
            geometry.fractionToOffsetPx(-5f),
            tolerance
        )

        assertEquals(
            geometry.maxOffsetPx,
            geometry.fractionToOffsetPx(5f),
            tolerance
        )
    }

    /**
     * 单个入口时滑块应当位于轨道中央。
     */
    @Test
    fun singleItemIsCentered() {

        val geometry =
            calculateNavigationSliderGeometry(
                trackLengthPx = 430f,
                itemCount = 1
            )

        assertEquals(
            215f,
            geometry.itemCenterPx(0),
            tolerance
        )

        assertEquals(
            0f,
            geometry.travelDistancePx,
            tolerance
        )
    }

    /**
     * 零长度轨道不会产生除零错误。
     */
    @Test
    fun zeroLengthTrackIsSafe() {

        val geometry =
            calculateNavigationSliderGeometry(
                trackLengthPx = 0f
            )

        assertEquals(0f, geometry.sliderLengthPx, tolerance)

        assertEquals(0f, geometry.travelDistancePx, tolerance)

        assertEquals(0f, geometry.offsetToFraction(0f), tolerance)

        assertEquals(0f, geometry.fractionToOffsetPx(1f), tolerance)
    }

    /**
     * 自定义滑块最大长度限制能够正常工作。
     */
    @Test
    fun maximumSliderLengthIsRespected() {

        val geometry =
            calculateNavigationSliderGeometry(
                trackLengthPx = 1280f,
                maxSliderLengthPx = 120f
            )

        assertEquals(
            120f,
            geometry.sliderLengthPx,
            tolerance
        )
    }

    /**
     * 不同轨道尺寸下滑块始终位于轨道范围内。
     */
    @Test
    fun sliderAlwaysFitsInsideTrack() {

        listOf(
            0f,
            1f,
            48f,
            100f,
            280f,
            393f,
            430f,
            840f,
            1280f,
            2000f
        ).forEach { trackLength ->

            val geometry =
                calculateNavigationSliderGeometry(
                    trackLengthPx = trackLength
                )

            assertTrue(
                geometry.minOffsetPx >= 0f
            )

            assertTrue(
                geometry.maxOffsetPx +
                        geometry.sliderLengthPx <=
                        trackLength + tolerance
            )
        }
    }

    /**
     * 默认吸附模式继续继承原有最近位置策略。
     */
    @Test
    fun nearestStopSelectionIsCorrect() {

        val geometry = defaultGeometry()

        assertEquals(
            0,
            findNearestNavigationStop(geometry, 30f)
        )

        assertEquals(
            1,
            findNearestNavigationStop(geometry, 170f)
        )

        assertEquals(
            2,
            findNearestNavigationStop(geometry, 290f)
        )
    }

    /**
     * 两个停靠点距离相同时，
     * 保持原有较小索引优先的行为。
     */
    @Test
    fun nearestStopTiePrefersLowerIndex() {

        val geometry =
            OtakuNavigationSliderGeometry(
                trackLengthPx = 430f,
                sliderLengthPx = 110f,
                edgePaddingPx = 20f,
                itemCount = 3
            )

        assertEquals(
            0,
            findNearestNavigationStop(geometry, 90f)
        )

        assertEquals(
            1,
            findNearestNavigationStop(geometry, 230f)
        )
    }

    /**
     * 原有吸附模式不根据松手速度改变目标。
     */
    @Test
    fun nearestModeIgnoresReleaseVelocity() {

        val geometry = defaultGeometry()

        val config =
            OtakuNavigationSliderPhysicsConfig(
                snapMode = OtakuSliderSnapMode.Nearest
            )

        assertEquals(
            0,
            calculateNavigationSnapTarget(
                geometry = geometry,
                currentOffsetPx = 50f,
                releaseVelocityPxPerSecond = 5000f,
                physicsConfig = config
            )
        )
    }

    /**
     * 增强惯性模式允许正向速度影响目标。
     */
    @Test
    fun positiveVelocityCanSelectNextStop() {

        val geometry = defaultGeometry()

        val config =
            OtakuNavigationSliderPhysicsConfig(
                snapMode = OtakuSliderSnapMode.VelocityAware
            )

        assertEquals(
            1,
            calculateNavigationSnapTarget(
                geometry = geometry,
                currentOffsetPx = 50f,
                releaseVelocityPxPerSecond = 1000f,
                physicsConfig = config
            )
        )
    }

    /**
     * 增强惯性模式允许反向速度影响目标。
     */
    @Test
    fun negativeVelocityCanSelectPreviousStop() {

        val geometry = defaultGeometry()

        val config =
            OtakuNavigationSliderPhysicsConfig(
                snapMode = OtakuSliderSnapMode.VelocityAware
            )

        assertEquals(
            1,
            calculateNavigationSnapTarget(
                geometry = geometry,
                currentOffsetPx = 270f,
                releaseVelocityPxPerSecond = -1000f,
                physicsConfig = config
            )
        )
    }

    /**
     * 极端速度不能导致预测位置突破最大预测距离。
     */
    @Test
    fun projectedMovementIsLimited() {

        val geometry = defaultGeometry()

        val config =
            OtakuNavigationSliderPhysicsConfig(
                snapMode = OtakuSliderSnapMode.VelocityAware,
                maxProjectedIntervals = 1f
            )

        assertEquals(
            1,
            calculateNavigationSnapTarget(
                geometry = geometry,
                currentOffsetPx = geometry.stopOffsetPx(0),
                releaseVelocityPxPerSecond = Float.MAX_VALUE,
                physicsConfig = config
            )
        )
    }

    /**
     * 负数轨道长度属于无效参数。
     */
    @Test(expected = IllegalArgumentException::class)
    fun negativeTrackLengthIsRejected() {

        calculateNavigationSliderGeometry(
            trackLengthPx = -1f
        )
    }

    /**
     * 非有限轨道长度属于无效参数。
     */
    @Test(expected = IllegalArgumentException::class)
    fun nonFiniteTrackLengthIsRejected() {

        calculateNavigationSliderGeometry(
            trackLengthPx = Float.NaN
        )
    }

    /**
     * 导航入口数量不能为零。
     */
    @Test(expected = IllegalArgumentException::class)
    fun zeroItemCountIsRejected() {

        calculateNavigationSliderGeometry(
            trackLengthPx = 430f,
            itemCount = 0
        )
    }

    /**
     * 无效停靠索引应当明确抛出异常。
     */
    @Test(expected = IllegalArgumentException::class)
    fun invalidStopIndexIsRejected() {

        defaultGeometry().stopOffsetPx(3)
    }

    /**
     * 非有限松手速度属于无效参数。
     */
    @Test(expected = IllegalArgumentException::class)
    fun nonFiniteReleaseVelocityIsRejected() {

        calculateNavigationSnapTarget(
            geometry = defaultGeometry(),
            currentOffsetPx = 100f,
            releaseVelocityPxPerSecond = Float.POSITIVE_INFINITY
        )
    }
}