package com.example.otakumaster.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import com.example.otakumaster.ui.glass.FrostedPanel
import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** OTK-17：独立弹窗中性色，不改变应用全局 surfaceTint、卡片、状态或品牌色。 */
internal data class OtakuDialogPalette(
    val container: Color, val title: Color, val secondary: Color,
    val input: Color, val border: Color
)

@Composable
internal fun otakuDialogPalette(): OtakuDialogPalette = if (isOtakuInDarkTheme()) {
    OtakuDialogPalette(Color(0xFF242424), Color(0xFFF2F2F2), Color(0xFFB5B5B5),
        Color(0xFF333333), Color(0xFF484848))
} else {
    OtakuDialogPalette(Color.White, Color(0xFF242424), Color(0xFF666666),
        Color(0xFFF3F3F3), Color(0xFFDEDEDE))
}

internal val OtakuDialogShape = RoundedCornerShape(26.dp)

/** 清除继承的绝对色调高程，避免亮色容器等于 theme.surface 时仍被祖先染色。 */
@Composable
internal fun NeutralDialogElevation(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAbsoluteTonalElevation provides 0.dp, content = content)
}

/** 保留 Material3 的确认、返回和无障碍交互，仅统一中性背景及圆角。 */
@Composable
internal fun OtakuNeutralAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismissRequest) {
        NeutralDialogElevation {
            FrostedPanel(Modifier.widthIn(max = 520.dp).fillMaxWidth(), shape = OtakuDialogShape) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ProvideTextStyle(MaterialTheme.typography.titleLarge, title)
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}
