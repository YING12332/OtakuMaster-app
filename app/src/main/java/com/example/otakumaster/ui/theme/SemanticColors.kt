package com.example.otakumaster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * 单个功能语义的颜色集合。
 *
 * accent：强调文字或图标颜色。
 * container：提示容器的背景颜色。
 * onContainer：提示容器上的文字或图标颜色。
 */
@Immutable
data class SemanticColor(
    val accent: Color,
    val container: Color,
    val onContainer: Color
)

/**
 * OtakuMaster 功能语义颜色集合。
 *
 * 与番剧业务状态颜色独立管理。
 */
@Immutable
data class OtakuSemanticColors(
    val success: SemanticColor,
    val warning: SemanticColor,
    val error: SemanticColor,
    val info: SemanticColor
)

// ============================================================
// 浅色模式功能语义颜色
// ============================================================

private val LightSemanticColors = OtakuSemanticColors(
    success = SemanticColor(
        accent = Color(0xFF287443),
        container = Color(0xFFE0F2E4),
        onContainer = Color(0xFF205A34)
    ),

    warning = SemanticColor(
        accent = Color(0xFF8A5B00),
        container = Color(0xFFFFEBC2),
        onContainer = Color(0xFF634200)
    ),

    error = SemanticColor(
        accent = LightError,
        container = LightErrorContainer,
        onContainer = LightOnErrorContainer
    ),

    info = SemanticColor(
        accent = LightTertiary,
        container = LightTertiaryContainer,
        onContainer = LightOnTertiaryContainer
    )
)

// ============================================================
// 深色模式功能语义颜色
// ============================================================

private val DarkSemanticColors = OtakuSemanticColors(
    success = SemanticColor(
        accent = Color(0xFF91D5A1),
        container = Color(0xFF23452D),
        onContainer = Color(0xFFBFEBC8)
    ),

    warning = SemanticColor(
        accent = Color(0xFFF2C36B),
        container = Color(0xFF503900),
        onContainer = Color(0xFFFFDFA0)
    ),

    error = SemanticColor(
        accent = DarkError,
        container = DarkErrorContainer,
        onContainer = DarkOnErrorContainer
    ),

    info = SemanticColor(
        accent = DarkTertiary,
        container = DarkTertiaryContainer,
        onContainer = DarkOnTertiaryContainer
    )
)

/**
 * 根据指定的深浅色主题获取功能语义颜色。
 *
 * 可在非 Compose 环境中使用。
 */
fun semanticColors(
    darkTheme: Boolean
): OtakuSemanticColors {
    return if (darkTheme) {
        DarkSemanticColors
    } else {
        LightSemanticColors
    }
}

/**
 * OtakuMaster 自定义主题扩展入口。
 *
 * 普通颜色通过 MaterialTheme.colorScheme 获取；
 * 功能语义颜色通过 OtakuTheme.semanticColors 获取。
 */
object OtakuTheme {

    /**
     * 根据应用当前实际主题获取功能语义颜色。
     *
     * 错误颜色跟随当前 MaterialTheme，
     * 避免未来启用动态取色时出现错误颜色不一致。
     */
    val semanticColors: OtakuSemanticColors
        @Composable
        get() {
            val colors = semanticColors(
                darkTheme = isOtakuInDarkTheme()
            )

            val colorScheme = MaterialTheme.colorScheme

            return colors.copy(
                error = SemanticColor(
                    accent = colorScheme.error,
                    container = colorScheme.errorContainer,
                    onContainer = colorScheme.onErrorContainer
                )
            )
        }
}