package com.example.otakumaster.ui.screens.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.data.query.AnimeStatus
import com.example.otakumaster.ui.screens.home.components.*
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.ui.screens.home.search.*
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import com.example.otakumaster.ui.theme.animeStatusColors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 使用正式卡片/Feed；独立样本，不读取或写入用户数据库。 */
@RunWith(AndroidJUnit4::class)
class HomeCardDisplayUiTest {
    @get:Rule val compose = createComposeRule()
    private fun text(value: String) = compose.onNodeWithText(value, useUnmergedTree = true)
    private fun card(id: String) = compose.onNodeWithTag("home_item_anime_$id")

    @Test fun gridEpisodeTagAndEmptyCardsHaveEqualHeight() {
        compose.setContent {
            OtakuMasterTheme {
                val context = LocalContext.current
                // 固定同宽卡片；测试标签/集数变化不改变网格卡片高度。
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                    Column(Modifier.width(164.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        HomeTextCard("作品甲", "episode", "在看", false, {}, context,
                            episode = 12, tags = listOf("隐藏标签"))
                        HomeTextCard("作品乙", "tags", "想看", false, {}, context,
                            episode = 0, tags = listOf("奇幻"))
                        HomeTextCard("作品丙", "empty", "看完", false, {}, context)
                    }
                }
            }
        }
        text("第12集").assertExists()
        text("隐藏标签").assertDoesNotExist()
        text("奇幻").assertExists()
        // 三卡片若超出测试窗口，boundsInRoot 可能裁切；以未裁切的语义布局 size 校验。
        val sizes = listOf("episode", "tags", "empty").map { card(it).fetchSemanticsNode().size.height }
        assertTrue(sizes.first() > 0)
        assertEquals(sizes[0], sizes[1]); assertEquals(sizes[0], sizes[2])
        card("episode").performScrollTo()
        assertSameLine("在看", "第12集")
        card("tags").performScrollTo()
        assertSameLine("想看", "奇幻")
        compose.onAllNodesWithTag("home_card_tags", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun enlargedStatusCapsuleKeepsSeriesAndAnimeGridHeightsAligned() {
        compose.setContent {
            OtakuMasterTheme {
                val context = LocalContext.current
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                    Column(Modifier.width(164.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        HomeTextCard("作品甲", "r2-anime", "在看", false, {}, context,
                            episode = 12, tags = listOf("隐藏标签"))
                        HomeTextCard("测试系列", "r2-series", "共 3 部", true, {}, context)
                    }
                }
            }
        }
        val animeHeight = card("r2-anime").fetchSemanticsNode().size.height
        val seriesHeight = compose.onNodeWithTag("home_item_series_r2-series")
            .fetchSemanticsNode().size.height
        assertTrue(animeHeight > 0)
        assertEquals(animeHeight, seriesHeight)
        compose.onAllNodesWithTag("home_card_status", useUnmergedTree = true).assertCountEquals(1)
        text("隐藏标签").assertDoesNotExist()
    }

    private fun assertSameLine(status: String, extra: String) {
        val left = text(status).fetchSemanticsNode().boundsInRoot
        val right = text(extra).fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(left.center.y - right.center.y) <= 2f)
        assertTrue(right.left >= left.right)
    }

    @Test fun searchFeedDirectToggleShowsBothFieldsInListAndKeepsHighlight() {
        val request = HomeSearchRequest.fromRaw("cx")
        val record = HomeSearchRecord("summer", "夏日重现", "watching", null, null, 1, 1,
            episode = 12, tags = listOf("悬疑"))
        val result = runBlocking {
            val index = HomeSearchIndex(SearchDocumentBuilder(AndroidIcuPinyinProvider()))
            HomeSearchEngine.search(index.prepare(listOf(record)), request)
        }
        val toggles = mutableListOf<HomeLibraryDisplayMode>()
        val clicked = mutableListOf<String>()
        compose.setContent {
            OtakuMasterTheme {
                val library = rememberHomeState(HomeUiState(query = "cx"))
                val browse = rememberHomeCategoryBrowseState()
                HomeSearchLibraryFeed(HomeSearchPresentation.from(HomeSearchUiState.Ready(result), request),
                    rememberLazyListState(), library.displayMode, browse, { clicked.add(it) }, {}, {},
                    scrollableHeader = { Spacer(Modifier.height(32.dp)) },
                    pinnedControls = { HomeLibraryControls(library, {}, {}, onDisplayModeChanged = { toggles.add(it) }) })
            }
        }
        text("第12集").assertIsDisplayed()
        text("悬疑").assertDoesNotExist()
        compose.onNodeWithContentDescription("切换为垂直列表").performClick()
        text("第12集").assertIsDisplayed()
        text("悬疑").assertIsDisplayed()
        val highlighted = text("夏日重现").fetchSemanticsNode().config[SemanticsProperties.Text].first()
        assertTrue(highlighted.spanStyles.any { it.start == 2 && it.end == 4 })
        compose.onNodeWithContentDescription("切换为网格").performClick()
        text("悬疑").assertDoesNotExist()
        card("summer").performClick()
        compose.runOnIdle {
            assertEquals(listOf(HomeLibraryDisplayMode.List, HomeLibraryDisplayMode.Grid), toggles)
            assertEquals(listOf("summer"), clicked)
        }
    }

    @Test fun seriesDoesNotDisplayMemberMetadataAndKeepsClick() {
        var clicked = false
        compose.setContent {
            OtakuMasterTheme {
                HomeTextCard("测试系列", "s", "共 3 部", true, { clicked = true }, LocalContext.current,
                    episode = 12, tags = listOf("成员标签"))
            }
        }
        text("共 3 部").assertIsDisplayed()
        text("第12集").assertDoesNotExist(); text("成员标签").assertDoesNotExist()
        compose.onNodeWithTag("home_item_series_s").performClick()
        compose.runOnIdle { assertTrue(clicked) }
    }

    @Test fun narrowLargeFontMetadataRemainsWithinSingleStatusRow() {
        compose.setContent {
            OtakuMasterTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                    Column {
                        Box(Modifier.width(100.dp).testTag("narrow")) {
                            HomeCardMetadata("想看", false, false, 0, listOf("超长标签".repeat(40), "奇幻"))
                        }
                        Box(Modifier.width(100.dp).testTag("plain")) {
                            HomeCardMetadata("想看", false, false, 0, emptyList())
                        }
                    }
                }
            }
        }
        val narrow = compose.onNodeWithTag("narrow").fetchSemanticsNode().size
        val plain = compose.onNodeWithTag("plain").fetchSemanticsNode().size
        assertEquals(plain.height, narrow.height)
        assertEquals(plain.width, narrow.width)
        compose.onAllNodesWithTag("home_card_tags", useUnmergedTree = true).assertCountEquals(0)
    }
    @Test fun statusCapsulesAppearInBothModesWithoutSeriesBadge() {
        compose.setContent {
            OtakuMasterTheme {
                Column(Modifier.width(180.dp)) {
                    for (listMode in listOf(false, true)) {
                        AnimeStatusTab.entries.filter { it != AnimeStatusTab.ALL }.forEach { tab ->
                            HomeCardMetadata(tab.label, false, listMode, 0, emptyList())
                        }
                        HomeCardMetadata("共 3 部", true, listMode, null, emptyList())
                    }
                }
            }
        }
        val badges = compose.onAllNodesWithTag("home_card_status", useUnmergedTree = true)
        badges.assertCountEquals(8)
        for (tab in AnimeStatusTab.entries.filter { it != AnimeStatusTab.ALL }) {
            compose.onAllNodes(hasTestTag("home_card_status") and hasText(tab.label),
                useUnmergedTree = true).assertCountEquals(2)
        }
    }

    @Test fun sharedStatusPaletteUsesFixedBrandColorsInBothThemesAndPreservesDropped() {
        val actual = mutableMapOf<Boolean, List<HomeStatusCapsulePalette>>()
        val expected = mutableMapOf<Boolean, List<HomeStatusCapsulePalette>>()
        val actualCards = mutableMapOf<Boolean, List<HomeStatusCapsulePalette>>()
        val expectedCards = mutableMapOf<Boolean, List<HomeStatusCapsulePalette>>()
        compose.setContent {
            Column {
                for (dark in listOf(false, true)) {
                    OtakuMasterTheme(darkTheme = dark, dynamicColor = false) {
                        val scheme = MaterialTheme.colorScheme
                        val track = scheme.surfaceContainerHigh
                        // 原 OTK-08 选中滑块配色基准；防止提取公共配色时改变顶栏颜色。
                        // R3 只保留弃番的 OTK-08 基准；其余按新需求固定 RGBA。
                        val dropped = lerp(track, animeStatusColors(AnimeStatus.DROPPED).accent,
                            if (dark) .68f else .53f)
                        val reference = listOf(
                            HomeStatusCapsulePalette(scheme.primary.copy(alpha = 1f), Color.White),
                            HomeStatusCapsulePalette(Color(0xFFF5A9C4).copy(alpha = 1f), Color(0xFF994765)),
                            HomeStatusCapsulePalette(Color(0xFF39C5BB).copy(alpha = 1f), Color(0xFF00766F)),
                            HomeStatusCapsulePalette(Color(0xFFF6BB83).copy(alpha = 1f), Color(0xFF91551D)),
                            HomeStatusCapsulePalette(dropped, scheme.onSurface)
                        )
                        val colors = AnimeStatusTab.entries.map { homeStatusCapsulePalette(it) }
                        val cardTabs = AnimeStatusTab.entries.filter { it != AnimeStatusTab.ALL }
                        val cards = cardTabs.map { homeCardStatusCapsulePalette(it) } +
                            homeCardStatusCapsulePalette(null)
                        val droppedTint = dropped.copy(alpha = 1f)
                        val neutral = scheme.onSurfaceVariant.copy(alpha = 1f)
                        // R4：卡片品牌背景保留 30% alpha，顶部品牌背景使用 100%。
                        val cardReference = listOf(
                            HomeStatusCapsulePalette(Color(0xFFF5A9C4).copy(alpha = .30f), Color(0xFF994765)),
                            HomeStatusCapsulePalette(Color(0xFF39C5BB).copy(alpha = .30f), Color(0xFF00766F)),
                            HomeStatusCapsulePalette(Color(0xFFF6BB83).copy(alpha = .30f), Color(0xFF91551D)),
                            HomeStatusCapsulePalette(droppedTint.copy(alpha = .20f), droppedTint),
                            HomeStatusCapsulePalette(neutral.copy(alpha = .20f), neutral)
                        )
                        SideEffect {
                            actual[dark] = colors; expected[dark] = reference
                            actualCards[dark] = cards; expectedCards[dark] = cardReference
                        }
                        Spacer(Modifier.height(1.dp))
                    }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(setOf(false, true), actual.keys)
            assertEquals(expected, actual)
            assertEquals(expectedCards, actualCards)
            // 默认 OtakuMaster 主题的 primary 在深浅色下相同。
            assertEquals(actual.getValue(false).first(), actual.getValue(true).first())
            // 三种品牌状态在两种主题下使用相同 RGBA，并与对应卡片完全共享。
            // 上述是 R3 规则；R4 顶部与卡片分别固定 alpha，两种主题内 RGB 仍相同。
            assertEquals(actual.getValue(false).subList(1, 4), actual.getValue(true).subList(1, 4))
            assertEquals(actualCards.getValue(false).take(3), actualCards.getValue(true).take(3))
            for (dark in listOf(false, true)) {
                // R4：只共享 RGB 和文字色，不共享背景透明度。
                val topBrands = actual.getValue(dark).subList(1, 4)
                val cardBrands = actualCards.getValue(dark).take(3)
                topBrands.zip(cardBrands).forEach { (top, card) ->
                    assertEquals(1f, top.background.alpha, .001f)
                    assertEquals(.30f, card.background.alpha, 1f / 255f)
                    assertEquals(top.background, card.background.copy(alpha = 1f))
                    assertEquals(top.foreground, card.foreground)
                    assertEquals(1f, card.foreground.alpha, .001f)
                }
            }
        }
    }
}
