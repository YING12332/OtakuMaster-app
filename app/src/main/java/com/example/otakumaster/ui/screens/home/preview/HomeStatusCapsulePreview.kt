package com.example.otakumaster.ui.screens.home.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.components.HomeLibraryToolbar
import com.example.otakumaster.ui.screens.home.components.HomeStatusCapsule
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import com.example.otakumaster.ui.theme.OtakuMasterTheme

/** OTK-08 C：专项预览使用正式组件，无数据库、无虚构业务统计。 */
@Composable
private fun StatusCapsuleSample(dark: Boolean = false, initialTab: AnimeStatusTab = AnimeStatusTab.ALL) {
    OtakuMasterTheme(darkTheme = dark, dynamicColor = false) {
        var tab by rememberSaveable { mutableStateOf(initialTab) }
        var folded by rememberSaveable { mutableStateOf(false) }
        var sort by rememberSaveable { mutableStateOf(HomeLibrarySort.Recent) }
        var mode by rememberSaveable { mutableStateOf(HomeLibraryDisplayMode.Grid) }
        var requests by rememberSaveable { mutableIntStateOf(0) }
        var animate by rememberSaveable { mutableStateOf(true) }
        fun select(target: AnimeStatusTab) {
            if (target != tab) { tab = target; requests += 1 }
        }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("正式工具栏 · 32dp / 16dp", style = MaterialTheme.typography.titleSmall)
            HomeLibraryToolbar(tab, ::select, folded, { folded = !folded }, sort, { sort = it },
                mode, { mode = if (mode == HomeLibraryDisplayMode.Grid) HomeLibraryDisplayMode.List else HomeLibraryDisplayMode.Grid })
            Text("独立胶囊 · 动画测试", style = MaterialTheme.typography.titleSmall)
            HomeStatusCapsule(tab, ::select, animationEnabled = animate)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("独立胶囊动画", Modifier.weight(1f))
                Switch(checked = animate, onCheckedChange = { animate = it })
            }
            Text("实际选中：${tab.label} · 演示切换请求：$requests")
            TextButton(onClick = { tab = AnimeStatusTab.DROPPED }) { Text("模拟外部切换至弃番") }
            TextButton(onClick = { tab = AnimeStatusTab.ALL; requests = 0 }) { Text("重置") }
        }
    }
}

@Preview(name = "OTK-08 · 393dp Light", widthDp = 393, heightDp = 450, showBackground = true)
@Composable private fun StatusLight() = StatusCapsuleSample()

@Preview(name = "OTK-08 · 393dp Dark", widthDp = 393, heightDp = 450, showBackground = true)
@Composable private fun StatusDark() = StatusCapsuleSample(dark = true, initialTab = AnimeStatusTab.PLAN)

@Preview(name = "OTK-08 · 280dp Narrow", widthDp = 280, heightDp = 490, showBackground = true)
@Composable private fun StatusNarrow() = StatusCapsuleSample(initialTab = AnimeStatusTab.DROPPED)

@Preview(name = "OTK-08 · Font 200%", widthDp = 393, heightDp = 760, fontScale = 2f, showBackground = true)
@Composable private fun StatusLargeFont() = StatusCapsuleSample()

@Preview(name = "OTK-08 · 760dp Wide", widthDp = 760, heightDp = 450, showBackground = true)
@Composable private fun StatusWide() = StatusCapsuleSample(dark = true)
