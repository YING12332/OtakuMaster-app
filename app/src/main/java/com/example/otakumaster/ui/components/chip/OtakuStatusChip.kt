package com.example.otakumaster.ui.components.chip

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.otakumaster.data.query.AnimeStatus
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.ui.theme.OtakuSpacing
import com.example.otakumaster.ui.theme.animeStatusColors

/**
 * OtakuMaster 番剧状态标签。
 *
 * 支持想看、在看、看过及弃番四种业务状态。
 *
 * 默认使用全局番剧状态颜色体系，并在状态发生变化时
 * 对背景颜色、文字颜色及显示内容进行过渡动画。
 *
 * status：当前番剧状态。
 * text：自定义状态文字，null 时使用默认状态名称。
 * showDot：是否显示状态颜色圆点。
 * enabled：是否允许交互。
 * onClick：为 null 时仅展示状态，否则支持点击。
 *
 * 组件不负责修改番剧状态或操作数据库。
 */
@Composable
fun OtakuStatusChip(
    status: AnimeStatus,
    modifier: Modifier = Modifier,
    text: String? = null,
    showDot: Boolean = true,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    // 获取当前番剧状态在实际应用主题下的颜色
    val statusColors = animeStatusColors(status)

    // 根据状态生成默认显示文字
    val displayText = text ?: when (status) {
        AnimeStatus.PLAN -> "想看"
        AnimeStatus.WATCHING -> "在看"
        AnimeStatus.COMPLETED -> "看过"
        AnimeStatus.DROPPED -> "弃番"
    }

    val interactive = onClick != null

    // 禁用状态仅作用于可交互标签
    val disabled = interactive && !enabled

    val targetContainerColor = if (disabled) {
        MaterialTheme.colorScheme.onSurface.copy(
            alpha = 0.12f
        )
    } else {
        statusColors.container
    }

    val targetContentColor = if (disabled) {
        MaterialTheme.colorScheme.onSurface.copy(
            alpha = 0.38f
        )
    } else {
        statusColors.onContainer
    }

    val targetDotColor = if (disabled) {
        MaterialTheme.colorScheme.onSurface.copy(
            alpha = 0.38f
        )
    } else {
        statusColors.accent
    }

    // 状态容器背景颜色过渡
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = tween(
            durationMillis = OtakuMotion.ColorChange,
            easing = OtakuMotion.StandardEasing
        ),
        label = "statusChipContainer"
    )

    // 状态文字颜色过渡
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = tween(
            durationMillis = OtakuMotion.ColorChange,
            easing = OtakuMotion.StandardEasing
        ),
        label = "statusChipContent"
    )

    // 状态圆点颜色过渡
    val dotColor by animateColorAsState(
        targetValue = targetDotColor,
        animationSpec = tween(
            durationMillis = OtakuMotion.ColorChange,
            easing = OtakuMotion.StandardEasing
        ),
        label = "statusChipDot"
    )

    // 可交互标签拥有独立的最小触控区域，
    // 纯展示标签则保持紧凑。
    val interactionModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier.then(interactionModifier),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(containerColor)
                .animateContentSize(
                    animationSpec = tween(
                        durationMillis = OtakuMotion.SelectionChange,
                        easing = OtakuMotion.StandardEasing
                    )
                )
                .heightIn(min = 28.dp)
                .padding(
                    horizontal = OtakuSpacing.Medium,
                    vertical = OtakuSpacing.XSmall
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(
                OtakuSpacing.XSmall
            )
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            color = dotColor,
                            shape = CircleShape
                        )
                )
            }

            // 状态名称变化时使用轻量淡入淡出过渡
            AnimatedContent(
                targetState = displayText,
                transitionSpec = {
                    fadeIn(
                        animationSpec = tween(
                            durationMillis = OtakuMotion.SelectionChange
                        )
                    ) togetherWith fadeOut(
                        animationSpec = tween(
                            durationMillis = OtakuMotion.DurationFast
                        )
                    )
                },
                label = "statusChipText"
            ) { currentText ->
                Text(
                    text = currentText,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
            }
        }
    }
}