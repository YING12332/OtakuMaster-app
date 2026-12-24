package com.example.otakumaster.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.highlight.HighlightStyle
import com.example.otakumaster.core.GlassParameter as Param
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

// 上沿反光、下沿回光。中部保持透明，文字和图标在反光层之上绘制。
private val fullReflection = Brush.verticalGradient(
    0f to Color.White.copy(alpha = .17f),
    .22f to Color.White.copy(alpha = .035f),
    .5f to Color.White.copy(alpha = 0f),
    .84f to Color.White.copy(alpha = 0f),
    1f to Color.White.copy(alpha = .08f)
)

/**
 * 只绘制材质，不注册手势或修改子项语义。内容始终在玻璃之后清晰绘制。
 * 滑块等嵌套玻璃需要采样父表面时，父组件可开启 exportSurface。
 * Backdrop 导出的仅为表面，不包含子项，避免递归录制。
 */
@Composable
fun OtakuGlassSurface(
    modifier: Modifier = Modifier,
    style: GlassStyle = GlassStyle.Regular,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    exportSurface: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val source = LocalGlassSource.current
    val quality = if (source == null) GlassQuality.Off else LocalGlassQuality.current
    val exported = if (exportSurface && quality != GlassQuality.Off) rememberLayerBackdrop() else null
    val surface = modifier.glassFinish(source, style, shape, exported)
    CompositionLocalProvider(LocalGlassSource provides (exported ?: source)) {
        Box(surface, content = content)
    }
}

/** 允许现有卡片直接在自身背景上绘制材质，共享一份独立于列表的采样源。 */
@Composable
internal fun Modifier.glassFinish(
    source: Backdrop?,
    style: GlassStyle,
    shape: RoundedCornerShape,
    exported: LayerBackdrop? = null
): Modifier {
    val quality = if (source == null) GlassQuality.Off else LocalGlassQuality.current
    val custom = quality == GlassQuality.Custom
    val full = quality == GlassQuality.Full || custom
    val material = glassMaterial(style, quality)
    val tuning = material.tuning
    return if (source == null || quality == GlassQuality.Off) {
        clip(shape).background(material.tint)
    } else {
        drawBackdrop(
            backdrop = source,
            shape = { shape },
            effects = effects@{
                if (!size.isSpecified || size.isEmpty()) return@effects
                if (custom) colorControls(saturation = 1f + .5f * tuning.factor(Param.Saturation))
                else vibrancy()
                blur(material.blur.toPx())
                // 限制小尺寸胶囊的折射区域，避免两侧镜头在中心交叠。
                val height = minOf(material.lensHeight.toPx(), size.minDimension * .4f)
                val refraction = minOf(material.refraction.toPx(), size.minDimension * .75f)
                if (height > 0f && refraction > 0f) {
                    if (custom && (tuning[Param.Depth] != 100 || tuning[Param.Dispersion] != 100)) {
                        val originalPadding = padding
                        try {
                            adjustableLens(shape, height, refraction,
                                tuning.factor(Param.Depth), tuning.factor(Param.Dispersion))
                            return@effects
                        } catch (_: IllegalArgumentException) {
                            // 部分设备的着色器编译器可能拒绝自定义程序，回退到库内置镜头。
                            padding = originalPadding
                        }
                    }
                    lens(
                        refractionHeight = height,
                        refractionAmount = refraction,
                        depthEffect = full && tuning[Param.Depth] > 0,
                        chromaticAberration = full && tuning[Param.Dispersion] > 0
                    )
                }
            },
            highlight = if (material.highlightWidth > 0.dp && tuning[Param.Highlight] > 0) {
                { Highlight(width = material.highlightWidth, alpha = material.highlightAlpha,
                    blurRadius = material.highlightWidth * .5f * tuning.factor(Param.EdgeSoftness),
                    style = HighlightStyle.Default(color = Color.White.copy(alpha = .5f * tuning.factor(Param.Highlight)))) }
            } else null,
            shadow = if (tuning[Param.Shadow] > 0 && tuning[Param.ShadowRadius] > 0) {
                { Shadow(radius = 12.dp * tuning.factor(Param.ShadowRadius),
                    offset = DpOffset(0.dp, 2.dp * tuning.factor(Param.ShadowOffset)),
                    color = material.shadow.copy(alpha = material.shadow.alpha * tuning.factor(Param.Shadow))) }
            } else null,
            innerShadow = if (material.innerShadow) {
                { InnerShadow(radius = 5.dp * tuning.factor(Param.InnerRadius),
                    offset = DpOffset(0.dp, 2.dp * tuning.factor(Param.InnerOffset)),
                    color = material.shadow.copy(alpha = material.shadow.alpha * tuning.factor(Param.InnerShadow))) }
            } else null,
            exportedBackdrop = exported,
            onDrawSurface = {
                drawRect(material.tint)
                if (full) {
                    val reflection = tuning.factor(Param.Reflection)
                    if (reflection > 0f) drawRect(fullReflection, alpha = reflection.coerceAtMost(1f))
                    if (reflection > 1f) drawRect(fullReflection, alpha = reflection - 1f)
                }
            }
        )
    }
}
