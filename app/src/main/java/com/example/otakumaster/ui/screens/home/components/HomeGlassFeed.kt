package com.example.otakumaster.ui.screens.home.components

import kotlinx.coroutines.launch
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.LazyLayoutScrollScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.screens.home.layout.LocalHomeWallpaperSource
import com.example.otakumaster.core.GlassLocation
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalInspectionMode
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur

// 详情页也复用 HomeTextCard，只有首页列表启用轻量材质。
internal val LocalListStartAction = compositionLocalOf<(() -> Unit)?> { null }
internal val LocalHomeGlassCards = staticCompositionLocalOf { false }
internal val LocalCardMotion = compositionLocalOf<State<Boolean>?> { null }

/**
 * 列表只放同高的吸顶占位，保留原有 key、滚动锚点和吸顶算法。
 * 实际工具栏只组合一次，独立绘制在采样层外，避免背景包含玻璃自身。
 */
@Composable
internal fun HomeGlassFeed(
    state: LazyListState,
    padding: PaddingValues,
    pinnedKey: String,
    controlsMaxHeight: Dp,
    gap: Dp,
    header: (@Composable () -> Unit)?,
    controls: (@Composable () -> Unit)?,
    items: LazyListScope.(remainingHeight: Dp) -> Unit
) {
    val returnFade = remember(state) { mutableFloatStateOf(1f) }
    val toolbarProfile = glassAt(GlassLocation.Controls)
    val cardProfile = glassAt(GlassLocation.Cards)
    val glassCards = cardProfile.quality != GlassQuality.Off && controls != null &&
        LocalView.current.isHardwareAccelerated && !LocalInspectionMode.current
    val feedLayer = if (controls != null) rememberGlassSource(toolbarProfile.quality) else null
    val wallpaper = LocalHomeWallpaperSource.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val phase = lifecycle.currentStateFlow.collectAsState()
    val cardMotion = remember(state, phase) {
        derivedStateOf { phase.value != Lifecycle.State.RESUMED || state.isScrollInProgress }
    }
    val pinned by remember(state, pinnedKey) {
        derivedStateOf { state.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == pinnedKey }?.offset?.let { it <= 0 } == true }
    }
    val source = if (wallpaper != null && feedLayer != null) {
        rememberCombinedBackdrop(wallpaper, feedLayer)
    } else feedLayer
    val colors = MaterialTheme.colorScheme
    val direction = LocalLayoutDirection.current
    val sides = PaddingValues(start = padding.calculateStartPadding(direction),
        end = padding.calculateEndPadding(direction))
    val scroll = rememberScrollState()
    SubcomposeLayout(Modifier.fillMaxSize().clipToBounds()) { bounds ->
        val toolbar = if (controls == null) null else subcompose("toolbar") {
            // 未吸顶时控件下方只有等高空位，直接取固定底图即可。
            val controlsSource = if (!pinned && feedLayer != null && wallpaper != null) wallpaper else source
            // 绑定当前实际展示的分组/搜索会话，不读已离屏的列表控制器。
            val pinIndex = if (header == null) 0 else 1
            val pastStart by remember(state, pinIndex) {
                derivedStateOf {
                    state.firstVisibleItemIndex > pinIndex ||
                        (state.firstVisibleItemIndex == pinIndex && state.firstVisibleItemScrollOffset > 0)
                }
            }
            val scope = rememberCoroutineScope()
            var returning by remember(state) { mutableStateOf(false) }
            val motion = LocalAnimations.current
            val toStart = remember(state, pinIndex, motion, scope) {
                {
                    if (!returning) scope.launch {
                        returning = true
                        try {
                            if (motion) state.returnToControls(pinIndex, returnFade)
                            else state.scrollToItem(pinIndex)
                        } finally {
                            returnFade.floatValue = 1f
                            returning = false
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalListStartAction provides (if (pinned && (pastStart || returning)) toStart else null), LocalGlassSource provides controlsSource,
                LocalGlassQuality provides toolbarProfile.quality, LocalGlassTuning provides toolbarProfile.tuning) {
                Box(Modifier.fillMaxWidth().heightIn(max = controlsMaxHeight)
                    .testTag("home_pinned_controls")
                    .scrollable(state, Orientation.Vertical, reverseDirection = true)) {
                    if (controlsSource != null) {
                        val opacity = animateFloatAsState(if (pinned) 1f else 0f,
                            tween(if (LocalAnimations.current) 240 else 0), label = "pin")
                        if (pinned || opacity.value > 0f) {
                            PinnedScrim(controlsSource, opacity, Modifier.matchParentSize())
                        }
                    }
                    Column(Modifier.fillMaxWidth()
                        .then(if (source == null && pinned) Modifier.background(colors.background) else Modifier)
                        .verticalScroll(scroll).padding(sides)
                        .padding(top = if (source == null) 0.dp else 6.dp, bottom = gap)) { controls() }
                }
            }
        }.single().measure(bounds.copy(minHeight = 0))
        val reserved = (toolbar?.height ?: 0).toDp()
        // 反馈只有一行，首帧就要填满工具栏以下的空间，避免短列表被迫向前回滚。
        val remainingHeight = if (header != null && toolbar != null) {
            (bounds.maxHeight - toolbar.height - padding.calculateBottomPadding().roundToPx())
                .coerceAtLeast(0).toDp()
        } else 0.dp
        val feed = subcompose("feed") {
            val background = when {
                // 未吸顶时工具栏只读取静态底图，避免列表同时被导航栏和工具栏重复录制。
                feedLayer == null || (wallpaper != null && !pinned) -> Modifier
                wallpaper != null -> Modifier.layerBackdrop(feedLayer)
                else -> Modifier.layerBackdrop(feedLayer).background(colors.background)
            }
            CompositionLocalProvider(LocalHomeGlassCards provides glassCards, LocalCardMotion provides cardMotion,
                LocalGlassQuality provides cardProfile.quality, LocalGlassTuning provides cardProfile.tuning) {
                LazyColumn(state = state, modifier = Modifier.fillMaxSize().testTag("home_library_feed")
                    .then(background).graphicsLayer { alpha = returnFade.floatValue }, contentPadding = padding) {
                    if (header != null) item(key = "home_header", contentType = "header") { header() }
                    if (controls != null) stickyHeader(key = pinnedKey, contentType = "controls") {
                        Spacer(Modifier.fillMaxWidth().height(reserved))
                    }
                    items(remainingHeight)
                }
            }
        }.single().measure(bounds)
        layout(bounds.maxWidth, bounds.maxHeight) {
            feed.place(0, 0)
            if (toolbar != null) {
                // 在放置阶段跟随真实吸顶位置，不让整个列表随每一像素滚动重组。
                val info = state.layoutInfo
                val pin = info.visibleItemsInfo.firstOrNull { it.key == pinnedKey }
                val y = pin?.let { it.offset - info.viewportStartOffset } ?: bounds.maxHeight
                toolbar.placeWithLayer(0, y)
            }
        }
    }
}

// 使用一个可被手势打断的滚动事务。远距离先跳过屏外行，最后只滚动一个视口以内。
private suspend fun LazyListState.returnToControls(pin: Int, opacity: MutableFloatState) {
    scroll {
        val list = LazyLayoutScrollScope(this@returnToControls, this)
        val viewport = layoutInfo.viewportSize.height.toFloat()
        val pinSize = layoutInfo.visibleItemsInfo.firstOrNull { it.index == pin }?.size ?: 0
        val nearby = when (firstVisibleItemIndex) {
            pin -> firstVisibleItemScrollOffset.toFloat()
            pin + 1 -> (pinSize + firstVisibleItemScrollOffset).toFloat()
            else -> Float.POSITIVE_INFINITY
        }
        val distance = if (nearby <= viewport && pinSize > 0) nearby else {
            animate(1f, .35f, animationSpec = tween(75)) { value, _ -> opacity.floatValue = value }
            list.snapToItem(pin, 0)
            // 实际消费量可能受短列表、尾部补白影响，不能用估算行高回滚。
            scrollBy(viewport * .82f)
        }
        val initialAlpha = opacity.floatValue
        var moved = 0f
        animate(0f, 1f, animationSpec = tween(325, easing = LinearOutSlowInEasing)) { progress, _ ->
            opacity.floatValue = initialAlpha + (1f - initialAlpha) * (progress * 1.6f).coerceAtMost(1f)
            moved += scrollBy(-distance * progress - moved)
        }
        if (firstVisibleItemIndex != pin || firstVisibleItemScrollOffset != 0) list.snapToItem(pin, 0)
    }
}

/** 只对吸顶背景做羽化，玻璃按钮与文字在蒙版外绘制，四周不再叠加整块卡片阴影。 */
@Composable
private fun PinnedScrim(source: Backdrop, opacity: State<Float>, modifier: Modifier) {
    val material = glassMaterial(GlassStyle.Frosted, LocalGlassQuality.current)
    Box(modifier.graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        alpha = opacity.value
        translationY = 7.dp.toPx() * (1f - opacity.value)
        scaleX = .96f + .04f * opacity.value
        scaleY = .90f + .10f * opacity.value
    }.drawWithCache {
        val edge = (16.dp.toPx() / size.width.coerceAtLeast(1f)).coerceAtMost(.25f)
        val fade = Brush.verticalGradient(
            0f to Color.Black, .78f to Color.Black, 1f to Color.Transparent
        )
        val sides = Brush.horizontalGradient(
            0f to Color.Transparent, edge to Color.Black,
            1f - edge to Color.Black, 1f to Color.Transparent
        )
        onDrawWithContent {
            drawContent()
            drawRect(fade, blendMode = BlendMode.DstIn)
            drawRect(sides, blendMode = BlendMode.DstIn)
        }
    }.drawPlainBackdrop(
        backdrop = source,
        shape = { RectangleShape },
        effects = { blur(material.blur.toPx()) },
        onDrawSurface = { drawRect(material.tint) }
    ))
}
