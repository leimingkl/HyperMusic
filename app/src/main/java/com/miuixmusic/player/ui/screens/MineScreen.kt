package com.miuixmusic.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 我的页：账号区 + 功能区，均为占位 */
@Composable
fun MineScreen(innerPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlaceholderSection(
            title = "账号",
            hint = "账号信息占位",
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        )
        PlaceholderSection(
            title = "功能",
            hint = "功能入口占位",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

@Composable
private fun PlaceholderSection(
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val cardColor = if (dark) Color(0xFF242424) else Color(0xFFF3F5F7)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val hintColor = if (dark) Color(0xFF8A8A8A) else Color(0xFF8C8C8C)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .padding(16.dp),
    ) {
        BasicText(
            text = title,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = titleColor),
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = hint,
                style = TextStyle(fontSize = 13.sp, color = hintColor),
            )
        }
    }
}
