package com.example.otakumaster.ui.screens.home.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.otakumaster.ui.theme.OtakuTheme
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.otakumaster.core.search.SearchRange

/** E：原文 UTF-16 区间由搜索核心提供，封面、两行标题及长按复制仍使用原标题。 */
internal fun homeHighlightedTitle(title: String, ranges: List<SearchRange>, color: Color): AnnotatedString =
    buildAnnotatedString {
        append(title)
        ranges.forEach { range ->
            // 核心已保证完整字素；防止外部/预览错误区间越界或截断代理对。
            if (range.start < range.endExclusive && range.endExclusive <= title.length &&
                !title[range.start].isLowSurrogate() &&
                !title[range.endExclusive - 1].isHighSurrogate()) {
                addStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold), range.start, range.endExclusive)
            }
        }
    }

@Composable
internal fun HomeSearchHighlightedText(title: String, ranges: List<SearchRange>,
                                       minLines: Int = 2, maxLines: Int = 2) {
    // 品牌前景色继承 OTK-08；在卡片上不足 4.5:1 时向正文色靠拢，不修改全局主题。
    val brand = OtakuTheme.primaryForeground
    val background = MaterialTheme.colorScheme.surfaceContainerLow
    val foreground = MaterialTheme.colorScheme.onSurface
    val color = remember(brand, background, foreground) {
        fun contrast(a: Color, b: Color): Float {
            val x = a.luminance(); val y = b.luminance()
            return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
        }
        (0..20).asSequence().map { lerp(brand, foreground, it / 20f) }
            .firstOrNull { contrast(it, background) >= 4.5f } ?: foreground
    }
    // OTK-10：默认保持网格两行；列表由调用方传入 1..3 行，原文高亮不变。
    val text = remember(title, ranges, color) { homeHighlightedTitle(title, ranges, color) }
    Text(text = text, style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface, minLines = minLines, maxLines = maxLines,
        overflow = TextOverflow.Ellipsis)
}
