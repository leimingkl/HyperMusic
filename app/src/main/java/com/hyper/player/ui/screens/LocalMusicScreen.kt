package com.hyper.player.ui.screens

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyper.player.data.LocalAudio
import com.hyper.player.data.LocalAudioScanner
import com.hyper.player.data.LocalAudioStore
import com.hyper.player.player.PlaybackController
import com.hyper.player.ui.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hyper.player.ui.theme.HyperOs4

/** 本地音乐页：扫描 + 结果持久化 + 点击播放 */
@Composable
fun LocalMusicScreen(innerPadding: PaddingValues) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { PlaybackController.get(context) }
    val playback by controller.state.collectAsState()

    var granted by remember { mutableStateOf(LocalAudioScanner.hasPermission(context)) }
    var scanning by remember { mutableStateOf(false) }
    var audios by remember { mutableStateOf<List<LocalAudio>>(emptyList()) }
    // 本地独立搜索：只过滤本机曲库，与发现页的云端搜索状态完全分离
    var keyword by remember { mutableStateOf("") }

    // 启动时从存储恢复上次扫描结果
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

    val filtered = if (keyword.isBlank()) {
        audios
    } else {
        audios.filter { audio ->
            audio.title.contains(keyword, ignoreCase = true) ||
                audio.artist.contains(keyword, ignoreCase = true) ||
                audio.album.contains(keyword, ignoreCase = true)
        }
    }

    val dark = isSystemInDarkTheme()
    val cardColor = HyperOs4.cardSubtle(dark)
    val titleColor = HyperOs4.title(dark)
    val bodyColor = HyperOs4.bodyStrong(dark)
    val hintColor = HyperOs4.hint(dark)
    val dividerColor = HyperOs4.dividerSubtle(dark)
    val accentColor = HyperOs4.accent(dark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 扫描区域
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HyperOs4.CardShape)
                .background(cardColor)
                .padding(16.dp),
        ) {
            BasicText(text = "扫描", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = titleColor))
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(text = "点击以添加本地音乐", style = TextStyle(fontSize = 14.sp, color = bodyColor))
                    Spacer(Modifier.height(4.dp))
                    BasicText(
                        text = if (granted) "没找到本地音乐？点击扫描试试" else "需授予本地文件访问权限",
                        style = TextStyle(fontSize = 12.sp, color = hintColor),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(HyperOs4.CardShape)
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
                        text = if (scanning) "扫描中" else "扫描",
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White),
                    )
                }
            }
        }
        // 本地搜索：只过滤本机曲库
        LocalSearchField(
            keyword = keyword,
            dark = dark,
            onKeywordChange = { keyword = it },
        )
        // 列表区域
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(HyperOs4.CardShape)
                .background(cardColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(text = "列表显示", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = titleColor))
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = when {
                        audios.isEmpty() -> ""
                        keyword.isBlank() -> "共 ${audios.size} 首"
                        else -> "匹配 ${filtered.size} / ${audios.size} 首"
                    },
                    style = TextStyle(fontSize = 12.sp, color = hintColor),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(dividerColor))
            if (audios.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = if (scanning) "正在扫描本地音乐…" else "暂无本地音乐，点击上方扫描按钮添加",
                        style = TextStyle(fontSize = 13.sp, color = hintColor),
                    )
                }
            } else if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = "没有匹配的本地音乐",
                        style = TextStyle(fontSize = 13.sp, color = hintColor),
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.id }) { audio ->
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
                                text = if (isCurrent && playback.isPlaying) "播放中" else formatDuration(audio.durationMs),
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

/** 本地音乐页搜索框：仅作用于本地曲库，与发现页云端搜索互不影响 */
@Composable
private fun LocalSearchField(
    keyword: String,
    dark: Boolean,
    onKeywordChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(HyperOs4.PillShape)
            .background(HyperOs4.glassField(dark))
            .border(0.8.dp, HyperOs4.glassBorder(dark), HyperOs4.PillShape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = rememberVectorPainter(AppIcons.Search),
            contentDescription = null,
            colorFilter = ColorFilter.tint(HyperOs4.hint(dark)),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = keyword,
            onValueChange = onKeywordChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = HyperOs4.bodyStrong(dark)),
            cursorBrush = SolidColor(HyperOs4.accent(dark)),
            decorationBox = { innerTextField ->
                Box {
                    if (keyword.isEmpty()) {
                        BasicText(
                            text = "搜索本地歌曲、歌手",
                            style = TextStyle(fontSize = 13.sp, color = HyperOs4.hint(dark)),
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (keyword.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Image(
                painter = rememberVectorPainter(AppIcons.Close),
                contentDescription = "清空",
                colorFilter = ColorFilter.tint(HyperOs4.hint(dark)),
                modifier = Modifier
                    .size(15.dp)
                    .clickable { onKeywordChange("") },
            )
        }
    }
}
