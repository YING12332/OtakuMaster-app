package com.example.otakumaster.ui.theme

import androidx.compose.ui.unit.dp

/**
 * OtakuMaster 全局间距规范。
 *
 * 以 4dp 为基础间距网格，并保留 2dp 用于极紧密的内容。
 *
 * 基础间距用于普通布局；
 * 语义间距用于常见页面及组件场景。
 *
 * 所有间距都是推荐值，并不是强制所有组件使用相同尺寸。
 * 特殊布局可以根据内容和屏幕空间进行调整。
 */
object OtakuSpacing {

    // ============================================================
    // 基础间距尺度
    // ============================================================

    val None = 0.dp

    val XXSmall = 2.dp

    val XSmall = 4.dp

    val Small = 8.dp

    val Medium = 12.dp

    val Large = 16.dp

    val XLarge = 24.dp

    val XXLarge = 32.dp

    val XXXLarge = 48.dp

    val Huge = 64.dp

    // ============================================================
    // 页面间距
    // ============================================================

    // 手机及普通紧凑布局的推荐水平边距
    val PageHorizontal = Large

    // 宽屏布局的推荐水平边距
    val PageHorizontalWide = XLarge

    // 页面内容的推荐垂直边距
    val PageVertical = Large

    // 页面内不同内容区块之间的距离
    val SectionGap = XLarge

    // ============================================================
    // 组件间距
    // ============================================================

    // 普通卡片的内部边距
    val CardPadding = Large

    // 紧凑卡片的内部边距
    val CompactCardPadding = Medium

    // 普通列表项目之间的距离
    val ListItemGap = Small

    // 网格项目之间的距离
    val GridItemGap = Medium

    // 表单输入项之间的距离
    val FormItemGap = Large

    // 图标与文字之间的距离
    val IconTextGap = Small

    // 标签之间的距离
    val ChipGap = Small

    // 对话框的推荐内容边距
    val DialogPadding = XLarge
}