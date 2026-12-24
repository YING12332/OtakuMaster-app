package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.example.otakumaster.ui.glass.*

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.OtakuTheme

/** G-R1：原随机番剧入口迁到共享卡片，不占右侧三个工具位置。 */
@Composable
fun HomeRandomAnimeAction(modifier: Modifier = Modifier, onClick: () -> Unit) {
    // 如果列表大于1，排除上一次抽到的，避免连续重复。
    // 上述为旧规则；OTK-14 改为会话内无放回抽取，状态提升到首页返回栈。
    val glass = LocalGlassSource.current != null
    val action: @Composable () -> Unit = {
        IconButton(onClick = onClick, modifier = modifier.size(48.dp).testTag("home_random_open")) {
            Icon(Icons.Default.Shuffle, "随机想看番剧",
                tint = if (glass) MaterialTheme.colorScheme.onPrimaryContainer else OtakuTheme.primaryForeground,
                modifier = Modifier.size(22.dp))
        }
    }
    if (glass) OtakuGlassSurface(shape = CircleShape, style = GlassStyle.Clear) { action() }
    else action()
}
