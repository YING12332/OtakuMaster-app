package com.example.otakumaster.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// 复用面板底图的透色，长标签列表不为每个选项单独录制模糊图层。
@Composable
internal fun tagChipColors(label: String): androidx.compose.material3.SelectableChipColors {
    val colors = MaterialTheme.colorScheme
    val tint = when (label.hashCode() and 3) {
        0 -> colors.primary
        1 -> Color(0xFFE885A7)
        2 -> Color(0xFF819AED)
        else -> Color(0xFF9F83D9)
    }
    val glass = LocalGlassSource.current != null
    return FilterChipDefaults.filterChipColors(
        containerColor = if (glass) lerp(colors.surface, tint, .16f).copy(alpha = .74f) else colors.surface,
        labelColor = colors.onSurface, selectedContainerColor = colors.primary,
        selectedLabelColor = colors.onPrimary
    )
}

@Composable
private fun slidingPosition(target: Float) = animateFloatAsState(target,
    animationSpec = if (LocalAnimations.current) spring(.76f, 530f) else snap(), label = "selection")

/** 外层整行提供开关语义和触摸范围。 */
@Composable
internal fun LiquidToggle(checked: Boolean, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val progress = slidingPosition(if (checked) 1f else 0f)
    OtakuGlassSurface(Modifier.size(54.dp, 32.dp), shape = CircleShape, exportSurface = true) {
        val tint = if (checked) colors.primary else colors.outlineVariant
        Box(Modifier.fillMaxSize().background(tint.copy(alpha = if (enabled) .84f else .30f), CircleShape))
        OtakuGlassSurface(Modifier.align(Alignment.CenterStart)
            .offset { IntOffset((3.dp.toPx() + 22.dp.toPx() * progress.value).roundToInt(), 0) }
            .size(26.dp), GlassStyle.Clear, CircleShape) {
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = if (enabled) .85f else .46f), CircleShape))
        }
    }
}

@Composable
internal fun <T> GlassSegments(
    values: List<T>, selected: T, label: (T) -> String, tag: (T) -> String,
    ripple: Boolean = true, compact: Boolean = false, onSelect: (T) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val indication = if (ripple) androidx.compose.foundation.LocalIndication.current else null
    val index = values.indexOf(selected)
    val tap = rememberTapFeedback()
    val shape = RoundedCornerShape(22.dp)
    OtakuGlassSurface(Modifier.fillMaxWidth(), shape = shape, exportSurface = true) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
            val part = maxWidth / values.size
            if (index >= 0) {
                val position = slidingPosition(index.toFloat())
                Box(Modifier.matchParentSize()) {
                    OtakuGlassSurface(Modifier.offset { IntOffset((position.value * part.toPx()).roundToInt(), 0) }
                        .width(part).fillMaxHeight(), GlassStyle.Clear, RoundedCornerShape(18.dp)) {
                        Box(Modifier.fillMaxSize().background(colors.primary.copy(alpha = .79f), RoundedCornerShape(18.dp)))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().selectableGroup().height(IntrinsicSize.Min)) {
                values.forEach { option ->
                    val active = option == selected
                    Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = if (compact) 36.dp else 48.dp)
                        .selectable(active, interactionSource = null, indication = indication,
                            role = Role.RadioButton) { if (!active) { tap(); onSelect(option) } }
                        .testTag(tag(option)).padding(horizontal = 6.dp, vertical = if (compact) 5.dp else 8.dp),
                        contentAlignment = Alignment.Center) {
                        Text(label(option), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                            color = if (active) colors.onPrimary else colors.onSurface,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}
