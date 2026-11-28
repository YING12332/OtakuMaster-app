package com.example.otakumaster.ui.screens.home.components

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.R
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.query.AnimeQueryParams
import com.example.otakumaster.data.query.AnimeScope
import com.example.otakumaster.data.query.AnimeStatus
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * OtakuMaster 首页状态分类及辅助操作区域。
 *
 * 当前组件继续承担原有业务职责：
 *
 * 1. 全部、想看、在看、看完及弃番状态分类；
 * 2. 随机抽取想看列表中的番剧；
 * 3. 系列折叠及取消折叠。
 *
 * OTK-07 D2：
 *
 * 本次主要进行首页框架所需的布局兼容修改，
 * 不提前实施 OTK-08、OTK-11 或 OTK-14
 * 对应功能的完整视觉及业务重构。
 *
 * 布局原则：
 *
 * 1. 不再使用固定 45.dp 高度；
 * 2. 根据组件实际获得的宽度进行布局；
 * 3. 分类区域支持横向滚动；
 * 4. 优先保证随机及折叠操作可访问；
 * 5. 极窄空间允许切换为分行排列；
 * 6. 支持系统字体缩放；
 * 7. 不显示突兀的默认矩形点击效果；
 * 8. 保留状态分类的无障碍选中语义；
 * 9. 随机结果中的超长标题允许滚动查看；
 * 10. 不改变原有查询及随机抽取语义。
 *
 * 首页整体边距由外层 HomeScreenLayout 负责。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun HomeFilterBar(

    selectedTab: AnimeStatusTab,

    onTabChange: (AnimeStatusTab) -> Unit,

    folded: Boolean,

    onFoldChange: () -> Unit,

    modifier: Modifier = Modifier

) {

    val context = LocalContext.current

    val app =
        context.applicationContext as OtakuMasterApp

    val animeRepo = app.animeRepository

    val seriesRepo = app.animeSeriesRepository

    val scope = rememberCoroutineScope()

    // ---------- 原有随机番剧状态 ----------

    var showRandomCard by remember {
        mutableStateOf(false)
    }

    var pickedAnime by remember {
        mutableStateOf<AnimeEntity?>(null)
    }

    var pickedSeriesName by remember {
        mutableStateOf<String?>(null)
    }

    var isPicking by remember {
        mutableStateOf(false)
    }

    // 保存上一次抽中的番剧 ID。
    //
    // 只保存小型字符串状态，
    // 不将完整数据库实体保存到 Android Bundle。
    //
    // 在配置变化后尽可能继续避免连续抽中同一番剧。
    var lastPickedId by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    /**
     * 随机抽取想看列表中的番剧。
     *
     * 保留原有业务逻辑：
     *
     * 1. 仅查询 PLAN 状态；
     * 2. 防止同时进行多个抽取任务；
     * 3. 当候选数量大于 1 时排除上次结果；
     * 4. 查询番剧所属系列名称；
     * 5. 显示随机结果弹窗；
     * 6. 支持重新抽取。
     */
    fun pickRandomAnime() {

        if (isPicking) {
            return
        }

        isPicking = true

        scope.launch {

            try {

                val planList =
                    withContext(Dispatchers.IO) {

                        animeRepo.list(

                            AnimeQueryParams(

                                scope = AnimeScope.BY_STATUS,

                                status = AnimeStatus.PLAN
                            )
                        )
                    }

                if (planList.isEmpty()) {

                    Toast.makeText(

                        context,

                        "想看列表为空，请先添加番剧",

                        Toast.LENGTH_SHORT

                    ).show()

                    showRandomCard = false

                } else {

                    // 如果列表大于1，排除上一次抽到的，避免连续重复。
                    val candidates = if (

                        planList.size > 1 &&
                        lastPickedId != null

                    ) {

                        planList.filter {
                            it.id != lastPickedId
                        }

                    } else {

                        planList
                    }

                    val randomItem =
                        candidates.random()

                    // 查询系列名称。
                    //
                    // 先取得完整的番剧及系列数据，
                    // 再统一提交当前随机结果，
                    // 避免新番剧暂时搭配旧系列名称。
                    val randomSeriesName = if (
                        !randomItem.seriesId.isNullOrBlank()
                    ) {

                        withContext(Dispatchers.IO) {

                            seriesRepo.getActiveById(
                                randomItem.seriesId
                            )?.name
                        }

                    } else {

                        null
                    }

                    pickedAnime = randomItem

                    pickedSeriesName = randomSeriesName

                    lastPickedId = randomItem.id

                    showRandomCard = true
                }

            } catch (e: CancellationException) {

                // 正常协程取消不属于随机抽取失败。
                //
                // 当页面离开或组件被销毁时，
                // rememberCoroutineScope 可能自动取消任务。
                //
                // 必须继续传播取消异常，
                // 不应在此时弹出错误提示。
                throw e

            } catch (e: Exception) {

                Toast.makeText(

                    context,

                    "抽取失败",

                    Toast.LENGTH_SHORT

                ).show()

            } finally {

                isPicking = false
            }
        }
    }

    // ---------- 分类区域滚动状态 ----------

    // 将分类横向滚动状态提升至 HomeFilterBar 层级。
    //
    // 在普通横向布局及极窄分行布局之间切换时，
    // 尽可能保留原有分类区域的滚动位置。
    val statusScrollState = rememberScrollState()

    val fontScale = LocalDensity.current.fontScale

    // ---------- 自适应分类布局 ----------

    BoxWithConstraints(

        modifier = modifier.fillMaxWidth()

    ) {

        // 使用当前分类组件实际获得的宽度。
        //
        // 不使用整个设备的 screenWidthDp，
        // 因为首页在宽屏环境下可能采用横向组合布局，
        // 当前组件实际获得的宽度可能远小于整个窗口。
        //
        // 两个辅助操作各需要 48.dp 触控宽度。
        //
        // 同时为分类区域预留基本可用空间，
        // 避免极窄环境下只剩几个像素可供滚动。

        val effectiveFontScale =
            fontScale.coerceAtLeast(1f)

        val minStatusAreaWidth =
            112.dp * effectiveFontScale

        val actionsAreaWidth = 96.dp

        val sectionGap = 8.dp

        val requiredInlineWidth =
            minStatusAreaWidth +
                    actionsAreaWidth +
                    sectionGap

        val useStackedLayout =
            constraints.hasBoundedWidth &&
                    maxWidth < requiredInlineWidth

        if (useStackedLayout) {

            // 极窄布局：
            //
            // 第一行完整用于状态分类；
            // 第二行用于随机番剧及系列折叠。
            //
            // 不因空间不足而删除实际业务操作。

            Column(

                modifier = Modifier.fillMaxWidth(),

                verticalArrangement =
                    Arrangement.spacedBy(4.dp)

            ) {

                HomeStatusTabs(

                    selectedTab = selectedTab,

                    onTabChange = onTabChange,

                    scrollState = statusScrollState,

                    modifier = Modifier.fillMaxWidth()
                )

                Row(

                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.End,

                    verticalAlignment =
                        Alignment.CenterVertically

                ) {

                    HomeFilterActions(

                        folded = folded,

                        isPicking = isPicking,

                        onRandomClick = {
                            pickRandomAnime()
                        },

                        onFoldChange = onFoldChange
                    )
                }
            }

        } else {

            // 普通横向布局。
            //
            // 分类区域使用剩余宽度，
            // 随机番剧及折叠按钮使用独立操作区域。
            //
            // 不再使用原有的 3:1 固定权重分配。

            Row(

                modifier = Modifier

                    .fillMaxWidth()

                    .heightIn(min = 48.dp),

                verticalAlignment =
                    Alignment.CenterVertically

            ) {

                HomeStatusTabs(

                    selectedTab = selectedTab,

                    onTabChange = onTabChange,

                    scrollState = statusScrollState,

                    modifier = Modifier.weight(1f)
                )

                Spacer(
                    modifier = Modifier.width(sectionGap)
                )

                HomeFilterActions(

                    folded = folded,

                    isPicking = isPicking,

                    onRandomClick = {
                        pickRandomAnime()
                    },

                    onFoldChange = onFoldChange
                )
            }
        }
    }

    // ---------- 原有随机番剧弹窗 ----------

    val currentPickedAnime = pickedAnime

    if (

        showRandomCard &&
        currentPickedAnime != null

    ) {

        AlertDialog(

            onDismissRequest = {

                showRandomCard = false
            },

            title = {

                Text(

                    text = "随机番剧",

                    fontWeight = FontWeight.Bold
                )
            },

            text = {

                // 随机结果中的番剧名称及系列名称
                // 可能包含非常长的原始文字。
                //
                // 将弹窗正文放入有限高度的滚动区域，
                // 避免超长文字挤压底部操作按钮。
                //
                // 不截断或修改数据库中的原始名称。

                Column(

                    modifier = Modifier

                        .fillMaxWidth()

                        .heightIn(max = 320.dp)

                        .verticalScroll(
                            rememberScrollState()
                        )

                ) {

                    Text(

                        text = currentPickedAnime.title,

                        style =
                            MaterialTheme
                                .typography
                                .titleMedium,

                        fontWeight = FontWeight.Bold,

                        color =
                            MaterialTheme
                                .colorScheme
                                .onSurface
                    )

                    Spacer(
                        modifier = Modifier.height(8.dp)
                    )

                    if (pickedSeriesName != null) {

                        Text(

                            text = "系列: $pickedSeriesName",

                            style =
                                MaterialTheme
                                    .typography
                                    .bodyMedium,

                            color =
                                MaterialTheme
                                    .colorScheme
                                    .onSurfaceVariant
                        )

                        Spacer(
                            modifier = Modifier.height(4.dp)
                        )
                    }

                    Text(

                        text = "状态: 想看",

                        style =
                            MaterialTheme
                                .typography
                                .bodyMedium,

                        color =
                            MaterialTheme
                                .colorScheme
                                .onSurfaceVariant
                    )
                }
            },

            confirmButton = {

                TextButton(

                    // 查询未完成时禁止重复抽取。
                    enabled = !isPicking,

                    onClick = {
                        pickRandomAnime()
                    }

                ) {

                    Text(

                        text = if (isPicking) {

                            "抽取中…"

                        } else {

                            "换一个"
                        }
                    )
                }
            },

            dismissButton = {

                TextButton(

                    onClick = {

                        showRandomCard = false
                    }

                ) {

                    Text("取消")
                }
            }
        )
    }
}

/**
 * 首页状态分类区域。
 *
 * 继续使用原有五个分类：
 *
 * 全部、想看、在看、看完、弃番。
 *
 * 本次只处理布局兼容及交互语义，
 * 不提前实施 OTK-08 状态分类栏的正式设计。
 */
@Composable
private fun HomeStatusTabs(

    selectedTab: AnimeStatusTab,

    onTabChange: (AnimeStatusTab) -> Unit,

    scrollState: androidx.compose.foundation.ScrollState,

    modifier: Modifier = Modifier

) {

    Row(

        modifier = modifier

            .horizontalScroll(scrollState)

            .selectableGroup(),

        verticalAlignment =
            Alignment.CenterVertically

    ) {

        // 遍历所有按钮的文字并获取下标。
        AnimeStatusTab.entries.forEachIndexed { index, tab ->

            // 如果 tab 被选中则 isSelected 为真。
            val isSelected = tab == selectedTab

            // 独立声明交互状态，
            // 与此前导航组件的处理方式保持一致。
            val interactionSource = remember {

                MutableInteractionSource()
            }

            Box(

                modifier = Modifier

                    // 分类区域保持最小操作尺寸，
                    // 同时允许大字体自然增加宽高。
                    .heightIn(min = 48.dp)

                    .clip(
                        RoundedCornerShape(8.dp)
                    )

                    // 保留选中及无障碍语义，
                    // 但不绘制默认 Ripple。
                    .selectable(

                        selected = isSelected,

                        interactionSource =
                            interactionSource,

                        indication = null,

                        role = Role.Tab,

                        onClick = {
                            onTabChange(tab)
                        }
                    )

                    .padding(
                        horizontal = 8.dp,
                        vertical = 8.dp
                    ),

                contentAlignment = Alignment.Center

            ) {

                Text(

                    text = tab.label,

                    // 保留原有状态分类主题主色。
                    //
                    // 正式状态语义配色将在 OTK-08
                    // 中统一接入。
                    color =
                        MaterialTheme
                            .colorScheme
                            .primary,

                    fontWeight = if (isSelected) {

                        FontWeight.Bold

                    } else {

                        FontWeight.Normal
                    },

                    style =
                        MaterialTheme
                            .typography
                            .bodyMedium,

                    // 分类名称属于短文本操作入口，
                    // 保持单行显示。
                    //
                    // 横向空间不足时由外层负责滚动，
                    // 不将分类文字强行拆分为多行。
                    maxLines = 1,

                    softWrap = false
                )
            }

            // 如果当前不是最后一个，则在 text 右边加空间。
            //
            // 原有 16.dp 固定间距调整为
            // 项目内部边距与较小的外部间距，
            // 降低窄屏环境下的横向空间占用。
            if (
                index != AnimeStatusTab.entries.lastIndex
            ) {

                Spacer(
                    modifier = Modifier.width(2.dp)
                )
            }
        }
    }
}

/**
 * 首页分类栏辅助操作区域。
 *
 * 当前包含：
 *
 * 1. 随机番剧；
 * 2. 系列折叠。
 *
 * 保留原有图标及业务操作，
 * 仅扩大实际触控区域。
 */
@Composable
private fun HomeFilterActions(

    folded: Boolean,

    isPicking: Boolean,

    onRandomClick: () -> Unit,

    onFoldChange: () -> Unit

) {

    val randomInteractionSource = remember {

        MutableInteractionSource()
    }

    val foldInteractionSource = remember {

        MutableInteractionSource()
    }

    Row(

        horizontalArrangement = Arrangement.End,

        verticalAlignment =
            Alignment.CenterVertically

    ) {

        // ---------- 随机番剧 ----------

        Box(

            modifier = Modifier

                .size(48.dp)

                .clip(
                    RoundedCornerShape(24.dp)
                )

                .clickable(

                    interactionSource =
                        randomInteractionSource,

                    indication = null,

                    enabled = !isPicking,

                    role = Role.Button,

                    onClickLabel = "随机番剧",

                    onClick = onRandomClick
                ),

            contentAlignment = Alignment.Center

        ) {

            Icon(

                imageVector = Icons.Default.Shuffle,

                contentDescription = "随机番剧",

                tint = if (isPicking) {

                    MaterialTheme
                        .colorScheme
                        .primary
                        .copy(alpha = 0.38f)

                } else {

                    MaterialTheme.colorScheme.primary
                },

                // 保留原有图标尺寸。
                modifier = Modifier.size(20.dp)
            )
        }

        // ---------- 系列折叠 ----------

        Box(

            modifier = Modifier

                .size(48.dp)

                .clip(
                    RoundedCornerShape(24.dp)
                )

                .clickable(

                    interactionSource =
                        foldInteractionSource,

                    indication = null,

                    role = Role.Button,

                    onClickLabel = if (folded) {

                        "取消系列折叠"

                    } else {

                        "折叠系列"
                    },

                    onClick = onFoldChange
                ),

            contentAlignment = Alignment.Center

        ) {

            Icon(

                painter = painterResource(
                    id = R.drawable.ic_fold
                ),

                contentDescription = if (folded) {

                    "取消系列折叠"

                } else {

                    "折叠系列"
                },

                // 保留原有折叠状态颜色反馈。
                tint = if (folded) {

                    MaterialTheme.colorScheme.primary

                } else {

                    MaterialTheme
                        .colorScheme
                        .onSurfaceVariant
                },

                // 保留原有图标尺寸。
                modifier = Modifier.size(20.dp)
            )
        }
    }
}