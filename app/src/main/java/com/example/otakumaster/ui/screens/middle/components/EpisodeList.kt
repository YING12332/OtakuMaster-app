package com.example.otakumaster.ui.screens.middle.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.components.cover.*
import com.example.otakumaster.ui.components.animation.OtakuAnimatedNumber
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.navigation.components.LocalBottomNavigationInset
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.entities.AnimeEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

@Composable
fun EpisodeList(onAnimeClick: (String) -> Unit, grid: LazyGridState = rememberLazyGridState()) {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val animeRepo = remember(app) { app.animeRepository }
    val actions = app.episodeActions

    var animeWatchingList by remember { mutableStateOf<List<AnimeEntity>?>(null) }

    // Room Flow 统一发布数据库快照；连续点击不再各自查询并覆盖列表。
    LaunchedEffect(animeRepo) {
        try {
            animeRepo.observeWatchingAnime().collect { animeWatchingList = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            animeWatchingList = emptyList()
            Toast.makeText(context, "获取计划失败", Toast.LENGTH_SHORT).show()
        }
    }

    // 避免 Room 首次发射前空列表把恢复的滚动位置截断。
    EpisodeListContent(animeWatchingList ?: return, actions::adjust, onAnimeClick, grid)
}

@Composable
internal fun EpisodeListContent(
    animeWatchingList: List<AnimeEntity>,
    onAdjust: (String, Int) -> Unit,
    onAnimeClick: (String) -> Unit,
    grid: LazyGridState = rememberLazyGridState()
) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val colors = MaterialTheme.colorScheme
    LazyVerticalGrid(state = grid, columns = GridCells.Adaptive(336.dp * scale),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp,
            bottom = LocalBottomNavigationInset.current + 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text("正在追番 · ${animeWatchingList.size} 部", style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant)
            }
        }
        if (animeWatchingList.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().softPanel().padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("还没有在看的番剧", style = MaterialTheme.typography.titleMedium)
                Text("在番剧详情中将状态改为「在看」，就能在这里记录进度。", color = colors.onSurfaceVariant)
            }
        }
        items(animeWatchingList, key = { it.id }) { anime ->
            EpisodeCard(anime, adjust = { onAdjust(anime.id, it) }, openDetail = { onAnimeClick(anime.id) })
        }
    }
}

@Composable
private fun EpisodeCard(anime: AnimeEntity, adjust: (Int) -> Unit, openDetail: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val episode = anime.episode ?: 0
    val tap = rememberTapFeedback()
    Column(Modifier.fillMaxWidth().softPanel(26).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            OtakuAnimeCover(title = anime.title, stableKey = anime.id, coverType = OtakuCoverType.Anime,
                format = OtakuCoverFormat.Portrait, modifier = Modifier.width(56.dp)
                    .clip(RoundedCornerShape(14.dp)).testTag("plan_cover_${anime.id}")
                    .clickable(role = Role.Button, onClickLabel = "查看${anime.title}详情", onClick = openDetail),
                shape = RoundedCornerShape(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(anime.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("已观看 $episode 集", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassAction({ adjust(-1) }, Modifier.weight(1f), quiet = true) { Text("-1", fontWeight = FontWeight.Bold) }
            Box(Modifier.weight(1.25f), contentAlignment = Alignment.Center) {
                OtakuAnimatedNumber(value = episode, style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface, animationEnabled = LocalAnimations.current)
            }
            GlassAction({ adjust(1) }, Modifier.weight(1f)) { Text("+1", fontWeight = FontWeight.Bold) }
        }
        // 所有按键只发送相对增量，快速连点仍由原有串行队列处理。
        FlowRow(Modifier.fillMaxWidth().background(colors.surfaceVariant.copy(alpha = .48f), RoundedCornerShape(18.dp)),
            horizontalArrangement = Arrangement.SpaceEvenly) {
            for (delta in listOf(-25, -5, 5, 25)) {
                TextButton(onClick = { tap(); adjust(delta) }, modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(if (delta > 0) "+$delta" else "$delta", color = colors.onSurface)
                }
            }
        }
    }
}
