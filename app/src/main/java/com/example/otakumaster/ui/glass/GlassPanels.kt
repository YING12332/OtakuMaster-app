package com.example.otakumaster.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.otakumaster.core.GlassParameter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme
import com.example.otakumaster.ui.theme.otakuDialogPalette
import com.kyant.backdrop.backdrops.layerBackdrop

internal val LocalAnimations = compositionLocalOf { true }
internal val LocalHaptics = compositionLocalOf { true }

@Composable
internal fun rememberTapFeedback(): () -> Unit {
    val feedback = LocalHapticFeedback.current
    val enabled = LocalHaptics.current
    return remember(enabled, feedback) {
        { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
}

/** 每个页面或独立弹窗只采样本窗口内的一层底图，内容决定尺寸。 */
@Composable
internal fun PanelBackdrop(
    modifier: Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    secondary: Color = Color(0xFFF5A9C4),
    dialogShape: RoundedCornerShape? = null,
    quality: GlassQuality = LocalGlassQuality.current,
    background: (@Composable (Modifier) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val source = rememberGlassSource(quality)
    val dialog = dialogShape != null
    val base = if (dialog) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background
    val dark = isOtakuInDarkTheme()
    Box(modifier, propagateMinConstraints = true) {
        val recording = if (source == null) Modifier else Modifier.layerBackdrop(source)
        val mask = if (dialogShape != null) Modifier.clip(dialogShape) else Modifier
        val layer = Modifier.matchParentSize().then(mask).then(recording)
        if (background != null) background(layer) else Canvas(layer) {
            drawRect(base)
            if ((dialog && source == null) || size.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val radius = minOf(w * .88f, 460.dp.toPx())
            fun glow(color: Color, point: Offset, strength: Float) {
                drawRect(Brush.radialGradient(listOf(color.copy(alpha = strength), color.copy(alpha = 0f)),
                    center = point, radius = radius))
            }
            if (dialog && !dark) {
                // 独立窗口没有页面可供折射，在边缘保留有明暗差的采样细节，正文区域保持清透。
                val r = minOf(w, h)
                glow(accent, Offset(.03f * w, .05f * h), .48f)
                glow(secondary, Offset(w, h * .50f), .37f)
                glow(Color(0xFF87BDF5), Offset(w * .65f, h * 1.18f), .38f)
                drawCircle(accent.copy(alpha = .23f), r * .45f, Offset(-r * .13f, -r * .19f))
                drawCircle(Color.White.copy(alpha = .85f), r * .39f, Offset(-r * .10f, -r * .15f),
                    style = Stroke(r * .045f))
                drawCircle(secondary.copy(alpha = .32f), r * .44f, Offset(w + r * .22f, h + r * .09f))
                drawCircle(Color.White.copy(alpha = .78f), r * .47f, Offset(w + r * .22f, h + r * .09f),
                    style = Stroke(r * .055f))
                return@Canvas
            }
            glow(accent, Offset(.08f * w, 0f), if (dialog) .38f else if (dark) .22f else .20f)
            glow(secondary, Offset(.97f * w, minOf(h * .31f, 166.dp.toPx())), if (dark) .19f else .26f)
            glow(accent, Offset(.84f * w, h), if (dialog) .27f else .12f)
        }
        CompositionLocalProvider(LocalGlassSource provides source, content = content)
    }
}

/** 只让底图进入状态栏，列表、输入框和返回按钮仍位于安全区内。 */
@Composable
internal fun PageContent(content: @Composable () -> Unit) {
    val top = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    Box(Modifier.fillMaxSize().windowInsetsPadding(top), propagateMinConstraints = true) { content() }
}

@Composable
internal fun GlassPage(location: GlassLocation, content: @Composable () -> Unit) {
    GlassScope(location) { PanelBackdrop(Modifier.fillMaxSize()) { PageContent(content) } }
}

@Composable
internal fun FrostedPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(26.dp),
    accent: Color = MaterialTheme.colorScheme.primary,
    secondary: Color = Color(0xFFF5A9C4),
    content: @Composable () -> Unit
) {
    GlassScope(GlassLocation.Dialogs) {
        PanelBackdrop(modifier, accent, secondary, shape) {
            val colors = MaterialTheme.colorScheme
            val surface = rememberGlassSource()
            val finish = if (LocalGlassSource.current == null) {
                Modifier.clip(shape).background(otakuDialogPalette().container)
            } else if (!isOtakuInDarkTheme()) {
                // 浅色面板避免两层白色遮罩叠加。边缘单独加强，仍遵循自定义高光与边缘宽度。
                val material = glassMaterial(GlassStyle.Regular, LocalGlassQuality.current)
                val intensity = material.tuning.factor(GlassParameter.Highlight).coerceAtMost(1f)
                val rim = if (material.highlightWidth.value > 0f && intensity > 0f) {
                    Modifier.border(material.highlightWidth, Brush.linearGradient(
                        0f to Color.White.copy(alpha = .98f * intensity),
                        .36f to Color.White.copy(alpha = .22f * intensity),
                        .64f to accent.copy(alpha = .25f * intensity),
                        1f to Color.White.copy(alpha = .90f * intensity)
                    ), shape)
                } else Modifier
                rim.glassFinish(LocalGlassSource.current, GlassStyle.Regular, shape, surface)
            } else {
                Modifier.glassFinish(LocalGlassSource.current, GlassStyle.Frosted, shape, surface)
                    .background(colors.surface.copy(alpha = .27f), shape)
            }
            Box(finish, propagateMinConstraints = true) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurface,
                    LocalGlassSource provides surface, content = content)
            }
        }
    }
}

@Composable
internal fun Modifier.softPanel(radius: Int = 22): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(radius.dp)
    val glass = LocalGlassSource.current != null
    return background(colors.surface.copy(alpha = if (glass) .80f else 1f), shape)
        .border(1.dp, if (glass) Color.White.copy(alpha = if (isOtakuInDarkTheme()) .11f else .78f)
            else colors.outlineVariant.copy(alpha = .5f), shape)
}

@Composable
internal fun GlassPageBar(
    title: String, onBack: () -> Unit, enabled: Boolean = true,
    modifier: Modifier = Modifier, compact: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    val source = LocalGlassSource.current
    val barSurface = if (source != null) rememberGlassSource() else null
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = if (compact) 0.dp else 6.dp)
        .glassFinish(source, GlassStyle.Regular, RoundedCornerShape(26.dp), barSurface)
        .heightIn(min = if (compact) 48.dp else 56.dp).padding(start = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = onBack, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(39.dp).glassFinish(barSurface, GlassStyle.Clear, CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", Modifier.size(22.dp))
            }
        }
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        action?.invoke()
    }
}

@Composable
internal fun GlassAction(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    quiet: Boolean = false, destructive: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val source = LocalGlassSource.current
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed && LocalAnimations.current) .955f else 1f,
        animationSpec = if (LocalAnimations.current) spring(.72f, 580f) else snap(), label = "glassPress")
    val tap = rememberTapFeedback()
    val finish = if (source != null && enabled) Modifier.glassFinish(source, GlassStyle.Clear, CircleShape)
        else Modifier
    val fill = when {
        destructive -> colors.error
        quiet -> if (source != null) colors.surface.copy(alpha = .44f) else colors.surfaceVariant
        else -> colors.primary.copy(alpha = if (source != null) .82f else 1f)
    }
    val ink = when {
        destructive -> colors.onError
        quiet -> colors.onSurface
        else -> colors.onPrimary
    }
    Button(onClick = { tap(); onClick() }, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .then(finish),
        colors = ButtonDefaults.buttonColors(containerColor = fill, contentColor = ink),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        interactionSource = interactions, content = content)
}

@Composable
internal fun glassFieldColors(): TextFieldColors {
    val colors = MaterialTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(focusedContainerColor = colors.surface,
        unfocusedContainerColor = colors.surface.copy(alpha = .81f),
        unfocusedBorderColor = colors.outlineVariant, focusedBorderColor = colors.primary)
}
