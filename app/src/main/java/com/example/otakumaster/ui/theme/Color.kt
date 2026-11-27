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

// Miku Mint · 未来薄荷
val OtakuPrimary = Color(0xFF39C5BB)

// Sakura Pink · 樱花粉
val OtakuSecondary = Color(0xFFF5A9C4)

// Apricot · 暖杏橙
val OtakuTertiary = Color(0xFFF6BB83)

// ============================================================
// 浅色背景上的品牌前景色
//
// 品牌原色主要用于容器、按钮背景及装饰。
// 以下颜色主要用于浅色背景上的文字、图标等内容，
// 避免直接使用明亮品牌色导致对比度不足。
// ============================================================

val LightPrimaryForeground = Color(0xFF00766F)

val LightSecondaryForeground = Color(0xFF994765)

val LightTertiaryForeground = Color(0xFF91551D)

// ============================================================
// 浅色主题：主要颜色
// ============================================================

val LightPrimary = OtakuPrimary
val LightOnPrimary = Color(0xFF003D38)
val LightPrimaryContainer = Color(0xFFDCF7F4)
val LightOnPrimaryContainer = Color(0xFF165D57)

// 浅色主题：次要颜色
val LightSecondary = OtakuSecondary
val LightOnSecondary = Color(0xFF632B43)
val LightSecondaryContainer = Color(0xFFFDE8F0)
val LightOnSecondaryContainer = Color(0xFF803D58)

// 浅色主题：第三强调色
val LightTertiary = OtakuTertiary
val LightOnTertiary = Color(0xFF573410)
val LightTertiaryContainer = Color(0xFFFFF0DF)
val LightOnTertiaryContainer = Color(0xFF75491D)

// ============================================================
// 浅色主题：背景与表面
// ============================================================

val LightBackground = Color(0xFFF8F9FC)
val LightOnBackground = Color(0xFF292D38)

val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF292D38)

val LightSurfaceVariant = Color(0xFFEDF0F6)
val LightOnSurfaceVariant = Color(0xFF626978)

// Material 3 表面层级
val LightSurfaceDim = Color(0xFFDFE3EB)
val LightSurfaceBright = Color(0xFFFFFFFF)

val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF5F7FB)
val LightSurfaceContainer = Color(0xFFEEF1F6)
val LightSurfaceContainerHigh = Color(0xFFE9EDF3)
val LightSurfaceContainerHighest = Color(0xFFE3E7EF)

// 边框与分割线
val LightOutline = Color(0xFF858C9A)
val LightOutlineVariant = Color(0xFFE2E5EC)

// 反转颜色，用于 Snackbar 等反转表面
val LightInverseSurface = Color(0xFF303541)
val LightInverseOnSurface = Color(0xFFF1F3F9)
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
val DarkOnPrimary = Color(0xFF003D38)
val DarkPrimaryContainer = Color(0xFF19423F)
val DarkOnPrimaryContainer = Color(0xFFA5EDE5)

// 深色主题：次要颜色
val DarkSecondary = OtakuSecondary
val DarkOnSecondary = Color(0xFF632B43)
val DarkSecondaryContainer = Color(0xFF49303E)
val DarkOnSecondaryContainer = Color(0xFFFFD5E5)

// 深色主题：第三强调色
val DarkTertiary = OtakuTertiary
val DarkOnTertiary = Color(0xFF573410)
val DarkTertiaryContainer = Color(0xFF493425)
val DarkOnTertiaryContainer = Color(0xFFFFDAB8)

// ============================================================
// 深色主题：品牌前景色
// ============================================================

val DarkPrimaryForeground = OtakuPrimary

val DarkSecondaryForeground = OtakuSecondary

val DarkTertiaryForeground = OtakuTertiary

// ============================================================
// 深色主题：背景与表面
// ============================================================

val DarkBackground = Color(0xFF14161E)
val DarkOnBackground = Color(0xFFECEEF5)

val DarkSurface = Color(0xFF1C1F29)
val DarkOnSurface = Color(0xFFECEEF5)

val DarkSurfaceVariant = Color(0xFF272C38)
val DarkOnSurfaceVariant = Color(0xFFABB2C2)

// Material 3 表面层级
val DarkSurfaceDim = Color(0xFF14161E)
val DarkSurfaceBright = Color(0xFF393F4D)

val DarkSurfaceContainerLowest = Color(0xFF10121A)
val DarkSurfaceContainerLow = Color(0xFF1C1F29)
val DarkSurfaceContainer = Color(0xFF222632)
val DarkSurfaceContainerHigh = Color(0xFF292E3B)
val DarkSurfaceContainerHighest = Color(0xFF303645)

// 边框与分割线
val DarkOutline = Color(0xFF858D9D)
val DarkOutlineVariant = Color(0xFF353946)

// 反转颜色
val DarkInverseSurface = Color(0xFFECEEF5)
val DarkInverseOnSurface = Color(0xFF303541)
val DarkInversePrimary = LightPrimaryForeground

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