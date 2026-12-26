package com.example.otakumaster.ui.screens.home.components

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import com.example.otakumaster.ui.glass.LocalAnimations
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.glass.GlassStyle
import com.example.otakumaster.ui.glass.LocalGlassQuality
import com.example.otakumaster.ui.glass.glassFinish
import com.example.otakumaster.ui.glass.glassMaterial
import com.example.otakumaster.ui.screens.home.layout.LocalHomeWallpaperSource
import com.example.otakumaster.ui.screens.home.layout.LocalHasHomeWallpaper
import com.example.otakumaster.core.search.SearchRange
import com.example.otakumaster.ui.components.cover.OtakuAnimeCover
import com.example.otakumaster.ui.components.cover.OtakuCoverFormat
import com.example.otakumaster.ui.components.cover.OtakuCoverType
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.utils.CopyToClipboard.copyTextToClipboard
import com.example.otakumaster.ui.screens.home.search.HomeSearchItem

/**
 * 同一网格内统一两行标题与一行状态空间，不按原始标题长度增高。
 * 通过 minLines 预留实际字体行高，避免固定海报比例裁切大字体。
 * 长按仍复制完整标题；省略仅影响显示。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeTextCard(
    title: String,
    stableKey: String,
    sub: String,
    isSeries: Boolean,
    onClick: () -> Unit,
    context: Context,
    displayMode: HomeLibraryDisplayMode = HomeLibraryDisplayMode.Grid,
    highlights: List<SearchRange> = emptyList(),
    enabled: Boolean = true,
    episode: Int? = null,
    tags: List<String> = emptyList(),
    seriesInfo: HomeSearchItem.Series? = null,
    expanded: Boolean = false,
    onSeriesDetail: (() -> Unit)? = null
) {
    val interactionSource = remember(stableKey, isSeries) { MutableInteractionSource() }
    val glass = LocalHomeGlassCards.current
    val scheme = MaterialTheme.colorScheme
    val radius = if (glass) 22.dp else 15.dp
    val shape = RoundedCornerShape(radius)
    val wallpaper = if (glass && LocalHasHomeWallpaper.current) LocalHomeWallpaperSource.current else null
    val material = glassMaterial(GlassStyle.Regular, LocalGlassQuality.current)
    // 纯色背景保留轻量高光。选图后，各卡片从同一张固定壁纸采样，不采样列表自身。
    val finish = if (glass) {
        val pressed by interactionSource.collectIsPressedAsState()
        val scale = animateFloatAsState(if (pressed && LocalAnimations.current) .974f else 1f, label = "homeCardPress")
        val rim = remember(scheme) {
            Brush.linearGradient(listOf(Color.White.copy(alpha = .58f),
                scheme.outlineVariant.copy(alpha = .3f), scheme.primary.copy(alpha = .16f)))
        }
        val motion = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        if (wallpaper != null) motion
        else motion.border(material.highlightWidth, rim, shape)
    } else Modifier.shadow(1.dp, shape, clip = false)
    // 随机弹窗提供固定卡槽，最小高度也要传给可点击的卡片。普通列表仍按内容测量。
    Box(Modifier.fillMaxWidth().then(finish), propagateMinConstraints = true) {
        if (wallpaper != null) {
            val moving = LocalCardMotion.current
            // 只替换动态帧的背景绘制。封面、文字、尺寸和手势无需重组，停止后恢复用户的玻璃参数。
            Box(Modifier.matchParentSize().drawWithContent {
                if (moving?.value == true) {
                    val corner = CornerRadius(radius.toPx())
                    drawRoundRect(material.tint.copy(alpha = (material.tint.alpha + .14f).coerceAtMost(1f)),
                        cornerRadius = corner)
                    if (material.highlightWidth.value > 0f) drawRoundRect(
                        Color.White.copy(alpha = .46f * material.highlightAlpha.coerceIn(0f, 1f)),
                        cornerRadius = corner,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(material.highlightWidth.toPx()))
                } else drawContent()
            }.glassFinish(wallpaper, GlassStyle.Regular, shape))
        }
        ElevatedCard(
            shape = shape,
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = when {
                    !glass -> scheme.surface
                    wallpaper != null -> scheme.surface.copy(alpha = .36f)
                    else -> scheme.surface.copy(alpha = (.66f + material.tint.alpha / 3f).coerceAtMost(1f))
                },
                contentColor = scheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
                .then(if (expanded) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier)
                .testTag("home_item_${if (isSeries) "series" else "anime"}_$stableKey")
                // 原方案：.clickable { onClick() }；保留 combinedClickable 以支持长按复制。
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onLongClick = { if (title.isNotBlank()) copyTextToClipboard(context, title) },
                    onClick = onClick
                )
        ) {
            if (displayMode == HomeLibraryDisplayMode.List) {
                // G-R1：垂直列表每行一项，左侧 3:4 封面，右侧两行标题及状态；极窄时缩小装饰封面。
                // OTK-10：右侧标题改为最多三行，状态/集数同行，标签独立单行。
                // OTK-10 R5：缩小封面与卡片纵向内边距，提升列表信息密度。
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val coverWidth = minOf(48.dp, maxWidth * .30f)
                    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        OtakuAnimeCover(title = title, stableKey = stableKey, animateColors = false,
                            format = OtakuCoverFormat.Portrait,
                            coverType = if (isSeries) OtakuCoverType.Series else OtakuCoverType.Anime,
                            modifier = Modifier.width(coverWidth), shape = RoundedCornerShape(if (glass) 14.dp else 10.dp))
                        HomeCardInformation(title, sub, isSeries, Modifier.weight(1f), compact = true, highlights = highlights, episode = episode, tags = tags, seriesInfo = seriesInfo)
                        if (onSeriesDetail != null) HomeSeriesCardActions(expanded, enabled, onSeriesDetail)
                    }
                }
            } else {
                // 顶部封面：统一 16:9 比例，使用作品 ID 保持渐变配色稳定。
                // 首字符由公共组件提取；不依赖网络图片，也不修改原始名称。
                Box(Modifier.fillMaxWidth()) {
                    OtakuAnimeCover(
                        title = title,
                        stableKey = stableKey,
                        animateColors = false,
                        format = OtakuCoverFormat.Landscape,
                        coverType = if (isSeries)
                            OtakuCoverType.Series
                        else
                            OtakuCoverType.Anime,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(
                            topStart = radius,
                            topEnd = radius,
                            bottomStart = 0.dp,
                            bottomEnd = 0.dp
                        ),
                        // OTK-11 R1：存在独立系列详情按钮时，
                        // 隐藏封面自带的系列角标，避免图标重复及错位。
                        showSeriesIndicator = onSeriesDetail == null
                    )

                    if (onSeriesDetail != null) {
                        Box(Modifier.matchParentSize()) {
                            Box(Modifier.align(Alignment.TopEnd)) {
                                HomeSeriesCardActions(
                                    expanded = expanded,
                                    enabled = enabled,
                                    onDetail = onSeriesDetail,
                                    // OTK-11 R1：网格封面仅保留系列详情图标。
                                    showArrow = false
                                )
                            }
                        }
                    }
                }

                HomeCardInformation(
                    title = title,
                    sub = sub,
                    isSeries = isSeries,
                    modifier = Modifier.fillMaxWidth().then(if (glass) Modifier.background(
                        Brush.verticalGradient(listOf(scheme.surfaceContainerLow.copy(alpha = .24f), scheme.surface.copy(alpha = .36f)))
                    ) else Modifier),
                    highlights = highlights,
                    episode = episode,
                    tags = tags,
                    seriesInfo = seriesInfo,
                    // OTK-11 R1：将展开状态传递到底部系列信息行。
                    seriesExpanded = if (onSeriesDetail != null) expanded else null
                )
            }
        }
    }
}

@Composable
private fun HomeCardInformation(
    title: String,
    sub: String,
    isSeries: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    highlights: List<SearchRange> = emptyList(),
    episode: Int? = null,
    tags: List<String> = emptyList(),
    seriesInfo: HomeSearchItem.Series? = null,
    seriesExpanded: Boolean? = null
) {
    // 封面与信息区独立布局，长标题不会挤压封面。
    // OTK-10 R5：列表模式缩小信息区域内边距，网格模式保持原有尺寸。
    Column(
        modifier = modifier.padding(
            horizontal = if (compact) 10.dp else 12.dp,
            vertical = if (compact) 4.dp else 12.dp
        )
    ) {
        val minTitleLines = if (compact) 1 else 2
        val maxTitleLines = if (compact) 3 else 2

        if (highlights.isNotEmpty()) {
            HomeSearchHighlightedText(
                title,
                highlights,
                minTitleLines,
                maxTitleLines
            )
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                minLines = minTitleLines,
                maxLines = maxTitleLines,
                overflow = TextOverflow.Ellipsis
            )
        }

        // R2：网格 10→6dp，抵消状态胶囊增加的上下各 2dp；
        // 列表 4→2dp，系列列表没有胶囊，保留原有 4dp。
        // 独立标签行的间距由 HomeCardMetadata 保持为 4dp。
        Spacer(
            Modifier.height(
                if (compact) {
                    if (isSeries) 4.dp else 2.dp
                } else {
                    6.dp
                }
            )
        )

        if (seriesInfo != null) {
            // OTK-11 R1：网格系列信息行同时负责展示展开箭头。
            HomeSeriesCardSummary(
                series = seriesInfo,
                listMode = compact,
                expanded = seriesExpanded
            )
        } else {
            HomeCardMetadata(
                sub,
                isSeries,
                compact,
                episode,
                tags
            )
        }
    }
}
