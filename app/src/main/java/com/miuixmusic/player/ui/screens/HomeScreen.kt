package com.miuixmusic.player.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.miuixmusic.player.data.LocalAudio
import com.miuixmusic.player.data.LocalAudioStore
import com.miuixmusic.player.player.PlaybackController
import com.miuixmusic.player.ui.AppIcons
import java.time.LocalTime

/**
 * 发现页（首页）。
 *
 * 结构参考目标图：顶部问候、每日推荐 / 私人雷达双卡、推荐歌曲列表。
 * 数据来自本地扫描结果（无在线曲库时以本地歌曲承载）。
 */
@Composable
fun HomeScreen(innerPadding: PaddingValues) {
    val context = LocalContext.current
    val controller = remember { PlaybackController.get(context) }
    val playback by controller.state.collectAsState()

    var audios by remember { mutableStateOf<List<LocalAudio>>(emptyList()) }
    var nickname by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        audios = LocalAudioStore.load(context)
        val uid = KugouAccountStore.userid(context)
        nickname = if (KugouAccountStore.isLoggedIn(context) && uid != null) {
            "酷狗用户 ${uid.takeLast(4)}"
        } else {
            null
        }
    }

    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF101010) else Color(0xFFF7F7F8)
    val titleColor = if (dark) Color(0xFFF2F2F2) else Color(0xFF151515)
    val bodyColor = if (dark) Color(0xFF9E9E9E) else Color(0xFF757575)
    val cardColor = if (dark) Color(0xFF1D1D1D) else Color(0xFFFFFFFF)
    val accentColor = if (dark) Color(0xFF5B9BFF) else Color(0xFF2F6BFF)
    val dividerColor = if (dark) Color(0xFF272727) else Color(0xFFEDEDED)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = greetingText(),
                        style = TextStyle(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                        ),
                    )
                    Spacer(Modifier.height(6.dp))
                    BasicText(
                        text = nickname ?: "未登录 · 点击我的完成登录",
                        style = TextStyle(fontSize = 13.sp, color = bodyColor),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color(0xFF2A2A2A) else Color(0xFFEDF0F4)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = rememberVectorPainter(AppIcons.Account),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(accentColor),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeRecommendCard(
                    title = "每日推荐",
                    subtitle = audios.firstOrNull()?.artist ?: "暂无本地歌曲",
                    hint = if (audios.isEmpty()) "去本地音乐扫描" else "为你精选 ${audios.size} 首",
                    darkBrush = Brush.linearGradient(listOf(Color(0xFF2B2B31), Color(0xFF15151A))),
                    dark = dark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (audios.isNotEmpty()) controller.playAll(audios, 0)
                    },
                )
                HomeRecommendCard(
                    title = "私人雷达",
                    subtitle = audios.drop(1).firstOrNull()?.artist ?: "根据你的收藏生成",
                    hint = "随机播放",
                    darkBrush = Brush.linearGradient(listOf(Color(0xFFFF8A3D), Color(0xFFF2542D))),
                    dark = dark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (audios.isNotEmpty()) {
                            controller.playAll(audios.shuffled(), 0)
                        }
                    },
                )
            }
        }

        item {
            Column {
                BasicText(
                    text = "为你推荐",
                    style = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                    ),
                )
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = if (audios.isEmpty()) {
                        "本地暂无歌曲，扫描后这里会展示推荐列表"
                    } else {
                        "根据本地收藏与播放记录生成"
                    },
                    style = TextStyle(fontSize = 12.sp, color = bodyColor),
                )
            }
        }

        items(audios.take(30), key = { it.id }) { audio ->
            val isCurrent = playback.current?.id == audio.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
                    .clickable {
                        val index = audios.indexOfFirst { it.id == audio.id }
                        controller.playAll(audios, if (index >= 0) index else 0)
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = audio.title,
                        style = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isCurrent) accentColor else titleColor,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    BasicText(
                        text = audio.artist,
                        style = TextStyle(fontSize = 12.sp, color = bodyColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                BasicText(
                    text = if (isCurrent && playback.isPlaying) "播放中" else formatDuration(audio.durationMs),
                    style = TextStyle(fontSize = 11.sp, color = bodyColor),
                )
            }
        }

        if (audios.isNotEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(dividerColor),
                )
            }
        }
    }
}

/** 双卡之一：标题 + 副标题 + 底部提示 */
@Composable
private fun HomeRecommendCard(
    title: String,
    subtitle: String,
    hint: String,
    darkBrush: Brush,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(darkBrush)
            .clickable { onClick() }
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(
            text = title,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
        )
        Column {
            BasicText(
                text = subtitle,
                style = TextStyle(fontSize = 12.sp, color = Color(0xCCFFFFFF)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            BasicText(
                text = hint,
                style = TextStyle(fontSize = 11.sp, color = Color(0x99FFFFFF)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

private fun greetingText(): String {
    val hour = LocalTime.now().hour
    return when {
        hour in 5..10 -> "早上好"
        hour in 11..12 -> "中午好"
        hour in 13..17 -> "下午好"
        hour in 18..22 -> "晚上好"
        else -> "夜深了"
    }
}
