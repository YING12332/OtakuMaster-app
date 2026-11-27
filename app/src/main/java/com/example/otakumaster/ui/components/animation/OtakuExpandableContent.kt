package com.example.otakumaster.ui.components.animation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.otakumaster.ui.theme.OtakuMotion

/**
 * OtakuMaster 通用内容展开与收起组件。
 *
 * 用于系列分组、长文本、详细信息、高级选项、
 * 筛选区域以及其他需要动态显示的内容。
 *
 * 展开时同时执行高度展开及内容淡入动画；
 * 收起时同时执行高度收起及内容淡出动画。
 *
 * 组件不保存业务展开状态，
 * expanded 由调用方控制。
 *
 * expanded：当前是否展开。
 * modifier：外部布局修饰。
 * durationMillis：高度变化动画时长。
 * expandFrom：内容展开及收起的对齐方向。
 * fadeEnabled：是否同时执行淡入淡出动画。
 * content：需要展开或收起的内容。
 *
 * 注意：
 * 内容完全收起后会离开 Composition。
 * 需要长期保留的输入内容、业务状态及滚动位置，
 * 应由调用方负责保存。
 */
@Composable
fun OtakuExpandableContent(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    durationMillis: Int = OtakuMotion.ExpandCollapse,
    expandFrom: Alignment.Vertical = Alignment.Top,
    fadeEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    // 避免外部传入负数动画时长。
    // 0ms 表示立即完成过渡。
    val animationDuration = durationMillis.coerceAtLeast(0)

    // 内容淡入与淡出的时间不超过高度变化时间。
    val fadeInDuration = minOf(
        OtakuMotion.SelectionChange,
        animationDuration
    )

    val fadeOutDuration = minOf(
        OtakuMotion.DurationFast,
        animationDuration
    )

    // 高度展开动画
    val expandTransition = expandVertically(
        animationSpec = tween(
            durationMillis = animationDuration,
            easing = OtakuMotion.StandardEasing
        ),
        expandFrom = expandFrom,
        clip = true
    )

    // 高度收起动画
    val collapseTransition = shrinkVertically(
        animationSpec = tween(
            durationMillis = animationDuration,
            easing = OtakuMotion.StandardEasing
        ),
        shrinkTowards = expandFrom,
        clip = true
    )

    // 根据调用方设置决定是否组合透明度动画。
    val enterTransition = if (fadeEnabled) {
        expandTransition + fadeIn(
            animationSpec = tween(
                durationMillis = fadeInDuration,
                easing = OtakuMotion.EnterEasing
            )
        )
    } else {
        expandTransition
    }

    val exitTransition = if (fadeEnabled) {
        collapseTransition + fadeOut(
            animationSpec = tween(
                durationMillis = fadeOutDuration,
                easing = OtakuMotion.ExitEasing
            )
        )
    } else {
        collapseTransition
    }

    AnimatedVisibility(
        visible = expanded,
        modifier = modifier,
        enter = enterTransition,
        exit = exitTransition,
        label = "otakuExpandableContent"
    ) {
        Column(
            content = content
        )
    }
}