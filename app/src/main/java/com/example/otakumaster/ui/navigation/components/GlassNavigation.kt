package com.example.otakumaster.ui.navigation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.navigation.slider.OtakuNavigationSliderVisualConfig

/** 浮动底栏覆盖的区域由滚动内容在末尾让出，最后一项仍可完全滚出底栏。 */
internal val LocalBottomNavigationInset = staticCompositionLocalOf { 0.dp }

@Composable
internal fun bottomBarHeight(config: OtakuNavigationSliderVisualConfig): Dp {
    val icon = (config.baseBarHeight * config.iconFraction).coerceAtLeast(20.dp)
    val label = with(LocalDensity.current) { 16.sp.toDp() }
    val padding = config.baseBarHeight * config.sliderTopFraction
    return maxOf(config.baseBarHeight, config.minTouchTarget, icon + 2.dp + label + padding * 2)
}

/** 保持手势和图标在玻璃上方，滑块只采样轨道，不重复绘制文字。 */
@Composable
internal fun NavigationThumb(
    modifier: Modifier,
    color: Color,
    config: OtakuNavigationSliderVisualConfig
) {
    if (LocalGlassSource.current == null) {
        Box(modifier.background(color.copy(alpha = config.sliderAlpha), RoundedCornerShape(config.sliderCornerRadius)))
    } else {
        OtakuGlassSurface(modifier, GlassStyle.Clear, CircleShape) {
            Box(Modifier.fillMaxSize().background(color.copy(alpha = .16f)))
        }
    }
}

/** 侧栏不覆盖页面，单独采样窄轨道的主题渐变，避免录制整幅横屏内容。 */
@Composable
internal fun NavigationRailTrack(
    modifier: Modifier,
    content: @Composable BoxWithConstraintsScope.() -> Unit
) {
    if (LocalGlassQuality.current == GlassQuality.Off) {
        BoxWithConstraints(modifier, content = content)
        return
    }
    val colors = MaterialTheme.colorScheme
    OtakuGlassHost(
        modifier.padding(horizontal = 5.dp, vertical = 6.dp),
        background = {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Brush.verticalGradient(
                listOf(colors.primaryContainer, colors.surface, colors.tertiaryContainer)
            )))
        }
    ) {
        OtakuGlassSurface(Modifier.fillMaxSize(), shape = CircleShape, exportSurface = true) {
            BoxWithConstraints(Modifier.fillMaxSize(), content = content)
        }
    }
}
