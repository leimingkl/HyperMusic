package com.miuixmusic.player.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable

/** 本地音乐占位页 */
@Composable
fun LocalMusicScreen(innerPadding: PaddingValues) {
    PlaceholderPage(text = "本地音乐", innerPadding = innerPadding)
}
