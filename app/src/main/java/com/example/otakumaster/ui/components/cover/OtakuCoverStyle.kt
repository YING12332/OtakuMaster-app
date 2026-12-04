package com.example.otakumaster.ui.components.cover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.text.Normalizer
import java.util.Locale

/**
 * OtakuMaster 封面展示形态。
 *
 * 同一套封面组件可以根据不同页面的布局要求，
 * 使用不同的宽高比例。
 *
 * 宽高比表示：
 *
 * width / height
 *
 * 不表示实际固定宽度或固定高度。
 */
enum class OtakuCoverFormat(
    val aspectRatio: Float
) {

    /**
     * 首页网格封面。
     *
     * 使用横向封面区域，
     * 对应首页交互草图中的卡片顶部图片。
     */
    Landscape(
        aspectRatio = 16f / 9f
    ),

    /**
     * 垂直列表封面。
     *
     * 使用较为紧凑的竖向海报比例。
     *
     * 通常放置在列表条目的左侧。
     */
    Portrait(
        aspectRatio = 3f / 4f
    ),

    /**
     * 正方形封面。
     *
     * 可用于选择器、紧凑条目、
     * 随机番剧及其他小型展示区域。
     */
    Square(
        aspectRatio = 1f
    ),

    /** 番剧详情页：独立的 2:3 海报比例，不改变首页及表单封面。 */
    DetailPortrait(aspectRatio = 2f / 3f)
}

/**
 * OtakuMaster 封面内容类型。
 *
 * 番剧与系列共用同一套封面生成规则，
 * 但允许通过附加视觉标识进行区分。
 */
enum class OtakuCoverType {

    /**
     * 单部番剧。
     */
    Anime,

    /**
     * 番剧系列。
     */
    Series
}

/**
 * 单组封面渐变配色。
 *
 * 每组配色同时包含浅色模式和深色模式。
 *
 * 封面配色仅用于作品视觉识别，
 * 不应被用于判断番剧的观看状态。
 */
@Immutable
data class OtakuCoverPalette(

    /**
     * 配色名称。
     *
     * 主要用于测试、调试及 Preview。
     */
    val name: String,

    /**
     * 浅色模式渐变起始颜色。
     */
    val lightStart: Color,

    /**
     * 浅色模式渐变结束颜色。
     */
    val lightEnd: Color,

    /**
     * 浅色模式首字符颜色。
     */
    val lightForeground: Color,

    /**
     * 深色模式渐变起始颜色。
     */
    val darkStart: Color,

    /**
     * 深色模式渐变结束颜色。
     */
    val darkEnd: Color,

    /**
     * 深色模式首字符颜色。
     */
    val darkForeground: Color
)

/**
 * 当前封面实际使用的颜色组合。
 *
 * 已经根据当前主题解析为
 * 浅色或深色模式对应的颜色。
 */
@Immutable
data class OtakuCoverColors(

    val start: Color,

    val end: Color,

    val foreground: Color
)

/**
 * OtakuMaster 公共封面配色集合。
 *
 * 设计原则：
 *
 * 1. 与品牌主色及辅助色保持协调；
 * 2. 使用柔和且具有动漫收藏氛围的颜色；
 * 3. 不依赖随机数生成配色；
 * 4. 同一稳定标识始终映射到同一组配色；
 * 5. 深浅色模式保持相同配色家族；
 * 6. 首字符具有足够的可读性；
 * 7. 不与观看状态建立直接对应关系。
 *
 * 注意：
 *
 * 如果后续需要增加新的配色，
 * 直接改变配色列表数量可能导致旧作品
 * 重新映射到其他颜色。
 *
 * 因此正式确定配色集合后，
 * 不应随意改变列表顺序及数量。
 */
object OtakuCoverPalettes {

    val all: List<OtakuCoverPalette> = listOf(

        // ---------- 01 薄荷青 ----------

        OtakuCoverPalette(
            name = "Mint",

            lightStart = Color(0xFF39C5BB),
            lightEnd = Color(0xFFBCEBE3),
            lightForeground = Color(0xFF124D48),

            darkStart = Color(0xFF205B56),
            darkEnd = Color(0xFF397F76),
            darkForeground = Color(0xFFDDF9F3)
        ),

        // ---------- 02 樱花粉 ----------

        OtakuCoverPalette(
            name = "Sakura",

            lightStart = Color(0xFFF5A9C4),
            lightEnd = Color(0xFFFCE1EC),
            lightForeground = Color(0xFF71334B),

            darkStart = Color(0xFF69394D),
            darkEnd = Color(0xFF96576F),
            darkForeground = Color(0xFFFFE6F0)
        ),

        // ---------- 03 暖杏橙 ----------

        OtakuCoverPalette(
            name = "Apricot",

            lightStart = Color(0xFFF6BB83),
            lightEnd = Color(0xFFFCE6C9),
            lightForeground = Color(0xFF704421),

            darkStart = Color(0xFF69472B),
            darkEnd = Color(0xFF93643D),
            darkForeground = Color(0xFFFFECD8)
        ),

        // ---------- 04 晴空蓝 ----------

        OtakuCoverPalette(
            name = "Sky",

            lightStart = Color(0xFF83C4EC),
            lightEnd = Color(0xFFCDE9FA),
            lightForeground = Color(0xFF285573),

            darkStart = Color(0xFF304D70),
            darkEnd = Color(0xFF486E97),
            darkForeground = Color(0xFFE1F2FF)
        ),

        // ---------- 05 薰衣草紫 ----------

        OtakuCoverPalette(
            name = "Lavender",

            lightStart = Color(0xFFB6A1E6),
            lightEnd = Color(0xFFE9DFFA),
            lightForeground = Color(0xFF514177),

            darkStart = Color(0xFF494060),
            darkEnd = Color(0xFF6D5C91),
            darkForeground = Color(0xFFF1E8FF)
        ),

        // ---------- 06 蜜桃 ----------

        OtakuCoverPalette(
            name = "Peach",

            lightStart = Color(0xFFF3AB99),
            lightEnd = Color(0xFFFADBCD),
            lightForeground = Color(0xFF733E36),

            darkStart = Color(0xFF70413A),
            darkEnd = Color(0xFF925D51),
            darkForeground = Color(0xFFFFE7DE)
        ),

        // ---------- 07 水色 ----------

        OtakuCoverPalette(
            name = "Aqua",

            lightStart = Color(0xFF78CFCF),
            lightEnd = Color(0xFFCEF1ED),
            lightForeground = Color(0xFF245758),

            darkStart = Color(0xFF285B60),
            darkEnd = Color(0xFF3D7A7E),
            darkForeground = Color(0xFFDEF8F6)
        ),

        // ---------- 08 玫瑰 ----------

        OtakuCoverPalette(
            name = "Rose",

            lightStart = Color(0xFFDF9CB7),
            lightEnd = Color(0xFFF7DCE7),
            lightForeground = Color(0xFF703A50),

            darkStart = Color(0xFF623747),
            darkEnd = Color(0xFF89536A),
            darkForeground = Color(0xFFFFE8F0)
        ),

        // ---------- 09 奶油黄 ----------

        OtakuCoverPalette(
            name = "Lemon",

            lightStart = Color(0xFFE8CE80),
            lightEnd = Color(0xFFFAF0CA),
            lightForeground = Color(0xFF655323),

            darkStart = Color(0xFF61532C),
            darkEnd = Color(0xFF867443),
            darkForeground = Color(0xFFFFF3CD)
        ),

        // ---------- 10 淡蓝紫 ----------

        OtakuCoverPalette(
            name = "Periwinkle",

            lightStart = Color(0xFFA0AFE8),
            lightEnd = Color(0xFFDEE4FA),
            lightForeground = Color(0xFF414E7A),

            darkStart = Color(0xFF404C73),
            darkEnd = Color(0xFF606E9C),
            darkForeground = Color(0xFFE9EEFF)
        ),

        // ---------- 11 抹茶绿 ----------

        OtakuCoverPalette(
            name = "Matcha",

            lightStart = Color(0xFFA4C5A1),
            lightEnd = Color(0xFFE0EED9),
            lightForeground = Color(0xFF38563A),

            darkStart = Color(0xFF3A5940),
            darkEnd = Color(0xFF597C59),
            darkForeground = Color(0xFFEAF8E4)
        ),

        // ---------- 12 晚霞 ----------

        OtakuCoverPalette(
            name = "Sunset",

            lightStart = Color(0xFFF4AEAA),
            lightEnd = Color(0xFFE6D4F3),
            lightForeground = Color(0xFF70465C),

            darkStart = Color(0xFF6C404B),
            darkEnd = Color(0xFF705D8A),
            darkForeground = Color(0xFFFFE8F4)
        )
    )
}

/**
 * 提取番剧名称用于占位封面的首个有效字符。
 *
 * 处理原则：
 *
 * 1. 跳过前导空白；
 * 2. 跳过前导标点及装饰符号；
 * 3. 优先提取 Unicode 字母或数字；
 * 4. 英文等支持大小写的字符转换为大写；
 * 5. 保留中文、日文等文字；
 * 6. 支持 UTF-16 代理对表示的补充平面字符；
 * 7. 无有效字符时返回问号。
 *
 * 例如：
 *
 * 《CLANNAD》 -> C
 * 【我推的孩子】 -> 我
 * 86－不存在的战区－ -> 8
 * Re:Zero -> R
 * けいおん！ -> け
 *
 * 注意：
 *
 * 此函数只生成用于封面显示的字符，
 * 不修改原始标题。
 */
fun extractOtakuCoverInitial(
    title: String
): String {

    // 使用 Unicode 规范化，
    // 使常见全角英数字能够获得一致的显示结果。
    //
    // 规范化仅作用于封面生成，
    // 不会写回数据库。
    val normalized = Normalizer.normalize(
        title,
        Normalizer.Form.NFKC
    )

    var index = 0

    while (index < normalized.length) {

        val codePoint =
            normalized.codePointAt(index)

        if (Character.isLetterOrDigit(codePoint)) {

            val upperCodePoint =
                Character.toUpperCase(codePoint)

            return String(
                Character.toChars(upperCodePoint)
            )
        }

        index += Character.charCount(codePoint)
    }

    return "?"
}

/**
 * 根据稳定标识计算封面渐变配色索引。
 *
 * 优先建议使用番剧或系列的 UUID。
 *
 * 这样即使修改作品标题，
 * 也不会导致其渐变颜色突然变化。
 *
 * 如果调用方尚未提供稳定 ID，
 * 可以使用作品名称作为回退。
 *
 * 不使用 abs(hashCode)，
 * 避免 Int.MIN_VALUE 无法被正常取绝对值的问题。
 */
fun calculateOtakuCoverPaletteIndex(

    stableKey: String,

    paletteCount: Int =
        OtakuCoverPalettes.all.size

): Int {

    require(paletteCount > 0) {
        "paletteCount 必须大于 0"
    }

    val normalizedKey = Normalizer.normalize(

        stableKey.trim(),

        Normalizer.Form.NFKC

    ).lowercase(Locale.ROOT)

    return Math.floorMod(
        normalizedKey.hashCode(),
        paletteCount
    )
}

/**
 * 获取指定作品对应的封面渐变配色。
 */
fun resolveOtakuCoverPalette(

    title: String,

    stableKey: String? = null,

    coverType: OtakuCoverType =
        OtakuCoverType.Anime

): OtakuCoverPalette {

    // 当没有可用的稳定 ID 时，
    // 回退至作品名称。
    val sourceKey = stableKey
        ?.takeIf { it.isNotBlank() }
        ?: title

    // 区分番剧与系列命名空间，
    // 避免不同类型的相同标识产生完全相同的映射。
    val namespacedKey =
        "${coverType.name}:$sourceKey"

    val index = calculateOtakuCoverPaletteIndex(
        stableKey = namespacedKey
    )

    return OtakuCoverPalettes.all[index]
}

/**
 * 根据当前主题获取实际封面颜色。
 *
 * 同一作品在深浅色模式下仍属于
 * 同一渐变配色家族。
 */
fun resolveOtakuCoverColors(

    palette: OtakuCoverPalette,

    darkTheme: Boolean

): OtakuCoverColors {

    return if (darkTheme) {

        OtakuCoverColors(

            start = palette.darkStart,

            end = palette.darkEnd,

            foreground = palette.darkForeground
        )

    } else {

        OtakuCoverColors(

            start = palette.lightStart,

            end = palette.lightEnd,

            foreground = palette.lightForeground
        )
    }
}