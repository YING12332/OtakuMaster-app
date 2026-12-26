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
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun copyTrace(): (MemoryRecord) -> Unit {
    val context = LocalContext.current
    val tap = rememberTapFeedback()
    return { trace ->
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("痕迹", trace.body))
        tap()
        Toast.makeText(context, "已复制痕迹", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun TraceDialog(trace: MemoryRecord, dismiss: () -> Unit, detail: (String) -> Unit) {
    val copy = copyTrace()
    val open = { dismiss(); detail(trace.animeId) }
    Dialog(dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.padding(16.dp).widthIn(max = 760.dp)) {
            val tall = maxWidth >= 580.dp && maxHeight >= 500.dp
            val wide = tall || (maxWidth >= 580.dp && maxWidth > maxHeight)
            val cover: @Composable () -> Unit = {
                OtakuAnimeCover(title = trace.title, stableKey = trace.animeId,
                    coverType = OtakuCoverType.Anime, format = OtakuCoverFormat.Portrait,
                    modifier = Modifier.width(if (tall) 142.dp else 58.dp), shape = RoundedCornerShape(16.dp))
            }
            val info: @Composable () -> Unit = {
                Column(horizontalAlignment = if (tall) Alignment.CenterHorizontally else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(trace.title, style = MaterialTheme.typography.titleMedium,
                        maxLines = if (tall) 5 else 3, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold,
                        textAlign = if (tall) TextAlign.Center else TextAlign.Start)
                    Text(trace.timestamp(), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val header: @Composable () -> Unit = {
                val link = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = open)
                if (tall) Column(link, horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    cover()
                    info()
                } else Row(link, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    cover()
                    info()
                }
            }
            val body: @Composable (Modifier) -> Unit = { modifier ->
                Text(trace.body, modifier.verticalScroll(rememberScrollState())
                    .combinedClickable(hapticFeedbackEnabled = false, onLongClick = { copy(trace) }, onLongClickLabel = "复制完整痕迹", onClick = {})
                    .padding(vertical = 8.dp), style = MaterialTheme.typography.bodyLarge)
            }
            FrostedPanel(Modifier.widthIn(max = if (tall) 620.dp else if (wide) 760.dp else 520.dp)) {
                if (wide) Row(Modifier.fillMaxWidth().padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Box(Modifier.weight(if (tall) .78f else 1f).verticalScroll(rememberScrollState())) { header() }
                    body(Modifier.weight(1.35f).align(Alignment.CenterVertically))
                } else Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    header()
                    HorizontalDivider()
                    body(Modifier.fillMaxWidth().weight(1f, fill = false))
                }
            }
        }
    }
}

@Composable
internal fun TraceCard(trace: MemoryRecord, open: () -> Unit, lines: Int = 6, query: String = "") {
    val copy = copyTrace()
    Column(Modifier.fillMaxWidth().softPanel().clip(RoundedCornerShape(22.dp))
        .combinedClickable(hapticFeedbackEnabled = false, onLongClick = { copy(trace) }, onClick = open).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TraceDate(trace)
        Text(highlight(trace.body, query, 40), style = MaterialTheme.typography.bodyLarge, maxLines = lines, overflow = TextOverflow.Ellipsis)
        Signature(trace, query)
    }
}

@Composable
private fun TraceDate(trace: MemoryRecord) {
    Text(trace.timestamp(), color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun highlight(text: String, query: String, context: Int): AnnotatedString {
    val accent = MaterialTheme.colorScheme.primary
    return remember(text, query, context, accent) {
        val first = if (query.isBlank()) -1 else text.indexOf(query, ignoreCase = true)
        if (first < 0) return@remember AnnotatedString(text)
        // 让长痕迹和长标题中的首个命中也能出现在预览内，原文仍用于弹窗与复制。
        var start = (first - context).coerceAtLeast(0)
        if (start > 0 && text[start].isLowSurrogate()) start--
        val sample = if (start == 0) text else "…" + text.substring(start)
        buildAnnotatedString {
            append(sample)
            var at = sample.indexOf(query, ignoreCase = true)
            while (at >= 0) {
                addStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold), at, at + query.length)
                at = sample.indexOf(query, at + query.length, ignoreCase = true)
            }
        }
    }
}

@Composable
private fun ColumnScope.Signature(trace: MemoryRecord, query: String = "") {
    Text(AnnotatedString("──  ") + highlight(trace.title, query, 6), Modifier.align(Alignment.End), style = MaterialTheme.typography.labelLarge,
        color = if (query.isBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun DrawCard(trace: MemoryRecord?, guess: Boolean, canRefresh: Boolean = false,
    refresh: () -> Unit = {}, read: () -> Unit = {}) {
    val motion = LocalAnimations.current
    val tap = rememberTapFeedback()
    val copy = copyTrace()
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    var flipped by rememberSaveable(trace?.recordId) { mutableStateOf(false) }
    val target = if (flipped) 180f else 0f
    val angle = key(trace?.recordId) {
        if (motion) animateFloatAsState(target, tween(450), label = "翻牌").value else target
    }
    val back = angle >= 90f
    val pulse = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(trace?.recordId) }
    LaunchedEffect(trace?.recordId, motion) {
        val changed = previous != trace?.recordId && previous != null
        previous = trace?.recordId
        if (motion && changed) {
            pulse.snapTo(.94f)
            pulse.animateTo(1f, spring(dampingRatio = .57f, stiffness = 350f))
        } else pulse.snapTo(1f)
    }
    Box(Modifier.fillMaxWidth().height(232.dp * scale)) {
        OtakuGlassSurface(Modifier.fillMaxSize().graphicsLayer {
            rotationY = if (back) 180f - angle else -angle
            scaleX = pulse.value
            scaleY = pulse.value
            cameraDistance = 14f * density
        }.clip(RoundedCornerShape(24.dp)).combinedClickable(hapticFeedbackEnabled = false,
            enabled = trace != null,
            onLongClick = if (guess || trace == null) null else ({ copy(trace) }),
            onClick = {
                if (angle == target) {
                    tap()
                    if (guess) flipped = !flipped else read()
                }
            }
        )) {
            if (trace == null) {
                Text("在番剧详情里写下第一条痕迹吧", Modifier.align(Alignment.Center).padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (back) {
                Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(trace.title, style = MaterialTheme.typography.headlineSmall,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                    TraceDate(trace)
                }
            } else {
                AnimatedContent(trace, transitionSpec = {
                    if (!motion) EnterTransition.None togetherWith ExitTransition.None
                    else (slideInVertically(tween(400, 55)) { it / 4 } + fadeIn(tween(320, 55)) +
                        scaleIn(tween(420, 55), initialScale = .92f)) togetherWith
                        (slideOutVertically(tween(215)) { -it / 5 } + fadeOut(tween(175)))
                }, label = "刷新痕迹") { item ->
                    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                        if (!guess) {
                            Box(Modifier.height(52.dp).fillMaxWidth().padding(end = 40.dp),
                                contentAlignment = Alignment.CenterStart) { TraceDate(item) }
                        }
                        // 上下留白相同，短痕迹以整张卡片为中心，长文不会覆盖页脚。
                        val inset = (if (guess) 42.dp else 52.dp) * scale
                        Box(Modifier.fillMaxSize().padding(vertical = inset), contentAlignment = Alignment.CenterStart) {
                            Text(item.body, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge,
                                overflow = TextOverflow.Ellipsis)
                        }
                        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 14.dp)) {
                            if (guess) Text("这是哪一部番剧？", Modifier.align(Alignment.CenterHorizontally),
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            else Signature(item)
                        }
                    }
                }
            }
        }
        if (!guess && trace != null) RefreshTrace("换一条", canRefresh, refresh,
            Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 2.dp))
    }
}

@Composable
internal fun RefreshTrace(label: String, enabled: Boolean, refresh: () -> Unit, modifier: Modifier = Modifier) {
    val tap = rememberTapFeedback()
    var turns by remember { mutableIntStateOf(0) }
    val spin = if (LocalAnimations.current) animateFloatAsState(turns * 360f, tween(560), label = "刷新").value else 0f
    IconButton(onClick = {
        tap()
        turns++
        refresh()
    }, enabled = enabled, modifier = modifier) {
        Icon(Icons.Outlined.Refresh, label, Modifier.graphicsLayer { rotationZ = spin })
    }
}
