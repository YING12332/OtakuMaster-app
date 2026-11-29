package com.example.otakumaster.ui.screens.home.layout

import kotlin.math.roundToInt

/** OTK-08：等宽分类的像素布局。外层可视胶囊与内部内容宽度相互独立。 */
internal data class HomeStatusCapsuleMetrics(
    val viewportWidthPx: Int,
    val contentWidthPx: Int,
    val itemWidthPx: Int,
    val edgePaddingPx: Float,
    val itemCount: Int
) {
    val maxScrollPx: Int get() = contentWidthPx - viewportWidthPx

    fun itemLeftPx(index: Int): Float {
        require(index in 0 until itemCount)
        return edgePaddingPx + itemWidthPx * index
    }
}

/** 宽度足够时均分；窄屏时保持最小文字/触控宽度，允许内部滚动。 */
internal fun calculateHomeStatusCapsuleMetrics(
    viewportWidthPx: Int,
    minItemWidthPx: Int,
    insetPx: Int,
    itemCount: Int = 5
): HomeStatusCapsuleMetrics {
    require(viewportWidthPx >= 0 && minItemWidthPx > 0 && insetPx >= 0 && itemCount > 0)
    val slot = maxOf(minItemWidthPx, (viewportWidthPx - 2 * insetPx) / itemCount)
    val content = maxOf(viewportWidthPx, slot * itemCount + 2 * insetPx)
    return HomeStatusCapsuleMetrics(viewportWidthPx, content, slot,
        (content - slot * itemCount) / 2f, itemCount)
}

/** 仅在目标不可完整显示时滚动；不把每次切换强制居中。 */
internal fun homeStatusRevealOffset(
    metrics: HomeStatusCapsuleMetrics,
    index: Int,
    currentScrollPx: Int
): Int {
    val left = metrics.itemLeftPx(index)
    val right = left + metrics.itemWidthPx
    val current = currentScrollPx.coerceIn(0, metrics.maxScrollPx)
    val inset = metrics.edgePaddingPx
    val desired = when {
        metrics.viewportWidthPx < metrics.itemWidthPx + 2 * inset ->
            left + metrics.itemWidthPx / 2f - metrics.viewportWidthPx / 2f
        left < current + inset -> left - inset
        right > current + metrics.viewportWidthPx - inset ->
            right + inset - metrics.viewportWidthPx
        else -> current.toFloat()
    }
    return desired.roundToInt().coerceIn(0, metrics.maxScrollPx)
}

/** 仅在可视轨道边缘产生滚动速度；不使用手势速度作为滚动速度。 */
internal fun homeStatusEdgeVelocity(
    pointerX: Float,
    viewportWidthPx: Float,
    preferredEdgePx: Float,
    maxVelocityPxPerSecond: Float
): Float {
    require(pointerX.isFinite() && viewportWidthPx.isFinite() && viewportWidthPx >= 0f)
    require(preferredEdgePx.isFinite() && preferredEdgePx > 0f)
    require(maxVelocityPxPerSecond.isFinite() && maxVelocityPxPerSecond >= 0f)
    val edge = minOf(preferredEdgePx, viewportWidthPx / 2f)
    if (edge <= 0f) return 0f
    return when {
        pointerX < edge -> -((edge - pointerX) / edge).coerceIn(0f, 1f)
        pointerX > viewportWidthPx - edge ->
            ((pointerX - viewportWidthPx + edge) / edge).coerceIn(0f, 1f)
        else -> 0f
    } * maxVelocityPxPerSecond
}
