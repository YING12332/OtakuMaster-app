package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.model.HomeStatisticsState

/** D5-D：标题、头像与真实统计共享同一背景，不添加外部页面边距。 */
@Composable
fun HomeSpaceHeader(
    statistics: HomeStatisticsState,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onRetryStatistics: (() -> Unit)? = null,
    animateNumbers: Boolean = true,
    showDecoration: Boolean = true,
    avatarContent: (@Composable () -> Unit)? = null
) {
    HomeSpaceDecoration(modifier = modifier, showDecoration = showDecoration) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val padding = minOf(if (compact) 12.dp else 16.dp, maxWidth / 8f)
            val inline = compact && maxWidth >= 720.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            if (inline) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HomeSpaceIdentity(Modifier.weight(2f), compact = true, showSupportingText = false,
                        avatarContent = avatarContent)
                    HomeStatisticsRow(statistics, Modifier.weight(3f).padding(end = padding, top = padding, bottom = padding),
                        onRetryStatistics, animateNumbers)
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    HomeSpaceIdentity(compact = compact, showSupportingText = !compact, avatarContent = avatarContent)
                    HomeStatisticsRow(statistics, Modifier.fillMaxWidth().padding(start = padding, end = padding, bottom = padding),
                        onRetryStatistics, animateNumbers)
                }
            }
        }
    }
}
