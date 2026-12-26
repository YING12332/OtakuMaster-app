package com.example.otakumaster.ui.navigation.slider

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.otakumaster.ui.glass.LocalAnimations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * OtakuMaster 导航滑块交互状态。
 *
 * Idle：滑块处于静止状态。
 * Dragging：用户正在直接拖动滑块。
 * Animating：滑块正在执行弹簧吸附动画。
 */
enum class OtakuNavigationSliderInteraction {
    Idle,
    Dragging,
    Animating
}

/**
 * OtakuMaster 导航滑块状态控制器。
 *
 * 用于统一管理：
 * 1. 滑块归一化位置；
 * 2. 当前实际选中入口；
 * 3. 拖动过程中的位置更新；
 * 4. 点击切换动画；
 * 5. 松手吸附动画；
 * 6. 动画中断；
 * 7. 外部导航状态同步。
 *
 * 本状态控制器不直接持有 NavController，
 * 不负责业务页面跳转。
 *
 * 横向底部导航与纵向侧边导航
 * 可以共享相同的交互机制。
 *
 * 状态更新应在 Compose 所在的 UI 线程执行，
 * 不作为跨线程并发状态容器使用。
 */
@Stable
class OtakuNavigationSliderState internal constructor(
    initialSelectedIndex: Int,
    val itemCount: Int
) {
    init {
        require(itemCount >= 1) {
            "Navigation item count must be at least 1."
        }
        require(initialSelectedIndex in 0 until itemCount) {
            "Initial selected navigation index is out of range."
        }
    }

    // ========================================================
    // 实际导航状态
    // ========================================================

    /**
     * 当前由外部导航状态确认的入口索引。
     *
     * 与滑块当前视觉位置分离，
     * 避免拖动经过其他入口时自动触发实际页面切换。
     */
    var selectedIndex by mutableIntStateOf(initialSelectedIndex)
        private set

    /**
     * 当前滑块准备吸附到的目标入口。
     *
     * 目标入口不一定已经成为实际导航页面。
     */
    var targetIndex by mutableIntStateOf(initialSelectedIndex)
        private set

    // ========================================================
    // 滑块位置
    // ========================================================

    /**
     * 滑块当前归一化位置，取值范围为 0f..1f。
     *
     * 对于三个导航入口：
     * 0f   = 首页
     * 0.5f = 计划
     * 1f   = 我的
     *
     * 使用归一化位置而不是固定像素位置，
     * 使窗口尺寸变化时能够重新映射滑块位置。
     */
    var positionFraction by mutableFloatStateOf(
        fractionForIndex(initialSelectedIndex)
    )
        private set

    /** 当前交互状态。 */
    var interaction by mutableStateOf(OtakuNavigationSliderInteraction.Idle)
        private set

    /** 当前是否正在拖动滑块。 */
    val isDragging: Boolean
        get() = interaction == OtakuNavigationSliderInteraction.Dragging

    /** 当前是否正在执行吸附动画。 */
    val isAnimating: Boolean
        get() = interaction == OtakuNavigationSliderInteraction.Animating

    /** 当前滑块是否处于活动交互状态。 */
    val isInteracting: Boolean
        get() = isDragging || isAnimating

    // ========================================================
    // 动画管理
    // ========================================================

    /**
     * 当前执行中的滑块动画任务。
     * 同一时间只允许存在一个有效动画任务，
     * 避免多个动画同时修改滑块位置。
     */
    private var animationJob: Job? = null

    /**
     * 动画版本号。
     * 当新的拖动或动画开始时递增，
     * 使已经失效的旧动画无法覆盖新的交互状态。
     */
    private var animationGeneration = 0L

    /**
     * 当前动画归一化速度，单位为归一化位置 / 秒。
     * 在动画被新的点击操作打断时，
     * 可以用于保持速度连续性。
     */
    private var animationVelocity = 0f
    internal var animationsEnabled = true

    // ========================================================
    // 手势会话管理（F2.2）
    // ========================================================

    /**
     * 手势会话版本号。
     * 每次新的滑块拖动开始时递增，用于区分不同的拖动操作。
     * 当旧手势因窗口变化、组件销毁或外部导航变化而结束时，
     * 不允许其影响已经开始的新手势。
     */
    private var dragGeneration = 0L

    /** 当前有效的拖动会话标识。null 表示当前没有有效拖动会话。 */
    private var activeDragSession: Long? = null

    /**
     * 判断指定拖动会话是否仍然有效。
     * 用于防止已取消或过期的手势继续修改当前滑块状态。
     */
    fun isDragSessionActive(session: Long): Boolean {
        return isDragging && activeDragSession == session
    }

    /**
     * 使当前拖动会话失效。
     * 不直接修改滑块位置，具体位置由后续动画或状态同步决定。
     */
    private fun invalidateDragSession() {
        activeDragSession = null
    }

    // ========================================================
    // 基础位置计算
    // ========================================================

    /** 将入口索引转换为归一化停靠位置。 */
    private fun fractionForIndex(index: Int): Float {
        require(index in 0 until itemCount) {
            "Navigation index is out of range."
        }
        if (itemCount <= 1) return 0f
        return index.toFloat() / (itemCount - 1).toFloat()
    }

    /**
     * 根据当前轨道几何信息获取滑块像素偏移量。
     * 轨道尺寸变化时，不需要重新创建整个滑块状态。
     */
    fun offsetPx(geometry: OtakuNavigationSliderGeometry): Float {
        require(geometry.itemCount == itemCount) {
            "Slider geometry item count does not match state."
        }
        return geometry.fractionToOffsetPx(positionFraction)
    }

    /**
     * 获取距离当前滑块最近的导航入口。
     * 仅用于视觉反馈及目标计算，不代表实际导航已经发生。
     */
    fun nearestIndex(geometry: OtakuNavigationSliderGeometry): Int {
        return findNearestNavigationStop(
            geometry = geometry,
            offsetPx = offsetPx(geometry)
        )
    }

    /**
     * 获取指定导航入口与滑块当前位置的接近程度。
     * 返回值范围为 0f..1f。
     *
     * 1f：滑块位于该入口的停靠位置。
     * 0f：滑块距离该入口至少一个完整停靠区间。
     *
     * 可用于后续导航图标颜色、缩放及其他视觉联动效果。
     */
    fun proximityTo(index: Int): Float {
        require(index in 0 until itemCount)
        if (itemCount <= 1) return 1f
        val interval = 1f / (itemCount - 1).toFloat()
        val distance = abs(positionFraction - fractionForIndex(index))
        return (1f - distance / interval).coerceIn(0f, 1f)
    }

    // ========================================================
    // 动画中断
    // ========================================================

    /**
     * 取消当前正在执行的动画。
     * 保留滑块此时的视觉位置，不强制跳回已经选中的入口。
     */
    private fun cancelAnimation() {
        animationGeneration += 1L
        animationJob?.cancel()
        animationJob = null
    }

    // ========================================================
    // 拖动操作
    // ========================================================

    /**
     * 开始拖动滑块。
     * 如果滑块正在执行弹簧动画，立即中断动画并从当前位置继续拖动。
     * 每次拖动都会创建独立的手势会话，防止旧手势影响新的拖动操作。
     * 返回当前拖动会话标识。
     */
    fun beginDrag(): Long {
        cancelAnimation()
        dragGeneration += 1L
        activeDragSession = dragGeneration
        animationVelocity = 0f
        targetIndex = selectedIndex
        interaction = OtakuNavigationSliderInteraction.Dragging
        return dragGeneration
    }

    /**
     * 根据手指移动距离更新滑块位置。
     * deltaPx：当前手势增量，单位为像素。
     * 正值向索引增加方向移动；负值向索引减少方向移动。
     *
     * 本方法直接更新 Compose 状态，
     * 不为每一个拖动增量创建协程，减少拖动过程中的异步竞争。
     * session：可选的手势会话标识；共用手势层始终传入有效标识。
     */
    fun dragBy(
        deltaPx: Float,
        geometry: OtakuNavigationSliderGeometry,
        session: Long? = null
    ) {
        require(deltaPx.isFinite()) {
            "Slider drag delta must be finite."
        }
        require(geometry.itemCount == itemCount) {
            "Slider geometry item count does not match state."
        }
        // 当前不处于拖动状态时，不允许继续修改滑块位置。
        if (!isDragging) return

        // 已经取消的旧手势不能修改新手势的位置。
        if (session != null && !isDragSessionActive(session)) return
        if (geometry.travelDistancePx <= 0f) return

        val fractionDelta = deltaPx.toDouble() / geometry.travelDistancePx.toDouble()

        // 使用 Double 处理中间计算，避免极端拖动增量产生 Float 溢出。
        positionFraction = (positionFraction.toDouble() + fractionDelta)
            .coerceIn(0.0, 1.0)
            .toFloat()
    }

    /**
     * 结束拖动并计算目标入口。
     * 默认采用原有最近停靠点吸附方式。
     * VelocityAware 模式下，可结合松手速度选择目标入口。
     *
     * 返回值为建议切换的入口索引。
     * 实际页面跳转由调用方负责，本控制器不会自行修改 NavController。
     * 已失效的手势不得发送导航请求，调用方应先检查会话有效性。
     */
    fun endDrag(
        scope: CoroutineScope,
        geometry: OtakuNavigationSliderGeometry,
        releaseVelocityPxPerSecond: Float = 0f,
        physicsConfig: OtakuNavigationSliderPhysicsConfig = OtakuNavigationSliderPhysicsConfig(),
        session: Long? = null
    ): Int {
        require(releaseVelocityPxPerSecond.isFinite()) {
            "Slider release velocity must be finite."
        }
        require(geometry.itemCount == itemCount) {
            "Slider geometry item count does not match state."
        }
        if (!isDragging) return selectedIndex

        // 旧手势结束时不得触发新的吸附动画，
        // 也不得改变当前有效的导航目标。
        if (session != null && !isDragSessionActive(session)) return selectedIndex

        // 当轨道没有有效移动空间时，保留实际导航入口。
        val destinationIndex = if (geometry.travelDistancePx <= 0f) {
            selectedIndex
        } else {
            calculateNavigationSnapTarget(
                geometry = geometry,
                currentOffsetPx = offsetPx(geometry),
                releaseVelocityPxPerSecond = releaseVelocityPxPerSecond,
                physicsConfig = physicsConfig
            )
        }

        // 默认最近停靠模式继续继承原有手感，不额外注入松手速度。
        // 仅在增强惯性模式下，将松手速度转换为归一化动画速度。
        val initialVelocity = if (
            physicsConfig.snapMode == OtakuSliderSnapMode.VelocityAware &&
            geometry.travelDistancePx > 0f
        ) {
            val normalizedVelocity = releaseVelocityPxPerSecond.toDouble() /
                    geometry.travelDistancePx.toDouble()
            normalizedVelocity.coerceIn(-10.0, 10.0).toFloat()
        } else {
            0f
        }

        animateToIndex(
            scope = scope,
            index = destinationIndex,
            physicsConfig = physicsConfig,
            initialVelocity = initialVelocity
        )
        return destinationIndex
    }

    /**
     * 取消本次拖动。
     * 不进行新的页面导航，滑块恢复至当前实际选中的入口。
     * 用于手势取消、窗口方向变化、导航栏隐藏等情况。
     * 当提供手势会话标识时，只允许取消对应的有效拖动会话。
     */
    fun cancelDrag(
        scope: CoroutineScope,
        physicsConfig: OtakuNavigationSliderPhysicsConfig = OtakuNavigationSliderPhysicsConfig(),
        session: Long? = null
    ) {
        if (session != null && !isDragSessionActive(session)) return
        animateToIndex(
            scope = scope,
            index = selectedIndex,
            physicsConfig = physicsConfig,
            initialVelocity = 0f
        )
    }

    // ========================================================
    // 弹簧吸附动画
    // ========================================================

    /**
     * 将滑块动画移动至指定导航入口。
     * 默认继续使用原有 SlidingBottomBar 的：
     * Spring.StiffnessMediumLow
     * Spring.DampingRatioMediumBouncy
     *
     * 动画运行过程中允许新的操作打断，并从当前视觉位置重新开始。
     */
    fun animateToIndex(
        scope: CoroutineScope,
        index: Int,
        physicsConfig: OtakuNavigationSliderPhysicsConfig = OtakuNavigationSliderPhysicsConfig(),
        initialVelocity: Float = animationVelocity
    ) {
        require(index in 0 until itemCount) {
            "Navigation target index is out of range."
        }
        require(initialVelocity.isFinite()) {
            "Slider animation velocity must be finite."
        }
        val destinationFraction = fractionForIndex(index)

        // 先取消旧动画，防止旧动画继续更新位置。
        cancelAnimation()

        // 开始吸附动画后，此前的拖动会话不再有效。
        invalidateDragSession()

        // 生命周期已结束的作用域不能启动有效动画。
        // 此时恢复实际选中入口，避免停留在 Animating 状态。
        if (!scope.isActive) {
            snapToIndex(selectedIndex)
            return
        }

        targetIndex = index
        animationVelocity = initialVelocity

        // 当前已经处于目标位置时，不重复执行无意义的动画。
        if (!animationsEnabled || (abs(positionFraction - destinationFraction) < 0.0001f &&
            abs(initialVelocity) < 0.0001f)
        ) {
            positionFraction = destinationFraction
            animationVelocity = 0f
            interaction = OtakuNavigationSliderInteraction.Idle
            return
        }

        interaction = OtakuNavigationSliderInteraction.Animating
        val generation = animationGeneration

        // 立即进入协程的 try/finally，避免任务尚未调度就被取消时
        // 遗留无法清理的 Animating 状态。
        animationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var completedNormally = false
            try {
                // 每次动画从当前视觉位置开始，
                // 不依赖上一次动画的最终位置。
                val animatable = Animatable(
                    initialValue = positionFraction,
                    visibilityThreshold = 0.0005f
                )
                animatable.animateTo(
                    targetValue = destinationFraction,
                    animationSpec = spring(
                        stiffness = physicsConfig.stiffness,
                        dampingRatio = physicsConfig.dampingRatio,
                        visibilityThreshold = 0.0005f
                    ),
                    initialVelocity = initialVelocity
                ) {
                    // 只有当前有效动画可以修改滑块的视觉位置。
                    if (generation == animationGeneration) {
                        // 弹簧允许在内部进行自然回弹，
                        // 但视觉位置始终受到轨道边界限制。
                        positionFraction = value.coerceIn(0f, 1f)
                        animationVelocity = velocity
                    }
                }

                // 正常完成动画后，精确吸附到目标停靠位置。
                if (generation == animationGeneration) {
                    positionFraction = destinationFraction
                }
                completedNormally = true
            } finally {
                // 被后续操作取消的旧动画不允许重置新的交互状态。
                if (generation == animationGeneration) {
                    // 当前动画因生命周期取消而未正常完成时，
                    // 恢复实际选中入口；新动画或新手势取消旧动画时
                    // 则由新的版本负责处理当前位置。
                    if (!completedNormally) {
                        targetIndex = selectedIndex
                        positionFraction = fractionForIndex(selectedIndex)
                    }
                    animationVelocity = 0f
                    interaction = OtakuNavigationSliderInteraction.Idle
                }
            }
        }
    }

    // ========================================================
    // 外部导航同步
    // ========================================================

    /**
     * 同步由外部实际导航状态确认的入口。
     * 当 NavController 的当前页面发生变化时，调用此方法更新滑块状态。
     * 如果外部确认的入口恰好是当前正在吸附的目标入口，
     * 则保留现有动画，避免重复启动动画。
     */
    fun synchronizeSelection(
        scope: CoroutineScope,
        index: Int,
        physicsConfig: OtakuNavigationSliderPhysicsConfig = OtakuNavigationSliderPhysicsConfig(),
        animate: Boolean = true
    ) {
        require(index in 0 until itemCount) {
            "Selected navigation index is out of range."
        }
        val selectionChanged = selectedIndex != index
        selectedIndex = index

        // 禁用、隐藏或方向切换要求立即同步时，
        // 即使实际选中索引没有变化，也必须使当前手势失效。
        if (!animate) {
            snapToIndex(index)
            return
        }

        // 不重复中断正常进行中的手势。
        // 如果实际页面确实发生变化，则以外部导航状态为准。
        if (isDragging && !selectionChanged) return

        // 松手后实际导航确认目标入口时，不重新启动同一个吸附动画。
        if (isAnimating && targetIndex == index) return

        animateToIndex(
            scope = scope,
            index = index,
            physicsConfig = physicsConfig,
            initialVelocity = if (isDragging) 0f else animationVelocity
        )
    }

    /**
     * 立即将滑块移动至指定入口。
     * 用于初始化、状态恢复，或调用方明确不需要动画的情况。
     * 不修改由外部确认的 selectedIndex。
     */
    fun snapToIndex(index: Int) {
        require(index in 0 until itemCount) {
            "Navigation index is out of range."
        }
        cancelAnimation()
        // 立即定位时同时清除临时拖动会话，防止旧手势继续更新滑块。
        invalidateDragSession()
        targetIndex = index
        positionFraction = fractionForIndex(index)
        animationVelocity = 0f
        interaction = OtakuNavigationSliderInteraction.Idle
    }

    /**
     * 停止当前滑块交互并恢复实际选中位置。
     * 可用于导航栏被隐藏或销毁时，清除临时拖动状态。
     */
    fun resetToSelection() {
        snapToIndex(selectedIndex)
    }
}

/**
 * 创建并保留 OtakuMaster 导航滑块状态。
 * initialSelectedIndex：状态首次创建时的初始选中入口。
 * itemCount：一级导航入口数量。
 *
 * initialSelectedIndex 后续变化时，不会因此重新创建整个滑块状态。
 * 后续实际导航变化应通过 synchronizeSelection() 进行同步。
 * 滑块状态仅负责临时视觉交互，不作为应用导航返回栈的持久化来源。
 */
@Composable
fun rememberOtakuNavigationSliderState(
    initialSelectedIndex: Int = 0,
    itemCount: Int = 3
): OtakuNavigationSliderState {
    require(itemCount >= 1)
    require(initialSelectedIndex in 0 until itemCount)
    val state = remember(itemCount) {
        OtakuNavigationSliderState(
            initialSelectedIndex = initialSelectedIndex,
            itemCount = itemCount
        )
    }
    val enabled = LocalAnimations.current
    SideEffect { state.animationsEnabled = enabled }
    return state
}
