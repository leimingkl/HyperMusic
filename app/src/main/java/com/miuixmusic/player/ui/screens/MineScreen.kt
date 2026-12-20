package com.miuixmusic.player.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.data.KugouAccountStore
import com.miuixmusic.player.ui.AppIcons

/** 我的页：账户信息项（HyperOS 4 设置页样式，点击进入账号二级页） + 功能区（收藏 / 歌单 / 设置） */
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
        val signed = KugouAccountStore.isLoggedIn(context) && !uid.isNullOrBlank()
        nickname = if (signed) {
            KugouAccountStore.nickname(context)?.takeIf { it.isNotBlank() }
                ?: "酷狗用户 ${uid.orEmpty().takeLast(4)}"
        } else {
            null
        }
    }

    val signedIn = !nickname.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AccountEntryRow(
            title = "酷狗概念版账号",
            subtitle = if (signedIn) {
                "已连接 · 点击查看签到与账号详情"
            } else {
                "登录酷狗概念版账号"
            },
            valueText = if (signedIn) nickname.orEmpty() else "未登录",
            dark = dark,
            onClick = onOpenAccount,
        )
        MenuSection(
            items = listOf("收藏", "歌单", "设置"),
            onItemClick = { item ->
                when (item) {
                    "收藏" -> if (KugouAccountStore.isLoggedIn(context)) {
                        onOpenFavorites()
                    } else {
                        Toast.makeText(context, "请先登录酷狗概念版账号", Toast.LENGTH_SHORT).show()
                    }
                    "歌单" -> if (KugouAccountStore.isLoggedIn(context)) {
                        onOpenPlaylists()
                    } else {
                        Toast.makeText(context, "请先登录酷狗概念版账号", Toast.LENGTH_SHORT).show()
                    }
                    "设置" -> onOpenSettings()
                    else -> Toast.makeText(context, "$item 暂未接入", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

/**
 * HyperOS 4 系统设置页样式的账户信息项：
 * 圆角分组卡片 + 左侧圆形图标底 + 主标题/副标题 + 右侧状态文本与右箭头，深浅色各一套配色。
 */
@Composable
private fun AccountEntryRow(
    title: String,
    subtitle: String,
    valueText: String,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardColor = if (dark) Color(0xFF242424) else Color(0xFFF3F5F7)
    val titleColor = if (dark) Color(0xFFF2F2F2) else Color(0xFF1A1A1A)
    val subColor = if (dark) Color(0xFFA6A6A6) else Color(0xFF7C7C7C)
    val valueColor = if (dark) Color(0xFF9A9A9A) else Color(0xFF8A8A8A)
    val arrowColor = if (dark) Color(0xFF6E6E6E) else Color(0xFFB4B4B4)
    val iconBg = if (dark) Color(0xFF3A3A3C) else Color(0xFFE6EBF1)
    val iconTint = if (dark) Color(0xFFD9D9D9) else Color(0xFF4C5563)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(AppIcons.Account),
                contentDescription = null,
                colorFilter = ColorFilter.tint(iconTint),
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = titleColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = subtitle,
                style = TextStyle(fontSize = 12.sp, color = subColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = valueText,
            style = TextStyle(fontSize = 13.sp, color = valueColor),
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Image(
            painter = rememberVectorPainter(AppIcons.ChevronRight),
            contentDescription = null,
            colorFilter = ColorFilter.tint(arrowColor),
            modifier = Modifier.size(16.dp),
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
                Image(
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
