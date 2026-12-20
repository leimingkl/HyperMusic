package com.miuixmusic.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.data.LocalAudio
import com.miuixmusic.player.player.PlaybackController
import com.miuixmusic.player.player.PlaybackState
import com.miuixmusic.player.ui.AppIcons
import com.miuixmusic.player.ui.components.CoverArt
import com.miuixmusic.player.ui.components.formatDuration
import kotlinx.coroutines.delay

/**
 * 二级播放详情页：大封面 + 曲目信息 + 进度 + 播放控制 + 播放队列。
 *
 * 交互参考 md3Music 的播放详情页，配色与迷你播放条保持一致。
 */
@Composable
fun PlayerDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val controller = remember { PlaybackController.get(context) }
    val state by controller.state.collectAsState()

    LaunchedEffect(Unit) {
        while (true) {
            controller.syncProgress()
            delay(500)
        }
    }

    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF121212) else Color(0xFFF7F7F8)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val hintColor = if (dark) Color(0xFF9A9A9A) else Color(0xFF7A7A7A)
    val trackColor = if (dark) Color(0x33FFFFFF) else Color(0x1F000000)
    val accentColor = if (dark) Color(0xFF3ED0AB) else Color(0xFF26A98B)

    val current = state.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .statusBarsPadding(),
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
                text = "正在播放",
                style = TextStyle(fontSize = 12.sp, color = hintColor),
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(58.dp))
        }

        if (current == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "当前没有播放内容",
                    style = TextStyle(fontSize = 14.sp, color = hintColor),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            ) {
                item(key = "cover") {
                    CoverArt(
                        audio = current,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 20.dp)
                            .aspectRatio(1f),
                        cornerRadius = 22.dp,
                    )
                }
                item(key = "meta") {
                    Column(Modifier.fillMaxWidth()) {
                        BasicText(
                            text = current.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = titleColor,
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        BasicText(
                            text = current.artist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontSize = 13.sp,
                                color = hintColor,
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        BasicText(
                            text = current.album,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontSize = 11.sp,
                                color = hintColor,
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                item(key = "progress") {
                    ProgressSection(
                        state = state,
                        controller = controller,
                        accentColor = accentColor,
                        trackColor = trackColor,
                        hintColor = hintColor,
                    )
                }
                item(key = "controls") {
                    ControlsSection(
                        state = state,
                        controller = controller,
                        accentColor = accentColor,
                        titleColor = titleColor,
                    )
                }
                item(key = "queueTitle") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = "播放队列",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = titleColor,
                            ),
                        )
                        Spacer(Modifier.weight(1f))
                        BasicText(
                            text = "${state.queueSize} 首",
                            style = TextStyle(fontSize = 11.sp, color = hintColor),
                        )
                    }
                }
                itemsIndexed(
                    items = state.queue,
                    key = { _, audio -> audio.id },
                ) { index, audio ->
                    QueueRow(
                        audio = audio,
                        index = index,
                        playing = index == state.index,
                        titleColor = titleColor,
                        hintColor = hintColor,
                        accentColor = accentColor,
                        onClick = {
                            // 云端队列的地址是按需解析的，不能交给 ExoPlayer 直接跳条目
                            if (state.current?.isCloud == true) {
                                controller.playCloudAt(index)
                            } else {
                                controller.playAll(state.queue, index)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressSection(
    state: PlaybackState,
    controller: PlaybackController,
    accentColor: Color,
    trackColor: Color,
    hintColor: Color,
) {
    var barWidth by remember { mutableIntStateOf(1) }
    val rawProgress = if (state.durationMs > 0L) {
        state.positionMs.toFloat() / state.durationMs
    } else {
        0f
    }
    val progress = rawProgress.coerceIn(0f, 1f).let { if (it <= 0f) 0.001f else it }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .onSizeChanged { barWidth = it.width.coerceAtLeast(1) }
                .pointerInput(state.durationMs) {
                    detectTapGestures { offset ->
                        val duration = controller.state.value.durationMs
                        if (duration > 0L) {
                            val fraction = (offset.x / barWidth).coerceIn(0f, 1f)
                            controller.seekTo((fraction * duration).toLong())
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(trackColor),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(accentColor),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            BasicText(
                text = formatDuration(state.positionMs),
                style = TextStyle(fontSize = 11.sp, color = hintColor),
            )
            Spacer(Modifier.weight(1f))
            BasicText(
                text = formatDuration(state.durationMs),
                style = TextStyle(fontSize = 11.sp, color = hintColor),
            )
        }
    }
}

@Composable
private fun ControlsSection(
    state: PlaybackState,
    controller: PlaybackController,
    accentColor: Color,
    titleColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = "◀◀",
            modifier = Modifier
                .clip(CircleShape)
                .clickable { controller.previous() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            style = TextStyle(fontSize = 18.sp, color = titleColor),
        )
        Spacer(Modifier.width(18.dp))
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(accentColor)
                .clickable { controller.toggle() },
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = if (state.isPlaying) "❚❚" else "▶",
                style = TextStyle(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                ),
            )
        }
        Spacer(Modifier.width(18.dp))
        BasicText(
            text = "▶▶",
            modifier = Modifier
                .clip(CircleShape)
                .clickable { controller.next() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            style = TextStyle(fontSize = 18.sp, color = titleColor),
        )
    }
}

@Composable
private fun QueueRow(
    audio: LocalAudio,
    index: Int,
    playing: Boolean,
    titleColor: Color,
    hintColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            audio = audio,
            modifier = Modifier.size(40.dp),
            cornerRadius = 8.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            BasicText(
                text = audio.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = if (playing) FontWeight.Medium else FontWeight.Normal,
                    color = if (playing) accentColor else titleColor,
                ),
            )
            Spacer(Modifier.height(2.dp))
            BasicText(
                text = audio.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontSize = 11.sp, color = hintColor),
            )
        }
        Spacer(Modifier.width(8.dp))
        BasicText(
            text = if (playing) "播放中" else formatDuration(audio.durationMs),
            style = TextStyle(
                fontSize = 11.sp,
                color = if (playing) accentColor else hintColor,
            ),
        )
    }
}
