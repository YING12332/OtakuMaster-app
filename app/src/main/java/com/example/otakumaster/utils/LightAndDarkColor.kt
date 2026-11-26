package com.example.otakumaster.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.otakumaster.ui.theme.isOtakuInDarkTheme

/**
 * 根据 OtakuMaster 当前实际使用的深浅色主题返回对应颜色。
 *
 * 如果当前组件不在 OtakuMasterTheme 内部，
 * isOtakuInDarkTheme() 会自动回退到系统深色模式。
 *
 * 保留原有函数名称和参数，兼容已有页面及组件。
 */
@Composable
fun lightAndDarkColor (
    lightColor: Color,
    darkColor: Color
): Color {
    return if (isOtakuInDarkTheme()) {
        darkColor
    } else {
        lightColor
    }
}