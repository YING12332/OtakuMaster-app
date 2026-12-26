package com.example.otakumaster.ui.screens.middle

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.ui.screens.middle.components.EpisodeListContent
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EpisodeProgressUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun repeatedClicksEmitDeltasEvenWhileDisplayedEpisodeIsStale() {
        val emitted = mutableListOf<Pair<String, Int>>()
        val opened = mutableListOf<String>()
        // 故意不更新展示快照，模拟 Room 正在处理上一批点击。
        val anime = AnimeEntity(id = "a", title = "测试番剧", currentStatus = "watching",
            createdAt = 1L, episode = 10)

        compose.setContent { OtakuMasterTheme {
            EpisodeListContent(listOf(anime),
                onAdjust = { id, delta -> emitted.add(id to delta) },
                onAnimeClick = { opened.add(it) })
        } }

        repeat(10) { compose.onNodeWithText("+1").performClick() }
        compose.onNodeWithText("+5").performClick()
        compose.onNodeWithText("-1").performClick()
        compose.onNodeWithText("+25").performClick()
        compose.onNodeWithText("移动到看完").assertDoesNotExist()
        compose.onNodeWithTag("plan_cover_a").performClick()
        compose.runOnIdle {
            assertEquals(List(10) { "a" to 1 } + listOf("a" to 5, "a" to -1, "a" to 25), emitted)
            assertEquals(listOf("a"), opened)
        }
    }
}
