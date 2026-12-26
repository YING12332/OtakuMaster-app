package com.example.otakumaster.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.example.otakumaster.ui.glass.GlassQuality
import com.example.otakumaster.ui.glass.LocalGlassQuality
import com.example.otakumaster.ui.glass.LocalGlassTuning
import com.example.otakumaster.core.GlassTuning

/**
 * 当前 OtakuMaster 实际使用的深浅色主题状态。
 *
 * 不直接依赖系统深色模式，避免未来手动切换应用主题时，
 * MaterialTheme 与自定义颜色的深浅状态不一致。
 *
 * null 表示当前组件不在 OtakuMasterTheme 内部，
 * 此时工具函数可以回退到系统主题。
 */
val LocalOtakuDarkTheme = staticCompositionLocalOf<Boolean?> {
    null
}

// ============================================================
// OtakuMaster 浅色主题
// ============================================================

private val LightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,

    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,

    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,

    background = LightBackground,
    onBackground = LightOnBackground,

    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,

    surfaceDim = LightSurfaceDim,
    surfaceBright = LightSurfaceBright,

    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,

    outline = LightOutline,
    outlineVariant = LightOutlineVariant,

    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LightInversePrimary,

    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,

    surfaceTint = LightPrimary,
    scrim = OtakuScrim
)

// ============================================================
// OtakuMaster 深色主题
// ============================================================

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,

    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,

    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,

    background = DarkBackground,
    onBackground = DarkOnBackground,

    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,

    surfaceDim = DarkSurfaceDim,
    surfaceBright = DarkSurfaceBright,

    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,

    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,

    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = DarkInversePrimary,

    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,

    surfaceTint = DarkPrimary,
    scrim = OtakuScrim
)

/**
 * 获取当前应用实际使用的深色主题状态。
 *
 * 如果没有被 OtakuMasterTheme 包裹，
 * 则回退到 Android 系统的深色模式。
 */
@Composable
fun isOtakuInDarkTheme(): Boolean {
    return LocalOtakuDarkTheme.current ?: isSystemInDarkTheme()
}

/**
 * OtakuMaster 全局主题入口。
 *
 * 默认跟随系统深浅色模式，并使用 OtakuMaster 专属配色。
 */
@Composable
fun OtakuMasterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),

    // Dynamic color is available on Android 12+
    // 默认关闭动态取色，以保持 OtakuMaster 的品牌一致性。
    // 保留该参数，方便后续按需启用 Android 系统动态取色。
    dynamicColor: Boolean = false,
    glassQuality: GlassQuality = LocalGlassQuality.current,
    glassTuning: GlassTuning = LocalGlassTuning.current,

    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current

            if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }

        darkTheme -> DarkColors

        else -> LightColors
    }

    CompositionLocalProvider(
        LocalOtakuDarkTheme provides darkTheme,
        LocalContentColor provides colorScheme.onBackground,
        LocalGlassQuality provides if (glassQuality == GlassQuality.Custom) glassTuning.quality else glassQuality,
        LocalGlassTuning provides glassTuning
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = OtakuMaterialShapes,
            content = content
        )
    }
}
