package com.example.otakumaster.ui.screens.add

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.theme.otakuDialogPalette

/** 40dp 胶囊视觉高度，独立 48dp 操作区；文字随系统字号自然增高。 */
@Composable
internal fun AddDialogSearchField(
    query: String,
    onQuery: (String) -> Unit,
    placeholder: String,
    fieldTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyboardActions: KeyboardActions = KeyboardActions(),
    showSearchIcon: Boolean = true,
    clearDescription: String = "清空搜索"
) {
    val palette = otakuDialogPalette()
    val primary = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }
    Box(modifier.heightIn(min = 48.dp)) {
        Box(Modifier.matchParentSize().padding(vertical = 4.dp).background(palette.input, CircleShape)
            .border(1.dp, if (focused && enabled) primary else palette.border, CircleShape).testTag("${fieldTag}_pill"))
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showSearchIcon) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.secondary)
                Spacer(Modifier.width(6.dp))
            }
            BasicTextField(value = query, onValueChange = { onQuery(it.replace('\n', ' ').replace('\r', ' ')) }, singleLine = true, enabled = enabled,
                modifier = Modifier.weight(1f).testTag(fieldTag).onFocusChanged { focused = it.isFocused }.padding(vertical = 8.dp)
                    .semantics { contentDescription = placeholder },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.title), cursorBrush = SolidColor(primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = keyboardActions,
                decorationBox = { inner -> Box { if (query.isEmpty()) Text(placeholder, color = palette.secondary,
                    style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis); inner() } })
            IconButton(onClick = { onQuery("") }, enabled = enabled && query.isNotEmpty(),
                modifier = Modifier.size(48.dp).testTag("${fieldTag}_clear")) {
                if (query.isNotEmpty()) Icon(Icons.Default.Close, contentDescription = clearDescription, modifier = Modifier.size(18.dp), tint = palette.secondary)
            }
        }
    }
}
