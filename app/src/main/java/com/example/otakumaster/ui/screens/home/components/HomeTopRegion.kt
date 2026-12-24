package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import com.example.otakumaster.ui.screens.home.layout.LocalHomeWallpaperSource
import com.example.otakumaster.ui.screens.home.layout.LocalHasHomeWallpaper
import androidx.compose.runtime.CompositionLocalProvider
import com.example.otakumaster.ui.glass.*
import com.kyant.backdrop.backdrops.layerBackdrop

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.layout.resolveHomeTopRegionBudget
import com.example.otakumaster.ui.screens.home.model.HomeStatisticsState
import com.example.otakumaster.ui.screens.home.model.HomeView

/**
 * G-R1：卡片 + 可选滑块为同一个可滚动项目，搜索栏的初始 Y 不因启用滑块而下移。
 * 旧 HomeSpaceHeader 在相同宽度/字体/统计状态下仅用于测量原高度，不放置、不提供交互。
 * 两种模式使用同一个实测预算；开启滑块时从卡片高度扣除实际滑块高度和间隔。
 * 不硬编码用户举例的 50dp，也不把字体或 48dp 操作触点强行压小。
 */
@Composable
fun HomeTopRegion(
    statistics: HomeStatisticsState,
    selectedView: HomeView,
    onViewChange: (HomeView) -> Unit,
    showViewSwitcher: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onRetryStatistics: (() -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    showDecoration: Boolean = true
) {
    val hasWallpaper = LocalHasHomeWallpaper.current
    val illustration = if (hasWallpaper) null else rememberGlassSource()
    val source = when {
        LocalGlassQuality.current == GlassQuality.Off -> null
        hasWallpaper -> LocalHomeWallpaperSource.current
        else -> illustration
    }
    SubcomposeLayout(modifier.fillMaxWidth().testTag("home_top_region")) { constraints ->
        require(constraints.hasBoundedWidth) { "首页头部需要有限宽度" }
        val width = constraints.maxWidth
        val loose = Constraints(minWidth = width, maxWidth = width)
        val gap = 4.dp.roundToPx()
        // 只测量历史无滑块版的实际高度，不在页面内绘制第二份卡片。
        val reference = subcompose("legacy_measurement") {
            HomeSpaceHeader(statistics, modifier = Modifier.clearAndSetSemantics {},
                compact = compact, onRetryStatistics = if (onRetryStatistics != null) ({}) else null,
                animateNumbers = false, showDecoration = false)
        }.single().measure(loose)
        // 未开放回忆也测量滑块所需空间；不放置该节点，不暴露入口。
        val switcher = subcompose("view_switcher") {
            HomeViewSwitcher(selectedView, if (showViewSwitcher) onViewChange else ({}),
                modifier = if (showViewSwitcher) Modifier else Modifier.clearAndSetSemantics {})
        }.single().measure(loose)
        val body = subcompose("compact_body") {
            CompositionLocalProvider(LocalGlassSource provides source) {
                HomeCompactSpaceContent(statistics, compact, onRetryStatistics, headerAction)
            }
        }.single().measure(loose)
        val budget = resolveHomeTopRegionBudget(reference.height, body.height, switcher.height, gap, showViewSwitcher)
        val background = subcompose("visible_background") {
            Box(Modifier.fillMaxSize().testTag("home_space_card")) {
                val colors = MaterialTheme.colorScheme
                val shape = RoundedCornerShape(24.dp)
                if (!hasWallpaper) {
                    val sample = if (illustration == null) Modifier else Modifier.layerBackdrop(illustration)
                    HomeSpaceDecoration(Modifier.fillMaxSize().then(sample), showDecoration) {}
                } else if (source == null) {
                    Box(Modifier.matchParentSize().background(colors.surface, shape)
                        .border(1.dp, colors.outlineVariant.copy(alpha = .5f), shape))
                }
                if (source != null) CompositionLocalProvider(LocalGlassSource provides source) {
                    OtakuGlassSurface(Modifier.fillMaxSize(), shape = shape,
                        style = if (hasWallpaper) GlassStyle.Regular else GlassStyle.Clear) {
                        // 保持标题与统计数字可读，留出中间的透光区域。
                        if (hasWallpaper) Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                            listOf(colors.surface.copy(alpha = .46f), colors.surface.copy(alpha = .26f),
                                colors.surface.copy(alpha = .56f))), shape))
                    }
                }
                if (showDecoration && !hasWallpaper) HomeSkyDetails(Modifier.matchParentSize())
            }
        }.single().measure(Constraints.fixed(width, budget.cardHeight))
        // 在 LazyColumn 的普通 item 中自然测量，不挤压下方 stickyHeader 或内容区域。
        layout(width, budget.totalHeight) {
            background.placeRelative(0, 0)
            body.placeRelative(0, (budget.cardHeight - body.height) / 2)
            if (showViewSwitcher) switcher.placeRelative(0, budget.cardHeight + gap)
        }
    }
}

/** 紧凑内容：减少头像、留白、数字字号及间隔，不缩放系统字体。 */
@Composable
private fun HomeCompactSpaceContent(
    statistics: HomeStatisticsState,
    compact: Boolean,
    onRetryStatistics: (() -> Unit)?,
    headerAction: (@Composable () -> Unit)?
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val padding = minOf(16.dp, maxWidth / 18f)
        // 横屏/宽屏优先把身份与统计横向合并，尽可能在旧的紧凑高度预算内腾出滑块空间。
        val wideInline = maxWidth >= 620.dp * scale
        val identityWidth = if (wideInline) (maxWidth - padding * 2f - 8.dp) * .4f else maxWidth - padding * 2f
        val showAvatar = identityWidth >= 240.dp * scale
        val actionInline = identityWidth >= 220.dp * scale
        val identity: @Composable (Modifier) -> Unit = { identityModifier ->
            Column(identityModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showAvatar) {
                        if (LocalGlassSource.current == null) HomeSpaceAvatar(avatarSize = 44.dp)
                        else OtakuGlassSurface(shape = CircleShape, style = GlassStyle.Clear) {
                            HomeSpaceAvatar(Modifier.padding(3.dp), avatarSize = 44.dp)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("我的空间", Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val subtitle = when {
                            statistics == HomeStatisticsState.Loading -> "统计加载中…"
                            statistics == HomeStatisticsState.Error -> "统计尚未取得"
                            !compact -> "记录我的动漫旅程"
                            else -> null
                        }
                        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                    if (actionInline && headerAction != null) headerAction()
                }
                if (!actionInline && headerAction != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { headerAction() }
                }
            }
        }
        if (wideInline) {
            Row(Modifier.fillMaxWidth().padding(horizontal = padding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                identity(Modifier.weight(2f))
                HomeStatisticsRow(statistics, Modifier.weight(3f), onRetry = onRetryStatistics, dense = true)
            }
        } else {
            // 这里只保留最小留白，其余由父布局在原卡片高度内居中分配，给视图滑块留足空间。
            Column(Modifier.fillMaxWidth().padding(horizontal = padding, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                identity(Modifier.fillMaxWidth())
                HomeStatisticsRow(statistics, onRetry = onRetryStatistics, dense = true)
            }
        }
    }
}
