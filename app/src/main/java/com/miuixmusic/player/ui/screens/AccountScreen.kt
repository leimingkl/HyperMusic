package com.miuixmusic.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.ui.AppIcons

/**
 * 账号二级页。
 *
 * 仅按参考图 2 实现登录区：顶部标题 + 大圆角渐变卡片（头像占位 / 点击登录 / 箭头指示）。
 * 参考图中的其余功能入口按需求忽略。
 */
@Composable
fun AccountScreen(
    onBack: () -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF121212) else Color(0xFFF7F7F8)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onBack() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = rememberVectorPainter(AppIcons.Back),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(titleColor),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                BasicText(
                    text = "返回",
                    style = TextStyle(fontSize = 13.sp, color = titleColor),
                )
            }
            Spacer(Modifier.weight(1f))
            BasicText(
                text = "账号",
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = titleColor),
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(58.dp))
        }

        LoginCard(
            dark = dark,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            onClick = onLoginClick,
        )
    }
}

/**
 * 登录卡片：大圆角渐变底 + 圆形头像占位 + “点击登录” + 右侧箭头。
 * 未登录态与登录后态共用同一张卡片的尺寸与圆角。
 */
@Composable
fun LoginCard(
    dark: Boolean,
    modifier: Modifier = Modifier,
    nickname: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val brush = if (dark) {
        Brush.linearGradient(listOf(Color(0xFF2C2C2F), Color(0xFF3E3E43)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFE6EBF2), Color(0xFFF8FAFC)))
    }
    val titleColor = if (dark) Color(0xFFF2F2F2) else Color(0xFF1A1A1A)
    val subColor = if (dark) Color(0xFFA6A6A6) else Color(0xFF7C7C7C)
    val avatarBg = if (dark) Color(0x26FFFFFF) else Color(0x14000000)
    val avatarTint = if (dark) Color(0xFFE8E8E8) else Color(0xFF5F6368)
    val loggedIn = !nickname.isNullOrBlank()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(shape)
            .background(brush)
            .clickable { onClick() }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(AppIcons.Account),
                contentDescription = null,
                colorFilter = ColorFilter.tint(avatarTint),
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = if (loggedIn) nickname.orEmpty() else "点击登录",
                style = TextStyle(
                    fontSize = if (loggedIn) 17.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                ),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = if (loggedIn) "酷狗概念版账号" else "登录后同步收藏、歌单与云端记录",
                style = TextStyle(fontSize = 12.sp, color = subColor),
            )
        }
        Spacer(Modifier.width(10.dp))
        Image(
            painter = rememberVectorPainter(AppIcons.ChevronRight),
            contentDescription = null,
            colorFilter = ColorFilter.tint(subColor),
            modifier = Modifier.size(18.dp),
        )
    }
}
