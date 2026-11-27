package com.example.otakumaster.ui.components.preview

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.otakumaster.data.query.AnimeStatus
import com.example.otakumaster.ui.components.action.OtakuLoadingButton
import com.example.otakumaster.ui.components.action.OtakuLoadingButtonType
import com.example.otakumaster.ui.components.animation.OtakuAnimatedNumber
import com.example.otakumaster.ui.components.animation.OtakuExpandableContent
import com.example.otakumaster.ui.components.chip.OtakuStatusChip
import com.example.otakumaster.ui.components.chip.OtakuTagChip
import com.example.otakumaster.ui.components.dialog.OtakuConfirmDialog
import com.example.otakumaster.ui.components.feedback.OtakuEmptyState
import com.example.otakumaster.ui.components.feedback.OtakuErrorState
import com.example.otakumaster.ui.components.feedback.OtakuLoadingState
import com.example.otakumaster.ui.components.input.OtakuSearchField
import com.example.otakumaster.ui.components.layout.OtakuSectionHeader
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.ui.theme.OtakuShapes
import com.example.otakumaster.ui.theme.OtakuSpacing

/**
 * OtakuMaster 公共组件预览。
 *
 * 本文件用于 Android Studio Compose Preview，
 * 集中展示公共组件及交互动画。
 *
 * 不作为正式业务页面使用，
 * 不接入应用导航，不操作数据库，
 * 不依赖 Repository 或 ViewModel。
 *
 * 所有示例数据均为本地测试数据。
 */

// ============================================================
// 公共组件整体验览
// ============================================================

@Preview(
    name = "Light Components",
    group = "01 Components",
    widthDp = 393,
    heightDp = 900,
    showBackground = true
)
@Composable
private fun LightComponentsPreview() {
    OtakuMasterTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        ComponentsGallery()
    }
}

@Preview(
    name = "Dark Components",
    group = "01 Components",
    widthDp = 393,
    heightDp = 900,
    showBackground = true
)
@Composable
private fun DarkComponentsPreview() {
    OtakuMasterTheme(
        darkTheme = true,
        dynamicColor = false
    ) {
        ComponentsGallery()
    }
}

@Preview(
    name = "Compact Components",
    group = "02 Adaptive Layout",
    widthDp = 320,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun CompactComponentsPreview() {
    OtakuMasterTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        ComponentsGallery()
    }
}

@Preview(
    name = "Large Font Components",
    group = "02 Adaptive Layout",
    widthDp = 393,
    heightDp = 900,
    fontScale = 1.5f,
    showBackground = true
)
@Composable
private fun LargeFontComponentsPreview() {
    OtakuMasterTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        ComponentsGallery()
    }
}

@Preview(
    name = "Tablet Components",
    group = "02 Adaptive Layout",
    widthDp = 840,
    heightDp = 1000,
    showBackground = true
)
@Composable
private fun TabletComponentsPreview() {
    OtakuMasterTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        ComponentsGallery()
    }
}

@Preview(
    name = "Landscape Components",
    group = "02 Adaptive Layout",
    widthDp = 800,
    heightDp = 400,
    showBackground = true
)
@Composable
private fun LandscapeComponentsPreview() {
    OtakuMasterTheme(
        darkTheme = true,
        dynamicColor = false
    ) {
        ComponentsGallery()
    }
}

// ============================================================
// 独立功能预览
// ============================================================

@Preview(
    name = "Animation Playground",
    group = "03 Interactive",
    widthDp = 393,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun AnimationPlaygroundPreview() {
    OtakuMasterTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(
                        rememberScrollState()
                    )
                    .padding(
                        OtakuSpacing.PageHorizontal
                    ),
                verticalArrangement = Arrangement.spacedBy(
                    OtakuSpacing.SectionGap
                )
            ) {
                AnimationPlayground()
                StatusChipSamples()
                TagChipSamples()
            }
        }
    }
}

@Preview(
    name = "Feedback Components",
    group = "04 Feedback",
    widthDp = 393,
    heightDp = 1000,
    showBackground = true
)
@Composable
private fun FeedbackComponentsPreview() {
    OtakuMasterTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(
                        rememberScrollState()
                    )
                    .padding(
                        OtakuSpacing.PageHorizontal
                    ),
                verticalArrangement = Arrangement.spacedBy(
                    OtakuSpacing.SectionGap
                )
            ) {
                FeedbackSamples()
            }
        }
    }
}

@Preview(
    name = "Confirmation Dialog",
    group = "05 Dialog",
    widthDp = 393,
    heightDp = 800,
    showBackground = true
)
@Composable
private fun ConfirmationDialogPreview() {
    OtakuMasterTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.padding(
                    OtakuSpacing.PageHorizontal
                )
            ) {
                DialogSamples()
            }
        }
    }
}

// ============================================================
// 公共组件展示页面
// ============================================================

/**
 * 公共组件集中展示。
 *
 * 通过实际可用宽度选择单列或双列展示，
 * 仅用于当前预览场景。
 *
 * 不作为应用全局窗口尺寸分类规范，
 * 正式自适应布局将在 OTK-05 中建立。
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun ComponentsGallery() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(
                    rememberScrollState()
                )
                .padding(
                    OtakuSpacing.PageHorizontal
                ),
            verticalArrangement = Arrangement.spacedBy(
                OtakuSpacing.SectionGap
            )
        ) {
            Text(
                text = "OtakuMaster",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "公共组件 · Component Gallery",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth()
            ) {
                // 宽屏预览使用双列组件展示，
                // 普通手机保持单列。
                if (maxWidth >= 700.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.spacedBy(
                                OtakuSpacing.XLarge
                            )
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement =
                                Arrangement.spacedBy(
                                    OtakuSpacing.SectionGap
                                )
                        ) {
                            TypographySamples()
                            StatusChipSamples()
                            TagChipSamples()
                            AnimationPlayground()
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement =
                                Arrangement.spacedBy(
                                    OtakuSpacing.SectionGap
                                )
                        ) {
                            SearchSamples()
                            LoadingButtonSamples()
                            SectionHeaderSamples()
                            DialogSamples()
                            FeedbackSamples()
                        }
                    }
                } else {
                    Column(
                        verticalArrangement =
                            Arrangement.spacedBy(
                                OtakuSpacing.SectionGap
                            )
                    ) {
                        TypographySamples()
                        SearchSamples()
                        StatusChipSamples()
                        TagChipSamples()
                        LoadingButtonSamples()
                        SectionHeaderSamples()
                        AnimationPlayground()
                        DialogSamples()
                        FeedbackSamples()
                    }
                }
            }
        }
    }
}

// ============================================================
// 多语言字体展示
// ============================================================

@Composable
private fun TypographySamples() {
    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Small
        )
    ) {
        OtakuSectionHeader(
            title = "多语言排版",
            description = "Chinese · English · Japanese"
        )

        Text(
            text = "葬送的芙莉莲",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "Frieren: Beyond Journey's End",
            style = MaterialTheme.typography.titleLarge
        )

        Text(
            text = "葬送のフリーレン",
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = "Re:ゼロから始める異世界生活",
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = "Fate/stay night [Unlimited Blade Works]",
            style = MaterialTheme.typography.bodyLarge
        )

        Text(
            text = "BanG Dream! It's MyGO!!!!!",
            style = MaterialTheme.typography.bodyMedium
        )

        Text(
            text = "2026-11-27 · Episode 12",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ============================================================
// 番剧状态标签展示
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusChipSamples() {
    var status by rememberSaveable {
        mutableStateOf(AnimeStatus.PLAN)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Medium
        )
    ) {
        OtakuSectionHeader(
            title = "番剧状态",
            description = "Anime Status"
        )

        FlowRow(
            horizontalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                ),
            verticalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                )
        ) {
            OtakuStatusChip(
                status = AnimeStatus.PLAN
            )

            OtakuStatusChip(
                status = AnimeStatus.WATCHING
            )

            OtakuStatusChip(
                status = AnimeStatus.COMPLETED
            )

            OtakuStatusChip(
                status = AnimeStatus.DROPPED
            )
        }

        FlowRow(
            horizontalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                ),
            verticalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                )
        ) {
            OtakuStatusChip(
                status = AnimeStatus.PLAN,
                text = "Plan to watch"
            )

            OtakuStatusChip(
                status = AnimeStatus.WATCHING,
                text = "Watching"
            )

            OtakuStatusChip(
                status = AnimeStatus.COMPLETED,
                text = "看过 · Completed"
            )

            OtakuStatusChip(
                status = AnimeStatus.DROPPED,
                text = "Dropped"
            )
        }

        Text(
            text = "点击下方标签，测试状态过渡动画",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OtakuStatusChip(
            status = status,
            onClick = {
                status = when (status) {
                    AnimeStatus.PLAN ->
                        AnimeStatus.WATCHING

                    AnimeStatus.WATCHING ->
                        AnimeStatus.COMPLETED

                    AnimeStatus.COMPLETED ->
                        AnimeStatus.DROPPED

                    AnimeStatus.DROPPED ->
                        AnimeStatus.PLAN
                }
            }
        )
    }
}

// ============================================================
// 普通标签展示
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagChipSamples() {
    var selected by rememberSaveable {
        mutableStateOf(false)
    }

    var showRemovableTag by rememberSaveable {
        mutableStateOf(true)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Medium
        )
    ) {
        OtakuSectionHeader(
            title = "普通标签",
            description = "Tags & Selection"
        )

        FlowRow(
            horizontalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                ),
            verticalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                )
        ) {
            OtakuTagChip(
                text = "日常"
            )

            OtakuTagChip(
                text = "Science Fiction"
            )

            OtakuTagChip(
                text = "ラブコメ"
            )

            OtakuTagChip(
                text = "日常系 Slice of Life",
                selected = true
            )

            OtakuTagChip(
                text = "可选标签",
                selected = selected,
                onClick = {
                    selected = !selected
                }
            )

            if (showRemovableTag) {
                OtakuTagChip(
                    text = "异世界 Fantasy",
                    onRemove = {
                        showRemovableTag = false
                    }
                )
            }

            OtakuTagChip(
                text = "Disabled",
                enabled = false,
                onClick = {}
            )
        }

        TextButton(
            onClick = {
                showRemovableTag = true
                selected = false
            }
        ) {
            Text("重置标签")
        }
    }
}

// ============================================================
// 搜索框展示
// ============================================================

@Composable
private fun SearchSamples() {
    var query by rememberSaveable {
        mutableStateOf("")
    }

    var loading by rememberSaveable {
        mutableStateOf(false)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Medium
        )
    ) {
        OtakuSectionHeader(
            title = "搜索输入框",
            description = "Search Field"
        )

        OtakuSearchField(
            value = query,
            onValueChange = {
                query = it
            },
            placeholder = "搜索番剧 Search anime",
            loading = loading
        )

        OtakuSearchField(
            value = "Fate/stay night",
            onValueChange = {},
            enabled = false
        )

        TextButton(
            onClick = {
                loading = !loading
            }
        ) {
            Text(
                if (loading) {
                    "停止加载演示"
                } else {
                    "开始加载演示"
                }
            )
        }
    }
}

// ============================================================
// 加载按钮展示
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoadingButtonSamples() {
    var loading by rememberSaveable {
        mutableStateOf(false)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Medium
        )
    ) {
        OtakuSectionHeader(
            title = "操作按钮",
            description = "Action Buttons"
        )

        FlowRow(
            horizontalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                ),
            verticalArrangement =
                Arrangement.spacedBy(
                    OtakuSpacing.Small
                )
        ) {
            OtakuLoadingButton(
                text = "保存",
                icon = Icons.Default.Check,
                onClick = {}
            )

            OtakuLoadingButton(
                text = "创建",
                icon = Icons.Default.Add,
                type = OtakuLoadingButtonType.Secondary,
                onClick = {}
            )

            OtakuLoadingButton(
                text = "取消",
                type = OtakuLoadingButtonType.Outlined,
                onClick = {}
            )

            OtakuLoadingButton(
                text = "删除",
                icon = Icons.Default.Delete,
                type = OtakuLoadingButtonType.Destructive,
                onClick = {}
            )

            OtakuLoadingButton(
                text = "Disabled",
                enabled = false,
                onClick = {}
            )
        }

        OtakuLoadingButton(
            text = "保存番剧 Save Anime",
            modifier = Modifier.fillMaxWidth(),
            loading = loading,
            loadingText = "保存中 · Saving",
            onClick = {
                loading = true
            }
        )

        TextButton(
            onClick = {
                loading = !loading
            }
        ) {
            Text(
                if (loading) {
                    "结束加载"
                } else {
                    "测试加载动画"
                }
            )
        }
    }
}

// ============================================================
// 区块标题展示
// ============================================================

@Composable
private fun SectionHeaderSamples() {
    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Small
        )
    ) {
        OtakuSectionHeader(
            title = "区块标题",
            description = "Section Header"
        )

        Card(
            shape = OtakuShapes.Card
        ) {
            Column(
                modifier = Modifier.padding(
                    OtakuSpacing.CardPadding
                )
            ) {
                OtakuSectionHeader(
                    title = "我的痕迹",
                    count = 12,
                    actionText = "查看全部",
                    onAction = {}
                )

                HorizontalDivider()

                OtakuSectionHeader(
                    title = "Related Anime Series",
                    description = "相关系列与作品",
                    count = 8,
                    actionText = "Manage",
                    onAction = {}
                )
            }
        }
    }
}

// ============================================================
// 动画交互测试
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimationPlayground() {
    var expanded by rememberSaveable {
        mutableStateOf(false)
    }

    var number by rememberSaveable {
        mutableIntStateOf(12)
    }

    var animationEnabled by rememberSaveable {
        mutableStateOf(true)
    }

    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) {
            180f
        } else {
            0f
        },
        animationSpec = tween(
            durationMillis = if (animationEnabled) {
                OtakuMotion.ExpandCollapse
            } else {
                0
            },
            easing = OtakuMotion.StandardEasing
        ),
        label = "previewExpandArrow"
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Medium
        )
    ) {
        OtakuSectionHeader(
            title = "过渡动画",
            description = "Motion & Transitions"
        )

        // 数字变化测试
        Card(
            shape = OtakuShapes.Card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        OtakuSpacing.CardPadding
                    ),
                horizontalAlignment =
                    Alignment.CenterHorizontally,
                verticalArrangement =
                    Arrangement.spacedBy(
                        OtakuSpacing.Medium
                    )
            ) {
                Text(
                    text = "观看集数 Episode",
                    style = MaterialTheme.typography.titleMedium
                )

                OtakuAnimatedNumber(
                    value = number,
                    style =
                        MaterialTheme.typography.displayMedium,
                    color =
                        MaterialTheme.colorScheme.primary,
                    animationEnabled = animationEnabled
                )

                FlowRow(
                    horizontalArrangement =
                        Arrangement.spacedBy(
                            OtakuSpacing.Small
                        ),
                    verticalArrangement =
                        Arrangement.spacedBy(
                            OtakuSpacing.Small
                        )
                ) {
                    OutlinedButton(
                        enabled = number > 0,
                        onClick = {
                            number = (number - 1)
                                .coerceAtLeast(0)
                        }
                    ) {
                        Text("-1")
                    }

                    Button(
                        onClick = {
                            number += 1
                        }
                    ) {
                        Text("+1")
                    }

                    OutlinedButton(
                        onClick = {
                            number += 10
                        }
                    ) {
                        Text("+10")
                    }
                }

                TextButton(
                    onClick = {
                        number = 99
                    }
                ) {
                    Text("测试 99 → 100")
                }

                TextButton(
                    onClick = {
                        animationEnabled =
                            !animationEnabled
                    }
                ) {
                    Text(
                        if (animationEnabled) {
                            "关闭动画"
                        } else {
                            "启用动画"
                        }
                    )
                }
            }
        }

        // 内容展开与收起测试
        Card(
            shape = OtakuShapes.Card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        OtakuSpacing.CardPadding
                    )
            ) {
                TextButton(
                    onClick = {
                        expanded = !expanded
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Fate Series",
                            style =
                                MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )

                        Icon(
                            imageVector =
                                Icons.Default.KeyboardArrowDown,
                            contentDescription =
                                if (expanded) {
                                    "收起"
                                } else {
                                    "展开"
                                },
                            modifier = Modifier.rotate(
                                arrowRotation
                            )
                        )
                    }
                }

                OtakuExpandableContent(
                    expanded = expanded,
                    durationMillis =
                        if (animationEnabled) {
                            OtakuMotion.ExpandCollapse
                        } else {
                            0
                        }
                ) {
                    Column(
                        verticalArrangement =
                            Arrangement.spacedBy(
                                OtakuSpacing.Medium
                            )
                    ) {
                        HorizontalDivider()

                        Text(
                            text = "Fate/stay night [Unlimited Blade Works]",
                            style =
                                MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = "Fate/Zero",
                            style =
                                MaterialTheme.typography.bodyLarge
                        )

                        Text(
                            text = "Fate/Apocrypha",
                            style =
                                MaterialTheme.typography.bodyLarge
                        )

                        OtakuStatusChip(
                            status =
                                AnimeStatus.COMPLETED
                        )
                    }
                }
            }
        }

        // 用于观察上方内容展开时，
        // 后方组件是否自然发生位置变化。
        Card(
            shape = OtakuShapes.Card
        ) {
            Text(
                text = "下方内容 · Following Content",
                modifier = Modifier.padding(
                    OtakuSpacing.CardPadding
                ),
                style =
                    MaterialTheme.typography.bodyMedium
            )
        }
    }
}

// ============================================================
// 确认对话框展示
// ============================================================

@Composable
private fun DialogSamples() {
    var showDialog by rememberSaveable {
        mutableStateOf(false)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Small
        )
    ) {
        OtakuSectionHeader(
            title = "确认对话框",
            description = "Confirmation Dialog"
        )

        OtakuLoadingButton(
            text = "测试删除确认",
            type = OtakuLoadingButtonType.Destructive,
            icon = Icons.Default.Delete,
            onClick = {
                showDialog = true
            }
        )

        if (showDialog) {
            OtakuConfirmDialog(
                title = "删除番剧",
                message = "确定删除 Fate/stay night [Unlimited Blade Works] 吗？\n\n此处仅为公共组件预览，不会修改任何实际数据。",
                confirmText = "删除",
                destructive = true,
                icon = Icons.Default.Delete,
                onConfirm = {
                    showDialog = false
                },
                onDismiss = {
                    showDialog = false
                }
            )
        }
    }
}

// ============================================================
// 页面反馈组件展示
// ============================================================

@Composable
private fun FeedbackSamples() {
    Column(
        verticalArrangement = Arrangement.spacedBy(
            OtakuSpacing.Medium
        )
    ) {
        OtakuSectionHeader(
            title = "页面反馈",
            description = "Empty · Loading · Error"
        )

        Card(
            shape = OtakuShapes.Card
        ) {
            OtakuEmptyState(
                title = "没有找到番剧",
                description = "No matching anime found.",
                icon = Icons.Default.Search,
                actionText = "重新搜索",
                onAction = {}
            )
        }

        Card(
            shape = OtakuShapes.Card
        ) {
            OtakuLoadingState(
                message = "正在加载番剧 Loading..."
            )
        }

        Card(
            shape = OtakuShapes.Card
        ) {
            OtakuLoadingState(
                message = "正在备份 65%",
                progress = 0.65f
            )
        }

        Card(
            shape = OtakuShapes.Card
        ) {
            OtakuErrorState(
                title = "加载失败",
                description = "Unable to load anime data.",
                onRetry = {}
            )
        }
    }
}