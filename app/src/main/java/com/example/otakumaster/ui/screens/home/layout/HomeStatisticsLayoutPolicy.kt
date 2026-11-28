package com.example.otakumaster.ui.screens.home.layout

/** 根据真实文字测量值决定三列是否足够，不缩小字体或截断统计数字。 */
fun useThreeStatisticsColumns(widthPx: Int, minimumCardWidthPx: Int, gapPx: Int): Boolean {
    require(widthPx >= 0 && minimumCardWidthPx >= 0 && gapPx >= 0)
    return widthPx.toLong() >= 3L * minimumCardWidthPx + 2L * gapPx
}
