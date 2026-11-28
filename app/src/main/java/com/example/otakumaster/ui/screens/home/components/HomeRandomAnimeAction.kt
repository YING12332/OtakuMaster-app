package com.example.otakumaster.ui.screens.home.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.query.AnimeQueryParams
import com.example.otakumaster.data.query.AnimeScope
import com.example.otakumaster.data.query.AnimeStatus
import com.example.otakumaster.ui.theme.OtakuTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** G-R1：原随机番剧入口迁到共享卡片，不占右侧三个工具位置。 */
@Composable
fun HomeRandomAnimeAction(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val app = context.applicationContext as OtakuMasterApp
    val scope = rememberCoroutineScope()
    var lastPickedId by rememberSaveable { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<AnimeEntity?>(null) }
    var seriesName by remember { mutableStateOf<String?>(null) }
    var dialogOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun pick() {
        if (busy) return
        busy = true
        job = scope.launch {
            try {
                val previous = lastPickedId
                val result = withContext(Dispatchers.IO) {
                    val all = app.animeRepository.list(AnimeQueryParams(scope = AnimeScope.BY_STATUS, status = AnimeStatus.PLAN))
                    // 如果列表大于1，排除上一次抽到的，避免连续重复。
                    val candidates = if (all.size > 1) all.filter { it.id != previous } else all
                    val anime = candidates.randomOrNull()
                    anime?.let { it to it.seriesId?.takeIf { id -> id.isNotBlank() }?.let { id -> app.animeSeriesRepository.getActiveById(id)?.name } }
                }
                coroutineContext.ensureActive()
                if (result == null) {
                    dialogOpen = false
                    Toast.makeText(context, "想看列表为空，请先添加番剧", Toast.LENGTH_SHORT).show()
                } else {
                    picked = result.first
                    lastPickedId = result.first.id
                    seriesName = result.second
                    dialogOpen = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                Toast.makeText(context, "抽取失败", Toast.LENGTH_SHORT).show()
            } finally {
                busy = false
            }
        }
    }
    fun dismiss() { job?.cancel(); dialogOpen = false }
    IconButton(onClick = { pick() }, enabled = !busy, modifier = modifier.size(48.dp)) {
        Icon(Icons.Default.Shuffle, "随机想看番剧", tint = OtakuTheme.primaryForeground, modifier = Modifier.size(22.dp))
    }
    if (dialogOpen && picked != null) {
        AlertDialog(onDismissRequest = { dismiss() }, title = { Text("随机番剧") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(picked!!.title, style = MaterialTheme.typography.titleMedium)
                    seriesName?.let { Text("系列：$it") }
                    Text("状态：想看")
                }
            }, confirmButton = { TextButton(onClick = { pick() }, enabled = !busy) { Text("换一个") } },
            dismissButton = { TextButton(onClick = { dismiss() }) { Text("取消") } })
    }
}
