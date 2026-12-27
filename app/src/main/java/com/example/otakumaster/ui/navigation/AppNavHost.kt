import androidx.compose.runtime.saveable.rememberSaveable
import com.example.otakumaster.ui.screens.memories.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.ui.glass.GlassScope
import com.example.otakumaster.ui.glass.GlassPage
import com.example.otakumaster.ui.glass.LocalAnimations
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.otakumaster.ui.navigation.AppRoute
import com.example.otakumaster.ui.navigation.OtakuNavigationMotionConfig
import androidx.compose.runtime.rememberUpdatedState
import com.example.otakumaster.ui.navigation.otakuEnterTransition
import com.example.otakumaster.ui.navigation.otakuExitTransition
import com.example.otakumaster.ui.navigation.otakuPopEnterTransition
import com.example.otakumaster.ui.navigation.otakuPopExitTransition
import com.example.otakumaster.ui.screens.middle.MiddlePageScreen
import com.example.otakumaster.ui.screens.home.HomeScreen
import com.example.otakumaster.ui.screens.home.layout.HomeWallpaperHost
import com.example.otakumaster.ui.screens.settings.asHomeWallpaper
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.otakumaster.ui.screens.home.HomeSortFilterScreen
import com.example.otakumaster.ui.screens.profile.ProfileScreen
import com.example.otakumaster.ui.screens.profile.AccountScreen
import com.example.otakumaster.ui.screens.profile.BackupScreen
import com.example.otakumaster.ui.screens.profile.AccountViewModel
import com.example.otakumaster.OtakuMasterApp
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.otakumaster.ui.screens.settings.AppearanceViewModel
import com.example.otakumaster.ui.screens.settings.SettingsScreen
import com.example.otakumaster.ui.screens.add.AddAnimeScreen
import com.example.otakumaster.ui.screens.add.AddSeriesScreen
import com.example.otakumaster.ui.screens.detail.EditAnimeScreen
import com.example.otakumaster.ui.screens.detail.AnimeDetailScreen
import com.example.otakumaster.ui.screens.detail.SeriesDetailScreen
import com.example.otakumaster.ui.screens.detail.DetailScene

@Composable
fun AppNavHost(
    navController: NavHostController,
    settings: AppearanceViewModel,
    verticalTabs: Boolean,
    checkingVersion: Boolean,
    onCheckVersion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checking = rememberUpdatedState(checkingVersion)
    val checkVersion = rememberUpdatedState(onCheckVersion)
    val motion = rememberUpdatedState(OtakuNavigationMotionConfig(enabled = LocalAnimations.current, verticalTabs = verticalTabs))
    val appearance = settings.appearance.collectAsStateWithLifecycle()
    val start = rememberSaveable {
        when (appearance.value?.pages?.start) {
            "plan" -> AppRoute.MiddlePage.route
            "profile" -> AppRoute.Profile.route
            else -> AppRoute.Home.route
        }
    }
    NavHost(
        navController = navController,
        startDestination = start,
        modifier = modifier,
        // OTK-06：统一页面过渡策略，替代原有 350ms 淡入淡出。
        exitTransition = { otakuExitTransition(motion.value) },
        enterTransition = { otakuEnterTransition(motion.value) },
        popExitTransition = { otakuPopExitTransition(motion.value) },
        popEnterTransition = { otakuPopEnterTransition(motion.value) },
        // 侧滑仍由 NavHost 驱动进度和取消，转场与点击返回一致，避免默认缩放。
        predictivePopEnterTransition = { otakuPopEnterTransition(motion.value) },
        predictivePopExitTransition = { otakuPopExitTransition(motion.value) }
    ) {
        // 一级页面的导航占位由 OtakuNavigationScaffold 统一提供。
        composable(AppRoute.Home.route) { homeEntry ->
            val wallpaper = settings.wallpaper.collectAsStateWithLifecycle().value
            HomeWallpaperHost(wallpaper.asHomeWallpaper(), wallpaper.blurCache) {
                HomeScreen(
                    navController = navController,
                    homeEntry = homeEntry
                )
            }
        }

        composable(AppRoute.MiddlePage.route) { entry ->
            MiddlePageScreen(
                defaultMemories = appearance.value?.pages?.memories == true,
                openSection = { if (navController.currentBackStackEntry == entry) navController.navigate(it.route) }
            ) { id ->
                if (navController.currentBackStackEntry == entry) {
                    navController.navigate(AppRoute.AnimeDetail.create(id)) { launchSingleTop = true }
                }
            }
        }

        MemorySection.entries.forEach { section ->
            composable(section.route) { entry ->
                GlassPage(GlassLocation.Memories) {
                    MemoryBrowser(section, { if (navController.currentBackStackEntry == entry) navController.popBackStack() }) { id ->
                        if (navController.currentBackStackEntry == entry) navController.navigate(AppRoute.AnimeDetail.create(id))
                    }
                }
            }
        }

        composable(AppRoute.Profile.route) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                GlassPage(GlassLocation.Profile) {
                    ProfileScreen(settings, onAccount = {
                        navController.navigate(AppRoute.Account.route) { launchSingleTop = true }
                    }, onBackups = {
                        navController.navigate(AppRoute.Backups.route) { launchSingleTop = true }
                    }, onSettings = {
                        navController.navigate(AppRoute.Settings.route) { launchSingleTop = true }
                    })
                }
            }
        }

        composable(AppRoute.Backups.route) { entry ->
            GlassPage(GlassLocation.Profile) {
                BackupScreen {
                    if (navController.currentBackStackEntry == entry) navController.popBackStack()
                }
            }
        }

        composable(AppRoute.Account.route) { entry ->
            val app = LocalContext.current.applicationContext as OtakuMasterApp
            val model = remember(entry) {
                ViewModelProvider(entry, viewModelFactory {
                    initializer { AccountViewModel(app.accounts) }
                })[AccountViewModel::class.java]
            }
            GlassPage(GlassLocation.Profile) {
                AccountScreen(model) {
                    if (navController.currentBackStackEntry == entry) navController.popBackStack()
                }
            }
        }

        composable(AppRoute.Settings.route) { entry ->
            GlassPage(GlassLocation.Profile) {
                SettingsScreen(settings, checking.value, checkVersion.value, openGlass = {
                    if (navController.currentBackStackEntry == entry) navController.navigate("settings/glass")
                }) {
                    if (navController.currentBackStackEntry == entry) navController.popBackStack()
                }
            }
        }

        composable("settings/glass") { entry ->
            GlassPage(GlassLocation.Profile) {
                SettingsScreen(settings, checking.value, checkVersion.value, glassPage = true) {
                    if (navController.currentBackStackEntry == entry) navController.popBackStack()
                }
            }
        }

        composable(AppRoute.HomeSortFilter.route) { filterEntry ->
            GlassPage(GlassLocation.Filters) { HomeSortFilterScreen(navController, filterEntry) }
        }

        composable(AppRoute.AddAnime.route) {
            GlassPage(GlassLocation.Forms) { AddAnimeScreen(navController) }
        }
        composable(
            route = AppRoute.EditAnime.route,
            arguments = listOf(navArgument("animeId") { type = NavType.StringType })
        ) { entry ->
            GlassPage(GlassLocation.Forms) {
                EditAnimeScreen(navController, requireNotNull(entry.arguments?.getString("animeId")))
            }
        }
        composable(AppRoute.AddSeries.route) {
            GlassPage(GlassLocation.Forms) { AddSeriesScreen(navController) }
        }
        composable(
            route = AppRoute.SeriesDetail.route,
            arguments = listOf(navArgument("seriesId") { type = NavType.StringType })
        ) { backStackEntry ->
            val seriesId = backStackEntry.arguments?.getString("seriesId")!!
            GlassScope(GlassLocation.SeriesDetail) {
                DetailScene(seriesId, series = true) {
                    SeriesDetailScreen(navController = navController, seriesId = seriesId)
                }
            }
        }
        composable(
            route = AppRoute.AnimeDetail.route,
            arguments = listOf(navArgument("animeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val animeId = backStackEntry.arguments?.getString("animeId")!!
            GlassScope(GlassLocation.AnimeDetail) {
                DetailScene(animeId, series = false) {
                    AnimeDetailScreen(navController = navController, animeId = animeId)
                }
            }
        }

    }
}
