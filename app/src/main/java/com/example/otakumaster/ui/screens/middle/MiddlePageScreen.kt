package com.example.otakumaster.ui.screens.middle

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.pager.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.screens.memories.*
import com.example.otakumaster.ui.screens.middle.components.EpisodeList
import kotlinx.coroutines.launch

@Composable
internal fun MiddlePageScreen(defaultMemories: Boolean = false, openSection: (MemorySection) -> Unit = {},
    onAnimeClick: (String) -> Unit) {
    val planScroll = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val pager = rememberPagerState(initialPage = if (defaultMemories) 1 else 0) { 2 }
    val scope = rememberCoroutineScope()
    val motion = LocalAnimations.current
    val memories = pager.currentPage == 1
    val feedback = rememberTapFeedback()
    fun select(index: Int) {
        scope.launch { if (motion) pager.animateScrollToPage(index) else pager.scrollToPage(index) }
    }
    GlassPage(if (memories) GlassLocation.Memories else GlassLocation.Plan) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (memories) "我的回忆" else "观看计划", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Box(Modifier.weight(1.15f), contentAlignment = Alignment.CenterEnd) {
                    Box(Modifier.widthIn(max = 290.dp).pointerInput(motion, feedback) {
                        var distance = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { distance = 0f },
                            onDragEnd = {
                                if (kotlin.math.abs(distance) > 16.dp.toPx()) {
                                    val next = if (distance > 0) 1 else 0
                                    if (next != pager.currentPage) { feedback(); select(next) }
                                }
                            }
                        ) { change, drag -> change.consume(); distance += drag }
                    }) {
                        GlassSegments(listOf(0, 1), pager.currentPage, { if (it == 0) "计划" else "回忆" },
                            { "plan_tab_$it" }, ripple = false) { select(it) }
                    }
                }
            }
            HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f)) { index ->
                if (index == 0) EpisodeList(onAnimeClick, planScroll) else Memories(openSection, onAnimeClick)
            }
        }
    }
}
