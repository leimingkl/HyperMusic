package com.miuixmusic.player.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.data.KugouAccountStore
import com.miuixmusic.player.ui.AppIcons

/** 我的页：账号登录卡片（点击进入账号二级页） + 功能区（收藏 / 歌单 / 设置） */
@Composable
fun MineScreen(
    innerPadding: PaddingValues,
    onOpenAccount: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenPlaylists: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    var nickname by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val uid = KugouAccountStore.userid(context)
        nickname = if (KugouAccountStore.isLoggedIn(context) && uid != null) {
            "酷狗用户 ${uid.takeLast(4)}"
        } else {
            null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LoginCard(
            dark = dark,
            modifier = Modifier.fillMaxWidth(),
            nickname = nickname,
            onClick = onOpenAccount,
        )
        MenuSection(
            items = listOf("收藏", "歌单", "设置"),
            onItemClick = { item ->
                when (item) {
                    "收藏" -> if (KugouAccountStore.isLoggedIn(context)) {
                        onOpenFavorites()
                    } else {
                        Toast.makeText(context, "请先登录酷狗账号", Toast.LENGTH_SHORT).show()
                    }
                    "歌单" -> if (KugouAccountStore.isLoggedIn(context)) {
                        onOpenPlaylists()
                    } else {
                        Toast.makeText(context, "请先登录酷狗账号", Toast.LENGTH_SHORT).show()
                    }
                    "设置" -> onOpenSettings()
                    else -> Toast.makeText(context, "$item 暂未接入", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

/** 功能列表卡片：无标题标识，仅子项，右侧箭头 */
@Composable
private fun MenuSection(
    items: List<String>,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val cardColor = if (dark) Color(0xFF242424) else Color(0xFFF3F5F7)
    val itemColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val dividerColor = if (dark) Color(0x1FFFFFFF) else Color(0x14000000)
    val arrowColor = if (dark) Color(0xFF6E6E6E) else Color(0xFFB4B4B4)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor),
    ) {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clickable { onItemClick(item) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = item,
                    style = TextStyle(fontSize = 15.sp, color = itemColor),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                androidx.compose.foundation.Image(
                    painter = rememberVectorPainter(AppIcons.ChevronRight),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(arrowColor),
                    modifier = Modifier.size(16.dp),
                )
            }
            if (index != items.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp)
                        .height(0.6.dp)
                        .background(dividerColor),
                )
            }
        }
    }
}
