package com.example.otakumaster.ui.screens.home.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.example.otakumaster.ui.glass.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.otakumaster.data.query.AnimeStatus
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderGeometry
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderPhysicsConfig
import com.example.otakumaster.ui.navigation.slider.OtakuSliderSnapMode
import com.example.otakumaster.ui.navigation.slider.rememberOtakuNavigationSliderState
import com.example.otakumaster.ui.screens.home.interaction.homeStatusCapsuleGesture
import com.example.otakumaster.ui.screens.home.layout.calculateHomeStatusCapsuleMetrics
import com.example.otakumaster.ui.screens.home.layout.homeStatusRevealOffset
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.theme.LightPrimaryForeground
import com.example.otakumaster.ui.theme.LightSecondaryForeground
import com.example.otakumaster.ui.theme.LightTertiaryForeground
import com.example.otakumaster.ui.theme.animeStatusColors
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * OTK-08：五状态连续胶囊。固定外壳、唯一选中滑块与独立文字触控层。
 * 默认视觉高度 32dp / 滑块 26dp / 内边距 3dp；分类触控行至少 48dp。
 * 真实选中状态由调用方持有，拖动过程中不发送业务查询请求。
 * 不显示分类数量，不依赖 Repository，也不修改全局导航或主题。
 */
@Composable
fun HomeStatusCapsule(
    selectedTab: AnimeStatusTab,
    onTabChange: (AnimeStatusTab) -> Unit,
    modifier: Modifier = Modifier,
    animationEnabled: Boolean = LocalAnimations.current,
    includeAll: Boolean = true,
    enabled: Boolean = true
) {
    // 当前五个中文分类保持固定从左至右的次序，与轨道物理坐标一致。
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        // OTK-15：添加页复用同一轨道、滑块、配色和手势，默认仍为首页五分类。
        val tabs = remember(includeAll) { AnimeStatusTab.entries.filter { includeAll || it != AnimeStatusTab.ALL } }
        val scheme = MaterialTheme.colorScheme
        val trackColor = scheme.surfaceContainerHigh
        // 主题的三组品牌前景色已经在 R2 互换；不能直接使用旧状态 accent。
        // 上述是旧 R2 配色约束；OTK-10-R3 改为固定品牌背景与深色文字，弃番保持旧算法。
        val palettes = tabs.map { homeStatusCapsulePalette(it) }
        val labelStyle = MaterialTheme.typography.labelLarge
        val density = LocalDensity.current
        val labelHeight = with(density) { labelStyle.lineHeight.toDp() }
        val minItemWidth = maxOf(48.dp, with(density) { (labelStyle.fontSize * 2).toDp() } + 16.dp)
        val glass = LocalGlassSource.current != null
        val trackHeight = maxOf(if (glass) 38.dp else 32.dp, labelHeight + 12.dp)
        val sliderHeight = trackHeight - 6.dp
        val touchHeight = maxOf(48.dp, trackHeight + 4.dp)
        val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
        val state = rememberOtakuNavigationSliderState(selectedIndex, tabs.size)
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        val latestTab by rememberUpdatedState(selectedTab)
        val latestCallback by rememberUpdatedState(onTabChange)
        val latestEnabled by rememberUpdatedState(enabled)
        val physics = remember { OtakuNavigationSliderPhysicsConfig(stiffness = 230f,
            dampingRatio = .79f, snapMode = OtakuSliderSnapMode.VelocityAware) }

        LaunchedEffect(state, selectedIndex, animationEnabled) {
            state.synchronizeSelection(scope, selectedIndex, physics, animate = animationEnabled)
        }
        DisposableEffect(state) { onDispose { state.resetToSelection() } }

        // 选中项只由点击或正常释放提交；视觉动画与实际选中语义分离。
        fun submit(index: Int) {
            val tab = tabs[index]
            if (latestEnabled && tab != latestTab) latestCallback(tab)
        }
        // 必须在 pointerInput 的长期协程中读取最新回调，而不是捕获旧重组实例。
        val latestSubmit by rememberUpdatedState<(Int) -> Unit>({ submit(it) })

        BoxWithConstraints(modifier.fillMaxWidth().height(touchHeight).selectableGroup()) {
            val viewport = constraints.maxWidth
            val minWidthPx = with(density) { minItemWidth.roundToPx() }.coerceAtLeast(1)
            val insetPx = with(density) { 3.dp.roundToPx() }
            val metrics = remember(viewport, minWidthPx, insetPx, tabs.size) {
                calculateHomeStatusCapsuleMetrics(viewport, minWidthPx, insetPx, tabs.size)
            }
            val geometry = remember(metrics) {
                OtakuNavigationSliderGeometry(metrics.contentWidthPx.toFloat(),
                    metrics.itemWidthPx.toFloat(), metrics.edgePaddingPx, metrics.itemCount)
            }
            val itemWidth = with(density) { metrics.itemWidthPx.toDp() }
            val contentWidth = with(density) { metrics.contentWidthPx.toDp() }
            val sliderTop = with(density) { ((touchHeight - sliderHeight) / 2).toPx() }
            val sliderHeightPx = with(density) { sliderHeight.toPx() }
            val edgeZone = with(density) { 22.dp.toPx() }
            val edgeVelocity = with(density) { 520.dp.toPx() }

            // 滚动容器首次测量或窗口宽度变化后，确保实际选中项可以完整看到。
            // 拖动期间由手势层掌管滚动；普通手动浏览隐藏分类时不强制拉回。
            LaunchedEffect(selectedIndex, metrics, scroll.maxValue, state.isDragging, animationEnabled) {
                if (!state.isDragging && scroll.maxValue != Int.MAX_VALUE) {
                    val target = homeStatusRevealOffset(metrics, selectedIndex, scroll.value)
                        .coerceAtMost(scroll.maxValue)
                    if (target != scroll.value) {
                        if (animationEnabled) scroll.animateScrollTo(target) else scroll.scrollTo(target)
                    }
                }
            }

            // 使用滑块实际位置在相邻状态之间插值，与 HTML 原型保持一致。
            val position = state.positionFraction.coerceIn(0f, 1f) * tabs.lastIndex
            val lower = floor(position).toInt().coerceIn(0, tabs.lastIndex)
            val upper = (lower + 1).coerceAtMost(tabs.lastIndex)
            // 插值最终背景（含 alpha），端点即对应分类的精确静止配色。
            val fraction = position - lower
            val sliderColor = when {
                fraction == 0f -> palettes[lower].background
                fraction == 1f -> palettes[upper].background
                else -> lerp(palettes[lower].background, palettes[upper].background, fraction)
            }

            Box(Modifier.fillMaxSize().then(if (enabled) Modifier.homeStatusCapsuleGesture(scope, state, geometry, scroll,
                viewport.toFloat(), sliderTop, sliderHeightPx, edgeZone, edgeVelocity, physics,
                animationEnabled, onTargetSelected = { latestSubmit(it) }) else Modifier)) {
                // 视觉层独立于文字与手势。只导出轨道表面，滑块永远不会采样到自身。
                val track = Modifier.align(Alignment.Center).fillMaxWidth().height(trackHeight)
                val thumb = Modifier.align(Alignment.CenterStart).absoluteOffset {
                        IntOffset((state.offsetPx(geometry) - scroll.value).roundToInt(), 0)
                }.size(itemWidth, sliderHeight)
                if (glass) {
                    val stretch by animateFloatAsState(
                        if (animationEnabled && state.isDragging) 1.08f else 1f, label = "tabStretch"
                    )
                    OtakuGlassSurface(track, GlassStyle.Regular, CircleShape, exportSurface = true) {
                        Box(Modifier.fillMaxSize().background(scheme.surface.copy(alpha = .53f)))
                        OtakuGlassSurface(thumb.graphicsLayer {
                            scaleX = stretch
                            scaleY = 1f / stretch
                        }, GlassStyle.Clear, CircleShape) {
                            Box(Modifier.fillMaxSize().background(sliderColor.copy(alpha = .76f)))
                        }
                    }
                } else {
                    Box(track.shadow(1.dp, CircleShape, clip = false).clip(CircleShape)
                        .background(trackColor).border(.5.dp, scheme.outlineVariant, CircleShape)) {
                        Box(thumb.shadow(1.dp, CircleShape, clip = false).background(sliderColor, CircleShape))
                    }
                }
                // 文字层与滑块共用同一几何模型，滚动时同步移动，保留 Tab 选中语义。
                Box(Modifier.fillMaxWidth().height(touchHeight).horizontalScroll(scroll)) {
                    Box(Modifier.width(contentWidth).height(touchHeight)) {
                        tabs.forEachIndexed { index, tab ->
                            val active = tab == selectedTab
                            val color: Color = if (glass && active && tab != AnimeStatusTab.DROPPED) {
                                when (tab) {
                                    AnimeStatusTab.PLAN -> Color(0xFF582239)
                                    AnimeStatusTab.COMPLETED -> Color(0xFF552F12)
                                    else -> Color(0xFF083F3C)
                                }
                            } else if (active && tab != AnimeStatusTab.DROPPED) {
                                palettes[index].foreground
                            } else {
                                // 未选中与弃番仍沿用原来的文字过渡。
                                lerp(scheme.onSurfaceVariant, scheme.onSurface, state.proximityTo(index))
                            }
                            Box(Modifier.absoluteOffset {
                                IntOffset(metrics.itemLeftPx(index).roundToInt(), 0)
                            }.size(itemWidth, touchHeight).selectable(selected = active, enabled = enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null, role = Role.Tab, onClick = {
                                    if (state.targetIndex != index || state.isDragging) {
                                        if (animationEnabled) state.animateToIndex(scope, index, physics)
                                        else state.snapToIndex(index)
                                    }
                                    submit(index)
                                }), contentAlignment = Alignment.Center) {
                                Text(tab.label, color = color, style = labelStyle,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** OTK-10-R1：顶部选中滑块与番剧状态标签使用同一套状态色来源。 */
// R3：共享的是完整背景/文字颜色对；三种品牌状态不随深浅主题切换。
// R4：共享基础 RGB 与文字色，顶部品牌背景不透明，卡片单独设置背景 alpha。
internal data class HomeStatusCapsulePalette(val background: Color, val foreground: Color)

@Composable
internal fun homeStatusCapsulePalette(tab: AnimeStatusTab): HomeStatusCapsulePalette {
    val scheme = MaterialTheme.colorScheme
    return when (tab) {
        AnimeStatusTab.ALL -> HomeStatusCapsulePalette(scheme.primary.copy(alpha = 1f), Color.White)
        AnimeStatusTab.PLAN -> HomeStatusCapsulePalette(
            Color(0xFFF5A9C4).copy(alpha = 1f), LightSecondaryForeground.copy(alpha = 1f))
        AnimeStatusTab.WATCHING -> HomeStatusCapsulePalette(
            Color(0xFF39C5BB).copy(alpha = 1f), LightPrimaryForeground.copy(alpha = 1f))
        AnimeStatusTab.COMPLETED -> HomeStatusCapsulePalette(
            Color(0xFFF6BB83).copy(alpha = 1f), LightTertiaryForeground.copy(alpha = 1f))
        AnimeStatusTab.DROPPED -> HomeStatusCapsulePalette(
            homeStatusCapsuleFill(scheme.surfaceContainerHigh,
                animeStatusColors(AnimeStatus.DROPPED).accent, isOtakuInDarkTheme()),
            scheme.onSurface)
    }
}

/** 保留 OTK-08 的实际填充色算法，而不是直接把品牌 accent 当作胶囊背景。 */
internal fun homeStatusCapsuleFill(trackColor: Color, accent: Color, dark: Boolean): Color =
    lerp(trackColor, accent, if (dark) .68f else .53f)

/** 卡片使用对应状态的静止选中色，不跟随当前选中分类或拖动动画。 */
// R3：想看/在看/看完直接共享顶部配色；弃番及未知状态保留 R2 卡片外观。
// R4：三种品牌状态的卡片背景固定 alpha=.30，不继承顶部滑块的透明度。
@Composable
internal fun homeCardStatusCapsulePalette(tab: AnimeStatusTab?): HomeStatusCapsulePalette {
    val scheme = MaterialTheme.colorScheme
    if (tab == null || tab == AnimeStatusTab.ALL) {
        val tint = scheme.onSurfaceVariant.copy(alpha = 1f)
        return HomeStatusCapsulePalette(tint.copy(alpha = .20f), tint)
    }
    val palette = homeStatusCapsulePalette(tab)
    return if (tab == AnimeStatusTab.DROPPED) {
        val tint = palette.background.copy(alpha = 1f)
        HomeStatusCapsulePalette(tint.copy(alpha = .20f), tint)
    } else {
        palette.copy(background = palette.background.copy(alpha = .30f))
    }
}
