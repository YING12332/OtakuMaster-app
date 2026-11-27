package com.example.otakumaster.ui.components.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 通用错误状态。
 *
 * 用于页面加载失败、数据读取异常或其他需要向用户
 * 展示错误说明的场景。
 *
 * 调用方可以决定是否提供重试操作。
 *
 * description 应提供适合用户阅读的错误说明，
 * 不建议直接传入异常堆栈或内部实现信息。
 */
@Composable
fun OtakuErrorState(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    retryText: String = "重试",
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = 24.dp,
                vertical = 32.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.error
            )

            Spacer(
                modifier = Modifier.height(16.dp)
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )

        if (!description.isNullOrBlank()) {
            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (onRetry != null) {
            Spacer(
                modifier = Modifier.height(24.dp)
            )

            OutlinedButton(
                onClick = onRetry,

                // 重试属于普通操作，使用品牌前景色，
                // 而不是表示危险操作的错误颜色。
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = OtakuTheme.primaryForeground
                )
            ) {
                Text(
                    text = retryText
                )
            }
        }
    }
}