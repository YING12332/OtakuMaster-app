package com.example.otakumaster.ui.components.action

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.OtakuDimensions
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.ui.theme.OtakuShapes
import com.example.otakumaster.ui.theme.OtakuSpacing
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 加载按钮的视觉类型。
 *
 * Primary：主要操作。
 * Secondary：次要操作。
 * Outlined：辅助操作。
 * Destructive：删除等危险操作。
 */
enum class OtakuLoadingButtonType {
    Primary,
    Secondary,
    Outlined,
    Destructive
}

/**
 * OtakuMaster 通用加载按钮。
 *
 * 用于保存、创建、删除、备份、恢复等可能需要等待的操作。
 *
 * loading 由调用方控制。
 * 加载期间按钮不会响应新的点击事件。
 *
 * 按钮只负责界面展示及点击事件，
 * 不直接启动异步任务或操作数据库。
 *
 * text：正常状态显示文字。
 * loading：当前是否处于加载状态。
 * loadingText：加载状态显示文字。
 * icon：正常状态下的可选前置图标。
 * enabled：是否允许操作。
 * type：按钮的视觉类型。
 */
@Composable
fun OtakuLoadingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    loadingText: String = "处理中",
    icon: ImageVector? = null,
    enabled: Boolean = true,
    type: OtakuLoadingButtonType =
        OtakuLoadingButtonType.Primary
) {
    // 加载期间禁用点击，避免重复提交。
    val buttonEnabled = enabled && !loading

    // 所有按钮使用最小高度，而非固定高度，
    // 以适配系统字体放大及较长的按钮文字。
    val buttonModifier = modifier
        .heightIn(
            min = OtakuDimensions.ButtonMinHeight
        )
        .semantics {
            liveRegion = LiveRegionMode.Polite
        }

    // 各种按钮类型共享相同的内容及动画实现。
    val buttonContent: @Composable () -> Unit = {
        LoadingButtonContent(
            text = text,
            loading = loading,
            loadingText = loadingText,
            icon = icon
        )
    }

    when (type) {
        OtakuLoadingButtonType.Primary -> {
            Button(
                onClick = onClick,
                modifier = buttonModifier,
                enabled = buttonEnabled,
                shape = OtakuShapes.Pill
            ) {
                buttonContent()
            }
        }

        OtakuLoadingButtonType.Secondary -> {
            FilledTonalButton(
                onClick = onClick,
                modifier = buttonModifier,
                enabled = buttonEnabled,
                shape = OtakuShapes.Pill
            ) {
                buttonContent()
            }
        }

        OtakuLoadingButtonType.Outlined -> {
            OutlinedButton(
                onClick = onClick,
                modifier = buttonModifier,
                enabled = buttonEnabled,
                shape = OtakuShapes.Pill,

                // 描边按钮使用品牌前景色，
                // 避免浅色模式下文字及图标对比度不足。
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = OtakuTheme.primaryForeground
                )
            ) {
                buttonContent()
            }
        }

        OtakuLoadingButtonType.Destructive -> {
            Button(
                onClick = onClick,
                modifier = buttonModifier,
                enabled = buttonEnabled,
                shape = OtakuShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor =
                        MaterialTheme.colorScheme.error,
                    contentColor =
                        MaterialTheme.colorScheme.onError
                )
            ) {
                buttonContent()
            }
        }
    }
}

/**
 * 加载按钮内部内容。
 *
 * 通过 AnimatedContent 实现普通内容与加载内容之间
 * 的淡入淡出及尺寸过渡。
 *
 * 使用当前按钮提供的 LocalContentColor，
 * 保持文字、图标及进度指示器颜色一致。
 */
@Composable
private fun LoadingButtonContent(
    text: String,
    loading: Boolean,
    loadingText: String,
    icon: ImageVector?
) {
    AnimatedContent(
        targetState = loading,
        transitionSpec = {
            fadeIn(
                animationSpec = tween(
                    durationMillis =
                        OtakuMotion.SelectionChange
                )
            ) togetherWith fadeOut(
                animationSpec = tween(
                    durationMillis =
                        OtakuMotion.DurationFast
                )
            )
        },
        contentAlignment = Alignment.Center,
        label = "loadingButtonContent"
    ) { isLoading ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(
                OtakuSpacing.IconTextGap
            )
        ) {
            if (isLoading || icon != null) {
                Box(
                    modifier = Modifier.size(
                        OtakuDimensions.IconCompact
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(
                                OtakuDimensions.IconSmall
                            ),
                            color = LocalContentColor.current,
                            strokeWidth = 2.dp
                        )
                    } else if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(
                                OtakuDimensions.IconCompact
                            )
                        )
                    }
                }
            }

            Text(
                text = if (isLoading) {
                    loadingText
                } else {
                    text
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}