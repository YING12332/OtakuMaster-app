package com.example.otakumaster.ui.screens.middle.components

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import com.example.otakumaster.ui.navigation.components.LocalBottomNavigationInset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.entities.AnimeEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

@Composable
fun EpisodeList() {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val animeRepo = remember(app) { app.animeRepository }
    val actions = app.episodeActions

    var animeWatchingList by remember { mutableStateOf<List<AnimeEntity>>(emptyList()) }

    // Room Flow 统一发布数据库快照；连续点击不再各自查询并覆盖列表。
    LaunchedEffect(animeRepo) {
        try {
            animeRepo.observeWatchingAnime().collect { animeWatchingList = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(context, "获取计划失败", Toast.LENGTH_SHORT).show()
        }
    }

    EpisodeListContent(animeWatchingList, actions::adjust, actions::complete)
}

/** 保留原有布局，业务事件由调用方统一处理；可独立验证按钮不会依赖旧集数。 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
internal fun EpisodeListContent(
    animeWatchingList: List<AnimeEntity>,
    onAdjust: (String, Int) -> Unit,
    onComplete: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = LocalBottomNavigationInset.current),
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp)
    ) {
        items(animeWatchingList, key = { it.id }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 5.dp, bottom = 5.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 5.dp, end = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.title,
                            fontSize = 20.sp,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 5.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(onClick = { onComplete(item.id) }) {
                            Text(text = "移动到看完")
                        }
                    }
                    BoxWithConstraints (modifier = Modifier.fillMaxWidth()){
                        val rowWidth=maxWidth
                        val spacing=4.dp
                        val textWidthPlaceholder=40.dp
                        val totalSpacing=spacing*7

                        val buttonWidth=(rowWidth-totalSpacing-textWidthPlaceholder)/6

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            NumberButton(false, 25, buttonWidth) { onAdjust(item.id, it) }
                            NumberButton(false, 5, buttonWidth) { onAdjust(item.id, it) }
                            NumberButton(false, 1, buttonWidth) { onAdjust(item.id, it) }
                            Text(
                                text = item.episode.toString(),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            NumberButton(true, 1, buttonWidth) { onAdjust(item.id, it) }
                            NumberButton(true, 5, buttonWidth) { onAdjust(item.id, it) }
                            NumberButton(true, 25, buttonWidth) { onAdjust(item.id, it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberButton(
    isAdd: Boolean,
    number: Int,
    buttonWidth: Dp,
    onAdjust: (Int) -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(if(buttonWidth>50.dp) 50.dp else buttonWidth)
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            // 只提交这一次点击的相对增量，绝不使用组合时捕获的集数。
            .clickable { onAdjust(if (isAdd) number else -number) }
    ) {
        Text(text = if (isAdd) "+$number" else "-$number", fontSize = 14.sp)
    }
}
