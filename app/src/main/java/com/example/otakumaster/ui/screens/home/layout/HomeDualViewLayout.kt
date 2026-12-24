package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.ui.glass.GlassScope
import com.example.otakumaster.ui.screens.home.components.HomeTopRegion
import com.example.otakumaster.ui.screens.home.model.HomeStatisticsState
import com.example.otakumaster.ui.screens.home.model.HomeView

internal val LocalHomeFeedPadding = compositionLocalOf { 0.dp }

/**
 * D6/E 原先按可用高度选择固定或滚动共享头部。
 * G-R1 用户确认：共享卡片与双视图滑块永远随列表滚出屏幕；
 * 搜索、分类和工具作为同一个 stickyHeader，不能和共享头部合并为普通项目。
 * 不在尚未实现真实回忆业务时显示无效入口。
 */
@Composable
fun HomeDualViewLayout(
    selectedView: HomeView,
    statistics: HomeStatisticsState,
    onViewChange: (HomeView) -> Unit,
    modifier: Modifier = Modifier,
    wallpaper: HomeWallpaper? = null,
    onRetryStatistics: (() -> Unit)? = null,
    libraryControls: @Composable (HomeLayoutInfo) -> Unit,
    libraryContent: @Composable (HomeLayoutInfo, @Composable () -> Unit, @Composable () -> Unit) -> Unit,
    memoriesContent: (@Composable (HomeLayoutInfo, (@Composable () -> Unit)?) -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null
) {
    val available = memoriesContent != null
    val effectiveView = if (available) selectedView else HomeView.Library
    val config = remember(available) { homeSharedHeaderConfig(available) }
    HomeScreenLayout(modifier = modifier, config = config, forceScrollableHeader = true,
        wallpaper = wallpaper, feedOwnsPadding = effectiveView == HomeView.Library) { info, _ ->
        val sharedHeader: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth().padding(bottom = info.sectionSpacing)) {
                GlassScope(GlassLocation.Header) {
                    HomeTopRegion(statistics, effectiveView, onViewChange, available,
                        compact = info.isCompactHeight, onRetryStatistics = onRetryStatistics,
                        headerAction = headerAction)
                }
            }
        }
        AnimatedContent(targetState = effectiveView, modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "homeDualViewContent") { view ->
            if (view == HomeView.Memories && memoriesContent != null) {
                memoriesContent(info, sharedHeader)
            } else {
                // 分开的 slot：调用方必须分别创建普通 item 和 stickyHeader。
                CompositionLocalProvider(LocalHomeFeedPadding provides info.horizontalPadding) {
                    libraryContent(info, sharedHeader) { libraryControls(info) }
                }
            }
        }
    }
}
