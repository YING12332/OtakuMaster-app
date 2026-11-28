package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 首页公共头部组件。
 *
 * 负责提供首页标题及可选辅助信息。
 *
 * 设计原则：
 *
 * 1. 不使用固定页面头部高度；
 * 2. 支持主题及深浅色模式；
 * 3. 支持系统字体缩放；
 * 4. 避免过长文字挤压右侧关键操作；
 * 5. 不主动添加默认点击效果；
 * 6. 不依赖数据库及导航控制器；
 * 7. 没有辅助信息时不保留额外空白；
 * 8. 没有操作时不显示无效占位。
 *
 * 本组件不负责系统 Insets、
 * 一级导航区域及页面水平边距。
 *
 * 上述布局由外层首页框架统一处理。
 */
@Composable
fun HomeHeader(

    /**
     * 首页主标题。
     */
    title: String = "番剧库",

    /**
     * 外部布局 Modifier。
     */
    modifier: Modifier = Modifier,

    /**
     * 可选辅助信息。
     *
     * 例如真实查询统计或页面说明。
     *
     * null 或空白字符串时不显示。
     */
    supportingText: String? = null,

    /**
     * 主标题最大显示行数。
     *
     * 默认使用单行标题，
     * 避免占用过多首页垂直空间。
     */
    titleMaxLines: Int = 1,

    /**
     * 辅助信息最大显示行数。
     */
    supportingTextMaxLines: Int = 2,

    /**
     * 主标题颜色。
     *
     * 使用主题语义颜色，
     * 避免在深浅色模式中使用固定文字颜色。
     */
    titleColor: Color =
        MaterialTheme.colorScheme.onSurface,

    /**
     * 辅助信息颜色。
     */
    supportingTextColor: Color =
        MaterialTheme.colorScheme.onSurfaceVariant,

    /**
     * 是否使用紧凑标题样式。
     *
     * 当外层布局仍希望显示标题，
     * 但需要减少头部空间占用时可以启用。
     */
    compact: Boolean = false,

    /**
     * 可选右侧操作区域。
     *
     * 该插槽可以承载已经实现的快捷操作。
     *
     * 具体按钮尺寸、点击语义及视觉反馈
     * 由实际操作组件负责。
     *
     * 当前没有操作时保持 null。
     */
    actions: (@Composable RowScope.() -> Unit)? = null

) {

    require(titleMaxLines >= 1) {
        "titleMaxLines 必须至少为 1"
    }

    require(supportingTextMaxLines >= 1) {
        "supportingTextMaxLines 必须至少为 1"
    }

    val titleStyle = if (compact) {

        MaterialTheme.typography.titleLarge

    } else {

        MaterialTheme.typography.headlineSmall
    }

    Row(

        modifier = modifier.fillMaxWidth(),

        verticalAlignment = Alignment.CenterVertically,

        horizontalArrangement = Arrangement.spacedBy(12.dp)

    ) {

        Column(

            // 标题区域使用剩余宽度，
            // 避免长标题挤出右侧操作区域。
            modifier = Modifier.weight(1f),

            verticalArrangement = Arrangement.spacedBy(4.dp)

        ) {

            Text(

                text = title,

                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        heading()
                    },

                style = titleStyle,

                color = titleColor,

                maxLines = titleMaxLines,

                softWrap = titleMaxLines > 1,

                overflow = TextOverflow.Ellipsis
            )

            if (!supportingText.isNullOrBlank()) {

                Text(

                    text = supportingText,

                    modifier = Modifier.fillMaxWidth(),

                    style = MaterialTheme.typography.bodyMedium,

                    color = supportingTextColor,

                    maxLines = supportingTextMaxLines,

                    softWrap = supportingTextMaxLines > 1,

                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 仅在调用方提供实际操作内容时，
        // 才创建右侧操作区域。
        //
        // 不为未来尚未实现的按钮
        // 保留空白宽度。
        if (actions != null) {

            Row(

                verticalAlignment = Alignment.CenterVertically,

                horizontalArrangement =
                    Arrangement.spacedBy(4.dp),

                content = actions
            )
        }
    }
}