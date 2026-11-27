package com.example.otakumaster.ui.navigation

import com.example.otakumaster.ui.navigation.model.OtakuNavigationState
import com.example.otakumaster.ui.navigation.model.OtakuTopLevelDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OtakuMaster 一级导航模型及路由映射测试。
 *
 * 保证新版导航基础设施与原有业务路由兼容。
 *
 * 本文件只验证模型及纯路由映射逻辑，
 * 不模拟真实 NavController 返回栈。
 */
class OtakuNavigationActionsTest {

    @Test
    fun navigationContainsThreePrimaryDestinations() {

        assertEquals(
            3,
            OtakuTopLevelDestination.values().size
        )
    }

    @Test
    fun defaultDestinationIsHome() {

        assertEquals(
            OtakuTopLevelDestination.Home,
            OtakuTopLevelDestination.Default
        )
    }

    @Test
    fun originalNavigationOrderIsPreserved() {

        assertEquals(
            listOf(
                OtakuTopLevelDestination.Home,
                OtakuTopLevelDestination.Watching,
                OtakuTopLevelDestination.Profile
            ),
            OtakuTopLevelDestination.values().toList()
        )
    }

    @Test
    fun originalNavigationLabelsArePreserved() {

        assertEquals(
            "首页",
            OtakuTopLevelDestination.Home.label
        )

        assertEquals(
            "计划",
            OtakuTopLevelDestination.Watching.label
        )

        assertEquals(
            "我的",
            OtakuTopLevelDestination.Profile.label
        )
    }

    @Test
    fun homeRouteIsPreserved() {

        assertEquals(
            "home",
            OtakuTopLevelDestination.Home.toAppRoute().route
        )
    }

    @Test
    fun watchingUsesOriginalMiddlePageRoute() {

        assertEquals(
            "middle_page",
            OtakuTopLevelDestination.Watching.toAppRoute().route
        )
    }

    @Test
    fun profileRouteIsPreserved() {

        assertEquals(
            "profile",
            OtakuTopLevelDestination.Profile.toAppRoute().route
        )
    }

    @Test
    fun routeMappingRoundTripIsCorrect() {

        OtakuTopLevelDestination.values().forEach { destination ->

            assertEquals(
                destination,
                findTopLevelDestination(
                    route = destination.toAppRoute().route
                )
            )
        }
    }

    @Test
    fun primaryRoutesAreRecognized() {

        assertTrue(isPrimaryNavigationRoute("home"))

        assertTrue(isPrimaryNavigationRoute("middle_page"))

        assertTrue(isPrimaryNavigationRoute("profile"))
    }

    @Test
    fun detailRoutesAreNotPrimaryRoutes() {

        assertFalse(
            isPrimaryNavigationRoute("anime_detail/{animeId}")
        )

        assertFalse(
            isPrimaryNavigationRoute("series_detail/{seriesId}")
        )
    }

    @Test
    fun addRoutesAreNotPrimaryRoutes() {

        assertFalse(isPrimaryNavigationRoute("add_anime"))

        assertFalse(isPrimaryNavigationRoute("add_series"))
    }

    @Test
    fun unknownRouteDoesNotDefaultToHome() {

        assertNull(
            findTopLevelDestination(
                route = "unknown_route"
            )
        )
    }

    @Test
    fun nullRouteDoesNotDefaultToHome() {

        assertNull(
            findTopLevelDestination(
                route = null
            )
        )
    }

    @Test
    fun navigationIdMappingIsCorrect() {

        OtakuTopLevelDestination.values().forEach { destination ->

            assertEquals(
                destination,
                OtakuTopLevelDestination.fromId(destination.id)
            )
        }
    }

    @Test
    fun unknownNavigationIdReturnsNull() {

        assertNull(
            OtakuTopLevelDestination.fromId("unknown")
        )
    }

    @Test
    fun navigationIdsAreUnique() {

        val ids =
            OtakuTopLevelDestination.values().map {
                it.id
            }

        assertEquals(
            ids.size,
            ids.toSet().size
        )
    }

    @Test
    fun navigationIconsAreConfigured() {

        OtakuTopLevelDestination.values().forEach { destination ->

            assertTrue(
                destination.iconRes != 0
            )

            assertNotNull(
                destination.englishLabel
            )
        }
    }

    @Test
    fun defaultNavigationStateIsCorrect() {

        val state = OtakuNavigationState()

        assertTrue(state.isHome)

        assertFalse(state.isWatching)

        assertFalse(state.isProfile)

        assertTrue(state.showPrimaryNavigation)

        assertTrue(state.navigationEnabled)
    }

    @Test
    fun selectionChecksMatchDestination() {

        val state =
            OtakuNavigationState(
                selectedDestination =
                    OtakuTopLevelDestination.Watching
            )

        assertFalse(state.isHome)

        assertTrue(state.isWatching)

        assertFalse(state.isProfile)

        assertTrue(
            state.isSelected(
                OtakuTopLevelDestination.Watching
            )
        )
    }

    @Test
    fun hiddenAndDisabledStatesAreIndependent() {

        val state =
            OtakuNavigationState(
                selectedDestination =
                    OtakuTopLevelDestination.Profile,
                showPrimaryNavigation = false,
                navigationEnabled = false
            )

        assertTrue(state.isProfile)

        assertFalse(state.showPrimaryNavigation)

        assertFalse(state.navigationEnabled)
    }
}