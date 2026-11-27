package com.example.otakumaster.ui.components.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 通用加载状态。
 *
 * progress 为 null 时显示不确定进度；
 * progress 不为 null 时显示指定进度。
 *
 * 进度值范围为 0f 至 1f。
 *
 * 组件只展示当前加载状态，不负责启动或管理异步任务。
 */
@Composable
fun OtakuLoadingState(
    modifier: Modifier = Modifier,
    message: String? = null,
    progress: Float? = null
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
        val validProgress = progress
            ?.takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f)

        if (validProgress == null) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = OtakuTheme.primaryForeground,
                strokeWidth = 3.dp
            )
        } else {
            CircularProgressIndicator(
                progress = { validProgress },
                modifier = Modifier.size(36.dp),
                color = OtakuTheme.primaryForeground,
                strokeWidth = 3.dp
            )
        }

        if (!message.isNullOrBlank()) {
            Spacer(
                modifier = Modifier.height(16.dp)
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}