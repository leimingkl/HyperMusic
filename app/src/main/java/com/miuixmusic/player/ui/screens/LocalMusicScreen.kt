package com.miuixmusic.player.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.data.LocalAudio
import com.miuixmusic.player.data.LocalAudioScanner
import com.miuixmusic.player.data.LocalAudioStore
import com.miuixmusic.player.player.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 鏈湴闊充箰椤碉細鎵弿 + 缁撴灉鎸佷箙鍖?+ 鐐瑰嚮鎾斁 */
@Composable
fun LocalMusicScreen(innerPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { PlaybackController.get(context) }
    val playback by controller.state.collectAsState()

    var granted by remember { mutableStateOf(LocalAudioScanner.hasPermission(context)) }
    var scanning by remember { mutableStateOf(false) }
    var audios by remember { mutableStateOf<List<LocalAudio>>(emptyList()) }

    // 鍚姩鏃朵粠瀛樺偍鎭㈠涓婃鎵弿缁撴灉
    LaunchedEffect(Unit) {
        audios = withContext(Dispatchers.IO) { LocalAudioStore.load(context) }
    }

    fun runScan() {
        scope.launch {
            scanning = true
            val list = withContext(Dispatchers.IO) {
                val result = LocalAudioScanner.scan(context)
                LocalAudioStore.save(context, result)
                result
            }
            audios = list
            scanning = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { ok ->
        granted = ok || LocalAudioScanner.hasPermission(context)
        if (granted) runScan()
    }

    val dark = isSystemInDarkTheme()
    val cardColor = if (dark) Color(0xFF242424) else Color(0xFFF3F5F7)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFFB9B9B9) else Color(0xFF444444)
    val hintColor = if (dark) Color(0xFF8A8A8A) else Color(0xFF8C8C8C)
    val dividerColor = if (dark) Color(0x1FFFFFFF) else Color(0x12000000)
    val accentColor = if (dark) Color(0xFF3ED0AB) else Color(0xFF26A98B)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 鎵弿鍖哄煙
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardColor)
                .padding(16.dp),
        ) {
            BasicText(text = "鎵弿", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = titleColor))
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(text = "鐐瑰嚮浠ユ坊鍔犳湰鍦伴煶涔?, style = TextStyle(fontSize = 14.sp, color = bodyColor))
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        text = if (granted) "娌℃壘鍒版湰鍦伴煶涔愶紵鐐瑰嚮鎵弿璇曡瘯鈫? else "闇€鎺堜簣鏈湴鏂囦欢璁块棶鏉冮檺",
                        style = TextStyle(fontSize = 12.sp, color = hintColor),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(accentColor)
                        .clickable(enabled = !scanning) {
                            if (LocalAudioScanner.hasPermission(context)) {
                                granted = true
                                runScan()
                            } else {
                                permissionLauncher.launch(LocalAudioScanner.requiredPermission())
                            }
                        }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = if (scanning) "鎵弿涓? else "鎵弿",
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White),
                    )
                }
            }
        }
        // 鍒楄〃鍖哄煙
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(cardColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(text = "鍒楄〃鏄剧ず", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = titleColor))
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = if (audios.isEmpty()) "" else "鍏?${audios.size} 棣?,
                    style = TextStyle(fontSize = 12.sp, color = hintColor),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(dividerColor))
            if (audios.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = if (scanning) "姝ｅ湪鎵弿鏈湴闊充箰鈥? else "灏氭棤鏈湴闊充箰锛岀偣鍑讳笂鏂规壂鎻忔寜閽坊鍔?,
                        style = TextStyle(fontSize = 13.sp, color = hintColor),
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(audios, key = { it.id }) { audio ->
                        val isCurrent = playback.current?.id == audio.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable {
                                    val index = audios.indexOfFirst { it.id == audio.id }
                                    if (index >= 0) controller.playAll(audios, index)
                                }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = audio.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        color = if (isCurrent) accentColor else titleColor,
                                        fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                    ),
                                )
                                Spacer(Modifier.height(2.dp))
                                BasicText(
                                    text = audio.artist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontSize = 12.sp, color = hintColor),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            BasicText(
                                text = if (isCurrent && playback.isPlaying) "鎾斁涓? else formatDuration(audio.durationMs),
                                style = TextStyle(fontSize = 12.sp, color = if (isCurrent) accentColor else hintColor),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp).height(0.6.dp).background(dividerColor))
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
