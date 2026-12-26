package com.example.otakumaster.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Immutable
import androidx.navigation.NavBackStackEntry
import kotlin.math.roundToInt

/**
 * OtakuMaster 页面导航过渡动画类型。
 *
 * Forward：
 * 从当前页面进入新的下一级页面，
 * 或向索引更大的一级入口切换。
 *
 * Backward：
 * 从当前页面返回上一层页面，
 * 或向索引更小的一级入口切换。
 *
 * Fade：
 * 无需表达方向时，
 * 只进行透明度过渡。
 */
enum class OtakuNavigationMotionDirection {

    Forward,

    Backward,

    Fade
}

/**
 * OtakuMaster 页面导航过渡动画配置。
 *
 * 本配置仅负责页面切换动画，
 * 不影响导航滑块原有的 Spring 物理动画。
 *
 * 为满足任务独立性，
 * 默认参数不强制依赖 OTK-03 的动画常量。
 *
 * 参数设计与全局动画规范保持一致，
 * 未来可以根据实际需求统一调整。
 */
@Immutable
data class OtakuNavigationMotionConfig(

    /**
     * 是否启用页面导航动画。
     */
    val enabled: Boolean = true,

    /**
     * 是否启用页面位移动画。
     *
     * 关闭后仍然可以保留淡入淡出动画。
     */
    val slideEnabled: Boolean = true,

    /**
     * 一级页面切换时长。
     */
    val topLevelDurationMillis: Int = 280,

    /**
     * 二级页面进入时长。
     */
    val enterDurationMillis: Int = 320,

    /**
     * 二级页面返回时长。
     */
    val popDurationMillis: Int = 280,

    /**
     * 普通淡入淡出动画时长。
     */
    val fadeDurationMillis: Int = 180,

    /**
     * 一级页面切换位移比例。
     *
     * 默认仅移动页面宽度的 8%，
     * 避免整屏大幅滑动。
     */
    val topLevelSlideFraction: Float = 0.08f,

    /**
     * 二级页面进入及退出位移比例。
     */
    val detailSlideFraction: Float = 0.12f,

    /**
     * 下层背景页面的轻微位移比例。
     */
    val backgroundSlideFraction: Float = 0.04f,
    val verticalTabs: Boolean = false

) {

    init {

        require(
            topLevelDurationMillis >= 0
        )

        require(
            enterDurationMillis >= 0
        )

        require(
            popDurationMillis >= 0
        )

        require(
            fadeDurationMillis >= 0
        )

        require(

            topLevelSlideFraction.isFinite() &&
                    topLevelSlideFraction in 0f..1f
        )

        require(

            detailSlideFraction.isFinite() &&
                    detailSlideFraction in 0f..1f
        )

        require(

            backgroundSlideFraction.isFinite() &&
                    backgroundSlideFraction in 0f..1f
        )
    }
}

/**
 * OtakuMaster 一次页面导航动画的计算结果。
 *
 * direction：
 * 页面过渡方向。
 *
 * topLevelTransition：
 * 是否属于两个不同一级页面之间的切换。
 *
 * popTransition：
 * 是否属于导航返回操作。
 */
@Immutable
data class OtakuNavigationMotionInfo(

    val direction: OtakuNavigationMotionDirection,

    val topLevelTransition: Boolean,

    val popTransition: Boolean

)

/**
 * 根据来源及目标路由计算导航过渡方向。
 *
 * 一级页面之间根据入口排列顺序决定动画方向。
 *
 * 二级页面进入默认使用 Forward，
 * 二级页面返回默认使用 Backward。
 *
 * 相同路由及未知初始页面使用 Fade，
 * 不强制添加方向性位移动画。
 *
 * 本方法不依赖 Compose Composition，
 * 可以用于独立单元测试。
 */
fun calculateNavigationMotion(

    fromRoute: String?,

    toRoute: String?,

    isPop: Boolean = false

): OtakuNavigationMotionInfo {

    if (

        fromRoute == null ||

        toRoute == null ||

        fromRoute == toRoute

    ) {

        return OtakuNavigationMotionInfo(

            direction =
                OtakuNavigationMotionDirection.Fade,

            topLevelTransition = false,

            popTransition = isPop
        )
    }

    // 回忆与其子页共用背景，避免推拉两个带实时折射与图表的整屏图层。
    if ((fromRoute == AppRoute.MiddlePage.route && toRoute.startsWith("memory/")) ||
        (toRoute == AppRoute.MiddlePage.route && fromRoute.startsWith("memory/"))) {
        return OtakuNavigationMotionInfo(OtakuNavigationMotionDirection.Fade,
            topLevelTransition = false, popTransition = isPop)
    }

    val fromDestination =
        findTopLevelDestination(
            route = fromRoute
        )

    val toDestination =
        findTopLevelDestination(
            route = toRoute
        )

    // ========================================================
    // 一级页面之间的导航
    // ========================================================

    if (

        fromDestination != null &&

        toDestination != null

    ) {

        val direction =
            if (

                toDestination.ordinal >
                fromDestination.ordinal

            ) {

                OtakuNavigationMotionDirection.Forward

            } else {

                OtakuNavigationMotionDirection.Backward
            }

        return OtakuNavigationMotionInfo(

            direction = direction,

            topLevelTransition = true,

            popTransition = isPop
        )
    }

    // ========================================================
    // 二级及更深层级页面之间的导航
    // ========================================================

    return OtakuNavigationMotionInfo(

        direction =
            if (isPop) {

                OtakuNavigationMotionDirection.Backward

            } else {

                OtakuNavigationMotionDirection.Forward
            },

        topLevelTransition = false,

        popTransition = isPop
    )
}

/**
 * 根据动画类型获取本次页面切换时长。
 */
private fun resolveMotionDuration(

    motion: OtakuNavigationMotionInfo,

    config: OtakuNavigationMotionConfig

): Int {

    return when {

        motion.direction ==
                OtakuNavigationMotionDirection.Fade -> {

            config.fadeDurationMillis
        }

        motion.topLevelTransition -> {

            config.topLevelDurationMillis
        }

        motion.popTransition -> {

            config.popDurationMillis
        }

        else -> {

            config.enterDurationMillis
        }
    }
}

/**
 * 根据动画类型获取进入页面的位移比例。
 */
private fun resolveEnterSlideFraction(

    motion: OtakuNavigationMotionInfo,

    config: OtakuNavigationMotionConfig

): Float {

    return when {

        motion.topLevelTransition -> {

            config.topLevelSlideFraction
        }

        motion.popTransition -> {

            config.backgroundSlideFraction
        }

        else -> {

            config.detailSlideFraction
        }
    }
}

/**
 * 根据动画类型获取退出页面的位移比例。
 */
private fun resolveExitSlideFraction(

    motion: OtakuNavigationMotionInfo,

    config: OtakuNavigationMotionConfig

): Float {

    return when {

        motion.topLevelTransition -> {

            config.topLevelSlideFraction
        }

        motion.popTransition -> {

            config.detailSlideFraction
        }

        else -> {

            config.backgroundSlideFraction
        }
    }
}

/**
 * 创建页面进入过渡动画。
 *
 * 默认组合淡入与轻微水平位移。
 *
 * 不使用整屏宽度滑动，
 * 降低复杂业务页面切换时的视觉负担。
 */
fun createNavigationEnterTransition(

    motion: OtakuNavigationMotionInfo,

    config: OtakuNavigationMotionConfig =
        OtakuNavigationMotionConfig()

): EnterTransition {

    if (!config.enabled) {

        return EnterTransition.None
    }

    val durationMillis =
        resolveMotionDuration(
            motion = motion,
            config = config
        )

    if (durationMillis == 0) {

        return EnterTransition.None
    }

    val fadeTransition =
        fadeIn(

            animationSpec = tween(

                durationMillis =
                    durationMillis,

                easing =
                    LinearOutSlowInEasing
            )
        )

    if (

        !config.slideEnabled ||

        motion.direction ==
        OtakuNavigationMotionDirection.Fade

    ) {

        return fadeTransition
    }

    val fraction =
        resolveEnterSlideFraction(

            motion = motion,

            config = config
        )

    val directionMultiplier =
        when (motion.direction) {

            OtakuNavigationMotionDirection.Forward ->
                1f

            OtakuNavigationMotionDirection.Backward ->
                -1f

            OtakuNavigationMotionDirection.Fade ->
                0f
        }

    if (motion.topLevelTransition && config.verticalTabs) {
        return fadeTransition + slideInVertically(tween(durationMillis, easing = LinearOutSlowInEasing)) {
            (it * fraction * directionMultiplier).roundToInt()
        }
    }
    val slideTransition =
        slideInHorizontally(

            animationSpec = tween(

                durationMillis =
                    durationMillis,

                easing =
                    FastOutSlowInEasing
            ),

            initialOffsetX = { fullWidth ->

                (
                        fullWidth *
                                fraction *
                                directionMultiplier

                        ).roundToInt()
            }
        )

    return fadeTransition + slideTransition
}

/**
 * 创建页面退出过渡动画。
 *
 * 页面退出方向与进入方向保持协调。
 */
fun createNavigationExitTransition(

    motion: OtakuNavigationMotionInfo,

    config: OtakuNavigationMotionConfig =
        OtakuNavigationMotionConfig()

): ExitTransition {

    if (!config.enabled) {

        return ExitTransition.None
    }

    val durationMillis =
        resolveMotionDuration(

            motion = motion,

            config = config
        )

    if (durationMillis == 0) {

        return ExitTransition.None
    }

    val fadeTransition =
        fadeOut(

            animationSpec = tween(

                durationMillis =
                    durationMillis,

                easing =
                    FastOutLinearInEasing
            )
        )

    if (

        !config.slideEnabled ||

        motion.direction ==
        OtakuNavigationMotionDirection.Fade

    ) {

        return fadeTransition
    }

    val fraction =
        resolveExitSlideFraction(

            motion = motion,

            config = config
        )

    val directionMultiplier =
        when (motion.direction) {

            OtakuNavigationMotionDirection.Forward ->
                -1f

            OtakuNavigationMotionDirection.Backward ->
                1f

            OtakuNavigationMotionDirection.Fade ->
                0f
        }

    if (motion.topLevelTransition && config.verticalTabs) {
        return fadeTransition + slideOutVertically(tween(durationMillis, easing = FastOutSlowInEasing)) {
            (it * fraction * directionMultiplier).roundToInt()
        }
    }
    val slideTransition =
        slideOutHorizontally(

            animationSpec = tween(

                durationMillis =
                    durationMillis,

                easing =
                    FastOutSlowInEasing
            ),

            targetOffsetX = { fullWidth ->

                (
                        fullWidth *
                                fraction *
                                directionMultiplier

                        ).roundToInt()
            }
        )

    return fadeTransition + slideTransition
}

/**
 * 获取 NavHost 普通进入动画。
 *
 * 根据实际来源页面及目标页面，
 * 自动计算一级页面或二级页面的动画方向。
 */
fun AnimatedContentTransitionScope<NavBackStackEntry>
        .otakuEnterTransition(

    config: OtakuNavigationMotionConfig =
        OtakuNavigationMotionConfig()

): EnterTransition {

    val motion =
        calculateNavigationMotion(

            fromRoute =
                initialState.destination.route,

            toRoute =
                targetState.destination.route,

            isPop = false
        )

    return createNavigationEnterTransition(

        motion = motion,

        config = config
    )
}

/**
 * 获取 NavHost 普通退出动画。
 */
fun AnimatedContentTransitionScope<NavBackStackEntry>
        .otakuExitTransition(

    config: OtakuNavigationMotionConfig =
        OtakuNavigationMotionConfig()

): ExitTransition {

    val motion =
        calculateNavigationMotion(

            fromRoute =
                initialState.destination.route,

            toRoute =
                targetState.destination.route,

            isPop = false
        )

    return createNavigationExitTransition(

        motion = motion,

        config = config
    )
}

/**
 * 获取 NavHost 返回时的页面进入动画。
 */
fun AnimatedContentTransitionScope<NavBackStackEntry>
        .otakuPopEnterTransition(

    config: OtakuNavigationMotionConfig =
        OtakuNavigationMotionConfig()

): EnterTransition {

    val motion =
        calculateNavigationMotion(

            fromRoute =
                initialState.destination.route,

            toRoute =
                targetState.destination.route,

            isPop = true
        )

    return createNavigationEnterTransition(

        motion = motion,

        config = config
    )
}

/**
 * 获取 NavHost 返回时的页面退出动画。
 */
fun AnimatedContentTransitionScope<NavBackStackEntry>
        .otakuPopExitTransition(

    config: OtakuNavigationMotionConfig =
        OtakuNavigationMotionConfig()

): ExitTransition {

    val motion =
        calculateNavigationMotion(

            fromRoute =
                initialState.destination.route,

            toRoute =
                targetState.destination.route,

            isPop = true
        )

    return createNavigationExitTransition(

        motion = motion,

        config = config
    )
}
