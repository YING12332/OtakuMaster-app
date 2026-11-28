package com.example.otakumaster.ui.navigation.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.otakumaster.ui.navigation.model.OtakuTopLevelDestination
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 一级导航入口组件。
 *
 * 保留原有 SlidingBottomBar 的自定义图标及文字布局。
 *
 * 本组件只负责导航项目的显示及点击交互，
 * 不直接控制 NavController，
 * 也不负责滑块拖动及吸附动画。
 *
 * 横向底部导航与纵向侧边导航可以共同使用。
 *
 * destination：
 * 当前导航入口对应的数据模型。
 *
 * selected：
 * 当前实际导航页面是否属于该入口。
 *
 * proximity：
 * 滑块与当前入口的接近程度，范围为 0f..1f。
 *
 * selectedColor：
 * 滑块到达当前入口时使用的内容颜色。
 *
 * unselectedColor：
 * 滑块远离当前入口时使用的内容颜色。
 */
@Composable
fun OtakuNavigationItem(

    destination: OtakuTopLevelDestination,

    selected: Boolean,

    onClick: () -> Unit,

    modifier: Modifier = Modifier,

    proximity: Float = if (selected) 1f else 0f,

    enabled: Boolean = true,

    // 默认继承原有导航栏的品牌色设计。
//
// 选中及未选中入口均使用主题主色，
// 主要通过滑块位置区分当前选中入口。
    selectedColor: Color =
        OtakuTheme.primaryForeground,
    unselectedColor: Color =
        OtakuTheme.primaryForeground,
    iconSize: Dp = 22.dp,

    iconLabelGap: Dp = 2.dp,

    showLabel: Boolean = true,

    labelStyle: TextStyle =
        MaterialTheme.typography.labelMedium.copy(
            fontSize = 12.sp
        )

) {

    require(proximity.isFinite()) {
        "Navigation item proximity must be finite."
    }

    require(
        iconSize.value.isFinite() &&
                iconSize.value > 0f
    ) {
        "Navigation icon size must be finite and positive."
    }

    require(
        iconLabelGap.value.isFinite() &&
                iconLabelGap.value >= 0f
    ) {
        "Navigation icon label gap must be finite and non-negative."
    }

    // ========================================================
    // 滑块联动颜色
    // ========================================================

    // 颜色由滑块的实际位置连续计算，
    // 不为每个导航项目单独创建颜色动画。
    //
    // 当滑块经过某个入口时，
    // 图标及文字颜色会自然过渡。
    val contentColor = lerp(
        start = unselectedColor,
        stop = selectedColor,
        fraction = proximity.coerceIn(0f, 1f)
    )

    // 禁用导航操作时降低内容强调程度。
    val resolvedContentColor =
        if (enabled) {
            contentColor
        } else {
            contentColor.copy(
                alpha = contentColor.alpha * 0.38f
            )
        }

    // ========================================================
    // 导航项目布局
    // ========================================================
    /**
     * 导航入口交互状态。
     *
     * 保留点击及选中状态处理能力，
     * 但不使用 Material 默认的点击涟漪效果。
     */
    val interactionSource = remember {
        MutableInteractionSource()
    }
    Column(
        // 保留原有导航栏无默认点击特效的设计。
// 仅通过滑块移动及弹簧动画提供视觉反馈，
// 不显示默认 Ripple 涟漪或矩形按压背景。
// 同时保留选中状态及无障碍语义。
        modifier = modifier.selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick
            ),

        horizontalAlignment =
            Alignment.CenterHorizontally,

        verticalArrangement =
            Arrangement.spacedBy(
                space = iconLabelGap,
                alignment = Alignment.CenterVertically
            )

    ) {

        // 保留项目原有的 Drawable 导航图标。
        //
        // 如果文字标签已经显示，
        // 则由标签承担入口名称的无障碍语义，
        // 避免屏幕阅读器重复朗读。
        Icon(
            painter = painterResource(
                id = destination.iconRes
            ),

            contentDescription =
                if (showLabel) {
                    null
                } else {
                    destination.label
                },

            tint = resolvedContentColor,

            modifier = Modifier.size(iconSize)
        )

        if (showLabel) {

            // 所有导航项目采用统一的单行文字区域。
            //
            // 极端窄屏或大字体环境下，
            // 使用省略号保护布局，
            // 不允许文字突破导航项目边界。
            Text(
                text = destination.label,

                modifier = Modifier.fillMaxWidth(),

                color = resolvedContentColor,

                style = labelStyle,

                textAlign = TextAlign.Center,

                minLines = 1,

                maxLines = 1,

                softWrap = false,

                overflow = TextOverflow.Ellipsis
            )
        }
    }
}