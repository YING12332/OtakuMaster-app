package com.example.otakumaster.ui.screens.middle

import androidx.compose.runtime.Composable
import com.example.otakumaster.ui.screens.middle.components.EpisodeList

@Composable
fun MiddlePageScreen(onAnimeClick: (String) -> Unit) {
    EpisodeList(onAnimeClick)
}
