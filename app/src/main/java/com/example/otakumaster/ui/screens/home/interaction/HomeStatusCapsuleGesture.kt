package com.example.otakumaster.ui.screens.home.interaction

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderGeometry
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderPhysicsConfig
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderState
import com.example.otakumaster.ui.screens.home.layout.homeStatusEdgeVelocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * OTK-08：在固定可视胶囊坐标系中识别滑块拖动。
 *
 * 复用 OTK-06 的滑块状态、会话保护、速度预测及弹簧吸附。
 * 与导航手势不同，这里的内部轨道可以滚动，因此需要把实际滚动量
 * 与手指位移相加。只有从滑块起始区域横拖才消费事件；其他横拖交给
 * horizontalScroll，纵向手势不抢占外层 LazyColumn。
 */
internal fun Modifier.homeStatusCapsuleGesture(
    scope: CoroutineScope,
    sliderState: OtakuNavigationSliderState,
    geometry: OtakuNavigationSliderGeometry,
    scrollState: ScrollState,
    viewportWidthPx: Float,
    sliderTopPx: Float,
    sliderHeightPx: Float,
    edgeZonePx: Float,
    maxEdgeVelocityPx: Float,
    physicsConfig: OtakuNavigationSliderPhysicsConfig,
    animationEnabled: Boolean,
    onTargetSelected: (Int) -> Unit
): Modifier = pointerInput(sliderState, geometry, scrollState, viewportWidthPx,
    sliderTopPx, sliderHeightPx, edgeZonePx, maxEdgeVelocityPx, physicsConfig,
    animationEnabled, scope) {
    if (viewportWidthPx <= 0f || geometry.travelDistancePx <= 0f) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val start = sliderState.offsetPx(geometry) - scrollState.value
        if (down.position.x !in start..(start + geometry.sliderLengthPx) ||
            down.position.y !in sliderTopPx..(sliderTopPx + sliderHeightPx)) {
            return@awaitEachGesture
        }
        val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
        val slop = viewConfiguration.touchSlop
        var last = down.position
        var session: Long? = null
        var edgeJob: Job? = null
        var pointerX = down.position.x
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val activeSession = session
                if (activeSession != null && !sliderState.isDragSessionActive(activeSession)) break
                if (event.changes.any { it.id != down.id && it.pressed }) break
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) break
                velocity.addPosition(change.uptimeMillis, change.position)
                pointerX = change.position.x
                if (!change.pressed) {
                    edgeJob?.cancel()
                    if (activeSession != null && sliderState.isDragSessionActive(activeSession)) {
                        change.consume()
                        val releaseVelocity = velocity.calculateVelocity().x.let { if (it.isFinite()) it else 0f }
                        val target = sliderState.endDrag(scope, geometry, releaseVelocity,
                            physicsConfig, activeSession)
                        if (!animationEnabled) sliderState.snapToIndex(target)
                        onTargetSelected(target)
                    }
                    break
                }
                val delta = change.position - last
                last = change.position
                if (activeSession == null) {
                    val total = change.position - down.position
                    // 先判断方向，纵滑由首页列表负责。
                    if (abs(total.y) > slop && abs(total.y) > abs(total.x)) break
                    if (abs(total.x) <= slop || abs(total.x) < abs(total.y)) continue
                    val newSession = sliderState.beginDrag()
                    session = newSession
                    change.consume()
                    sliderState.dragBy(total.x - if (total.x > 0f) slop else -slop,
                        geometry, newSession)
                    // 以 UserInput 优先级取消尚未完成的自动定位/惯性滚动。
                    // 在固定视口上计算边缘速度；滚动位移也计入滑块位移，避免跳动。
                    edgeJob = scope.launch {
                        scrollState.scroll(MutatePriority.UserInput) {
                            var lastFrame = withFrameNanos { it }
                            while (isActive && sliderState.isDragSessionActive(newSession)) {
                                val now = withFrameNanos { it }
                                val dt = ((now - lastFrame) / 1_000_000_000f).coerceIn(0f, .05f)
                                lastFrame = now
                                val speed = homeStatusEdgeVelocity(pointerX, viewportWidthPx,
                                    edgeZonePx, maxEdgeVelocityPx)
                                if (speed != 0f) {
                                    val before = scrollState.value
                                    scrollBy(speed * dt)
                                    val consumed = scrollState.value - before
                                    if (consumed != 0) sliderState.dragBy(consumed.toFloat(), geometry, newSession)
                                }
                            }
                        }
                    }
                } else {
                    sliderState.dragBy(delta.x, geometry, activeSession)
                    change.consume()
                }
            }
        } finally {
            edgeJob?.cancel()
            session?.let {
                if (sliderState.isDragSessionActive(it)) {
                    if (animationEnabled) sliderState.cancelDrag(scope, physicsConfig, it)
                    else sliderState.resetToSelection()
                }
            }
        }
    }
}
