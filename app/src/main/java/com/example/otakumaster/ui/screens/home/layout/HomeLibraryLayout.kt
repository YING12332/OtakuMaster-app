package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.foundation.layout.Box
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

internal val LocalHomeFeedPadding = compositionLocalOf { 0.dp }

@Composable
fun HomeLibraryLayout(
    statistics: HomeStatisticsState,
    modifier: Modifier = Modifier,
    onRetryStatistics: (() -> Unit)? = null,
    libraryControls: @Composable (HomeLayoutInfo) -> Unit,
    libraryContent: @Composable (HomeLayoutInfo, @Composable () -> Unit, @Composable () -> Unit) -> Unit,
    headerAction: (@Composable () -> Unit)? = null
) {
    val config = remember { homeSharedHeaderConfig() }
    HomeScreenLayout(modifier = modifier, config = config, forceScrollableHeader = true,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        feedOwnsPadding = true) { info, _ ->
        val sharedHeader: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth().padding(bottom = info.sectionSpacing)) {
                GlassScope(GlassLocation.Header) {
                    HomeTopRegion(statistics,
                        compact = info.isCompactHeight, onRetryStatistics = onRetryStatistics,
                        headerAction = headerAction)
                }
            }
        }
        CompositionLocalProvider(LocalHomeFeedPadding provides info.horizontalPadding) {
            libraryContent(info, sharedHeader) { libraryControls(info) }
        }
    }
}
