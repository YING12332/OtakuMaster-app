package com.example.otakumaster.ui.screens.home.components

import com.example.otakumaster.ui.glass.*

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.screens.home.model.HomeRandomUi

/** OTK-14：固定容器、固定卡片槽、固定按钮；列表组件仍为首页原组件。 */
@Composable
internal fun HomeRandomAnimeDialog(
    state: HomeRandomUi,
    onClose: () -> Unit,
    onNext: () -> Unit,
    onDetail: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val width = minOf(340.dp, (configuration.screenWidthDp.dp - 32.dp).coerceAtLeast(1.dp))
    val height = minOf(300.dp * scale, (configuration.screenHeightDp.dp - 32.dp).coerceAtLeast(1.dp))
    val cardHeight = 140.dp * scale
    val padding = if (width < 300.dp) 14.dp else 20.dp
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val id = state.current?.id.orEmpty()
        val dark = com.example.otakumaster.ui.theme.isOtakuInDarkTheme()
        val cover = remember(id, dark) {
            com.example.otakumaster.ui.components.cover.resolveOtakuCoverColors(
                com.example.otakumaster.ui.components.cover.resolveOtakuCoverPalette("", id), dark)
        }
        val motion = LocalAnimations.current
        val glow by androidx.compose.animation.animateColorAsState(cover.start, tween(if (motion) 240 else 0), label = "drawGlow")
        FrostedPanel(modifier = Modifier.size(width, height).testTag("home_random_dialog"),
            accent = glow, secondary = cover.end) {
            Column(Modifier.fillMaxSize().padding(horizontal = padding, vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("随机番剧", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = onClose, modifier = Modifier.testTag("home_random_close")) {
                        Icon(Icons.Default.Close, contentDescription = "关闭随机番剧")
                    }
                }
                // 常规窗口居中，紧凑窗口允许中间滚动；底部操作不参与内容测量。
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val progress = if (state.total > 0) " · ${state.drawn}/${state.total}" else ""
                        Text("从想看列表中随机抽取$progress", Modifier.fillMaxWidth().testTag("home_random_progress"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Box(Modifier.fillMaxWidth().height(cardHeight).clipToBounds().testTag("home_random_slot"),
                            propagateMinConstraints = true) {
                            val item = state.current
                            if (item != null && state.failed == null) {
                                val fade = remember(item.id, motion) { Animatable(if (motion) .4f else 1f) }
                                LaunchedEffect(item.id, motion) { if (motion) fade.animateTo(1f, tween(160)) }
                                Box(Modifier.fillMaxSize().alpha(fade.value), propagateMinConstraints = true) {
                                    HomeTextCard(title = item.title, stableKey = item.id,
                                        sub = when (item.status) {
                                            "plan" -> "想看"
                                            "watching" -> "在看"
                                            "completed" -> "看完"
                                            "dropped" -> "弃番"
                                            else -> item.status.ifBlank { "未知状态" }
                                        }, isSeries = false, onClick = onDetail, context = LocalContext.current,
                                        displayMode = HomeLibraryDisplayMode.List, enabled = !state.busy,
                                        episode = item.episode, tags = item.tags)
                                }
                            } else {
                                Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                                        when {
                                            state.busy -> CircularProgressIndicator(Modifier.size(28.dp))
                                            state.failed != null -> Text("读取失败，请重试")
                                            state.currentId != null -> Text("当前番剧已不存在")
                                            else -> Text("暂无想看的番剧")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                GlassAction(onClick = onNext, enabled = state.canNext,
                    modifier = Modifier.fillMaxWidth().height(48.dp * scale).testTag("home_random_next")) {
                    Text(when {
                        state.busy -> "正在读取…"
                        state.failed != null -> "重试"
                        state.remaining > 0 -> "换一个"
                        state.drawn > 0 -> "已全部抽取"
                        else -> "暂无候选"
                    }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
