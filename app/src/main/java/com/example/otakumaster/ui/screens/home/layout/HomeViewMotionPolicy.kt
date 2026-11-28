package com.example.otakumaster.ui.screens.home.layout

import com.example.otakumaster.ui.screens.home.model.HomeView

/** 逻辑方向：0 为番剧库，1 为回忆；速度单位为每秒经过的滑块宽度。 */
fun resolveHomeViewAfterDrag(position: Float, velocity: Float): HomeView {
    if (!position.isFinite()) return HomeView.Library
    val target = if (velocity.isFinite() && kotlin.math.abs(velocity) >= 1.25f) {
        if (velocity > 0f) 1f else 0f
    } else position.coerceIn(0f, 1f)
    return if (target >= .5f) HomeView.Memories else HomeView.Library
}
