package com.example.otakumaster.ui.screens.home.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.model.HomeTagFilter

/** 与统计处于同一个 LazyColumn 项，保持原浏览锚点固定前缀。 */
@Composable
internal fun HomeActiveTagFilters(
    filter: HomeTagFilter,
    onRemove: (String) -> Unit,
    onClear: () -> Unit
) {
    if (!filter.active) return

    // OTK-12 R1：首页已生效的筛选标签统一使用主题色。
    // 与排序与筛选页面中的已选标签保持一致。
    val scheme = MaterialTheme.colorScheme

    val activeTagColors = InputChipDefaults.inputChipColors(
        selectedContainerColor = scheme.primary,
        selectedLabelColor = scheme.onPrimary
    )

    LazyRow(
        Modifier
            .fillMaxWidth()
            .testTag("home_active_tags"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            Text(
                filter.mode.label,
                style = MaterialTheme.typography.labelSmall
            )
        }

        items(
            filter.tags.toList(),
            key = { it }
        ) { tag ->
            InputChip(
                selected = true,
                onClick = { onRemove(tag) },
                label = { Text("$tag ×") },
                colors = activeTagColors
            )
        }

        item {
            TextButton(onClick = onClear) {
                Text("清除")
            }
        }
    }
}