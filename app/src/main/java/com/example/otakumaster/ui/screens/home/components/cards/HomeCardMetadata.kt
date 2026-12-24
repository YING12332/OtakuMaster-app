package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.R
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.fitHomeTags
import com.example.otakumaster.ui.screens.home.model.homeCardDetails

/** 状态始终在最前；网格仅一行，列表可另有一行标签。系列不继承成员元数据。 */
@Composable
internal fun HomeCardMetadata(sub: String, isSeries: Boolean, listMode: Boolean,
                              episode: Int?, tags: List<String>) {
    if (isSeries) {
        // R2：网格系列仍无状态胶囊，但补齐胶囊新增的纵向空间，保持同行卡片等高。
        Row(Modifier.fillMaxWidth().padding(vertical = if (listMode) 0.dp else 2.dp),
            verticalAlignment = Alignment.CenterVertically) {
            MetadataText(sub, Modifier.weight(1f))
            Spacer(Modifier.width(4.dp))
            Icon(painterResource(R.drawable.ic_series), contentDescription = "系列",
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
        }
        return
    }
    val details = remember(episode, tags, listMode) { homeCardDetails(episode, tags, listMode, false) }
    val trailing = listMode && LocalHomeGlassCards.current
    // 状态先测量；附加内容只用剩余宽度、且不能增加这一行的高度。
    // grid 的标签与集数共享同一位置，不额外创建纵向标签行。
    if (details.episodeText == null && details.inlineTags.isEmpty()) {
        Row(Modifier.fillMaxWidth().testTag("home_card_metadata"), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (trailing) Arrangement.End else Arrangement.Start) {
            HomeCardStatusCapsule(sub)
        }
    } else {
        SubcomposeLayout(Modifier.fillMaxWidth().testTag("home_card_metadata")) { constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val status = subcompose("status") { HomeCardStatusCapsule(sub) }.single().measure(loose)
            val gap = if (trailing) 6.dp.roundToPx() else 0
            val remaining = (constraints.maxWidth - status.width - gap).coerceAtLeast(0)
            val extra = if (remaining > 0 && (details.episodeText != null || details.inlineTags.isNotEmpty())) {
                subcompose("extra") {
                    HomeCardExtraRow(details.episodeText, details.inlineTags, maxTags = 2, separator = !trailing)
                }.single().measure(loose.copy(maxWidth = remaining, maxHeight = status.height))
            } else null
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else status.width + (extra?.width ?: 0)
            val height = status.height.coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, height) {
                status.placeRelative(if (trailing) width - status.width else 0, (height - status.height) / 2)
                extra?.let { it.placeRelative(if (trailing) 0 else status.width, (height - it.height) / 2) }
            }
        }
    }
    if (listMode && details.separateTags.isNotEmpty()) {
        // R2：标签独立行保持原有 4dp 间距，不受标题与状态间距调整影响。
        Spacer(Modifier.height(4.dp))
        HomeCardExtraRow(null, details.separateTags, maxTags = 3, separator = false,
            modifier = Modifier.fillMaxWidth().testTag("home_card_tags"))
    }
}

/** 状态为只读胶囊，不是分类按钮；只增加横向 padding，保持原有状态行高。 */
// 上述为 R1 规格；R2 增加纵向 padding，并缩短标题下方间距抵消网格高度。
@Composable
private fun HomeCardStatusCapsule(label: String) {
    val tab = AnimeStatusTab.entries.firstOrNull { it != AnimeStatusTab.ALL && it.label == label }
    // 沿用 R1 的实际顶部静止选中色；同一个 RGB，仅改变透明通道。
    // 未知状态使用中性前景色，避免中性表面色作为文字时不可辨认。
    // 上述是 R2 规则；R3 三种品牌状态直接共享顶部背景/文字色对，不再二次设置 alpha。
    // 弃番及未知状态由共享方法保留原来的 R2 配色。
    val palette = homeCardStatusCapsulePalette(tab)
    val glass = LocalHomeGlassCards.current
    val scheme = MaterialTheme.colorScheme
    val ink = when (tab) {
        AnimeStatusTab.WATCHING -> scheme.onPrimaryContainer
        AnimeStatusTab.PLAN -> scheme.onSecondaryContainer
        AnimeStatusTab.COMPLETED -> scheme.onTertiaryContainer
        else -> scheme.onSurface
    }
    Text(
        text = label,
        modifier = Modifier.testTag("home_card_status")
            .background(palette.background, CircleShape)
            .then(if (glass) Modifier.border(.6.dp, ink.copy(alpha = .18f), CircleShape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.bodySmall,
        color = if (glass) ink else palette.foreground,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun MetadataText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
        softWrap = false, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TagChip(text: String) {
    // 无纵向 padding，采用与状态相同的字体行高；不引入额外卡片高度。
    MetadataText(text, Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh,
        RoundedCornerShape(6.dp)).padding(horizontal = 3.dp))
}

/** 实测文本尺寸（含字体缩放、标签边距），而非按字符数猜测；只放置能容纳的标签。 */
@Composable
private fun HomeCardExtraRow(episodeText: String?, tags: List<String>, maxTags: Int,
                             separator: Boolean, modifier: Modifier = Modifier) {
    SubcomposeLayout(modifier) { constraints ->
        val gap = 4.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val prefix = if (separator) subcompose("separator") { MetadataText("·") }
            .single().measure(loose) else null
        val prefixWidth = if (prefix == null) 0 else prefix.width + gap * 2
        val available = (constraints.maxWidth - prefixWidth).coerceAtLeast(0)
        // 极窄时保留完整状态，不出现孤立分隔符或只有边距的标签。
        val minimum = (20.dp * fontScale.coerceAtLeast(1f)).roundToPx()
        val content = ArrayList<Placeable>(maxTags + 1)
        if (available >= minimum) {
            val bounded = loose.copy(maxWidth = available)
            if (episodeText != null) {
                content.add(subcompose("episode") { MetadataText(episodeText) }.single().measure(bounded))
            } else {
                val candidates = tags.take(maxTags).mapIndexed { index, text ->
                    subcompose("tag-$index") { TagChip(text) }.single().measure(bounded)
                }
                var overflow: Placeable? = null
                val fit = fitHomeTags(candidates.map { it.width }, tags.size, available, gap) { count ->
                    subcompose("overflow-$count") { MetadataText("+$count") }.single().measure(bounded)
                        .also { overflow = it }.width
                }
                content.addAll(candidates.take(fit.visibleCount))
                if (fit.overflowCount > 0) overflow?.let(content::add)
            }
        }
        if (content.isEmpty()) {
            layout(constraints.minWidth, constraints.minHeight) { }
        } else {
            val used = prefixWidth + content.sumOf { it.width } + gap * (content.size - 1)
            val width = used.coerceIn(constraints.minWidth, constraints.maxWidth)
            val height = maxOf(prefix?.height ?: 0, content.maxOf { it.height })
                .coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, height) {
                var x = 0
                if (prefix != null) {
                    x += gap
                    prefix.placeRelative(x, (height - prefix.height) / 2)
                    x += prefix.width + gap
                }
                content.forEach { item ->
                    item.placeRelative(x, (height - item.height) / 2)
                    x += item.width + gap
                }
            }
        }
    }
}
