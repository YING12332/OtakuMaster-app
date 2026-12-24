package com.example.otakumaster.ui.screens.home.components

import com.example.otakumaster.ui.glass.LocalGlassSource

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.components.animation.OtakuAnimatedNumber

/** 数字为 null 表示未知，而不是零。空间不足时完整数字允许换行。 */
@Composable
fun HomeStatisticCard(
    label: String,
    value: Long?,
    accent: Color,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
    animateNumbers: Boolean = true,
    horizontalContent: Boolean = false,
    unknownDescription: String = "尚未取得统计",
    dense: Boolean = false
) {
    val shape = RoundedCornerShape(if (dense) 12.dp else 16.dp)
    val style = if (dense) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall
    val surface = MaterialTheme.colorScheme.surface
    val glass = dense && LocalGlassSource.current != null
    val cardModifier = modifier.background(surface.copy(alpha = if (glass) .50f else .88f), shape)
        .border(1.dp, if (glass) surface.copy(alpha = .42f) else accent.copy(alpha = .20f), shape)
        .clearAndSetSemantics { contentDescription = "$label：${value?.toString() ?: unknownDescription}" }
        .padding(horizontal = if (dense) 6.dp else 12.dp, vertical = if (dense) 4.dp else 10.dp)
    val labelContent: @Composable () -> Unit = {
        Text(label, style = if (dense) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val numberContent: @Composable () -> Unit = {
        if (value == null) {
            Text("—", style = style, color = accent)
        } else if (stacked && !horizontalContent) {
            // 极窄或超大数字时不使用公共数字组件的单行省略策略。
            Text(value.toString(), style = style, color = accent, textAlign = TextAlign.Center)
        } else {
            OtakuAnimatedNumber(value = value, style = style, color = accent, animationEnabled = animateNumbers)
        }
    }
    if (horizontalContent) {
        Row(cardModifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            labelContent()
            numberContent()
        }
    } else {
        Column(cardModifier, horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (dense) 2.dp else 4.dp)) {
            numberContent()
            labelContent()
        }
    }
}
