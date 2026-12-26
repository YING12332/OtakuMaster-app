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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.model.HomeStatisticsState

@Composable
fun HomeTopRegion(
    statistics: HomeStatisticsState,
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
    // 背景和正文是同级节点。仅记录卡片底图、玻璃与装饰，避免子按钮读到原始壁纸或自身。
    val cardSurface = if (source != null) rememberGlassSource() else null
    // 保留常规字号的头部空间。窄窗口或大字体时由真实内容撑高，不额外组合隐藏卡片。
    Box(modifier.fillMaxWidth().heightIn(min = if (compact) 144.dp else 175.dp)
        .testTag("home_top_region"), contentAlignment = Alignment.Center) {
        val record = if (cardSurface != null) Modifier.layerBackdrop(cardSurface) else Modifier
        Box(Modifier.matchParentSize().testTag("home_space_card").then(record)) {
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
        CompositionLocalProvider(LocalGlassSource provides cardSurface) {
            HomeCompactSpaceContent(statistics, compact, onRetryStatistics, headerAction)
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
            Row(Modifier.fillMaxWidth().heightIn(min = if (compact) 144.dp else 177.dp)
                .padding(horizontal = padding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                identity(Modifier.weight(2f))
                HomeStatisticsRow(statistics, Modifier.weight(3f), onRetry = onRetryStatistics, dense = true)
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = padding, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                identity(Modifier.fillMaxWidth())
                HomeStatisticsRow(statistics, onRetry = onRetryStatistics, dense = true)
            }
        }
    }
}
