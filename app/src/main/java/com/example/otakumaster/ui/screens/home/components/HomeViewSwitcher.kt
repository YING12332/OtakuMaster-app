package com.example.otakumaster.ui.screens.home.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.layout.resolveHomeViewAfterDrag
import com.example.otakumaster.ui.screens.home.model.HomeView
import com.example.otakumaster.ui.theme.OtakuTheme
import kotlin.math.roundToInt

/** D6：点击与横向拖动共享一个选择状态；窄屏退回纵向可点击选项。 */
@Composable
fun HomeViewSwitcher(
    selectedView: HomeView,
    onViewChange: (HomeView) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(24.dp)
    val scheme = MaterialTheme.colorScheme
    val foreground = OtakuTheme.primaryForeground
    val callback by rememberUpdatedState(onViewChange)
    BoxWithConstraints(modifier.fillMaxWidth().clip(shape).background(scheme.surfaceVariant).padding(4.dp)) {
        val density = LocalDensity.current
        val horizontal = maxWidth >= 224.dp * density.fontScale.coerceAtLeast(1f)
        val selectedPosition = if (selectedView == HomeView.Library) 0f else 1f
        if (horizontal) {
            val halfWidth = maxWidth / 2f
            val halfPx = with(density) { halfWidth.toPx() }.coerceAtLeast(1f)
            var dragging by remember { mutableStateOf(false) }
            var dragPosition by remember { mutableFloatStateOf(selectedPosition) }
            val slider = remember { Animatable(selectedPosition) }
            // 释放时从真实拖动位置继续吸附，避免跳回旧选中项。
            LaunchedEffect(selectedPosition, dragging) {
                if (!dragging) {
                    slider.animateTo(selectedPosition, spring(dampingRatio = .78f, stiffness = 420f))
                    dragPosition = selectedPosition
                }
            }
            val currentPosition = if (dragging) dragPosition else slider.value
            val latestHalfPx by rememberUpdatedState(halfPx)
            val dragState = rememberDraggableState { delta ->
                dragPosition = (dragPosition + delta / latestHalfPx).coerceIn(0f, 1f)
            }
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Box(Modifier.fillMaxWidth().selectableGroup().draggable(
                state = dragState, orientation = Orientation.Horizontal, reverseDirection = rtl,
                onDragStarted = { dragPosition = slider.value.coerceIn(0f, 1f); dragging = true },
                onDragStopped = { velocity ->
                    val target = resolveHomeViewAfterDrag(dragPosition, velocity / latestHalfPx)
                    slider.snapTo(dragPosition)
                    callback(target)
                    dragging = false
                }
            )) {
                Box(Modifier.matchParentSize()) {
                    Box(Modifier.offset { IntOffset((halfPx * currentPosition.coerceIn(0f, 1f)).roundToInt(), 0) }
                        .width(halfWidth).fillMaxHeight().clip(shape)
                        .background(scheme.primary.copy(alpha = .23f)))
                }
                Row(Modifier.fillMaxWidth()) {
                    HomeView.entries.forEach { view ->
                        HomeViewOption(view, selectedView == view, foreground, Modifier.weight(1f)) { callback(view) }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                HomeView.entries.forEach { view ->
                    val selected = selectedView == view
                    HomeViewOption(view, selected, foreground,
                        Modifier.fillMaxWidth().clip(shape).background(if (selected) scheme.primary.copy(alpha = .23f) else scheme.surfaceVariant)) { callback(view) }
                }
            }
        }
    }
}

@Composable
private fun HomeViewOption(view: HomeView, selected: Boolean, color: androidx.compose.ui.graphics.Color,
                           modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min = 48.dp).selectable(selected = selected,
        interactionSource = remember { MutableInteractionSource() }, indication = null,
        role = Role.Tab, onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        Text(if (view == HomeView.Library) "番剧库" else "我的回忆", color = color,
            style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}
