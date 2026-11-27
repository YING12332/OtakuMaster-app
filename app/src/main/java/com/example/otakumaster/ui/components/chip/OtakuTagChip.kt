package com.example.otakumaster.ui.components.chip

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.otakumaster.ui.theme.OtakuDimensions
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.ui.theme.OtakuSpacing

/**
 * OtakuMaster 通用标签组件。
 *
 * 支持纯展示、可选择、可移除及选择与移除组合模式。
 *
 * 标签选中时使用主色容器，并对背景、文字颜色
 * 及选中图标执行平滑过渡动画。
 *
 * text：标签文字，支持中英文及日文混合内容。
 * selected：标签当前是否选中。
 * showSelectionIcon：选中时是否显示勾选图标。
 * enabled：是否允许选择及移除。
 * onClick：标签选择或普通点击回调。
 * onRemove：标签移除回调。
 *
 * 组件不负责保存、创建或删除数据库中的标签。
 */
@Composable
fun OtakuTagChip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    showSelectionIcon: Boolean = true,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val interactive = onClick != null ||
            onRemove != null

    val disabled = interactive && !enabled

    // 根据选中及禁用状态计算目标背景颜色
    val targetContainerColor = when {
        disabled -> {
            MaterialTheme.colorScheme.onSurface.copy(
                alpha = 0.12f
            )
        }

        selected -> {
            MaterialTheme.colorScheme.primaryContainer
        }

        else -> {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
    }

    // 根据选中及禁用状态计算目标内容颜色
    val targetContentColor = when {
        disabled -> {
            MaterialTheme.colorScheme.onSurface.copy(
                alpha = 0.38f
            )
        }

        selected -> {
            MaterialTheme.colorScheme.onPrimaryContainer
        }

        else -> {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    // 标签背景颜色过渡
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = tween(
            durationMillis = OtakuMotion.ColorChange,
            easing = OtakuMotion.StandardEasing
        ),
        label = "tagChipContainer"
    )

    // 标签内容颜色过渡
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = tween(
            durationMillis = OtakuMotion.ColorChange,
            easing = OtakuMotion.StandardEasing
        ),
        label = "tagChipContent"
    )

    Box(
        modifier = modifier,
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
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 标签文字及选中图标区域。
            // 不将点击事件绑定到包含移除按钮的整个容器，
            // 避免不同交互操作之间发生冲突。
            val labelModifier = if (onClick != null) {
                Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.Checkbox,
                        onClick = onClick
                    )
            } else {
                Modifier
            }

            Row(
                modifier = labelModifier
                    .heightIn(min = 32.dp)
                    .padding(
                        start = OtakuSpacing.Medium,
                        end = if (onRemove != null) {
                            OtakuSpacing.XSmall
                        } else {
                            OtakuSpacing.Medium
                        },
                        top = OtakuSpacing.XSmall,
                        bottom = OtakuSpacing.XSmall
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(
                    OtakuSpacing.XSmall
                )
            ) {
                // 选中图标的显示和隐藏过渡
                AnimatedVisibility(
                    visible = selected && showSelectionIcon,
                    enter = fadeIn(
                        animationSpec = tween(
                            durationMillis = OtakuMotion.SelectionChange
                        )
                    ) + expandHorizontally(
                        animationSpec = tween(
                            durationMillis = OtakuMotion.SelectionChange
                        ),
                        expandFrom = Alignment.Start
                    ),
                    exit = fadeOut(
                        animationSpec = tween(
                            durationMillis = OtakuMotion.DurationFast
                        )
                    ) + shrinkHorizontally(
                        animationSpec = tween(
                            durationMillis = OtakuMotion.DurationFast
                        ),
                        shrinkTowards = Alignment.Start
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(
                            OtakuDimensions.IconSmall
                        ),
                        tint = contentColor
                    )
                }

                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
            }

            // 移除按钮拥有独立的点击事件和触控区域
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    enabled = enabled,
                    modifier = Modifier.size(
                        OtakuDimensions.MinTouchTarget
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "移除标签 $text",
                        modifier = Modifier.size(
                            OtakuDimensions.IconSmall
                        ),
                        tint = contentColor
                    )
                }
            }
        }
    }
}