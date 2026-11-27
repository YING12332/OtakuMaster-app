package com.example.otakumaster.ui.navigation.slider

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs

/**
 * OtakuMaster 导航滑块共用手势处理。
 *
 * 用于横向底部导航及纵向侧边导航。
 * 保留原有导航栏的直接拖动、滑块跟随、松手吸附及弹簧动画能力。
 * 本文件不负责绘制滑块，不直接持有 NavController。
 * 所有主轴移动距离均使用 px。
 * Horizontal：主轴为 X，交叉轴为 Y。
 * Vertical：主轴为 Y，交叉轴为 X。
 */

/** 获取指定方向的主轴坐标。 */
private fun Offset.mainAxis(orientation: Orientation): Float {
    return when (orientation) {
        Orientation.Horizontal -> x
        Orientation.Vertical -> y
    }
}

/** 获取指定方向的交叉轴坐标。 */
private fun Offset.crossAxis(orientation: Orientation): Float {
    return when (orientation) {
        Orientation.Horizontal -> y
        Orientation.Vertical -> x
    }
}

/**
 * 为导航轨道添加滑块直接拖动交互。
 *
 * sliderState：当前滑块状态控制器。
 * geometry：当前轨道的实际几何信息。
 * orientation：当前滑块移动方向。
 * crossAxisStartPx：滑块在交叉轴上的起始位置。
 * crossAxisLengthPx：滑块在交叉轴上的实际尺寸。
 * selectedIndex：当前外部确认的导航入口。
 * physicsConfig：滑块物理动画配置。
 * onTargetSelected：正常松手并计算出目标入口后调用。
 *
 * 调用方负责实际导航及回调更新。
 * 每次有效拖动使用独立手势会话，防止已经失效的旧手势
 * 修改新的拖动位置或导航状态。
 */
internal fun Modifier.navigationSliderGesture(
    scope: CoroutineScope,
    sliderState: OtakuNavigationSliderState,
    geometry: OtakuNavigationSliderGeometry,
    orientation: Orientation,
    crossAxisStartPx: Float,
    crossAxisLengthPx: Float,
    selectedIndex: Int,
    enabled: Boolean,
    physicsConfig: () -> OtakuNavigationSliderPhysicsConfig,
    onTargetSelected: (Int) -> Unit
): Modifier {
    require(crossAxisStartPx.isFinite())
    require(crossAxisLengthPx.isFinite() && crossAxisLengthPx >= 0f)
    require(geometry.itemCount == sliderState.itemCount)

    if (!enabled || geometry.travelDistancePx <= 0f || crossAxisLengthPx <= 0f) {
        return this
    }

    return pointerInput(
        sliderState,
        geometry,
        orientation,
        crossAxisStartPx,
        crossAxisLengthPx,
        selectedIndex,
        scope
    ) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )

            val sliderStart = sliderState.offsetPx(geometry)
            val sliderEnd = sliderStart + geometry.sliderLengthPx
            val crossAxisEnd = crossAxisStartPx + crossAxisLengthPx
            val downMain = down.position.mainAxis(orientation)
            val downCross = down.position.crossAxis(orientation)

            // 仅从滑块所在区域开始拖动。
            // 普通导航入口仍由自身的 selectable 处理点击及无障碍操作。
            val downOnSlider = downMain >= sliderStart &&
                    downMain <= sliderEnd &&
                    downCross >= crossAxisStartPx &&
                    downCross <= crossAxisEnd

            if (!downOnSlider) return@awaitEachGesture

            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(
                timeMillis = down.uptimeMillis,
                position = down.position
            )

            var lastPosition = down.position
            var totalMainDelta = 0f
            var totalCrossDelta = 0f
            var dragStarted = false
            var completedNormally = false
            var gestureCancelled = false

            // 当前手势独立持有的拖动会话。
            // 尚未识别为有效拖动时为 null。
            var dragSession: Long? = null

            // 按住正在移动的滑块时，从当前视觉位置中断动画。
            if (sliderState.isAnimating) {
                dragSession = sliderState.beginDrag()
            }

            try {
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)

                    // 外部导航变化、新动画或其他交互
                    // 可能使当前拖动会话提前失效，此时停止处理旧手势。
                    val currentSession = dragSession
                    if (currentSession != null &&
                        !sliderState.isDragSessionActive(currentSession)
                    ) {
                        gestureCancelled = true
                        break
                    }

                    // 多指操作不用于切换导航。
                    // 避免第二根手指加入后产生不确定的拖动目标。
                    if (event.changes.any { it.id != down.id && it.pressed }) {
                        gestureCancelled = true
                        break
                    }

                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || change.isConsumed) {
                        gestureCancelled = true
                        break
                    }

                    // 手势结束。
                    if (!change.pressed) {
                        velocityTracker.addPosition(
                            timeMillis = change.uptimeMillis,
                            position = change.position
                        )
                        if (dragStarted) {
                            change.consume()
                            completedNormally = true
                        }
                        break
                    }

                    val delta = change.position - lastPosition
                    lastPosition = change.position
                    velocityTracker.addPosition(
                        timeMillis = change.uptimeMillis,
                        position = change.position
                    )

                    val mainDelta = delta.mainAxis(orientation)
                    val crossDelta = delta.crossAxis(orientation)

                    if (!dragStarted) {
                        totalMainDelta += mainDelta
                        totalCrossDelta += crossDelta
                        val touchSlop = viewConfiguration.touchSlop

                        // 主要沿交叉轴移动时，不将其识别为导航滑块拖动。
                        if (abs(totalCrossDelta) > touchSlop &&
                            abs(totalCrossDelta) > abs(totalMainDelta)
                        ) {
                            gestureCancelled = true
                            break
                        }

                        if (abs(totalMainDelta) > touchSlop &&
                            abs(totalMainDelta) >= abs(totalCrossDelta)
                        ) {
                            dragStarted = true
                            if (dragSession == null) {
                                dragSession = sliderState.beginDrag()
                            }

                            // 扣除首次触控阈值，防止识别拖动时滑块突然跳动。
                            val initialDelta = totalMainDelta -
                                    if (totalMainDelta > 0f) touchSlop else -touchSlop

                            sliderState.dragBy(
                                deltaPx = initialDelta,
                                geometry = geometry,
                                session = dragSession
                            )
                            change.consume()
                        }
                    } else {
                        // 拖动过程中直接更新位置，不为每次手势增量创建协程。
                        sliderState.dragBy(
                            deltaPx = mainDelta,
                            geometry = geometry,
                            session = dragSession
                        )
                        change.consume()
                    }
                }

                // 正常松手后计算吸附目标。
                // 实际导航只在手势结束时请求，不在经过其他入口时反复切页。
                val completedSession = dragSession
                if (completedNormally && !gestureCancelled &&
                    completedSession != null &&
                    sliderState.isDragSessionActive(completedSession)
                ) {
                    val velocity = velocityTracker.calculateVelocity()
                    val axisVelocity = when (orientation) {
                        Orientation.Horizontal -> velocity.x
                        Orientation.Vertical -> velocity.y
                    }.let { if (it.isFinite()) it else 0f }

                    val targetIndex = sliderState.endDrag(
                        scope = scope,
                        geometry = geometry,
                        releaseVelocityPxPerSecond = axisVelocity,
                        physicsConfig = physicsConfig(),
                        session = completedSession
                    )
                    onTargetSelected(targetIndex)
                }
            } finally {
                // 手势取消、窗口尺寸变化、外部导航变化或组件销毁时，
                // 不执行新的导航操作。
                // 只允许清理当前手势自身的会话，不允许旧手势影响新手势。
                val sessionToCancel = dragSession
                if (sessionToCancel != null &&
                    sliderState.isDragSessionActive(sessionToCancel)
                ) {
                    sliderState.cancelDrag(
                        scope = scope,
                        physicsConfig = physicsConfig(),
                        session = sessionToCancel
                    )
                }
            }
        }
    }
}
