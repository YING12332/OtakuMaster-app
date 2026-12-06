package com.example.otakumaster.ui.screens.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 宽屏双列详情页使用的左侧标题栏。
 *
 * 标题栏只占据左侧信息列，不再压缩右侧痕迹列表的可视高度。
 */
@Composable
internal fun DetailPaneTopBar(
    title: String,
    onBack: () -> Unit,
    backEnabled: Boolean,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(enabled = backEnabled, onClick = onBack) {
            Icon(Icons.Default.ArrowBackIosNew, contentDescription = "返回")
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        actions()
    }
}

/**
 * 宽屏详情页的左下角操作区。
 *
 * 右侧痕迹列不放置此操作区，因此可以从窗口顶部完整延伸到底部。
 */
@Composable
internal fun DetailPaneBottomAction(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 8.dp),
        contentAlignment = Alignment.CenterStart,
        content = content
    )
}

/**
 * 统一的更多操作入口，调用方提供具体菜单项。
 */
@Composable
internal fun DetailPaneMoreAction(
    enabled: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Box(modifier) {
        IconButton(
            enabled = enabled,
            onClick = { onExpandedChange(true) },
            modifier = Modifier.testTag("detail_pane_more_button")
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
        }
        DetailDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { onExpandedChange(false) },
            content = content
        )
    }
}
