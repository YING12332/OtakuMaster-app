package com.example.otakumaster.ui.screens.home.layout

/** 全部尺寸使用实测像素，避免 dp/SP 估算及舍入误差。 */
data class HomeTopRegionBudget(val totalHeight: Int, val cardHeight: Int)

/**
 * G-R1：双视图滑块从原头部预算中扣除，不在原卡片之后追加高度。
 * 未开放回忆时，卡片占据相同总预算，不绘制空白或无效滑块。
 * 极窄、大字体、超长数字或错误重试内容若确实放不下，则两种模式一起扩展。
 */
fun resolveHomeTopRegionBudget(
    originalHeaderHeight: Int,
    compactContentHeight: Int,
    switcherHeight: Int,
    gap: Int,
    showSwitcher: Boolean
): HomeTopRegionBudget {
    require(originalHeaderHeight >= 0 && compactContentHeight >= 0 && switcherHeight >= 0 && gap >= 0)
    val switcherSpace = switcherHeight.toLong() + gap
    val total = maxOf(originalHeaderHeight.toLong(), compactContentHeight.toLong() + switcherSpace)
    require(total <= Int.MAX_VALUE) { "首页头部高度超过可表示范围" }
    return HomeTopRegionBudget(total.toInt(), (total - if (showSwitcher) switcherSpace else 0L).toInt())
}
