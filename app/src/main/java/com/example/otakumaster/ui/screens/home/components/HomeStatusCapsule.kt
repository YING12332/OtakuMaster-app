package com.example.otakumaster.ui.screens.home.components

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
import com.example.otakumaster.ui.theme.OtakuTheme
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
    animationEnabled: Boolean = true
) {
    // 当前五个中文分类保持固定从左至右的次序，与轨道物理坐标一致。
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val tabs = AnimeStatusTab.entries
        val scheme = MaterialTheme.colorScheme
        val dark = isOtakuInDarkTheme()
        val trackColor = scheme.surfaceContainerHigh
        // 主题的三组品牌前景色已经在 R2 互换；不能直接使用旧状态 accent。
        val accents = listOf(OtakuTheme.primaryForeground, OtakuTheme.secondaryForeground,
            OtakuTheme.primaryForeground, OtakuTheme.tertiaryForeground,
            animeStatusColors(AnimeStatus.DROPPED).accent)
        val labelStyle = MaterialTheme.typography.labelLarge
        val density = LocalDensity.current
        val labelHeight = with(density) { labelStyle.lineHeight.toDp() }
        val minItemWidth = maxOf(48.dp, with(density) { (labelStyle.fontSize * 2).toDp() } + 16.dp)
        val trackHeight = maxOf(32.dp, labelHeight + 12.dp)
        val sliderHeight = trackHeight - 6.dp
        val touchHeight = maxOf(48.dp, trackHeight + 4.dp)
        val selectedIndex = selectedTab.ordinal
        val state = rememberOtakuNavigationSliderState(selectedIndex, tabs.size)
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        val latestTab by rememberUpdatedState(selectedTab)
        val latestCallback by rememberUpdatedState(onTabChange)
        val physics = remember { OtakuNavigationSliderPhysicsConfig(stiffness = 230f,
            dampingRatio = .79f, snapMode = OtakuSliderSnapMode.VelocityAware) }

        LaunchedEffect(state, selectedIndex, animationEnabled) {
            state.synchronizeSelection(scope, selectedIndex, physics, animate = animationEnabled)
        }
        DisposableEffect(state) { onDispose { state.resetToSelection() } }

        // 选中项只由点击或正常释放提交；视觉动画与实际选中语义分离。
        fun submit(index: Int) {
            val tab = tabs[index]
            if (tab != latestTab) latestCallback(tab)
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
            val accent = lerp(accents[lower], accents[upper], position - lower)
            val sliderColor = lerp(trackColor, accent, if (dark) .68f else .53f)

            Box(Modifier.fillMaxSize().homeStatusCapsuleGesture(scope, state, geometry, scroll,
                viewport.toFloat(), sliderTop, sliderHeightPx, edgeZone, edgeVelocity, physics,
                animationEnabled, onTargetSelected = { latestSubmit(it) })) {
                // 视觉外框固定，裁剪仅作用于 32dp 的绘制层，不缩小 48dp 的点击层。
                Box(Modifier.align(Alignment.Center).fillMaxWidth().height(trackHeight)
                    .shadow(1.dp, CircleShape, clip = false).clip(CircleShape)
                    .background(trackColor).border(.5.dp, scheme.outlineVariant, CircleShape)) {
                    Box(Modifier.align(Alignment.CenterStart).absoluteOffset {
                        IntOffset((state.offsetPx(geometry) - scroll.value).roundToInt(), 0)
                    }.size(itemWidth, sliderHeight).shadow(1.dp, CircleShape, clip = false)
                        .background(sliderColor, CircleShape))
                }
                // 文字层与滑块共用同一几何模型，滚动时同步移动，保留 Tab 选中语义。
                Box(Modifier.fillMaxWidth().height(touchHeight).horizontalScroll(scroll)) {
                    Box(Modifier.width(contentWidth).height(touchHeight)) {
                        tabs.forEachIndexed { index, tab ->
                            val active = tab == selectedTab
                            val color: Color = lerp(scheme.onSurfaceVariant, scheme.onSurface,
                                state.proximityTo(index))
                            Box(Modifier.absoluteOffset {
                                IntOffset(metrics.itemLeftPx(index).roundToInt(), 0)
                            }.size(itemWidth, touchHeight).selectable(selected = active,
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
