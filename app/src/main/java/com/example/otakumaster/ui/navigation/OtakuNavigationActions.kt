package com.example.otakumaster.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.otakumaster.ui.navigation.model.OtakuNavigationState
import com.example.otakumaster.ui.navigation.model.OtakuTopLevelDestination

/**
 * 获取一级导航入口对应的原有应用路由。
 *
 * 将新版导航数据模型与已有 AppRoute 进行映射，
 * 不直接修改原有业务页面路由。
 *
 * Home：
 * 对应原有 home 路由。
 *
 * Watching：
 * 对应原有 middle_page 路由。
 * 当前界面继续使用原有的“计划”显示名称。
 *
 * Profile：
 * 对应原有 profile 路由。
 */
fun OtakuTopLevelDestination.toAppRoute(): AppRoute {

    return when (this) {

        OtakuTopLevelDestination.Home ->
            AppRoute.Home

        OtakuTopLevelDestination.Watching ->
            AppRoute.MiddlePage

        OtakuTopLevelDestination.Profile ->
            AppRoute.Profile
    }
}

/**
 * 根据实际路由地址查找对应的一级导航入口。
 *
 * 当路由不属于一级导航页面时返回 null。
 *
 * 不将所有未知页面直接视为首页，
 * 避免在详情页面或其他二级页面中
 * 错误显示首页选中状态。
 */
fun findTopLevelDestination(
    route: String?
): OtakuTopLevelDestination? {

    if (route == null) {

        return null
    }

    return OtakuTopLevelDestination
        .values()
        .firstOrNull { destination ->

            destination.toAppRoute().route == route
        }
}

/**
 * 根据实际 NavDestination 查找所属一级导航入口。
 *
 * 支持直接注册的一级页面，
 * 也为未来可能采用的嵌套导航图保留兼容能力。
 *
 * 优先检查当前目的地，
 * 再依次检查其父级导航图。
 */
fun findTopLevelDestination(
    destination: NavDestination?
): OtakuTopLevelDestination? {

    if (destination == null) {

        return null
    }

    return destination
        .hierarchy
        .mapNotNull { item ->

            findTopLevelDestination(
                route = item.route
            )
        }
        .firstOrNull()
}

/**
 * 判断指定实际路由是否属于一级导航页面。
 *
 * 当前只识别首页、计划及我的三个页面。
 *
 * 不将所有二级页面默认视为
 * 需要显示全局一级导航的页面。
 */
fun isPrimaryNavigationRoute(
    route: String?
): Boolean {

    return findTopLevelDestination(
        route = route
    ) != null
}

/**
 * 一级导航操作执行结果。
 *
 * Navigated：
 * 已执行实际导航请求。
 *
 * AlreadySelected：
 * 目标入口已经处于当前页面，
 * 无需重复导航。
 *
 * Unavailable：
 * 当前导航图或目标入口不可用。
 *
 * Disabled：
 * 调用方当前不允许执行导航操作。
 */
enum class OtakuNavigationResult {

    Navigated,

    AlreadySelected,

    Unavailable,

    Disabled
}

/**
 * OtakuMaster 统一导航操作控制器。
 *
 * 用于连接新版导航组件及原有 NavController。
 *
 * 主要职责：
 *
 * 1. 一级导航路由映射；
 * 2. 一级页面切换；
 * 3. 避免重复导航；
 * 4. 保存及恢复导航目的地状态；
 * 5. 普通页面返回；
 * 6. 检查当前导航状态。
 *
 * 本控制器不负责滑块动画、
 * 页面绘制或业务数据管理。
 *
 * NavController 仍然是实际导航状态的唯一来源。
 *
 * 所有导航操作应在 UI 线程执行。
 */
@Stable
class OtakuNavigationActions internal constructor(

    val navController: NavController

) {

    /**
     * 当前实际导航路由。
     *
     * 此属性用于即时读取 NavController 状态。
     *
     * 不属于独立的 Compose 可观察状态，
     * UI 应使用 rememberOtakuNavigationState()
     * 或 currentBackStackEntryAsState() 观察变化。
     */
    val currentRoute: String?
        get() =
            navController
                .currentDestination
                ?.route

    /**
     * 当前实际所属的一级导航入口。
     *
     * 当处于无法识别所属入口的二级页面时，
     * 返回 null。
     */
    val currentTopLevelDestination:
            OtakuTopLevelDestination?
        get() = findTopLevelDestination(
            destination =
                navController.currentDestination
        )

    /**
     * 当前是否可以执行普通返回操作。
     */
    val canNavigateBack: Boolean
        get() =
            navController.previousBackStackEntry != null

    /**
     * 判断是否已经位于指定一级导航入口。
     *
     * 此处检查实际目的地路由，
     * 而不是滑块临时选中位置。
     */
    fun isSelected(
        destination: OtakuTopLevelDestination
    ): Boolean {

        return currentRoute ==
                destination.toAppRoute().route
    }

    /**
     * 切换一级导航入口。
     *
     * 保留原有 SlidingBottomBar 的返回栈策略：
     *
     * popUpTo
     * saveState
     * launchSingleTop
     * restoreState
     *
     * 如果重复点击当前入口，
     * 则不重新创建页面。
     *
     * enabled：
     * 由调用方传入的导航操作权限。
     *
     * 返回值用于让调用方判断导航请求
     * 是否已执行或被拒绝。
     */
    fun navigateToTopLevelDestination(

        destination: OtakuTopLevelDestination,

        enabled: Boolean = true

    ): OtakuNavigationResult {

        if (!enabled) {

            return OtakuNavigationResult.Disabled
        }

        val targetRoute =
            destination.toAppRoute().route

        // NavHost 尚未注册导航图时，
        // 当前目的地可能不存在。
        //
        // 此时不提前执行实际导航操作。
        if (
            navController.currentDestination == null
        ) {

            return OtakuNavigationResult.Unavailable
        }

        // 当前已经处于目标入口时，
        // 不重新执行导航。
        if (
            currentRoute == targetRoute
        ) {

            return OtakuNavigationResult.AlreadySelected
        }

        val graph =
            navController.graph

        // 检查一级页面是否已经注册。
        //
        // 当前项目的三个一级页面
        // 均直接注册于原有导航图中。
        if (
            graph.findNode(targetRoute) == null
        ) {

            return OtakuNavigationResult.Unavailable
        }

        // 使用实际导航图的起始目的地。
        //
        // 相比直接读取 startDestinationId，
        // findStartDestination() 可以更好地兼容
        // 未来可能引入的嵌套导航图。
        val startDestinationId =
            graph.findStartDestination().id

        navController.navigate(
            targetRoute
        ) {

            // 避免一级导航切换导致
            // 返回栈无限增长。
            popUpTo(startDestinationId) {

                // 保存此前被弹出的页面状态。
                saveState = true
            }

            // 避免重复创建相同栈顶目的地。
            launchSingleTop = true

            // 尝试恢复此前保存的目的地状态。
            restoreState = true
        }

        return OtakuNavigationResult.Navigated
    }

    /**
     * 切换至首页。
     */
    fun navigateToHome(
        enabled: Boolean = true
    ): OtakuNavigationResult {

        return navigateToTopLevelDestination(

            destination =
                OtakuTopLevelDestination.Home,

            enabled = enabled
        )
    }

    /**
     * 切换至原有计划页面。
     */
    fun navigateToWatching(
        enabled: Boolean = true
    ): OtakuNavigationResult {

        return navigateToTopLevelDestination(

            destination =
                OtakuTopLevelDestination.Watching,

            enabled = enabled
        )
    }

    /**
     * 切换至我的页面。
     */
    fun navigateToProfile(
        enabled: Boolean = true
    ): OtakuNavigationResult {

        return navigateToTopLevelDestination(

            destination =
                OtakuTopLevelDestination.Profile,

            enabled = enabled
        )
    }

    /**
     * 返回上一实际导航目的地。
     *
     * 不直接结束 Activity，
     * 不自行处理强制更新、
     * 未保存草稿或其他业务拦截逻辑。
     *
     * 此类逻辑由对应页面负责。
     */
    fun navigateBack(): Boolean {

        if (!canNavigateBack) {

            return false
        }

        return navController.popBackStack()
    }
}

/**
 * 创建并保留统一导航操作控制器。
 *
 * 当 NavController 保持不变时，
 * 不重复创建控制器。
 */
@Composable
fun rememberOtakuNavigationActions(

    navController: NavController

): OtakuNavigationActions {

    return remember(navController) {

        OtakuNavigationActions(
            navController = navController
        )
    }
}

/**
 * 根据实际 NavController 返回栈
 * 创建一级导航 UI 状态。
 *
 * navigationEnabled：
 * 调用方是否允许用户切换一级导航入口。
 *
 * showPrimaryNavigation：
 * 可选的导航栏显示策略。
 *
 * 为 null 时使用默认策略：
 * 仅三个一级页面显示全局导航栏。
 *
 * fallbackDestination：
 * 当前页面无法确定所属一级入口时，
 * 用于提供稳定的数据模型。
 *
 * 注意：
 *
 * 在二级页面中，fallbackDestination
 * 不代表该页面实际上属于首页。
 *
 * 默认情况下二级页面隐藏一级导航栏，
 * 因此该值不会导致错误显示首页选中状态。
 */
@Composable
fun rememberOtakuNavigationState(

    navController: NavController,

    navigationEnabled: Boolean = true,

    showPrimaryNavigation: Boolean? = null,

    fallbackDestination: OtakuTopLevelDestination =
        OtakuTopLevelDestination.Default

): OtakuNavigationState {

    val backStackEntry by
    navController.currentBackStackEntryAsState()

    val currentDestination =
        backStackEntry?.destination

    val currentRoute =
        currentDestination?.route

    val topLevelDestination =
        findTopLevelDestination(
            destination = currentDestination
        )

    // 默认只允许实际一级页面
    // 显示全局导航栏。
    //
    // 后续宽屏列表与详情组合页面，
    // 可以通过外部参数指定特殊显示策略。
    val resolvedShowPrimaryNavigation =
        showPrimaryNavigation
            ?: isPrimaryNavigationRoute(
                route = currentRoute
            )

    return OtakuNavigationState(

        selectedDestination =
            topLevelDestination
                ?: fallbackDestination,

        showPrimaryNavigation =
            resolvedShowPrimaryNavigation,

        navigationEnabled =
            navigationEnabled
    )
}