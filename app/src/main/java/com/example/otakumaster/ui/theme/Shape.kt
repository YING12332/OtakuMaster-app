package com.example.otakumaster.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 全局圆角规范。
 *
 * 普通 Material 3 组件通过 MaterialTheme.shapes 使用。
 * 特殊形状可以通过 OtakuShapes 单独获取。
 *
 * 根据组件用途选择圆角，而不是让所有组件使用相同圆角。
 */
object OtakuShapes {

    // ============================================================
    // 基础圆角尺寸
    // ============================================================

    val RadiusNone = 0.dp

    val RadiusExtraSmall = 4.dp

    val RadiusSmall = 8.dp

    val RadiusMedium = 12.dp

    val RadiusLarge = 16.dp

    val RadiusExtraLarge = 24.dp

    // ============================================================
    // 基础形状
    // ============================================================

    val None = RoundedCornerShape(RadiusNone)

    val ExtraSmall = RoundedCornerShape(RadiusExtraSmall)

    val Small = RoundedCornerShape(RadiusSmall)

    val Medium = RoundedCornerShape(RadiusMedium)

    val Large = RoundedCornerShape(RadiusLarge)

    val ExtraLarge = RoundedCornerShape(RadiusExtraLarge)

    // 胶囊形状，圆角随组件尺寸变化
    val Pill = RoundedCornerShape(percent = 50)

    // 用于宽高相等的圆形组件
    val Circle = CircleShape

    // ============================================================
    // 常用组件形状
    // ============================================================

    val Card = Medium

    val CompactCard = Small

    val Input = Medium

    val Dialog = ExtraLarge

    val Chip = Pill

    // 底部弹出面板：仅顶部使用圆角
    val BottomSheet = RoundedCornerShape(
        topStart = RadiusExtraLarge,
        topEnd = RadiusExtraLarge
    )
}

/**
 * Material 3 全局形状配置。
 */
val OtakuMaterialShapes = Shapes(
    extraSmall = OtakuShapes.ExtraSmall,
    small = OtakuShapes.Small,
    medium = OtakuShapes.Medium,
    large = OtakuShapes.Large,
    extraLarge = OtakuShapes.ExtraLarge
)