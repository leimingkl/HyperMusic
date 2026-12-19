package com.miuixmusic.player.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.basic.Text

/** 发现占位页 */
@Composable
fun HomeScreen(innerPadding: PaddingValues) {
    PlaceholderPage(text = "发现", innerPadding = innerPadding)
}

/** 通用占位页 */
@Composable
internal fun PlaceholderPage(text: String, innerPadding: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text)
    }
}
