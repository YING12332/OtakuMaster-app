package com.example.otakumaster.ui.components.cover.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.components.cover.OtakuAnimeCover
import com.example.otakumaster.ui.components.cover.OtakuCoverFormat
import com.example.otakumaster.ui.components.cover.OtakuCoverPalettes
import com.example.otakumaster.ui.components.cover.OtakuCoverType
import com.example.otakumaster.ui.components.cover.resolveOtakuCoverColors
import com.example.otakumaster.ui.theme.OtakuMasterTheme

/**
 * OtakuMaster 公共封面组件专项 Preview。
 *
 * 用于检查：
 *
 * 1. 深浅色渐变配色；
 * 2. 网格及列表封面比例；
 * 3. 多语言首字符；
 * 4. 特殊 Unicode 字符；
 * 5. 不同封面尺寸；
 * 6. 系列标识；
 * 7. 系统字体放大；
 * 8. 背景装饰；
 * 9. 自定义封面内容插槽。
 *
 * 所有作品均为 Preview 示例数据，
 * 不连接数据库，不执行 Repository 查询。
 */

/**
 * Preview 专用番剧数据。
 */
private data class CoverPreviewItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: OtakuCoverType = OtakuCoverType.Anime
)

/**
 * 首页视觉检查使用的示例数据。
 */
private val previewItems = listOf(
    CoverPreviewItem(
        id = "preview-frieren",
        title = "葬送的芙莉莲",
        subtitle = "在看"
    ),
    CoverPreviewItem(
        id = "preview-clannad",
        title = "CLANNAD",
        subtitle = "想看"
    ),
    CoverPreviewItem(
        id = "preview-fate",
        title = "Fate 系列",
        subtitle = "共 6 部",
        type = OtakuCoverType.Series
    ),
    CoverPreviewItem(
        id = "preview-k-on",
        title = "けいおん！",
        subtitle = "看完"
    ),
    CoverPreviewItem(
        id = "preview-long-title",
        title = "转生之后发现自己成为了异世界的冒险者于是决定踏上寻找未知世界的漫长旅程 Re:Another World",
        subtitle = "想看"
    ),
    CoverPreviewItem(
        id = "preview-symbol",
        title = "【我推的孩子】",
        subtitle = "在看"
    )
)

/**
 * Preview 公共页面容器。
 *
 * 使用真实应用主题，
 * 而不是为封面预览单独建立另一套主题。
 */
@Composable
private fun CoverPreviewPage(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        content()
    }
}

/**
 * 展示全部渐变配色。
 *
 * 直接读取固定配色集合，避免依赖随机 ID
 * 恰好覆盖所有颜色。
 */
@Composable
private fun CoverPalettePreviewContent(
    darkTheme: Boolean
) {
    CoverPreviewPage(
        title = if (darkTheme) {
            "深色封面配色"
        } else {
            "浅色封面配色"
        }
    ) {
        OtakuCoverPalettes.all.chunked(3).forEach { palettes ->

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                palettes.forEach { palette ->

                    val colors = resolveOtakuCoverColors(
                        palette = palette,
                        darkTheme = darkTheme
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            colors.start,
                                            colors.end
                                        )
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(vertical = 22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "番",
                                color = colors.foreground,
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }

                        Text(
                            text = palette.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}

/**
 * 首页网格封面结构测试。
 *
 * 封面位于标题上方。
 * 标题统一预留两行空间。
 *
 * 此处仅为组件 Preview，
 * 不替代正式 HomeAnimeList。
 */
@Composable
private fun CoverGridPreviewCard(
    item: CoverPreviewItem,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp)
    ) {
        OtakuAnimeCover(
            title = item.title,
            stableKey = item.id,
            format = OtakuCoverFormat.Landscape,
            coverType = item.type,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(
                topStart = 15.dp,
                topEnd = 15.dp,
                bottomStart = 0.dp,
                bottomEnd = 0.dp
            ),
            animateColors = false
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 双列网格布局检查。
 */
@Composable
private fun CoverGridPreviewContent() {
    CoverPreviewPage(
        title = "番剧库 · 网格封面"
    ) {
        previewItems.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    CoverGridPreviewCard(
                        item = item,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * 垂直列表封面布局检查。
 *
 * 当前仅展示未来 OTK-10 的封面布局方向。
 */
@Composable
private fun CoverListPreviewContent() {
    CoverPreviewPage(
        title = "番剧库 · 垂直列表封面"
    ) {
        previewItems.forEach { item ->

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OtakuAnimeCover(
                        title = item.title,
                        stableKey = item.id,
                        coverType = item.type,
                        format = OtakuCoverFormat.Portrait,
                        modifier = Modifier.width(64.dp),
                        shape = RoundedCornerShape(10.dp),
                        animateColors = false
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * 首字符提取及多语言展示检查。
 */
@Composable
private fun MultilingualCoverPreviewContent() {

    val titles = listOf(
        "葬送的芙莉莲",
        "CLANNAD",
        "clannad",
        "けいおん！",
        "Re:ゼロから始める異世界生活",
        "【我推的孩子】",
        "《你的名字。》",
        "86－不存在的战区－",
        "𠮷野家",
        "ＡＮＩＭＥ",
        "   Fate/Zero",
        "★ 夏目友人帐",
        "    ",
        "★★★"
    )

    CoverPreviewPage(
        title = "多语言与 Unicode"
    ) {
        titles.forEachIndexed { index, title ->

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OtakuAnimeCover(
                    title = title,
                    stableKey = "language-preview-$index",
                    format = OtakuCoverFormat.Square,
                    modifier = Modifier.width(56.dp),
                    animateColors = false
                )

                Text(
                    text = if (title.isBlank()) {
                        "（空白标题测试）"
                    } else {
                        title
                    },
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 不同尺寸和比例检查。
 */
@Composable
private fun CoverSizePreviewContent() {
    CoverPreviewPage(
        title = "封面尺寸测试"
    ) {
        Text("正方形：24 / 40 / 64 / 96dp")

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(24, 40, 64, 96).forEach { size ->
                OtakuAnimeCover(
                    title = "芙莉莲",
                    stableKey = "same-preview-anime",
                    format = OtakuCoverFormat.Square,
                    modifier = Modifier.width(size.dp),
                    animateColors = false
                )
            }
        }

        Text("横向封面 16:9")

        OtakuAnimeCover(
            title = "芙莉莲",
            stableKey = "same-preview-anime",
            format = OtakuCoverFormat.Landscape,
            modifier = Modifier.fillMaxWidth(),
            animateColors = false
        )

        Text("竖向封面 3:4")

        OtakuAnimeCover(
            title = "芙莉莲",
            stableKey = "same-preview-anime",
            format = OtakuCoverFormat.Portrait,
            modifier = Modifier.width(96.dp),
            animateColors = false
        )
    }
}

/**
 * 系列封面标识检查。
 */
@Composable
private fun SeriesCoverPreviewContent() {
    CoverPreviewPage(
        title = "普通作品与系列"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OtakuAnimeCover(
                    title = "Fate/Zero",
                    stableKey = "preview-anime-fate",
                    coverType = OtakuCoverType.Anime,
                    modifier = Modifier.fillMaxWidth(),
                    animateColors = false
                )

                Text("普通番剧")
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OtakuAnimeCover(
                    title = "Fate 系列",
                    stableKey = "preview-series-fate",
                    coverType = OtakuCoverType.Series,
                    modifier = Modifier.fillMaxWidth(),
                    animateColors = false
                )

                Text("番剧系列")
            }
        }
    }
}

/**
 * 背景装饰开关检查。
 *
 * 使用相同稳定 ID，
 * 确保两张封面属于同一配色家族。
 */
@Composable
private fun DecorationCoverPreviewContent() {
    CoverPreviewPage(
        title = "封面装饰对比"
    ) {
        Text("启用装饰")

        OtakuAnimeCover(
            title = "夏目友人帐",
            stableKey = "preview-natsume",
            modifier = Modifier.fillMaxWidth(),
            showDecoration = true,
            animateColors = false
        )

        Text("关闭装饰")

        OtakuAnimeCover(
            title = "夏目友人帐",
            stableKey = "preview-natsume",
            modifier = Modifier.fillMaxWidth(),
            showDecoration = false,
            animateColors = false
        )
    }
}

/**
 * 自定义封面内容插槽检查。
 *
 * 此处只使用本地合成内容，
 * 不代表正式应用已经支持真实图片加载。
 */
@Composable
private fun CustomCoverPreviewContent() {
    CoverPreviewPage(
        title = "封面替换插槽"
    ) {
        Text("默认渐变占位封面")

        OtakuAnimeCover(
            title = "轻音少女",
            stableKey = "preview-custom-cover",
            modifier = Modifier.fillMaxWidth(),
            animateColors = false
        )

        Text("自定义内容")

        OtakuAnimeCover(
            title = "轻音少女",
            stableKey = "preview-custom-cover",
            modifier = Modifier.fillMaxWidth(),
            animateColors = false,
            coverContent = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFFF5A9C4),
                                    Color(0xFFB6A1E6)
                                )
                            )
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "K-ON!",
                        color = Color(0xFF514177),
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
            }
        )
    }
}

// ---------- Android Studio Preview 入口 ----------

@Preview(
    name = "01 Light Palette",
    widthDp = 390,
    heightDp = 640,
    showBackground = true
)
@Composable
private fun LightPalettePreview() {
    OtakuMasterTheme(darkTheme = false) {
        CoverPalettePreviewContent(darkTheme = false)
    }
}

@Preview(
    name = "02 Dark Palette",
    widthDp = 390,
    heightDp = 640,
    showBackground = true
)
@Composable
private fun DarkPalettePreview() {
    OtakuMasterTheme(darkTheme = true) {
        CoverPalettePreviewContent(darkTheme = true)
    }
}

@Preview(
    name = "03 Landscape Grid",
    widthDp = 390,
    heightDp = 850,
    showBackground = true
)
@Composable
private fun LandscapeGridPreview() {
    OtakuMasterTheme(darkTheme = false) {
        CoverGridPreviewContent()
    }
}

@Preview(
    name = "04 Portrait List",
    widthDp = 390,
    heightDp = 850,
    showBackground = true
)
@Composable
private fun PortraitListPreview() {
    OtakuMasterTheme(darkTheme = false) {
        CoverListPreviewContent()
    }
}

@Preview(
    name = "05 Multilingual",
    widthDp = 390,
    heightDp = 1100,
    showBackground = true
)
@Composable
private fun MultilingualPreview() {
    OtakuMasterTheme(darkTheme = false) {
        MultilingualCoverPreviewContent()
    }
}

@Preview(
    name = "06 Cover Sizes",
    widthDp = 390,
    heightDp = 650,
    showBackground = true
)
@Composable
private fun CoverSizesPreview() {
    OtakuMasterTheme(darkTheme = false) {
        CoverSizePreviewContent()
    }
}

@Preview(
    name = "07 Series Cover",
    widthDp = 390,
    heightDp = 260,
    showBackground = true
)
@Composable
private fun SeriesPreview() {
    OtakuMasterTheme(darkTheme = false) {
        SeriesCoverPreviewContent()
    }
}

@Preview(
    name = "08 Large Font",
    widthDp = 390,
    heightDp = 950,
    fontScale = 2f,
    showBackground = true
)
@Composable
private fun LargeFontCoverPreview() {
    OtakuMasterTheme(darkTheme = false) {
        CoverListPreviewContent()
    }
}

@Preview(
    name = "09 Decoration",
    widthDp = 390,
    heightDp = 650,
    showBackground = true
)
@Composable
private fun DecorationPreview() {
    OtakuMasterTheme(darkTheme = false) {
        DecorationCoverPreviewContent()
    }
}

@Preview(
    name = "10 Custom Content",
    widthDp = 390,
    heightDp = 650,
    showBackground = true
)
@Composable
private fun CustomContentPreview() {
    OtakuMasterTheme(darkTheme = false) {
        CustomCoverPreviewContent()
    }
}

@Preview(
    name = "11 Dark Grid",
    widthDp = 390,
    heightDp = 850,
    showBackground = true
)
@Composable
private fun DarkGridCoverPreview() {
    OtakuMasterTheme(darkTheme = true) {
        CoverGridPreviewContent()
    }
}

@Preview(
    name = "12 Dark List",
    widthDp = 390,
    heightDp = 850,
    showBackground = true
)
@Composable
private fun DarkListCoverPreview() {
    OtakuMasterTheme(darkTheme = true) {
        CoverListPreviewContent()
    }
}