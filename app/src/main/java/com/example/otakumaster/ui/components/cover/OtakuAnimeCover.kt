package com.example.otakumaster.ui.components.cover

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * OtakuMaster 通用番剧及系列封面。
 *
 * 当前阶段不依赖：
 *
 * 1. 网络图片；
 * 2. 图片加载框架；
 * 3. 用户提供的封面文件；
 * 4. 数据库存储的封面字段；
 * 5. 服务器封面 API。
 *
 * 当前使用：
 *
 * 稳定渐变背景
 * +
 * 作品名称首个有效字符
 *
 * 生成具有独立视觉识别能力的占位封面。
 *
 * 支持：
 *
 * 1. 横向网格封面；
 * 2. 竖向列表封面；
 * 3. 正方形封面；
 * 4. 深浅色主题；
 * 5. 系列封面；
 * 6. Unicode 首字符；
 * 7. 根据实际封面尺寸调整文字；
 * 8. 主题切换颜色过渡；
 * 9. 未来真实封面内容替换。
 *
 * 封面只负责视觉展示。
 *
 * 不负责：
 *
 * - 详情页面导航；
 * - 长按复制；
 * - 番剧状态修改；
 * - 图片下载；
 * - 图片缓存；
 * - 作品数据查询。
 *
 * 点击、长按及其他业务操作由调用方处理。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OtakuAnimeCover(

    /**
     * 番剧或系列完整名称。
     */
    title: String,

    /**
     * 外部布局 Modifier。
     *
     * 调用方应提供明确的宽度约束。
     *
     * 例如：
     *
     * Modifier.fillMaxWidth()
     *
     * 或：
     *
     * Modifier.width(72.dp)
     */
    modifier: Modifier = Modifier,

    /**
     * 作品稳定标识。
     *
     * 正式业务优先传入作品 UUID，
     * 使修改名称后仍保持原有封面颜色。
     *
     * 没有 ID 时回退至标题。
     */
    stableKey: String? = null,

    /**
     * 封面展示形态。
     */
    format: OtakuCoverFormat =
        OtakuCoverFormat.Landscape,

    /**
     * 封面类型。
     */
    coverType: OtakuCoverType =
        OtakuCoverType.Anime,

    /**
     * 封面裁剪形状。
     *
     * 网格卡片顶部封面可以由调用方传入
     * 仅顶部具有圆角的形状。
     */
    shape: Shape = RoundedCornerShape(12.dp),

    /**
     * 是否显示轻量背景装饰。
     *
     * 关闭后仅保留渐变背景及首字符。
     */
    showDecoration: Boolean = true,

    /**
     * 是否显示系列标识。
     *
     * 仅在 Series 类型下有效。
     */
    showSeriesIndicator: Boolean = true,

    /**
     * 是否启用颜色过渡动画。
     *
     * 动画只在目标配色变化时执行，
     * 不持续运行。
     */
    animateColors: Boolean = true,

    /**
     * 当前是否为深色主题。
     *
     * 默认根据当前 MaterialTheme 背景颜色判断，
     * 而不是仅依赖系统深色模式。
     *
     * 因此应用内部强制浅色或深色主题时，
     * 仍然可以正确选择封面配色。
     */
    darkTheme: Boolean =
        MaterialTheme.colorScheme.background.luminance() < 0.5f,

    /**
     * 可选真实封面内容。
     *
     * 当前正式业务保持 null，
     * 使用本地渐变占位封面。
     *
     * 未来拥有真实封面资源后，
     * 可以在不改变封面布局的情况下
     * 通过该插槽替换占位内容。
     *
     * 图片加载、失败及回退状态
     * 由调用方负责。
     */
    coverContent: (@Composable () -> Unit)? = null

) {

    // ---------- 首字符生成 ----------

    val initial = remember(title) {

        extractOtakuCoverInitial(
            title = title
        )
    }

    // ---------- 稳定配色 ----------

    val palette = remember(

        title,

        stableKey,

        coverType

    ) {

        resolveOtakuCoverPalette(

            title = title,

            stableKey = stableKey,

            coverType = coverType
        )
    }

    val targetColors = remember(

        palette,

        darkTheme

    ) {

        resolveOtakuCoverColors(

            palette = palette,

            darkTheme = darkTheme
        )
    }

    // ---------- 颜色过渡 ----------

    val animationDuration = if (animateColors) {

        240

    } else {

        0
    }

    val startColor by animateColorAsState(

        targetValue = targetColors.start,

        animationSpec = tween(
            durationMillis = animationDuration
        ),

        label = "OtakuCoverStartColor"
    )

    val endColor by animateColorAsState(

        targetValue = targetColors.end,

        animationSpec = tween(
            durationMillis = animationDuration
        ),

        label = "OtakuCoverEndColor"
    )

    val foregroundColor by animateColorAsState(

        targetValue = targetColors.foreground,

        animationSpec = tween(
            durationMillis = animationDuration
        ),

        label = "OtakuCoverForegroundColor"
    )

    val gradient = remember(

        startColor,

        endColor

    ) {

        Brush.linearGradient(

            colors = listOf(

                startColor,

                endColor
            )
        )
    }

    // ---------- 封面布局 ----------

    BoxWithConstraints(

        modifier = modifier

            // 封面比例由展示形态决定。
            //
            // 网格使用横向比例，
            // 垂直列表使用竖向比例。
            .aspectRatio(
                ratio = format.aspectRatio
            )

            .clip(shape)

            .background(gradient)

            // 封面属于作品的辅助视觉信息。
            //
            // 父级番剧卡片已经展示完整标题，
            // 不需要 TalkBack 再重复朗读首字符。
            .clearAndSetSemantics { },

        contentAlignment = Alignment.Center

    ) {

        // 未来真实封面内容存在时，
        // 使用真实封面替换当前占位内容。
        //
        // 封面尺寸、比例、外部形状保持不变。
        if (coverContent != null) {

            Box(

                modifier = Modifier.fillMaxSize(),

                contentAlignment = Alignment.Center

            ) {

                coverContent()
            }

        } else {

            // 根据实际封面尺寸计算首字符。
            //
            // 使用较短边作为计算基准，
            // 避免横向封面使用过大的文字。
            val shortSide = minOf(

                maxWidth,

                maxHeight
            )

            // 文字基础尺寸约占封面短边的 45%。
            //
            // 最大值限制为 72.dp，
            // 避免平板大尺寸封面出现夸张文字。
            //
            // 极小封面允许继续缩小，
            // 不强制设置会导致文字越界的最小字号。
            val initialTextSize = calculateCoverTextSize(
                shortSide = shortSide
            )

            val density = LocalDensity.current

            // 首字符属于封面视觉图案，
            // 而不是作品的实际信息文字。
            //
            // 使用 dp 转 sp 的方式使其始终适应封面。
            //
            // 作品标题、状态及其他真实文本
            // 仍然应正常响应系统字体缩放。
            val initialFontSize = with(density) {

                initialTextSize.toSp()
            }

            // ---------- 柔和背景装饰 ----------

            if (showDecoration) {

                OtakuCoverDecoration(

                    modifier = Modifier.fillMaxSize(),

                    darkTheme = darkTheme
                )
            }

            // ---------- 中央首字符 ----------

            Text(

                text = initial,

                modifier = Modifier.padding(

                    horizontal = 4.dp,

                    vertical = 2.dp
                ),

                color = foregroundColor,

                fontSize = initialFontSize,

                // 单字符装饰不需要继承
                // 普通段落较大的默认行高。
                lineHeight = initialFontSize * 1.2f,

                fontWeight = FontWeight.SemiBold,

                letterSpacing = 0.sp,

                textAlign = TextAlign.Center,

                maxLines = 1,

                softWrap = false,

                overflow = TextOverflow.Clip
            )
        }

        // ---------- 系列附加标识 ----------

        // 普通番剧不显示此标识。
        //
        // 系列封面右上角使用轻量叠层图案，
        // 区分单部作品与系列集合。
        //
        // 不使用额外的图片资源。
        if (

            coverType == OtakuCoverType.Series &&
            showSeriesIndicator

        ) {

            val indicatorSize = minOf(

                maxWidth * 0.25f,

                maxHeight * 0.25f,

                24.dp
            )

            if (indicatorSize >= 10.dp) {

                OtakuSeriesCoverIndicator(

                    modifier = Modifier

                        .align(Alignment.TopEnd)

                        .padding(6.dp),

                    indicatorSize = indicatorSize,

                    foregroundColor = foregroundColor
                )
            }
        }
    }
}

/**
 * 根据封面实际短边计算首字符尺寸。
 *
 * 此尺寸属于封面装饰图案，
 * 不代表实际标题或状态文字字号。
 */
private fun calculateCoverTextSize(

    shortSide: Dp

): Dp {

    if (

        !shortSide.value.isFinite() ||
        shortSide.value <= 0f

    ) {

        return 0.dp
    }

    return minOf(

        shortSide * 0.45f,

        72.dp
    )
}

/**
 * 封面背景轻量装饰。
 *
 * 使用少量半透明圆形，
 * 为普通线性渐变增加一定层次。
 *
 * 不使用位图、不使用外部图片，
 * 不启动持续动画。
 *
 * 所有超出封面边界的装饰
 * 由外层 clip 自动裁剪。
 */
@Composable
private fun OtakuCoverDecoration(

    modifier: Modifier = Modifier,

    darkTheme: Boolean

) {

    val primaryDecoration = if (darkTheme) {

        Color.White.copy(alpha = 0.055f)

    } else {

        Color.White.copy(alpha = 0.18f)
    }

    val secondaryDecoration = if (darkTheme) {

        Color.White.copy(alpha = 0.035f)

    } else {

        Color.White.copy(alpha = 0.12f)
    }

    Canvas(

        modifier = modifier

    ) {

        val shortSide = minOf(

            size.width,

            size.height
        )

        if (shortSide <= 0f) {
            return@Canvas
        }

        // 右上角较大的柔和圆形。
        drawCircle(

            color = primaryDecoration,

            radius = shortSide * 0.65f,

            center = Offset(

                x = size.width * 0.91f,

                y = size.height * 0.04f
            )
        )

        // 左下角辅助圆形。
        drawCircle(

            color = secondaryDecoration,

            radius = shortSide * 0.42f,

            center = Offset(

                x = size.width * 0.08f,

                y = size.height * 0.95f
            )
        )
    }
}

/**
 * 系列封面叠层标识。
 *
 * 通过三个菱形轮廓表达作品集合，
 * 不额外引入 drawable 或 Material 扩展图标依赖。
 *
 * 标识仅用于辅助视觉区分，
 * 系列的真实信息仍由卡片标题及数量表达。
 */
@Composable
private fun OtakuSeriesCoverIndicator(

    modifier: Modifier = Modifier,

    indicatorSize: Dp,

    foregroundColor: Color

) {

    Box(

        modifier = modifier

            .background(

                color = foregroundColor.copy(
                    alpha = 0.09f
                ),

                shape = RoundedCornerShape(6.dp)
            )

            .padding(3.dp),

        contentAlignment = Alignment.Center

    ) {

        Canvas(

            modifier = Modifier.size(indicatorSize)

        ) {

            val width = size.width

            val height = size.height

            val strokeWidth = minOf(

                width,

                height

            ) * 0.075f

            // 上层完整菱形。
            val top = Offset(
                x = width * 0.5f,
                y = height * 0.1f
            )

            val right = Offset(
                x = width * 0.88f,
                y = height * 0.3f
            )

            val bottom = Offset(
                x = width * 0.5f,
                y = height * 0.5f
            )

            val left = Offset(
                x = width * 0.12f,
                y = height * 0.3f
            )

            val points = listOf(

                top to right,

                right to bottom,

                bottom to left,

                left to top
            )

            points.forEach { (start, end) ->

                drawLine(

                    color = foregroundColor,

                    start = start,

                    end = end,

                    strokeWidth = strokeWidth
                )
            }

            // 第二层轮廓。
            drawLine(

                color = foregroundColor,

                start = Offset(
                    width * 0.12f,
                    height * 0.5f
                ),

                end = Offset(
                    width * 0.5f,
                    height * 0.7f
                ),

                strokeWidth = strokeWidth
            )

            drawLine(

                color = foregroundColor,

                start = Offset(
                    width * 0.5f,
                    height * 0.7f
                ),

                end = Offset(
                    width * 0.88f,
                    height * 0.5f
                ),

                strokeWidth = strokeWidth
            )

            // 第三层轮廓。
            drawLine(

                color = foregroundColor,

                start = Offset(
                    width * 0.12f,
                    height * 0.7f
                ),

                end = Offset(
                    width * 0.5f,
                    height * 0.9f
                ),

                strokeWidth = strokeWidth
            )

            drawLine(

                color = foregroundColor,

                start = Offset(
                    width * 0.5f,
                    height * 0.9f
                ),

                end = Offset(
                    width * 0.88f,
                    height * 0.7f
                ),

                strokeWidth = strokeWidth
            )
        }
    }
}
