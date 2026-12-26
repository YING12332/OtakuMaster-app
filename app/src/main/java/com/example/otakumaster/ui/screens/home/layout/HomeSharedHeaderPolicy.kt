package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.ui.unit.dp

fun homeSharedHeaderConfig(): HomeLayoutConfig = HomeLayoutConfig(
    standardHeaderEstimatedHeight = 224.dp,
    compactHeaderEstimatedHeight = 176.dp,
    expandedHeaderEstimatedHeight = 204.dp
)

/** 顶部卡片始终随内容滚出；搜索/工具栏由 LazyColumn stickyHeader 固定。 */
@Suppress("UNUSED_PARAMETER")
fun shouldScrollSharedHeader(info: HomeLayoutInfo): Boolean =
    true
