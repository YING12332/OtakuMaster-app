package com.example.otakumaster.ui.components.layout

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 通用内容区块标题。
 *
 * 支持主要标题、辅助说明、内容数量及操作按钮。
 *
 * 在窄屏或较大的系统字体下，
 * 操作按钮可以移动到标题下方，避免内容相互挤压。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun OtakuSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    count: Int? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    val hasAction = !actionText.isNullOrBlank() &&
            onAction != null

    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        // 基础组件自身的紧凑布局判断，
        // 不依赖后续全局窗口自适应系统。
        val stackedLayout =
            maxWidth < 280.dp || fontScale >= 1.5f

        if (stackedLayout && hasAction) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SectionHeaderContent(
                    title = title,
                    description = description,
                    count = count
                )

                TextButton(
                    onClick = { onAction?.invoke() },

                    // 区块操作文字使用高对比度品牌前景色。
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = OtakuTheme.primaryForeground
                    )
                ) {
                    Text(
                        text = actionText.orEmpty()
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionHeaderContent(
                    title = title,
                    description = description,
                    count = count,
                    modifier = Modifier.weight(1f)
                )

                if (hasAction) {
                    TextButton(
                        onClick = { onAction?.invoke() },

                        // 横向及纵向布局采用相同的操作颜色。
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = OtakuTheme.primaryForeground
                        )
                    ) {
                        Text(
                            text = actionText.orEmpty()
                        )
                    }
                }
            }
        }
    }
}

/**
 * 区块标题内部内容。
 *
 * 独立提取以供横向及纵向布局共同使用。
 */
@Composable
private fun SectionHeaderContent(
    title: String,
    description: String?,
    count: Int?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(
            vertical = 4.dp
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val displayTitle = if (count != null) {
            "$title ($count)"
        } else {
            title
        }

        Text(
            text = displayTitle,
            modifier = Modifier.semantics {
                heading()
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}