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

// 想看
private val LightPlanColors = AnimeStatusColors(
    accent = Color(0xFF4169A1),
    container = Color(0xFFE4EDFC),
    onContainer = Color(0xFF294D80)
)

// 在看
private val LightWatchingColors = AnimeStatusColors(
    accent = LightPrimary,
    container = LightPrimaryContainer,
    onContainer = LightOnPrimaryContainer
)

// 看过
private val LightCompletedColors = AnimeStatusColors(
    accent = Color(0xFF38774B),
    container = Color(0xFFE0F2E4),
    onContainer = Color(0xFF285D39)
)

// 弃番
private val LightDroppedColors = AnimeStatusColors(
    accent = Color(0xFF626C70),
    container = Color(0xFFE9EDEF),
    onContainer = Color(0xFF485358)
)

// ============================================================
// 深色模式下的番剧状态颜色
// ============================================================

// 想看
private val DarkPlanColors = AnimeStatusColors(
    accent = Color(0xFF9BBDF2),
    container = Color(0xFF263A56),
    onContainer = Color(0xFFD1E2FF)
)

// 在看
private val DarkWatchingColors = AnimeStatusColors(
    accent = DarkPrimary,
    container = DarkPrimaryContainer,
    onContainer = DarkOnPrimaryContainer
)

// 看过
private val DarkCompletedColors = AnimeStatusColors(
    accent = Color(0xFF91D5A1),
    container = Color(0xFF23452D),
    onContainer = Color(0xFFBFEBC8)
)

// 弃番
private val DarkDroppedColors = AnimeStatusColors(
    accent = Color(0xFFB3BFC4),
    container = Color(0xFF323C40),
    onContainer = Color(0xFFD3DDE1)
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