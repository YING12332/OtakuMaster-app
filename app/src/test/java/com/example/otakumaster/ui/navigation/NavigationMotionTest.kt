package com.example.otakumaster.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OtakuMaster 页面导航动画专项测试。
 *
 * 验证：
 *
 * 1. 一级页面切换方向；
 * 2. 二级页面进入方向；
 * 3. 二级页面返回方向；
 * 4. 相同及未知初始路由的淡入淡出；
 * 5. 动画关闭配置；
 * 6. 动画参数有效性。
 *
 * 本测试只验证动画策略及 Transition 创建结果，
 * 不验证实际设备上的逐帧动画效果。
 */
class NavigationMotionTest {

    @Test
    fun homeToWatchingMovesForward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "home",
                toRoute = "middle_page"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Forward,
            motion.direction
        )

        assertTrue(motion.topLevelTransition)

        assertFalse(motion.popTransition)
    }

    @Test
    fun homeToProfileMovesForward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "home",
                toRoute = "profile"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Forward,
            motion.direction
        )
    }

    @Test
    fun watchingToProfileMovesForward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "middle_page",
                toRoute = "profile"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Forward,
            motion.direction
        )
    }

    @Test
    fun profileToHomeMovesBackward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "profile",
                toRoute = "home"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Backward,
            motion.direction
        )

        assertTrue(motion.topLevelTransition)
    }

    @Test
    fun profileToWatchingMovesBackward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "profile",
                toRoute = "middle_page"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Backward,
            motion.direction
        )
    }

    @Test
    fun watchingToHomeMovesBackward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "middle_page",
                toRoute = "home"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Backward,
            motion.direction
        )
    }

    @Test
    fun detailEntryMovesForward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "home",
                toRoute = "anime_detail/{animeId}"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Forward,
            motion.direction
        )

        assertFalse(motion.topLevelTransition)

        assertFalse(motion.popTransition)
    }

    @Test
    fun detailPopMovesBackward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "anime_detail/{animeId}",
                toRoute = "home",
                isPop = true
            )

        assertEquals(
            OtakuNavigationMotionDirection.Backward,
            motion.direction
        )

        assertFalse(motion.topLevelTransition)

        assertTrue(motion.popTransition)
    }

    @Test
    fun seriesToAnimeDetailMovesForward() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "series_detail/{seriesId}",
                toRoute = "anime_detail/{animeId}"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Forward,
            motion.direction
        )

        assertFalse(motion.topLevelTransition)
    }

    @Test
    fun sameRouteUsesFade() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "home",
                toRoute = "home"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Fade,
            motion.direction
        )
    }

    @Test
    fun missingInitialRouteUsesFade() {

        val motion =
            calculateNavigationMotion(
                fromRoute = null,
                toRoute = "home"
            )

        assertEquals(
            OtakuNavigationMotionDirection.Fade,
            motion.direction
        )
    }

    @Test
    fun missingTargetRouteUsesFade() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "home",
                toRoute = null
            )

        assertEquals(
            OtakuNavigationMotionDirection.Fade,
            motion.direction
        )
    }

    @Test
    fun topLevelPopPreservesDestinationDirection() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "profile",
                toRoute = "home",
                isPop = true
            )

        assertEquals(
            OtakuNavigationMotionDirection.Backward,
            motion.direction
        )

        assertTrue(motion.topLevelTransition)

        assertTrue(motion.popTransition)
    }

    @Test
    fun disabledAnimationReturnsNone() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "home",
                toRoute = "profile"
            )

        val config =
            OtakuNavigationMotionConfig(
                enabled = false
            )

        assertEquals(
            EnterTransition.None,
            createNavigationEnterTransition(
                motion = motion,
                config = config
            )
        )

        assertEquals(
            ExitTransition.None,
            createNavigationExitTransition(
                motion = motion,
                config = config
            )
        )
    }

    @Test
    fun zeroDurationAnimationReturnsNone() {

        val motion =
            calculateNavigationMotion(
                fromRoute = "home",
                toRoute = "profile"
            )

        val config =
            OtakuNavigationMotionConfig(
                topLevelDurationMillis = 0
            )

        assertEquals(
            EnterTransition.None,
            createNavigationEnterTransition(
                motion = motion,
                config = config
            )
        )

        assertEquals(
            ExitTransition.None,
            createNavigationExitTransition(
                motion = motion,
                config = config
            )
        )
    }

    @Test
    fun defaultAnimationConfigurationIsCorrect() {

        val config =
            OtakuNavigationMotionConfig()

        assertTrue(config.enabled)

        assertTrue(config.slideEnabled)

        assertEquals(280, config.topLevelDurationMillis)

        assertEquals(320, config.enterDurationMillis)

        assertEquals(280, config.popDurationMillis)

        assertEquals(180, config.fadeDurationMillis)

        assertEquals(0.08f, config.topLevelSlideFraction, 0.001f)

        assertEquals(0.12f, config.detailSlideFraction, 0.001f)

        assertEquals(0.04f, config.backgroundSlideFraction, 0.001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeAnimationDurationIsRejected() {

        OtakuNavigationMotionConfig(
            topLevelDurationMillis = -1
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidSlideFractionIsRejected() {

        OtakuNavigationMotionConfig(
            topLevelSlideFraction = 1.5f
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonFiniteSlideFractionIsRejected() {

        OtakuNavigationMotionConfig(
            detailSlideFraction = Float.NaN
        )
    }
}