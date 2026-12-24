package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.layout.useThreeStatisticsColumns
import com.example.otakumaster.ui.screens.home.model.HomeStatisticsState
import com.example.otakumaster.ui.theme.OtakuTheme
import com.example.otakumaster.ui.glass.LocalGlassSource

/** 统计不依赖筛选条件；加载失败只影响本区域。 */
@Composable
fun HomeStatisticsRow(
    state: HomeStatisticsState,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    animateNumbers: Boolean = true,
    dense: Boolean = false
) {
    val statistics = (state as? HomeStatisticsState.Ready)?.statistics
    val values = listOf(statistics?.planCount, statistics?.watchingCount, statistics?.seriesCount)
    val labels = listOf("想看", "在看", "系列")
    val colors = MaterialTheme.colorScheme
    val accents = if (dense && LocalGlassSource.current != null) {
        listOf(colors.onSecondaryContainer, colors.onPrimaryContainer, colors.onTertiaryContainer)
    } else listOf(OtakuTheme.secondaryForeground, OtakuTheme.primaryForeground, OtakuTheme.tertiaryForeground)
    val unknown = if (state == HomeStatisticsState.Error) "统计加载失败" else "统计加载中"
    val measurer = rememberTextMeasurer()
    val numberStyle = if (dense) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall
    val labelStyle = if (dense) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
    val gap = if (dense) 4.dp else 8.dp
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // 预留至少三位数字宽度，避免常见位数变化导致布局频繁跳动。
        val numberWidth = (values.map { it?.toString() ?: "—" } + "888").maxOf {
            measurer.measure(AnnotatedString(it), style = numberStyle, softWrap = false).size.width
        }
        val labelWidth = labels.maxOf {
            measurer.measure(AnnotatedString(it), style = labelStyle, softWrap = false).size.width
        }
        val cardWidth = maxOf(numberWidth, labelWidth) + with(density) { (if (dense) 16.dp else 28.dp).roundToPx() }
        val three = constraints.hasBoundedWidth && useThreeStatisticsColumns(
            constraints.maxWidth, cardWidth, with(density) { gap.roundToPx() }
        )
        val horizontalContent = constraints.hasBoundedWidth &&
            constraints.maxWidth.toLong() >= numberWidth.toLong() + labelWidth + with(density) { 40.dp.roundToPx() }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            if (three) {
                val separators = if (!dense) Modifier else Modifier.drawBehind {
                    for (i in 1..2) {
                        val x = (size.width + gap.toPx()) * i / 3f - gap.toPx() / 2
                        drawLine(colors.onSurface.copy(alpha = .15f),
                            Offset(x, size.height * .23f), Offset(x, size.height * .77f), 1.dp.toPx())
                    }
                }
                Row(Modifier.fillMaxWidth().then(separators), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    labels.indices.forEach { i ->
                        HomeStatisticCard(labels[i], values[i], accents[i], Modifier.weight(1f),
                            animateNumbers = animateNumbers, unknownDescription = unknown, dense = dense)
                    }
                }
            } else {
                labels.indices.forEach { i ->
                    HomeStatisticCard(labels[i], values[i], accents[i], Modifier.fillMaxWidth(),
                        stacked = true, animateNumbers = animateNumbers && horizontalContent,
                        horizontalContent = horizontalContent, unknownDescription = unknown, dense = dense)
                }
            }
            if (state == HomeStatisticsState.Error || (state is HomeStatisticsState.Ready && state.refreshFailed)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (state is HomeStatisticsState.Ready) "统计更新失败，显示上次数据" else "统计加载失败", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                    if (onRetry != null) TextButton(onClick = onRetry) { Text("重试") }
                }
            }
        }
    }
}
