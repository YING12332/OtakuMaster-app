package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.OtakuTheme

/** 标题内容可独立使用，D5-D 将与统计卡片共用一层装饰背景。 */
@Composable
fun HomeSpaceIdentity(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showSupportingText: Boolean = true,
    avatarContent: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val narrow = maxWidth < 240.dp * scale
        val useCompact = compact || narrow
        val avatarSize = if (useCompact) 40.dp else 60.dp
        val padding = minOf(if (useCompact) 12.dp else 16.dp, maxWidth / 8f)
        Column(Modifier.fillMaxWidth().padding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // 极窄窗口只省略装饰头像；标题和真实操作仍保留。
                if (!narrow) HomeSpaceAvatar(avatarSize = avatarSize, avatarContent = avatarContent)
                HomeHeader(
                    modifier = Modifier.weight(1f),
                    title = "我的空间 ✦",
                    supportingText = if (showSupportingText) "记录我的动漫旅程 ♡" else null,
                    titleMaxLines = 2,
                    supportingTextMaxLines = 3,
                    titleColor = OtakuTheme.primaryForeground,
                    compact = useCompact
                )
            }
            // 操作单独一行，避免头像、标题和操作争抢宽度。调用方负责按钮尺寸及换行。
            if (actions != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), content = actions)
            }
        }
    }
}
