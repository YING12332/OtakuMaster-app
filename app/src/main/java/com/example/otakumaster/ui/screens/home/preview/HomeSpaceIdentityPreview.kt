package com.example.otakumaster.ui.screens.home.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.screens.home.components.HomeSpaceDecoration
import com.example.otakumaster.ui.screens.home.components.HomeSpaceIdentity
import com.example.otakumaster.ui.theme.OtakuMasterTheme

/** 独立视觉预览，不查询数据库，不接入正式首页。 */
@Composable
private fun IdentitySample(dark: Boolean = false, compact: Boolean = false, decoration: Boolean = true) {
    OtakuMasterTheme(darkTheme = dark) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(12.dp)) {
            HomeSpaceDecoration(showDecoration = decoration) {
                HomeSpaceIdentity(compact = compact, showSupportingText = !compact)
            }
        }
    }
}

@Preview(name = "01 Light", widthDp = 390, heightDp = 220, showBackground = true)
@Composable private fun IdentityLight() = IdentitySample()

@Preview(name = "02 Dark", widthDp = 390, heightDp = 220, showBackground = true)
@Composable private fun IdentityDark() = IdentitySample(dark = true)

@Preview(name = "03 Compact landscape", widthDp = 700, heightDp = 220, showBackground = true)
@Composable private fun IdentityCompact() = IdentitySample(compact = true)

@Preview(name = "04 Large font", widthDp = 390, heightDp = 320, fontScale = 2f, showBackground = true)
@Composable private fun IdentityLargeFont() = IdentitySample()

@Preview(name = "05 Narrow", widthDp = 220, heightDp = 300, showBackground = true)
@Composable private fun IdentityNarrow() = IdentitySample()

@Preview(name = "06 No decoration", widthDp = 390, heightDp = 220, showBackground = true)
@Composable private fun IdentityPlain() = IdentitySample(decoration = false)
