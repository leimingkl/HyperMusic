package com.miuixmusic.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.data.LocalAudio
import com.miuixmusic.player.player.PlaybackController
import com.miuixmusic.player.player.PlaybackState
import kotlinx.coroutines.delay

/** 底部迷你播放条：无曲目时不占位 */
@Composable
fun MiniPlayer(
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val controller = remember { PlaybackController.get(context) }
    val state by controller.state.collectAsState()
    val error by controller.lastError.collectAsState()

    LaunchedEffect(Unit) {
        while (true) {
            controller.syncProgress()
            delay(1000)
        }
    }

    val current = state.current
    if (current != null) {
        MiniPlayerBar(
            current = current,
            state = state,
            controller = controller,
            error = error,
            onOpenPlayer = onOpenPlayer,
            modifier = modifier,
        )
    }
}

@Composable
private fun MiniPlayerBar(
    current: LocalAudio,
    state: PlaybackState,
    controller: PlaybackController,
    error: String?,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val barColor = if (dark) Color(0xFF1C1C1C) else Color(0xFFFFFFFF)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val hintColor = if (dark) Color(0xFF8A8A8A) else Color(0xFF8C8C8C)
    val trackColor = if (dark) Color(0x33FFFFFF) else Color(0x1F000000)
    val dividerColor = if (dark) Color(0x1FFFFFFF) else Color(0x12000000)
    val accentColor = if (dark) Color(0xFF3ED0AB) else Color(0xFF26A98B)
    val errorColor = if (dark) Color(0xFFFF8A80) else Color(0xFFD93636)

    var barWidth by remember { mutableIntStateOf(1) }
    val rawProgress = if (state.durationMs > 0) {
        (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress = if (rawProgress <= 0f) 0.001f else rawProgress

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barColor)
            .clickable { onOpenPlayer() },
    ) {
        Box(Modifier.fillMaxWidth().height(0.6.dp).background(dividerColor))
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArt(
                    audio = current,
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 10.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = current.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = titleColor,
                        ),
                    )
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        text = error ?: "${current.artist} · ${formatDuration(state.positionMs)} / ${formatDuration(state.durationMs)}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontSize = 11.sp,
                            color = if (error != null) errorColor else hintColor,
                        ),
                    )
                }
                Spacer(Modifier.width(8.dp))
                BasicText(
                    text = "◀◀",
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { controller.previous() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    style = TextStyle(fontSize = 13.sp, color = titleColor),
                )
                BasicText(
                    text = if (state.isPlaying) "❚❚" else "▶",
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { controller.toggle() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accentColor),
                )
                BasicText(
                    text = "▶▶",
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { controller.next() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    style = TextStyle(fontSize = 13.sp, color = titleColor),
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .onSizeChanged { barWidth = it.width.coerceAtLeast(1) }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val duration = controller.state.value.durationMs
                            if (duration > 0) {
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
                        .height(3.dp)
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
        }
    }
}

internal fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
