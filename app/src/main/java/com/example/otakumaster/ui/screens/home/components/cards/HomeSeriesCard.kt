package com.example.otakumaster.ui.screens.home.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.R
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.search.HomeSearchItem
import com.example.otakumaster.ui.screens.home.search.HomeSeriesDistribution

/** 详情按钮与主体点击独立；箭头仅指示当前展开状态。 */
@Composable
internal fun HomeSeriesCardActions(
    expanded: Boolean,
    enabled: Boolean,
    onDetail: () -> Unit,
    showArrow: Boolean = true
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        // OTK-11 R1：列表模式保留箭头，网格模式将箭头移至信息行。
        if (showArrow) {
            HomeSeriesExpansionArrow(expanded)
        }

        IconButton(
            onClick = onDetail,
            enabled = enabled,
            modifier = Modifier.testTag("home_series_detail")
        ) {
            Icon(
                painterResource(R.drawable.ic_series),
                contentDescription = "系列详情",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** 折叠卡片仍只占原信息行，窄屏优先保留数量。 */
@Composable
internal fun HomeSeriesCardSummary(
    series: HomeSearchItem.Series,
    listMode: Boolean,
    expanded: Boolean? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (listMode) 0.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = series.countLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(2f)
        )

        Spacer(Modifier.width(4.dp))

        HomeSeriesDistributionBar(
            distribution = series.distribution,
            modifier = Modifier.weight(1f)
        )

        // OTK-11 R1：网格模式在状态分布条右侧显示展开箭头。
        if (!listMode && expanded != null) {
            Spacer(Modifier.width(4.dp))

            HomeSeriesExpansionArrow(expanded)
        }
    }
}

private fun HomeSeriesDistribution.counts() = listOf(
    AnimeStatusTab.PLAN to plan, AnimeStatusTab.WATCHING to watching,
    AnimeStatusTab.COMPLETED to completed, AnimeStatusTab.DROPPED to dropped, null to unknown)

@Composable
internal fun HomeSeriesDistributionBar(distribution: HomeSeriesDistribution, modifier: Modifier = Modifier) {
    Row(modifier.height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        for ((tab, count) in distribution.counts()) if (count > 0) {
            val color = if (tab == null) MaterialTheme.colorScheme.onSurfaceVariant
                else homeStatusCapsulePalette(tab).background.copy(alpha = 1f)
            Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeSeriesPanelHeader(series: HomeSearchItem.Series, enabled: Boolean,
                                  onDetail: () -> Unit, onCollapse: () -> Unit, notchFraction: Float = .5f) {
    Column(Modifier.fillMaxWidth().testTag("home_series_panel_${series.seriesId}")) {
        val surface = MaterialTheme.colorScheme.surfaceContainerLow
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val x = size.width * (if (rtl) 1f - notchFraction else notchFraction).coerceIn(.05f, .95f)
            val half = minOf(7.dp.toPx(), size.width / 2f)
            drawPath(Path().apply { moveTo(x, 0f); lineTo(x + half, size.height); lineTo(x - half, size.height); close() }, surface)
        }
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow,
            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).padding(10.dp)) {
            Text("${series.seriesName} · 全部成员", style = MaterialTheme.typography.titleSmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("当前匹配 ${series.count} 部 / 共 ${series.totalCount} 部", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            HomeSeriesDistributionBar(series.distribution, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((tab, count) in series.distribution.counts()) if (count > 0) {
                    val palette = homeCardStatusCapsulePalette(tab)
                    Text("${tab?.label ?: "未知"} $count", Modifier.background(palette.background, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp), color = palette.foreground,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDetail, enabled = enabled) { Text("系列详情") }
                TextButton(onClick = onCollapse, enabled = enabled,
                    modifier = Modifier.testTag("home_series_collapse_${series.seriesId}")) { Text("收起") }
            }
        }
    }
}

/** OTK-11 R1：独立展开箭头，供网格信息行及列表操作区复用。 */
@Composable
private fun HomeSeriesExpansionArrow(
    expanded: Boolean
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "series_arrow"
    )

    Icon(
        imageVector = Icons.Filled.KeyboardArrowDown,
        contentDescription = if (expanded) "已展开" else "已收起",
        modifier = Modifier
            .size(18.dp)
            .rotate(rotation),
        tint = MaterialTheme.colorScheme.onSurface
    )
}
