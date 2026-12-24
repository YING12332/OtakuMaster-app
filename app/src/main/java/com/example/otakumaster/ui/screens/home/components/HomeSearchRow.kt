package com.example.otakumaster.ui.screens.home.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import com.example.otakumaster.ui.glass.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.R

/**
 * OtakuMaster 首页搜索及添加操作区域。
 *
 * 当前组件继续承担原有业务职责：
 *
 * 1. 番剧名称搜索；
 * 2. 清空搜索内容；
 * 3. 展开添加菜单；
 * 4. 添加番剧；
 * 5. 添加系列。
 *
 * OTK-07 D1：
 *
 * 本次仅进行首页框架所需的布局兼容调整，
 * 不提前实施 OTK-09 搜索功能重构，
 * 也不提前实施 OTK-13 快捷操作重构。
 *
 * 布局原则：
 *
 * 1. 不强制限制整个搜索区域的高度；
 * 2. 根据实际内容及字体大小自然测量；
 * 3. 搜索输入区域使用剩余宽度；
 * 4. 添加及清空按钮保持可访问；
 * 5. 支持深浅色主题；
 * 6. 保留原有加号旋转动画；
 * 7. 不为添加按钮引入额外矩形按压效果；
 * 8. 不修改用户输入的原始搜索内容。
 *
 * 注意：
 *
 * 外层 HomeScreenLayout 负责页面整体水平边距。
 *
 * 本组件只处理自身内部的布局，
 * 不重复添加页面级边距。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeSearchRow(

    /**
     * 当前搜索框中的原始输入内容。
     */
    query: String,

    /**
     * 搜索内容变化回调。
     *
     * 搜索输入发生变化时立即通知调用方，
     * 保留当前原有搜索行为。
     *
     * 搜索防抖等功能将在 OTK-09 中统一处理。
     */
    onQueryChange: (String) -> Unit,

    /**
     * 添加番剧操作。
     */
    onAddAnimeClick: () -> Unit,

    /**
     * 添加系列操作。
     */
    onAddSeriesClick: () -> Unit,

    /**
     * 外部布局 Modifier。
     */
    modifier: Modifier = Modifier

) {

    // OTK-09 F：保留输入法组合、光标和选区；外部清空时同步，选择变化不触发搜索。
    // 拼音本身是合法搜索词，所以组合中的实际文本仍即时参与匹配，不强制等候候选词提交。
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var fieldValue by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val displayedValue = if (fieldValue.text == query) fieldValue else TextFieldValue(query, TextRange(query.length))
    SideEffect { if (fieldValue != displayedValue) fieldValue = displayedValue }

    // 控制菜单展开/关闭。
    //
    // 直接以菜单展开状态作为加号旋转动画的数据来源，
    // 避免菜单显示状态与旋转状态分别维护时出现不一致。
    var addMenuExpanded by remember {
        mutableStateOf(false)
    }

    // 保留原有加号旋转动画。
    //
    // 菜单关闭时为 0°，
    // 菜单展开时旋转至 135°。
    val rotation by animateFloatAsState(

        targetValue = if (addMenuExpanded) {
            135f
        } else {
            0f
        },

        label = "HomeAddMenuRotation"
    )

    // 统一搜索输入及提示文字的字体样式。
    //
    // 原有实现使用固定 40.sp 行高，
    // 在较大的系统字体缩放环境中，
    // 可能与外层固定高度产生冲突。
    //
    // 本次直接继承主题 Typography，
    // 不再人为指定固定的大行高。
    val inputTextStyle =
        MaterialTheme.typography.bodyLarge.copy(

            color = MaterialTheme.colorScheme.onSurface,

            platformStyle = PlatformTextStyle(
                includeFontPadding = false
            )
        )

    // 保留原有搜索框圆角设计。
    val glass = LocalGlassSource.current != null
    val searchShape = CircleShape
    var focused by remember { mutableStateOf(false) }
    val focus by animateFloatAsState(if (focused) 1f else 0f, label = "searchFocus")
    val scheme = MaterialTheme.colorScheme

    // 将交互状态对象独立声明，
    // 避免在 Modifier 重载调用中产生参数匹配问题。
    val clearInteractionSource = remember {
        MutableInteractionSource()
    }

    val addInteractionSource = remember {
        MutableInteractionSource()
    }

    val clearPressed by clearInteractionSource.collectIsPressedAsState()
    val clearScale by animateFloatAsState(if (clearPressed) .83f else 1f, label = "clearPress")
    Row(

        modifier = modifier // 使用 HomeScreen 传回的 modifier

            .fillMaxWidth()

            // 不再使用固定 55.dp 高度。
            //
            // 48.dp 是正常操作区域的最小高度，
            // 而不是整个搜索区域的最大高度。
            //
            // 当字体放大时，搜索区域可以自然增高。
            // OTK-08 用户确认最终最小高度为 40.dp，上述 48.dp 为旧方案。
            .heightIn(min = 40.dp),

        verticalAlignment = Alignment.CenterVertically

    ) {

        BasicTextField(

            value = displayedValue,

            onValueChange = { value ->
                val changed = value.text != fieldValue.text
                fieldValue = value
                if (changed) onQueryChange(value.text)
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                focusManager.clearFocus()
                keyboard?.hide()
            }),

            // 保留单行搜索。
            //
            // 即使搜索内容非常长，
            // 也不修改或截断实际 query。
            singleLine = true,

            textStyle = inputTextStyle,

            modifier = Modifier

                // 搜索框使用剩余可用宽度，
                // 不挤占右侧添加操作区域。
                .weight(1f)
                .onFocusChanged { focused = it.isFocused }
                .testTag("home_search_input")

                .heightIn(min = 40.dp),

            cursorBrush = SolidColor(
                MaterialTheme.colorScheme.primary
            ),

            decorationBox = { innerTextField ->

                HomeSearchGlass(Modifier.fillMaxWidth(), glass) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            .clip(searchShape)
                            .background(scheme.surface.copy(alpha = when {
                                !glass -> 0f
                                query.isNotEmpty() -> .78f
                                else -> .40f
                            }))
                            .border(
                                width = (1f + focus * .6f).dp,
                                color = androidx.compose.ui.graphics.lerp(
                                    if (glass) scheme.outlineVariant.copy(alpha = .60f) else scheme.onSurfaceVariant,
                                    scheme.primary, focus
                                ),
                                shape = searchShape
                            ).padding(start = 14.dp)
                    ) {
                        Icon(

                            painter = painterResource(
                                id = R.drawable.ic_search
                            ),

                            // 搜索图标不承担独立点击操作，
                            // 因此不额外创建重复的操作语义。
                            contentDescription = null,

                            modifier = Modifier.size(18.dp),

                            tint =
                                MaterialTheme
                                    .colorScheme
                                    .onSurfaceVariant
                        )

                        Spacer(
                            modifier = Modifier.width(8.dp)
                        )

                        Box(

                            modifier = Modifier

                                .weight(1f)

                                // 输入区域可以根据字体自然增高，
                                // 不再强制填满一个固定高度的父容器。
                                .padding(vertical = 4.dp),

                            contentAlignment =
                                Alignment.CenterStart

                        ) {

                            if (query.isEmpty()) {

                                Text(

                                    text = "搜索番剧名称…",

                                    style = inputTextStyle,

                                    color =
                                        MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant,

                                    maxLines = 1,

                                    softWrap = false,

                                    overflow =
                                        TextOverflow.Ellipsis
                                )
                            }

                            innerTextField()
                        }

                        if (query.isNotEmpty()) {

                            /**
                             * 清空搜索按钮。
                             *
                             * 原有图标尺寸保持为 14.dp，
                             * 但将操作区域扩大至 48.dp。
                             *
                             * 不使用额外的矩形按压效果。
                             */
                            Box(

                                modifier = Modifier

                                    .size(40.dp)

                                    .graphicsLayer { scaleX = clearScale; scaleY = clearScale }
                                    .clip(
                                        RoundedCornerShape(24.dp)
                                    )

                                    .clickable(

                                        interactionSource =
                                            clearInteractionSource,

                                        indication = null,

                                        role = Role.Button,

                                        onClickLabel = "清空搜索",

                                        onClick = {
                                            fieldValue = TextFieldValue("")
                                            onQueryChange("")
                                        }
                                    ),

                                contentAlignment =
                                    Alignment.Center

                            ) {

                                Icon(

                                    painter = painterResource(
                                        id = R.drawable.ic_text_clean
                                    ),

                                    contentDescription = "清空",

                                    modifier = Modifier.size(14.dp),

                                    tint =
                                        MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant
                                )
                            }

                        } else {

                            // ✅ 保持右侧占位，布局更稳定（可选）。
                            //
                            // 保留原有设计意图，
                            // 避免搜索文字变化时输入区域明显跳动。
                            Spacer(
                                modifier = Modifier.width(40.dp)
                            )
                        }
                    }
                }
            }
        )

        Spacer(
            modifier = Modifier.width(8.dp)
        )

        /**
         * 添加操作区域。
         *
         * 保留原有 24.dp 加号图标，
         * 外层使用独立的 48.dp 触控区域。
         *
         * 只对图标进行旋转，
         * 不旋转整个点击区域及菜单锚点。
         */
        Box {

            HomeSearchGlass(Modifier.size(44.dp), glass, clear = true) {
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                        .clickable(
                            interactionSource = addInteractionSource,
                            indication = androidx.compose.foundation.LocalIndication.current,
                            role = Role.Button,
                            onClickLabel = "添加",
                            onClick = { addMenuExpanded = true }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_add), "添加",
                            tint = scheme.onSurface, modifier = Modifier.size(24.dp).rotate(rotation))
                }
            }

            DropdownMenu(

                expanded = addMenuExpanded,

                onDismissRequest = {

                    // 点击空白处/返回键：
                    // 关闭菜单，并把 + 转回去。
                    addMenuExpanded = false
                },

                shape = RoundedCornerShape(22.dp),
                containerColor = scheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = .55f))

                // 不再使用固定 100.dp 宽度。
                //
                // 菜单宽度由实际文字内容及
                // DropdownMenu 自身的测量约束决定。
                //
                // 避免大字体环境下菜单文字被裁切。

            ) {

                DropdownMenuItem(

                    text = {

                        Text(

                            text = "添加番剧",

                            style =
                                MaterialTheme
                                    .typography
                                    .bodyMedium,

                            fontWeight = FontWeight.Medium,

                            color =
                                MaterialTheme
                                    .colorScheme
                                    .onSurface
                        )
                    },

                    onClick = {

                        addMenuExpanded = false

                        onAddAnimeClick()
                    },

                    modifier = Modifier

                        .heightIn(min = 40.dp),

                    contentPadding = PaddingValues(

                        horizontal = 16.dp,

                        vertical = 8.dp
                    )
                )

                DropdownMenuItem(

                    text = {

                        Text(

                            text = "管理系列",

                            style =
                                MaterialTheme
                                    .typography
                                    .bodyMedium,

                            fontWeight = FontWeight.Medium,

                            color =
                                MaterialTheme
                                    .colorScheme
                                    .onSurface
                        )
                    },

                    onClick = {

                        addMenuExpanded = false

                        onAddSeriesClick()
                    },

                    modifier = Modifier

                        .heightIn(min = 40.dp),

                    contentPadding = PaddingValues(

                        horizontal = 16.dp,

                        vertical = 8.dp
                    )
                )
            }
        }
    }
}

/*
 * 以下保留原有首页搜索组件中的历史实现。
 *
 * 这些代码暂时不参与实际运行，
 * 后续 OTK-09 或 OTK-13 正式重构时，
 * 可以作为原有交互设计的参考。
 */

/*OutlinedTextField(
            value = query,//输入框中的值
            onValueChange = onQueryChange,
            placeholder = { Text(text = "搜索番剧名称..") },
            singleLine = true,//只允许单行
            modifier = Modifier.weight(1f),
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = "搜索",
                    modifier = Modifier
                        .height(20.dp)
                        .width(20.dp)
                )
            },
            textStyle = MaterialTheme.typography.bodySmall.copy(platformStyle = PlatformTextStyle(includeFontPadding = false))
        )*/

/*IconButton(
            onClick = {
                rotated = !rotated
                onAddClick()
            }, modifier = Modifier
                .height(48.dp)
                .width(48.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_add),
                contentDescription = "添加",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .height(24.dp)
                    .width(24.dp)
                    .rotate(rotation)
            )
        }*/

@Composable
private fun HomeSearchGlass(
    modifier: Modifier, glass: Boolean, clear: Boolean = false,
    content: @Composable () -> Unit
) {
    if (glass) {
        OtakuGlassSurface(modifier, if (clear) GlassStyle.Clear else GlassStyle.Regular, CircleShape) {
            content()
        }
    } else Box(modifier) { content() }
}
