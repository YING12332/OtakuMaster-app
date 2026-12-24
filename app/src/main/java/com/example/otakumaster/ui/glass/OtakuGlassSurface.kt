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
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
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
    val full = quality == GlassQuality.Full
    val material = glassMaterial(style, quality)
    val exported = if (exportSurface && quality != GlassQuality.Off) rememberLayerBackdrop() else null
    val surface = if (source == null || quality == GlassQuality.Off) {
        modifier.clip(shape).background(material.tint)
    } else {
        modifier.drawBackdrop(
            backdrop = source,
            shape = { shape },
            effects = effects@{
                if (!size.isSpecified || size.isEmpty()) return@effects
                vibrancy()
                blur(material.blur.toPx())
                // 限制小尺寸胶囊的折射区域，避免两侧镜头在中心交叠。
                val height = minOf(material.lensHeight.toPx(), size.minDimension * .4f)
                if (height > 0f) {
                    lens(
                        refractionHeight = height,
                        refractionAmount = minOf(material.refraction.toPx(), size.minDimension * .75f),
                        depthEffect = full,
                        chromaticAberration = full
                    )
                }
            },
            highlight = { Highlight(width = material.highlightWidth, alpha = material.highlightAlpha) },
            shadow = { Shadow(radius = 12.dp, color = material.shadow) },
            innerShadow = if (material.innerShadow) {
                { InnerShadow(radius = 5.dp, offset = DpOffset(0.dp, 2.dp), color = material.shadow) }
            } else null,
            exportedBackdrop = exported,
            onDrawSurface = {
                drawRect(material.tint)
                if (full) drawRect(fullReflection)
            }
        )
    }
    CompositionLocalProvider(LocalGlassSource provides (exported ?: source)) {
        Box(surface, content = content)
    }
}
