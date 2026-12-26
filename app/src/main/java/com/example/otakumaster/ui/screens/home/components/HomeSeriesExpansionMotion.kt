package com.example.otakumaster.ui.screens.home.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeSeriesExpansion
import kotlin.math.roundToInt

private val ExpansionSaver = listSaver<HomeSeriesExpansion, String>(
    save = { value -> value.byTab.flatMap { listOf(it.key.name, it.value) } },
    restore = { saved -> HomeSeriesExpansion(buildMap {
        saved.chunked(2).forEach { pair ->
            val tab = AnimeStatusTab.entries.firstOrNull { it.name == pair.firstOrNull() }
            val id = pair.getOrNull(1)
            if (tab != null && !id.isNullOrBlank()) put(tab, id)
        }
    }) }
)

@Composable
internal fun rememberHomeSeriesExpansion(): MutableState<HomeSeriesExpansion> =
    rememberSaveable(stateSaver = ExpansionSaver) { mutableStateOf(HomeSeriesExpansion()) }

internal class HomeSeriesMotion(initial: String?) {
    var renderedId by mutableStateOf(initial)
        private set
    val progress = Animatable(if (initial == null) 0f else 1f)

    // 旧面板先收起再插入新面板，任意时刻最多一个；快速点击取消旧协程并从当前进度继续。
    suspend fun moveTo(target: String?, animate: Boolean = true) {
        if (!animate) {
            progress.snapTo(if (target == null) 0f else 1f)
            renderedId = target
            return
        }
        if (renderedId != target) {
            if (renderedId != null) progress.animateTo(0f, tween(180))
            renderedId = target
        }
        if (target != null) progress.animateTo(1f, tween(220))
        else progress.snapTo(0f)
    }
}

/** 每个成员仍是独立惰性项，只缩放实际已组合项的高度，不一次性组合全系列。 */
internal fun Modifier.homeSeriesReveal(progress: () -> Float): Modifier = clipToBounds()
    .layout { measurable, constraints ->
        val child = measurable.measure(constraints.copy(minHeight = 0))
        val fraction = progress().coerceIn(0f, 1f)
        // 动画起点也保留最小高度，避免 LazyColumn 将大量零高度项全量组合。
        val height = maxOf(1, (child.height * fraction).roundToInt())
            .coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(child.width, height) { child.placeRelative(0, 0) }
    }.graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
