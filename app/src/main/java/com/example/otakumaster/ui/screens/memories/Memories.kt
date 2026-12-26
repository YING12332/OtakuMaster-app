package com.example.otakumaster.ui.screens.memories

import com.example.otakumaster.data.db.dao.MemoryRecord
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.components.cover.*
import androidx.compose.foundation.lazy.staggeredgrid.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.otakumaster.ui.navigation.components.LocalBottomNavigationInset

private class Deck {
    private val used = mutableSetOf<String>()

    fun draw(rows: List<MemoryRecord>, current: MemoryRecord?, other: MemoryRecord?): String? {
        current?.let { used.add(it.recordId) }
        val choices = rows.filter { it != current && (rows.size < 3 || it != other) }
        val fresh = choices.filterNot { it.recordId in used }.ifEmpty {
            used.clear()
            choices
        }
        return (fresh.filter { it.animeId != current?.animeId && it.animeId != other?.animeId }
            .randomOrNull() ?: fresh.randomOrNull() ?: rows.firstOrNull())?.recordId
    }
}

@Composable
internal fun Memories(open: (MemorySection) -> Unit, detail: (String) -> Unit) {
    val data = rememberMemoryData()
    if (data == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val rows = data.traces
    val capsuleDeck = remember { Deck() }
    val quizDeck = remember { Deck() }
    var capsuleId by rememberSaveable { mutableStateOf(rows.randomOrNull()?.recordId) }
    var quizId by rememberSaveable { mutableStateOf<String?>(null) }
    val capsule = remember(rows, capsuleId) { data.traceById[capsuleId] ?: rows.firstOrNull() }
    val quiz = remember(rows, quizId) { data.traceById[quizId] }
    LaunchedEffect(rows) {
        capsuleId = capsule?.recordId
        if (quiz == null || (quiz == capsule && rows.size > 1)) quizId = quizDeck.draw(rows, null, capsule)
    }
    var reading by rememberSaveable { mutableStateOf(false) }
    if (reading && capsule != null) TraceDialog(capsule, { reading = false }, detail)

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 740.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val refreshable = rows.size > 1
        LazyVerticalStaggeredGrid(StaggeredGridCells.Fixed(if (wide) 2 else 1), Modifier.widthIn(max = 1180.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp,
                bottom = LocalBottomNavigationInset.current + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalItemSpacing = 16.dp) {
            item("capsule") {
                Block("时光胶囊", Icons.Outlined.HourglassEmpty) {
                    DrawCard(capsule, false, refreshable,
                        { capsuleId = capsuleDeck.draw(rows, capsule, quiz) }, { reading = true })
                }
            }
            item("archive") {
                Block("回忆档案", Icons.Outlined.Insights) { Archive(data) }
            }
            item("quiz") {
                Block("猜一猜", Icons.Outlined.QuestionMark, action = {
                    RefreshTrace("换一道题", refreshable, { quizId = quizDeck.draw(rows, quiz, capsule) })
                }) {
                    DrawCard(quiz, guess = true)
                }
            }
            item("links") {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MemorySection.entries.forEach { section ->
                            val icon = when (section) {
                                MemorySection.Traces -> Icons.Outlined.EditNote
                                MemorySection.Timeline -> Icons.Outlined.History
                                MemorySection.Works -> Icons.Outlined.CollectionsBookmark
                            }
                            val tap = rememberTapFeedback()
                            Column(Modifier.weight(1f).softPanel().clip(RoundedCornerShape(22.dp))
                                .clickable { tap(); open(section) }.padding(vertical = if (wide) 40.dp else 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                                Text(section.title, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Block(title: String, icon: ImageVector, action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            action?.invoke()
        }
        content()
    }
}
