package com.example.otakumaster.ui.navigation.model

import androidx.annotation.DrawableRes
import com.example.otakumaster.R

/**
 * OtakuMaster 一级导航入口。
 *
 * 一级导航入口用于描述应用的主要功能区域，
 * 不直接代表 NavController 中的具体路由地址。
 *
 * 将导航入口标识与实际路由分离，
 * 避免导航 UI 与具体业务页面形成过强耦合。
 *
 * 保留原有 SlidingBottomBar 使用的 Drawable 图标，
 * 不因导航系统重构而替换原有视觉设计。
 *
 * id：稳定的一级导航标识。
 * label：中文显示名称。
 * englishLabel：英文显示名称。
 * iconRes：导航入口使用的 Drawable 图标资源。
 */
enum class OtakuTopLevelDestination(
    val id: String,
    val label: String,
    val englishLabel: String,
    @DrawableRes val iconRes: Int
) {

    /**
     * 首页。
     *
     * 用于浏览全部番剧、状态分类、
     * 系列分组及其他收藏相关功能。
     */
    Home(
        id = "home",
        label = "首页",
        englishLabel = "Home",
        iconRes = R.drawable.ic_home
    ),

    /**
     * 在看。
     *
     * 对应原有中间页及计划入口。
     *
     * 用于管理当前正在观看的番剧、
     * 观看集数及快捷记录等功能。
     *
     * 继续使用原有 ic_time 图标。
     */
    Watching(
        id = "watching",
        label = "计划",
        englishLabel = "Plan",
        iconRes = R.drawable.ic_time
    ),

    /**
     * 我的。
     *
     * 用于个人收藏统计、回忆、
     * 应用设置及数据管理等功能。
     */
    Profile(
        id = "profile",
        label = "我的",
        englishLabel = "Profile",
        iconRes = R.drawable.ic_profile
    );

    companion object {

        /**
         * 默认一级导航入口。
         *
         * 应用首次进入时默认展示首页，
         * 后续如需恢复上一次浏览位置，
         * 可由导航状态管理逻辑决定。
         */
        val Default = Home

        /**
         * 根据稳定标识查找一级导航入口。
         *
         * 当标识不存在时返回 null，
         * 由调用方决定是否使用默认入口。
         */
        fun fromId(
            id: String
        ): OtakuTopLevelDestination? {

            return values().firstOrNull {
                it.id == id
            }
        }
    }
}