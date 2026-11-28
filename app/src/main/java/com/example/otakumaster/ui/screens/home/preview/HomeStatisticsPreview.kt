package com.example.otakumaster.ui.screens.home.preview

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.otakumaster.data.query.LibraryStatistics
import com.example.otakumaster.ui.screens.home.components.HomeTopRegion
import com.example.otakumaster.ui.screens.home.model.HomeView
import com.example.otakumaster.ui.screens.home.model.HomeStatisticsState
import com.example.otakumaster.ui.theme.OtakuMasterTheme

/** 所有示例数值仅用于 Preview，不读取真实收藏库。 */
@Composable
private fun StatsSample(dark: Boolean = false, compact: Boolean = false) {
    OtakuMasterTheme(darkTheme = dark) {
        var count by remember { mutableStateOf(328L) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("统计预览 · 示例数据")
            HomeTopRegion(HomeStatisticsState.Ready(LibraryStatistics(count + 12, 12, 86, planCount = count)), HomeView.Library, {}, true, compact = compact)
            TextButton(onClick = { count++ }) { Text("增加示例想看") }
            HomeTopRegion(HomeStatisticsState.Loading, HomeView.Library, {}, true, compact = compact)
            HomeTopRegion(HomeStatisticsState.Error, HomeView.Library, {}, true, compact = compact, onRetryStatistics = { count = 328L })
            HomeTopRegion(HomeStatisticsState.Ready(LibraryStatistics(0, 0, 0)), HomeView.Library, {}, false, compact = compact)
            HomeTopRegion(HomeStatisticsState.Ready(LibraryStatistics(Long.MAX_VALUE, 123456789, Long.MAX_VALUE, planCount = Long.MAX_VALUE - 123456789L)), HomeView.Library, {}, true, compact = compact)
        }
    }
}
@Preview(name = "Statistics light", widthDp = 390, heightDp = 900, showBackground = true)
@Composable private fun StatsLight() = StatsSample()
@Preview(name = "Statistics dark", widthDp = 390, heightDp = 900, showBackground = true)
@Composable private fun StatsDark() = StatsSample(dark = true)
@Preview(name = "Statistics large font", widthDp = 390, heightDp = 900, fontScale = 2f, showBackground = true)
@Composable private fun StatsLarge() = StatsSample()
@Preview(name = "Statistics narrow", widthDp = 220, heightDp = 900, showBackground = true)
@Composable private fun StatsNarrow() = StatsSample()
@Preview(name = "Statistics wide compact", widthDp = 900, heightDp = 420, showBackground = true)
@Composable private fun StatsWide() = StatsSample(compact = true)
