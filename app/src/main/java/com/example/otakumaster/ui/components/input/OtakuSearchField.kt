package com.example.otakumaster.ui.components.input

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.OtakuDimensions
import com.example.otakumaster.ui.theme.OtakuMotion
import com.example.otakumaster.ui.theme.OtakuShapes
import com.example.otakumaster.ui.theme.OtakuSpacing
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 通用搜索输入框。
 *
 * 支持搜索内容输入、清空操作、键盘搜索以及加载状态。
 *
 * 搜索内容由调用方控制。
 * 组件不负责数据库查询、防抖、筛选及排序。
 *
 * value：当前搜索文字。
 * onValueChange：搜索文字变化回调。
 * placeholder：未输入内容时显示的提示文字。
 * loading：是否正在加载搜索结果。
 * enabled：是否允许输入及清空。
 * onClear：可选的自定义清空操作。
 * onSearch：键盘搜索事件。
 * clearFocusOnSearch：提交搜索后是否清除焦点。
 */
@Composable
fun OtakuSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索",
    loading: Boolean = false,
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null,
    onSearch: ((String) -> Unit)? = null,
    clearFocusOnSearch: Boolean = true
) {
    val focusManager = LocalFocusManager.current

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,

        modifier = modifier
            .fillMaxWidth()
            .heightIn(
                min = OtakuDimensions.TextFieldMinHeight
            ),

        enabled = enabled,

        // 搜索框保持单行输入。
        // 较长的搜索内容由原生文本输入机制处理。
        singleLine = true,

        textStyle = MaterialTheme.typography.bodyLarge,

        shape = OtakuShapes.Input,
        // 输入框焦点及光标使用品牌前景色，
        // 保证浅色模式下的交互状态清晰可见。
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = OtakuTheme.primaryForeground,
            cursorColor = OtakuTheme.primaryForeground,
            focusedLeadingIconColor = OtakuTheme.primaryForeground,
            focusedLabelColor = OtakuTheme.primaryForeground
        ),

        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },

        // 搜索图标仅提供视觉提示，
        // 不单独绑定搜索点击事件。
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(
                    OtakuDimensions.IconStandard
                )
            )
        },

        trailingIcon = {
            Row(
                verticalAlignment =
                    Alignment.CenterVertically,
                horizontalArrangement =
                    Arrangement.spacedBy(
                        OtakuSpacing.XSmall
                    )
            ) {
                // 加载状态淡入淡出。
                // 加载期间仍允许用户修改搜索内容。
                AnimatedVisibility(
                    visible = loading,

                    enter = fadeIn(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.SelectionChange
                        )
                    ) + expandHorizontally(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.SelectionChange
                        )
                    ),

                    exit = fadeOut(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.DurationFast
                        )
                    ) + shrinkHorizontally(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.DurationFast
                        )
                    )
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(
                            OtakuDimensions.IconCompact
                        ),
                        color = OtakuTheme.primaryForeground,
                        strokeWidth = 2.dp
                    )
                }

                // 输入非空内容时显示清空按钮。
                // 清空后通过动画自然收起。
                AnimatedVisibility(
                    visible = value.isNotEmpty(),

                    enter = fadeIn(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.SelectionChange
                        )
                    ) + expandHorizontally(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.SelectionChange
                        )
                    ),

                    exit = fadeOut(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.DurationFast
                        )
                    ) + shrinkHorizontally(
                        animationSpec = tween(
                            durationMillis =
                                OtakuMotion.DurationFast
                        )
                    )
                ) {
                    IconButton(
                        // 清空按钮退出动画期间不再响应点击。
                        enabled = enabled && value.isNotEmpty(),
                        onClick = {
                            if (onClear != null) {
                                onClear()
                            } else {
                                onValueChange("")
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "清空搜索",
                            modifier = Modifier.size(
                                OtakuDimensions.IconCompact
                            )
                        )
                    }
                }
            }
        },

        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Search
        ),

        keyboardActions = KeyboardActions(
            onSearch = {
                onSearch?.invoke(value)

                if (clearFocusOnSearch) {
                    focusManager.clearFocus()
                }
            }
        )
    )
}