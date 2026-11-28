package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.ui.unit.dp

/** 共享身份、统计和可选双视图滑块的独立高度预算；不包含搜索/分类。
 * G-R1：估算不因开放回忆而增加；真正高度由 HomeTopRegion 的同宽实测决定。
 */
@Suppress("UNUSED_PARAMETER")
fun homeSharedHeaderConfig(memoriesAvailable: Boolean): HomeLayoutConfig = HomeLayoutConfig(
    standardHeaderEstimatedHeight = 224.dp,
    compactHeaderEstimatedHeight = 176.dp,
    expandedHeaderEstimatedHeight = 204.dp
)

/** G-R1：共享卡片和双视图滑块始终随内容滚出；搜索/工具栏由 LazyColumn stickyHeader 固定。 */
@Suppress("UNUSED_PARAMETER")
fun shouldScrollSharedHeader(info: HomeLayoutInfo): Boolean =
    true
