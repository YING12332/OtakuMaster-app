package com.example.otakumaster.ui.theme

import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 全局组件尺寸规范。
 *
 * 此处定义组件本身的推荐尺寸，而非组件之间的间距。
 * 间距相关规范请使用 OtakuSpacing。
 *
 * 带 MinHeight 或 MinSize 的属性表示最小尺寸，
 * 不应作为固定尺寸限制内容增长。
 */
object OtakuDimensions {

    // ============================================================
    // 图标尺寸
    // ============================================================

    val IconSmall = 16.dp

    val IconCompact = 20.dp

    val IconStandard = 24.dp

    val IconLarge = 32.dp

    val IconExtraLarge = 48.dp

    // ============================================================
    // 交互及触控区域
    // ============================================================

    // 最小推荐交互区域：48dp × 48dp
    val MinTouchTarget = 48.dp

    // ============================================================
    // 按钮及输入框
    // ============================================================

    val ButtonMinHeight = 48.dp

    val LargeButtonMinHeight = 56.dp

    val TextFieldMinHeight = 56.dp

    // ============================================================
    // 列表项目
    // ============================================================

    val CompactListItemMinHeight = 48.dp

    val ListItemMinHeight = 64.dp

    // ============================================================
    // 边框及分割线
    // ============================================================

    val BorderWidth = 1.dp

    val FocusedBorderWidth = 2.dp

    val DividerThickness = 1.dp

    // ============================================================
    // 装饰及内容标识
    // ============================================================

    // 小型状态指示点
    val StatusDot = 8.dp

    // 普通文字标识容器，例如番剧首字容器
    val TextIdentifierSize = 40.dp

    // 大型文字标识容器
    val LargeTextIdentifierSize = 56.dp
}