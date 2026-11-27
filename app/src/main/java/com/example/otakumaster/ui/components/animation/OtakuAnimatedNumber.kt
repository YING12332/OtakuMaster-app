package com.example.otakumaster.ui.components.animation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.otakumaster.ui.theme.OtakuMotion

/**
 * OtakuMaster 数字过渡组件。
 *
 * 用于观看集数、番剧数量、系列数量、
 * 统计信息等数值变化场景。
 *
 * 数值增加时向上滚动；
 * 数值减少时向下滚动；
 * 同时执行淡入淡出及尺寸过渡。
 *
 * 动画不会阻止业务数据继续更新。
 * 连续更新时以最新目标数值为准，
 * 不会强制逐个播放所有中间数值。
 *
 * 此重载用于 Int 类型数值，
 * 适合观看集数、列表数量等常见场景。
 */
@Composable
fun OtakuAnimatedNumber(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    durationMillis: Int = OtakuMotion.SelectionChange,
    animationEnabled: Boolean = true,
    textAlign: TextAlign = TextAlign.Center,
    formatter: (Int) -> String = { it.toString() }
) {
    OtakuAnimatedNumber(
        value = value.toLong(),
        modifier = modifier,
        style = style,
        color = color,
        durationMillis = durationMillis,
        animationEnabled = animationEnabled,
        textAlign = textAlign,
        formatter = {
            formatter(it.toInt())
        }
    )
}

/**
 * OtakuMaster 数字过渡组件。
 *
 * 此重载用于 Long 类型数值，
 * 适合更大的统计数量及其他数值展示场景。
 *
 * value：当前目标数值。
 * style：数字的文字样式。
 * color：文字颜色。
 * durationMillis：动画时长。
 * animationEnabled：是否启用动画。
 * textAlign：数字文字的对齐方式。
 * formatter：自定义数字格式。
 */
@Composable
fun OtakuAnimatedNumber(
    value: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    durationMillis: Int = OtakuMotion.SelectionChange,
    animationEnabled: Boolean = true,
    textAlign: TextAlign = TextAlign.Center,
    formatter: (Long) -> String = { it.toString() }
) {
    // 未指定颜色时，优先使用文字样式中的颜色，
    // 否则使用当前容器提供的内容颜色。
    val resolvedColor = when {
        color != Color.Unspecified -> color
        style.color != Color.Unspecified -> style.color
        else -> LocalContentColor.current
    }

    val animationDuration = durationMillis.coerceAtLeast(0)

    // 数字增加和减少的淡出动画可以稍快一些。
    val fadeOutDuration = minOf(
        animationDuration,
        OtakuMotion.DurationFast
    )

    val displayText = formatter(value)

    // 根据文字对齐方式确定动画内容在容器中的位置。
    val contentAlignment = when (textAlign) {
        TextAlign.Start -> Alignment.CenterStart
        TextAlign.End -> Alignment.CenterEnd
        else -> Alignment.Center
    }

    // 不需要动画时直接显示最新数值。
    if (!animationEnabled || animationDuration == 0) {
        Text(
            text = displayText,
            modifier = modifier,
            style = style,
            color = resolvedColor,
            textAlign = textAlign,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        return
    }

    AnimatedContent(
        targetState = value,

        modifier = modifier.semantics {
            // 对无障碍服务始终提供最新目标数值，
            // 避免同时读取正在退出及进入的两个数字。
            text = AnnotatedString(displayText)
        },

        transitionSpec = {
            // 数字增加时，新内容从下方进入。
            // 数字减少时，新内容从上方进入。
            val increasing = targetState > initialState

            val enterTransition = slideInVertically(
                animationSpec = tween(
                    durationMillis = animationDuration,
                    easing = OtakuMotion.StandardEasing
                ),
                initialOffsetY = { fullHeight ->
                    if (increasing) {
                        fullHeight
                    } else {
                        -fullHeight
                    }
                }
            ) + fadeIn(
                animationSpec = tween(
                    durationMillis = animationDuration,
                    easing = OtakuMotion.EnterEasing
                )
            )

            val exitTransition = slideOutVertically(
                animationSpec = tween(
                    durationMillis = animationDuration,
                    easing = OtakuMotion.StandardEasing
                ),
                targetOffsetY = { fullHeight ->
                    if (increasing) {
                        -fullHeight
                    } else {
                        fullHeight
                    }
                }
            ) + fadeOut(
                animationSpec = tween(
                    durationMillis = fadeOutDuration,
                    easing = OtakuMotion.ExitEasing
                )
            )

            // 在数字位数发生变化时，
            // 对内容尺寸进行平滑过渡。
            (enterTransition togetherWith exitTransition)
                .using(
                    SizeTransform(
                        clip = true,
                        sizeAnimationSpec = { _, _ ->
                            tween(
                                durationMillis = animationDuration,
                                easing = OtakuMotion.StandardEasing
                            )
                        }
                    )
                )
        },

        contentAlignment = contentAlignment,

        label = "otakuAnimatedNumber"
    ) { animatedValue ->
        Text(
            text = formatter(animatedValue),

            // 动画中的旧数字及新数字不分别暴露语义，
            // 由外层容器统一提供最新数值。
            modifier = Modifier.clearAndSetSemantics { },

            style = style,
            color = resolvedColor,
            textAlign = textAlign,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}