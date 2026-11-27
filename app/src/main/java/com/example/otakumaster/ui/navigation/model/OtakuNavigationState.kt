package com.example.otakumaster.ui.navigation.model

import androidx.compose.runtime.Immutable

/**
 * OtakuMaster 导航 UI 状态。
 *
 * 用于向底部导航、侧边导航及导航框架
 * 提供统一的只读导航状态。
 *
 * 本模型不直接持有 NavController，
 * 也不负责实际页面跳转。
 *
 * selectedDestination：
 * 当前所属或选中的一级导航入口。
 *
 * showPrimaryNavigation：
 * 当前页面是否显示全局一级导航栏。
 *
 * navigationEnabled：
 * 当前是否允许用户主动切换一级导航入口。
 */
@Immutable
data class OtakuNavigationState(

    val selectedDestination: OtakuTopLevelDestination =
        OtakuTopLevelDestination.Default,

    val showPrimaryNavigation: Boolean = true,

    val navigationEnabled: Boolean = true

) {

    /**
     * 当前是否选中指定导航入口。
     *
     * 可供底部导航及侧边导航共同使用，
     * 避免在不同导航组件中重复判断逻辑。
     */
    fun isSelected(
        destination: OtakuTopLevelDestination
    ): Boolean {

        return selectedDestination == destination
    }

    /**
     * 当前是否属于首页导航区域。
     */
    val isHome: Boolean
        get() = isSelected(
            OtakuTopLevelDestination.Home
        )

    /**
     * 当前是否属于在看导航区域。
     *
     * 对应原有导航栏的计划入口。
     */
    val isWatching: Boolean
        get() = isSelected(
            OtakuTopLevelDestination.Watching
        )

    /**
     * 当前是否属于我的导航区域。
     */
    val isProfile: Boolean
        get() = isSelected(
            OtakuTopLevelDestination.Profile
        )
}