package com.example.otakumaster.ui.components.dialog

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.otakumaster.ui.components.action.OtakuLoadingButton
import com.example.otakumaster.ui.components.action.OtakuLoadingButtonType
import com.example.otakumaster.ui.theme.OtakuShapes
import com.example.otakumaster.ui.theme.OtakuTheme

/**
 * OtakuMaster 通用确认对话框。
 *
 * 用于普通操作确认及删除、恢复等危险操作确认。
 *
 * destructive 为 true 时，
 * 确认按钮使用 MaterialTheme 的错误颜色。
 *
 * loading 为 true 时，
 * 禁止重复确认及取消操作，防止用户误以为
 * 关闭对话框可以取消正在执行的后台任务。
 *
 * 对话框的显示与关闭由调用方控制。
 * 组件不负责数据库操作或其他业务逻辑。
 *
 * title：对话框标题。
 * message：操作说明。
 * confirmText：确认按钮文字。
 * dismissText：取消按钮文字。
 * destructive：是否属于危险操作。
 * loading：确认操作是否正在执行。
 * loadingText：加载状态提示。
 * confirmEnabled：是否允许确认。
 * icon：可选提示图标。
 */
@Composable
fun OtakuConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String = "确认",
    dismissText: String = "取消",
    destructive: Boolean = false,
    loading: Boolean = false,
    loadingText: String = "处理中",
    confirmEnabled: Boolean = true,
    icon: ImageVector? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true
) {
    // 根据当前可用配置限制说明区域的最大高度。
    // 避免长文本在横屏或大字体模式下挤占全部空间。
    val messageMaxHeight = (
            LocalConfiguration.current.screenHeightDp * 0.4f
            ).coerceIn(
            80f,
            320f
        ).dp

    AlertDialog(
        modifier = modifier,

        onDismissRequest = {
            // 加载期间不响应外部关闭请求。
            if (!loading) {
                onDismiss()
            }
        },

        shape = OtakuShapes.Dialog,

        icon = if (icon != null) {
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        OtakuTheme.primaryForeground
                    }
                )
            }
        } else {
            null
        },

        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall
            )
        },

        text = {
            Text(
                text = message,
                modifier = Modifier
                    .heightIn(
                        max = messageMaxHeight
                    )
                    .verticalScroll(
                        rememberScrollState()
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },

        confirmButton = {
            OtakuLoadingButton(
                text = confirmText,
                loading = loading,
                loadingText = loadingText,
                enabled = confirmEnabled,

                type = if (destructive) {
                    OtakuLoadingButtonType.Destructive
                } else {
                    OtakuLoadingButtonType.Primary
                },

                onClick = onConfirm
            )
        },

        dismissButton = {
            TextButton(
                enabled = !loading,
                onClick = onDismiss,

                // 普通取消操作使用中性内容颜色，
                // 让视觉重点集中于确认操作。
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Text(
                    text = dismissText,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },

        properties = DialogProperties(
            dismissOnBackPress =
                dismissOnBackPress && !loading,

            dismissOnClickOutside =
                dismissOnClickOutside && !loading
        )
    )
}