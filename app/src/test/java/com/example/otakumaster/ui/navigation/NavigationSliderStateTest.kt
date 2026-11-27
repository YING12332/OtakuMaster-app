package com.example.otakumaster.ui.navigation

import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderInteraction
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderState
import com.example.otakumaster.ui.navigation.slider.calculateNavigationSliderGeometry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OtakuMaster 导航滑块状态专项测试。
 *
 * 重点验证：
 *
 * 1. 初始状态；
 * 2. 拖动位置；
 * 3. 实际选中状态与视觉位置分离；
 * 4. 手势会话隔离；
 * 5. 失效手势保护；
 * 6. 外部导航状态同步；
 * 7. 禁用及隐藏时的状态恢复；
 * 8. 已取消协程作用域的安全处理。
 *
 * 不依赖 Compose 动画帧时钟，
 * 不在本测试中播放真实 Spring 动画。
 */
class NavigationSliderStateTest {

    private val tolerance = 0.001f

    private val geometry =
        calculateNavigationSliderGeometry(
            trackLengthPx = 430f
        )

    private fun createState(
        selectedIndex: Int = 0
    ): OtakuNavigationSliderState {

        return OtakuNavigationSliderState(
            initialSelectedIndex = selectedIndex,
            itemCount = 3
        )
    }

    @Test
    fun initialHomeStateIsCorrect() {

        val state = createState()

        assertEquals(0, state.selectedIndex)

        assertEquals(0, state.targetIndex)

        assertEquals(0f, state.positionFraction, tolerance)

        assertEquals(
            OtakuNavigationSliderInteraction.Idle,
            state.interaction
        )
    }

    @Test
    fun initialMiddleStateIsCorrect() {

        val state = createState(1)

        assertEquals(1, state.selectedIndex)

        assertEquals(0.5f, state.positionFraction, tolerance)
    }

    @Test
    fun initialLastStateIsCorrect() {

        val state = createState(2)

        assertEquals(2, state.selectedIndex)

        assertEquals(1f, state.positionFraction, tolerance)
    }

    /**
     * 开始拖动后建立有效手势会话。
     */
    @Test
    fun beginDragCreatesActiveSession() {

        val state = createState()

        val session = state.beginDrag()

        assertTrue(state.isDragging)

        assertTrue(state.isDragSessionActive(session))
    }

    /**
     * 新拖动开始后旧会话自动失效。
     */
    @Test
    fun newDragInvalidatesPreviousSession() {

        val state = createState()

        val firstSession = state.beginDrag()

        val secondSession = state.beginDrag()

        assertNotEquals(firstSession, secondSession)

        assertFalse(state.isDragSessionActive(firstSession))

        assertTrue(state.isDragSessionActive(secondSession))
    }

    /**
     * 拖动半个完整轨道距离后，
     * 视觉位置应当到达中间入口。
     */
    @Test
    fun dragUpdatesNormalizedPosition() {

        val state = createState()

        val session = state.beginDrag()

        state.dragBy(
            deltaPx = geometry.travelDistancePx / 2f,
            geometry = geometry,
            session = session
        )

        assertEquals(
            0.5f,
            state.positionFraction,
            tolerance
        )
    }

    /**
     * 滑块经过其他入口时，
     * 实际导航页面不得自动改变。
     */
    @Test
    fun dragDoesNotChangeActualSelection() {

        val state = createState()

        val session = state.beginDrag()

        state.dragBy(
            deltaPx = geometry.travelDistancePx,
            geometry = geometry,
            session = session
        )

        assertEquals(0, state.selectedIndex)

        assertEquals(1f, state.positionFraction, tolerance)
    }

    /**
     * 未处于拖动状态时不能修改拖动位置。
     */
    @Test
    fun dragWithoutSessionStateDoesNothing() {

        val state = createState()

        state.dragBy(
            deltaPx = 100f,
            geometry = geometry
        )

        assertEquals(
            0f,
            state.positionFraction,
            tolerance
        )
    }

    /**
     * 旧手势不能修改新手势的位置。
     */
    @Test
    fun staleSessionCannotMoveSlider() {

        val state = createState()

        val oldSession = state.beginDrag()

        val newSession = state.beginDrag()

        state.dragBy(
            deltaPx = 100f,
            geometry = geometry,
            session = oldSession
        )

        assertEquals(
            0f,
            state.positionFraction,
            tolerance
        )

        assertTrue(
            state.isDragSessionActive(newSession)
        )
    }

    /**
     * 旧手势的取消操作不能取消新手势。
     */
    @Test
    fun staleSessionCannotCancelNewDrag() {

        val state = createState()

        val oldSession = state.beginDrag()

        val newSession = state.beginDrag()

        val job = Job()

        try {

            state.cancelDrag(
                scope = CoroutineScope(job),
                session = oldSession
            )

            assertTrue(state.isDragging)

            assertTrue(
                state.isDragSessionActive(newSession)
            )

        } finally {

            job.cancel()
        }
    }

    /**
     * 旧手势松手不能改变新的拖动状态。
     */
    @Test
    fun staleSessionCannotFinishNewDrag() {

        val state = createState()

        val oldSession = state.beginDrag()

        val newSession = state.beginDrag()

        val job = Job()

        try {

            val result = state.endDrag(
                scope = CoroutineScope(job),
                geometry = geometry,
                session = oldSession
            )

            assertEquals(
                state.selectedIndex,
                result
            )

            assertTrue(
                state.isDragSessionActive(newSession)
            )

        } finally {

            job.cancel()
        }
    }

    /**
     * 正向拖动不得突破归一化轨道边界。
     */
    @Test
    fun positiveDragIsClamped() {

        val state = createState()

        val session = state.beginDrag()

        state.dragBy(
            deltaPx = Float.MAX_VALUE,
            geometry = geometry,
            session = session
        )

        assertEquals(
            1f,
            state.positionFraction,
            tolerance
        )
    }

    /**
     * 反向拖动不得突破归一化轨道边界。
     */
    @Test
    fun negativeDragIsClamped() {

        val state = createState(2)

        val session = state.beginDrag()

        state.dragBy(
            deltaPx = -Float.MAX_VALUE,
            geometry = geometry,
            session = session
        )

        assertEquals(
            0f,
            state.positionFraction,
            tolerance
        )
    }

    /**
     * 立即定位只改变视觉目标，
     * 不替代真实导航状态。
     */
    @Test
    fun snapDoesNotChangeActualSelection() {

        val state = createState()

        state.snapToIndex(2)

        assertEquals(0, state.selectedIndex)

        assertEquals(2, state.targetIndex)

        assertEquals(1f, state.positionFraction, tolerance)
    }

    /**
     * 恢复实际选中位置时，
     * 同时清理临时手势状态。
     */
    @Test
    fun resetInvalidatesDragSession() {

        val state = createState(1)

        val session = state.beginDrag()

        state.dragBy(
            deltaPx = 100f,
            geometry = geometry,
            session = session
        )

        state.resetToSelection()

        assertFalse(
            state.isDragSessionActive(session)
        )

        assertEquals(1, state.targetIndex)

        assertEquals(0.5f, state.positionFraction, tolerance)

        assertEquals(
            OtakuNavigationSliderInteraction.Idle,
            state.interaction
        )
    }

    /**
     * 外部导航能够立即同步实际选中状态。
     */
    @Test
    fun externalSelectionCanSynchronizeImmediately() {

        val state = createState()

        val job = Job()

        try {

            state.synchronizeSelection(
                scope = CoroutineScope(job),
                index = 2,
                animate = false
            )

            assertEquals(2, state.selectedIndex)

            assertEquals(2, state.targetIndex)

            assertEquals(
                1f,
                state.positionFraction,
                tolerance
            )

        } finally {

            job.cancel()
        }
    }

    /**
     * 禁用或隐藏导航时，
     * 即使实际页面未变化也必须结束旧手势。
     */
    @Test
    fun immediateSynchronizationCancelsUnchangedSelectionDrag() {

        val state = createState()

        val session = state.beginDrag()

        state.dragBy(
            deltaPx = 100f,
            geometry = geometry,
            session = session
        )

        val job = Job()

        try {

            state.synchronizeSelection(
                scope = CoroutineScope(job),
                index = 0,
                animate = false
            )

            assertFalse(state.isDragging)

            assertFalse(
                state.isDragSessionActive(session)
            )

            assertEquals(
                0f,
                state.positionFraction,
                tolerance
            )

        } finally {

            job.cancel()
        }
    }

    /**
     * 正常同步未发生变化的页面时，
     * 不应打断有效拖动。
     */
    @Test
    fun unchangedAnimatedSelectionKeepsActiveDrag() {

        val state = createState()

        val session = state.beginDrag()

        val job = Job()

        try {

            state.synchronizeSelection(
                scope = CoroutineScope(job),
                index = 0,
                animate = true
            )

            assertTrue(
                state.isDragSessionActive(session)
            )

        } finally {

            state.resetToSelection()

            job.cancel()
        }
    }

    /**
     * 生命周期已经结束的协程作用域，
     * 不应使滑块停留在 Animating 状态。
     */
    @Test
    fun cancelledScopeDoesNotLeaveAnimatingState() {

        val state = createState()

        val job = Job()

        job.cancel()

        state.animateToIndex(
            scope = CoroutineScope(job),
            index = 2
        )

        assertFalse(state.isAnimating)

        assertEquals(0, state.selectedIndex)

        assertEquals(0, state.targetIndex)

        assertEquals(
            0f,
            state.positionFraction,
            tolerance
        )
    }

    /**
     * 滑块与相邻导航入口的接近程度计算正确。
     */
    @Test
    fun proximityIsCalculatedCorrectly() {

        val state = createState()

        val session = state.beginDrag()

        state.dragBy(
            deltaPx = geometry.travelDistancePx / 4f,
            geometry = geometry,
            session = session
        )

        assertEquals(
            0.5f,
            state.proximityTo(0),
            tolerance
        )

        assertEquals(
            0.5f,
            state.proximityTo(1),
            tolerance
        )

        assertEquals(
            0f,
            state.proximityTo(2),
            tolerance
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidInitialSelectionIsRejected() {

        createState(3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidSnapIndexIsRejected() {

        createState().snapToIndex(-1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidDragDeltaIsRejected() {

        val state = createState()

        state.beginDrag()

        state.dragBy(
            deltaPx = Float.NaN,
            geometry = geometry
        )
    }
}