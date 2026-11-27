package com.example.otakumaster.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.otakumaster.data.query.AnimeStatus

/**
 * 单个番剧状态的颜色集合。
 *
 * accent：状态强调色，用于图标、文字、时间线等。
 * container：状态容器背景色。
 * onContainer：状态容器上的文字或图标颜色。
 */
@Immutable
data class AnimeStatusColors(
    val accent: Color,
    val container: Color,
    val onContainer: Color
)

// ============================================================
// 浅色模式下的番剧状态颜色
// ============================================================

// 想看：樱花粉
private val LightPlanColors = AnimeStatusColors(
    accent = LightSecondaryForeground,
    container = LightSecondaryContainer,
    onContainer = LightOnSecondaryContainer
)

// 在看：未来薄荷
private val LightWatchingColors = AnimeStatusColors(
    accent = LightPrimaryForeground,
    container = LightPrimaryContainer,
    onContainer = LightOnPrimaryContainer
)

// 看过：暖杏橙
private val LightCompletedColors = AnimeStatusColors(
    accent = LightTertiaryForeground,
    container = LightTertiaryContainer,
    onContainer = LightOnTertiaryContainer
)

// 弃番：中性蓝灰
private val LightDroppedColors = AnimeStatusColors(
    accent = Color(0xFF657084),
    container = Color(0xFFEBEEF4),
    onContainer = Color(0xFF4E586B)
)

// ============================================================
// 深色模式下的番剧状态颜色
// ============================================================

// 想看：樱花粉
private val DarkPlanColors = AnimeStatusColors(
    accent = DarkSecondaryForeground,
    container = DarkSecondaryContainer,
    onContainer = DarkOnSecondaryContainer
)

// 在看：未来薄荷
private val DarkWatchingColors = AnimeStatusColors(
    accent = DarkPrimaryForeground,
    container = DarkPrimaryContainer,
    onContainer = DarkOnPrimaryContainer
)

// 看过：暖杏橙
private val DarkCompletedColors = AnimeStatusColors(
    accent = DarkTertiaryForeground,
    container = DarkTertiaryContainer,
    onContainer = DarkOnTertiaryContainer
)

// 弃番：中性蓝灰
private val DarkDroppedColors = AnimeStatusColors(
    accent = Color(0xFFA5AEBD),
    container = Color(0xFF303746),
    onContainer = Color(0xFFD5DCE8)
)

/**
 * 根据番剧状态和指定主题获取状态颜色。
 *
 * 此方法不依赖 Compose 环境，
 * 可以用于普通 Kotlin 逻辑、测试及其他非 Composable 场景。
 */
fun animeStatusColors(
    status: AnimeStatus,
    darkTheme: Boolean
): AnimeStatusColors {
    return when (status) {
        AnimeStatus.PLAN -> {
            if (darkTheme) DarkPlanColors else LightPlanColors
        }

        AnimeStatus.WATCHING -> {
            if (darkTheme) DarkWatchingColors else LightWatchingColors
        }

        AnimeStatus.COMPLETED -> {
            if (darkTheme) DarkCompletedColors else LightCompletedColors
        }

        AnimeStatus.DROPPED -> {
            if (darkTheme) DarkDroppedColors else LightDroppedColors
        }
    }
}

/**
 * 根据当前 OtakuMaster 主题自动获取番剧状态颜色。
 *
 * 当应用主题发生变化时，Compose 会重新读取对应的状态颜色。
 */
@Composable
fun animeStatusColors(
    status: AnimeStatus
): AnimeStatusColors {
    return animeStatusColors(
        status = status,
        darkTheme = isOtakuInDarkTheme()
    )
}