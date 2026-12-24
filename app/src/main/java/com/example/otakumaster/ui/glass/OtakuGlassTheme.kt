package com.example.otakumaster.ui.glass

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.core.GlassParameter.*

/** 材质决定透光程度，质量决定需要执行哪些绘制操作。 */
enum class GlassStyle { Clear, Regular, Frosted }
typealias GlassQuality = com.example.otakumaster.core.GlassQuality

internal val LocalGlassQuality = staticCompositionLocalOf { GlassQuality.Standard }
internal val LocalGlassTuning = staticCompositionLocalOf { GlassTuning.Full }

@Immutable
internal data class GlassMaterial(
    val blur: Dp,
    val lensHeight: Dp,
    val refraction: Dp,
    val tint: Color,
    val highlightWidth: Dp,
    val highlightAlpha: Float,
    val shadow: Color,
    val innerShadow: Boolean,
    val tuning: GlassTuning = GlassTuning.Full
)

internal fun resolveGlassMaterial(
    style: GlassStyle,
    quality: GlassQuality,
    dark: Boolean,
    surface: Color,
    tuning: GlassTuning = GlassTuning.Full
): GlassMaterial {
    if (quality == GlassQuality.Custom) {
        if (tuning.quality == GlassQuality.Off) return resolveGlassMaterial(style, GlassQuality.Off, dark, surface)
        val base = resolveGlassMaterial(style, GlassQuality.Full, dark, surface)
        val transparency = tuning.factor(Transparency)
        // 在完整档两侧分别插值，不透明 → 当前材质 → 全透明。
        val opacity = if (transparency <= 1f) 1f - transparency * (1f - base.tint.alpha)
            else base.tint.alpha * (2f - transparency)
        return base.copy(
            blur = base.blur * tuning.factor(Blur),
            lensHeight = base.lensHeight * tuning.factor(LensHeight),
            refraction = base.refraction * tuning.factor(Refraction),
            tint = surface.copy(alpha = opacity),
            highlightWidth = base.highlightWidth * tuning.factor(EdgeWidth),
            innerShadow = tuning[InnerShadow] > 0 && tuning[InnerRadius] > 0,
            tuning = tuning
        )
    }
    val full = quality == GlassQuality.Full
    val disabled = quality == GlassQuality.Off
    // 完整档保留更多背景细节，让边缘折射和色散在拖动时仍然可见。
    val blur = when (style) {
        GlassStyle.Clear -> if (full) 1.5.dp else 4.dp
        GlassStyle.Regular -> if (full) 5.dp else 10.dp
        GlassStyle.Frosted -> if (full) 14.dp else 20.dp
    }
    val opacity = when (style) {
        GlassStyle.Clear -> if (dark) .30f else .17f
        GlassStyle.Regular -> if (dark) .50f else .36f
        GlassStyle.Frosted -> if (dark) .77f else .68f
    }
    val height = when (style) {
        GlassStyle.Clear -> if (full) 20.dp else 12.dp
        GlassStyle.Regular -> if (full) 17.dp else 8.dp
        GlassStyle.Frosted -> if (full) 12.dp else 0.dp
    }
    val tintAlpha = when {
        disabled -> 1f
        !full -> opacity
        style == GlassStyle.Frosted -> opacity * .85f
        else -> opacity * .72f
    }
    return GlassMaterial(
        blur = if (disabled) 0.dp else blur,
        lensHeight = if (disabled) 0.dp else height,
        refraction = if (disabled) 0.dp else height * if (full) 1.8f else 1.35f,
        tint = surface.copy(alpha = tintAlpha),
        highlightWidth = if (full) 1.4.dp else .8.dp,
        highlightAlpha = if (full) {
            if (dark) .84f else 1f
        } else if (dark) .56f else .92f,
        shadow = Color.Black.copy(alpha = if (dark) .26f else .10f),
        innerShadow = full
    )
}

@Composable
internal fun glassMaterial(style: GlassStyle, quality: GlassQuality): GlassMaterial =
    resolveGlassMaterial(style, quality, isOtakuInDarkTheme(), MaterialTheme.colorScheme.surface,
        LocalGlassTuning.current)
