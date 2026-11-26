package com.example.otakumaster.ui.theme

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing

/**
 * OtakuMaster 全局动画规范。
 *
 * 动画用于表达界面状态变化，避免无意义的装饰性动画。
 *
 * 所有 Duration 属性的单位均为毫秒。
 * 手势跟随、弹簧动画及特殊交互可以根据实际场景独立配置。
 */
object OtakuMotion {

    // ============================================================
    // 基础动画时长
    // ============================================================

    const val DurationInstant = 0

    const val DurationFast = 120

    const val DurationShort = 180

    const val DurationMedium = 240

    const val DurationLong = 320

    const val DurationExtraLong = 400

    // ============================================================
    // 常见动画场景
    // ============================================================

    // 颜色及轻量状态变化
    const val ColorChange = DurationShort

    // 图标及选中状态变化
    const val SelectionChange = DurationShort

    // 内容展开与收起
    const val ExpandCollapse = DurationMedium

    // 内容淡入淡出
    const val ContentFade = DurationMedium

    // 页面切换
    const val PageTransition = DurationLong

    // 底部面板及其他大型容器
    const val PanelTransition = DurationLong

    // ============================================================
    // 动画缓动曲线
    // ============================================================

    // 普通状态变化
    val StandardEasing = FastOutSlowInEasing

    // 内容进入
    val EnterEasing = LinearOutSlowInEasing

    // 内容退出
    val ExitEasing = FastOutLinearInEasing

    // 匀速动画
    val Linear = LinearEasing
}