package com.example.otakumaster.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================
// 原有 Compose 默认颜色
// 暂时保留，以兼容原有代码中的颜色引用
// ============================================================

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

// ============================================================
// OtakuMaster 品牌色
// 品牌原色不直接等同于所有主题下的主要交互颜色
// ============================================================

val OtakuPrimary = Color(0xFF39C5BB)

// ============================================================
// 浅色主题：主要颜色
// ============================================================

val LightPrimary = Color(0xFF006B63)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFD6F5F0)
val LightOnPrimaryContainer = Color(0xFF004D46)

// 浅色主题：次要颜色
val LightSecondary = Color(0xFF4A6360)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFDCECE9)
val LightOnSecondaryContainer = Color(0xFF304B47)

// 浅色主题：第三强调色
val LightTertiary = Color(0xFF4169A1)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFE4EDFC)
val LightOnTertiaryContainer = Color(0xFF294D80)

// ============================================================
// 浅色主题：背景与表面
// ============================================================

val LightBackground = Color(0xFFF7F9F9)
val LightOnBackground = Color(0xFF192322)

val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF192322)

val LightSurfaceVariant = Color(0xFFEEF2F1)
val LightOnSurfaceVariant = Color(0xFF52615F)

// Material 3 表面层级
val LightSurfaceDim = Color(0xFFDDE4E2)
val LightSurfaceBright = Color(0xFFFFFFFF)

val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF4F7F6)
val LightSurfaceContainer = Color(0xFFEEF2F1)
val LightSurfaceContainerHigh = Color(0xFFE9EEEC)
val LightSurfaceContainerHighest = Color(0xFFE4EAE8)

// 边框与分割线
val LightOutline = Color(0xFF788582)
val LightOutlineVariant = Color(0xFFDCE4E2)

// 反转颜色，用于 Snackbar 等反转表面
val LightInverseSurface = Color(0xFF293331)
val LightInverseOnSurface = Color(0xFFF0F5F3)
val LightInversePrimary = OtakuPrimary

// 错误及危险操作颜色
val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)


// ============================================================
// 深色主题：主要颜色
// ============================================================

val DarkPrimary = OtakuPrimary
val DarkOnPrimary = Color(0xFF003732)
val DarkPrimaryContainer = Color(0xFF104B46)
val DarkOnPrimaryContainer = Color(0xFFA7F0E7)

// 深色主题：次要颜色
val DarkSecondary = Color(0xFFACCBC6)
val DarkOnSecondary = Color(0xFF203633)
val DarkSecondaryContainer = Color(0xFF354B48)
val DarkOnSecondaryContainer = Color(0xFFD2E7E3)

// 深色主题：第三强调色
val DarkTertiary = Color(0xFF9BBDF2)
val DarkOnTertiary = Color(0xFF17355B)
val DarkTertiaryContainer = Color(0xFF263A56)
val DarkOnTertiaryContainer = Color(0xFFD1E2FF)

// ============================================================
// 深色主题：背景与表面
// ============================================================

val DarkBackground = Color(0xFF101414)
val DarkOnBackground = Color(0xFFE3EBE9)

val DarkSurface = Color(0xFF181D1D)
val DarkOnSurface = Color(0xFFE3EBE9)

val DarkSurfaceVariant = Color(0xFF202727)
val DarkOnSurfaceVariant = Color(0xFFA9B8B5)

// Material 3 表面层级
val DarkSurfaceDim = Color(0xFF101414)
val DarkSurfaceBright = Color(0xFF353D3C)

val DarkSurfaceContainerLowest = Color(0xFF0B1010)
val DarkSurfaceContainerLow = Color(0xFF181D1D)
val DarkSurfaceContainer = Color(0xFF202727)
val DarkSurfaceContainerHigh = Color(0xFF252D2D)
val DarkSurfaceContainerHighest = Color(0xFF293131)

// 边框与分割线
val DarkOutline = Color(0xFF81918E)
val DarkOutlineVariant = Color(0xFF354240)

// 反转颜色
val DarkInverseSurface = Color(0xFFE3EBE9)
val DarkInverseOnSurface = Color(0xFF293331)
val DarkInversePrimary = LightPrimary

// 错误及危险操作颜色
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)


// ============================================================
// 通用颜色
// ============================================================

// 用于弹窗、遮罩等覆盖层
val OtakuScrim = Color(0xFF000000)