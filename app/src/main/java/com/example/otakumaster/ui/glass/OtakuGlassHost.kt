package com.example.otakumaster.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

internal val LocalGlassSource = compositionLocalOf<Backdrop?> { null }

@Composable
internal fun rememberGlassSource(quality: GlassQuality = LocalGlassQuality.current): LayerBackdrop? =
    if (quality != GlassQuality.Off && !LocalInspectionMode.current &&
        LocalView.current.isHardwareAccelerated
    ) rememberLayerBackdrop() else null

/**
 * 背景负责测量，浮层与其同尺寸。每个 Host 只记录一次背景，所有浮层玻璃共享。
 * 仅向 overlay 暴露采样源，避免玻璃读取包含自己的图层。
 * 关闭特效、软件绘制及 IDE 预览时保留布局和交互，不分配采样层。
 */
@Composable
fun OtakuGlassHost(
    modifier: Modifier = Modifier,
    quality: GlassQuality = LocalGlassQuality.current,
    background: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit
) {
    val source = rememberGlassSource(quality)
    Box(modifier, propagateMinConstraints = true) {
        Box(
            modifier = if (source == null) Modifier else Modifier.layerBackdrop(source),
            propagateMinConstraints = true,
            content = background
        )
        CompositionLocalProvider(
            LocalGlassSource provides source,
            LocalGlassQuality provides quality
        ) {
            Box(Modifier.matchParentSize(), content = overlay)
        }
    }
}
