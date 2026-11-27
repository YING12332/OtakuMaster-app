package com.example.otakumaster.ui.navigation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 通用页面顶部工具栏。
 *
 * 用于番剧详情、系列详情、添加页面、
 * 编辑页面、搜索页面及其他二级页面。
 *
 * 设计要求：
 *
 * 1. 返回按钮及操作按钮拥有独立区域；
 * 2. 标题仅使用剩余可用宽度；
 * 3. 超长标题不得挤压重要操作；
 * 4. 标题显示省略不修改原始字符串；
 * 5. 支持中英日混合名称；
 * 6. 支持系统大字体；
 * 7. 不采用限制文字的固定工具栏高度；
 * 8. 深浅色主题同步适配。
 *
 * 本组件不直接依赖 NavController。
 *
 * 系统安全区域由外部导航框架统一处理。
 *
 * title：
 * 页面完整原始标题。
 *
 * subtitle：
 * 可选辅助标题。
 *
 * onBack：
 * 返回操作。为 null 时不显示返回按钮。
 *
 * actions：
 * 工具栏右侧操作区域。
 */
@Composable
fun OtakuTopAppBar(

    title: String,

    modifier: Modifier = Modifier,

    subtitle: String? = null,

    onBack: (() -> Unit)? = null,

    titleMaxLines: Int = 1,

    minHeight: Dp = 56.dp,

    showDivider: Boolean = false,

    backEnabled: Boolean = true,

    containerColor: Color =
        MaterialTheme.colorScheme.surface,

    titleColor: Color =
        MaterialTheme.colorScheme.onSurface,

    subtitleColor: Color =
        MaterialTheme.colorScheme.onSurfaceVariant,

    navigationIconColor: Color =
        MaterialTheme.colorScheme.onSurface,

    actions: @Composable RowScope.() -> Unit = {}

) {

    require(titleMaxLines >= 1) {

        "Top app bar title maximum lines must be at least 1."
    }

    require(

        minHeight.value.isFinite() &&
                minHeight.value > 0f

    ) {

        "Top app bar minimum height must be finite and positive."
    }

    Column(

        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)

    ) {

        Row(

            modifier = Modifier
                .fillMaxWidth()
                .heightIn(
                    min = maxOf(
                        minHeight,
                        48.dp
                    )
                )
                .padding(
                    horizontal = 4.dp,
                    vertical = 4.dp
                ),

            verticalAlignment =
                Alignment.CenterVertically

        ) {

            // ================================================
            // 左侧返回操作区域
            // ================================================

            if (onBack != null) {

                IconButton(

                    onClick = onBack,

                    enabled = backEnabled,

                    modifier = Modifier.size(
                        48.dp
                    )

                ) {

                    Icon(

                        imageVector =
                            Icons.AutoMirrored.Filled.ArrowBack,

                        contentDescription =
                            "返回",

                        tint =
                            if (backEnabled) {

                                navigationIconColor

                            } else {

                                navigationIconColor.copy(

                                    alpha =
                                        navigationIconColor.alpha *
                                                0.38f
                                )
                            }
                    )
                }
            }

            // ================================================
            // 中间标题区域
            // ================================================

            // 使用 weight 分配剩余宽度。
            //
            // 不允许超长番剧名称
            // 挤占左侧返回按钮或右侧操作区域。
            Column(

                modifier = Modifier
                    .weight(1f)
                    .padding(
                        horizontal = 8.dp,
                        vertical = 4.dp
                    ),

                verticalArrangement =
                    Arrangement.spacedBy(
                        2.dp
                    )

            ) {

                Text(

                    text = title,

                    modifier = Modifier.fillMaxWidth(),

                    color = titleColor,

                    style =
                        MaterialTheme.typography.titleLarge,

                    maxLines = titleMaxLines,

                    softWrap = titleMaxLines > 1,

                    overflow =
                        TextOverflow.Ellipsis
                )

                if (!subtitle.isNullOrEmpty()) {

                    Text(

                        text = subtitle,

                        modifier =
                            Modifier.fillMaxWidth(),

                        color = subtitleColor,

                        style =
                            MaterialTheme.typography.labelMedium,

                        maxLines = 1,

                        softWrap = false,

                        overflow =
                            TextOverflow.Ellipsis
                    )
                }
            }

            // ================================================
            // 右侧操作区域
            // ================================================

            Row(

                verticalAlignment =
                    Alignment.CenterVertically,

                content = actions
            )
        }

        if (showDivider) {

            HorizontalDivider(

                color =
                    MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

/**
 * OtakuMaster 顶部工具栏图标操作。
 *
 * 提供统一的最小触控范围，
 * 供搜索、更多菜单、编辑、
 * 分享及其他页面操作使用。
 *
 * 不限制具体图标来源。
 *
 * 调用方可使用项目自定义 Drawable，
 * 也可以使用 Material Icons。
 */
@Composable
fun OtakuTopAppBarAction(

    onClick: () -> Unit,

    modifier: Modifier = Modifier,

    enabled: Boolean = true,

    icon: @Composable () -> Unit

) {

    IconButton(

        onClick = onClick,

        enabled = enabled,

        modifier = modifier.size(48.dp)

    ) {

        Box(

            contentAlignment = Alignment.Center

        ) {

            icon()
        }
    }
}