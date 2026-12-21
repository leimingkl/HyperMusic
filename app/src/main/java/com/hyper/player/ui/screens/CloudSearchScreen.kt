package com.hyper.player.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyper.player.data.KugouAccountStore
import com.hyper.player.data.KugouApi
import com.hyper.player.player.CloudPlayback
import com.hyper.player.player.PlaybackController
import com.hyper.player.ui.AppIcons
import com.hyper.player.ui.components.RemoteCover
import com.hyper.player.ui.theme.HyperOs4
import kotlinx.coroutines.launch

/** 单页搜索结果数量，与云端 /song_search_v2 默认 pagesize 对齐 */
private const val SEARCH_PAGE_SIZE = 30

/**
 * 云端搜索结果页（发现页搜索入口进入）。
 *
 * 复用发现页云队列播放链路：点击任意结果即用整页结果作为队列播放，
 * 首页结果首屏即完整可播，后续可「加载更多」按分页追加。
 * 与本地音乐页的搜索状态完全独立，互不影响。
 */
@Composable
fun CloudSearchScreen(
    innerPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    val controller = remember { PlaybackController.get(context) }
    val playback by controller.state.collectAsState()

    var keyword by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<KugouApi.KugouSong>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    suspend fun load(pageToLoad: Int, append: Boolean) {
        val query = submitted.trim()
        if (query.isEmpty()) return
        if (append) loadingMore = true else loading = true
        failed = false
        val device = KugouAccountStore.device(context)
        val songs = runCatching { KugouApi.searchSongs(device, query, pageToLoad, SEARCH_PAGE_SIZE) }.getOrNull()
        if (songs == null) {
            // 返回 null 只代表请求失败（网络异常 / 上游风控），与「有响应但零命中」严格区分：
            // 首屏失败展示可重试的错误卡片；加载更多失败只轻提示，不打断已有结果。
            failed = true
            if (append) {
                Toast.makeText(context, "加载更多失败，请检查网络后重试", Toast.LENGTH_SHORT).show()
            }
        } else {
            results = if (append) results + songs else songs
            page = pageToLoad
            endReached = songs.size < SEARCH_PAGE_SIZE
        }
        if (append) loadingMore = false else loading = false
    }

    // 只在用户真正提交关键词时检索，避免输入过程中频繁打接口
    LaunchedEffect(submitted) {
        if (submitted.isNotBlank()) {
            results = emptyList()
            endReached = false
            load(1, append = false)
        }
    }

    fun submit() {
        val query = keyword.trim()
        if (query.isEmpty()) {
            Toast.makeText(context, "请输入搜索关键词", Toast.LENGTH_SHORT).show()
            return
        }
        if (query == submitted) {
            scope.launch {
                results = emptyList()
                endReached = false
                load(1, append = false)
            }
        } else {
            submitted = query
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HyperOs4.background(dark))
            .padding(innerPadding),
    ) {
        // 返回 + 搜索输入
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = HyperOs4.ScreenPaddingH, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = rememberVectorPainter(AppIcons.Back),
                contentDescription = "返回",
                colorFilter = ColorFilter.tint(HyperOs4.title(dark)),
                modifier = Modifier
                    .size(24.dp)
                    .clickable { onBack() },
            )
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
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
                    onValueChange = { keyword = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.sp, color = HyperOs4.bodyStrong(dark)),
                    cursorBrush = SolidColor(HyperOs4.accent(dark)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    decorationBox = { innerTextField ->
                        Box {
                            if (keyword.isEmpty()) {
                                BasicText(
                                    text = "搜索歌曲、歌手",
                                    style = HyperOs4.itemSubtitle(dark),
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
                            .clickable { keyword = "" },
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            BasicText(
                text = "搜索",
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = HyperOs4.accent(dark),
                ),
                modifier = Modifier.clickable { submit() },
            )
        }

        when {
            submitted.isBlank() -> SearchStateCard(
                title = "搜索云端歌曲",
                subtitle = "输入歌名或歌手，回车即可搜索",
                actionText = null,
                dark = dark,
                onAction = {},
            )

            loading -> SearchStateCard(
                title = "正在搜索",
                subtitle = "关键词：${submitted}",
                actionText = null,
                dark = dark,
                onAction = {},
            )

            failed && results.isEmpty() -> SearchStateCard(
                title = "网络异常，搜索失败",
                subtitle = "未能连上云端搜索服务，请检查网络后重试",
                actionText = "重试",
                dark = dark,
                onAction = { scope.launch { load(1, append = false) } },
            )

            results.isEmpty() -> SearchStateCard(
                title = "没有找到相关歌曲",
                subtitle = "换个关键词试试，如「${submitted}」的歌手名",
                actionText = null,
                dark = dark,
                onAction = {},
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = HyperOs4.ScreenPaddingH,
                    end = HyperOs4.ScreenPaddingH,
                    bottom = 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item(key = "searchSummary") {
                    BasicText(
                        text = "「${submitted}」共 ${results.size} 首",
                        style = HyperOs4.pageSubtitle(dark),
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                itemsIndexed(
                    results,
                    key = { index, song -> "cloud_${index}_${song.hash}" },
                ) { index, song ->
                    val current = playback.current
                    CloudSearchRow(
                        title = song.name,
                        artist = song.artist,
                        subtitle = song.album.ifBlank { null },
                        coverUrl = song.cover,
                        tailText = formatSearchDuration(song.durationSec * 1000L),
                        highlight = current?.isCloud == true &&
                            song.hash.isNotBlank() && current.hash == song.hash,
                        dark = dark,
                        onClick = {
                            controller.playCloud(CloudPlayback.toQueue(results), index)
                        },
                    )
                }
                item(key = "searchMore") {
                    if (endReached) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(text = "已经到底了", style = HyperOs4.itemSubtitle(dark))
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                                .clickable {
                                    if (!loadingMore) {
                                        scope.launch { load(page + 1, append = true) }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = if (loadingMore) "加载中…" else "加载更多",
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = HyperOs4.accent(dark),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 搜索结果行：封面 + 歌名 + 歌手/专辑 + 时长 */
@Composable
private fun CloudSearchRow(
    title: String,
    artist: String,
    subtitle: String?,
    coverUrl: String?,
    tailText: String,
    highlight: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HyperOs4.RowHeight)
            .clip(HyperOs4.InnerShape)
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteCover(
            url = coverUrl,
            modifier = Modifier.size(40.dp),
            cornerRadius = 10.dp,
            iconSize = 16.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = HyperOs4.itemTitle(dark).copy(
                    color = if (highlight) HyperOs4.accent(dark) else HyperOs4.title(dark),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val rowSubtitle = searchRowSubtitle(artist, subtitle)
            if (rowSubtitle != null) {
                Spacer(Modifier.height(2.dp))
                BasicText(
                    text = rowSubtitle,
                    style = HyperOs4.itemSubtitle(dark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        BasicText(text = tailText, style = HyperOs4.caption(dark))
    }
}

/** 副标题：歌手优先，专辑作为补充信息跟在后面 */
private fun searchRowSubtitle(artist: String, subtitle: String?): String? {
    val parts = mutableListOf<String>()
    if (artist.isNotBlank() && artist != "未知歌手") parts.add(artist)
    if (!subtitle.isNullOrBlank()) parts.add(subtitle)
    return if (parts.isEmpty()) null else parts.joinToString(" · ")
}

/** 搜索页状态提示卡片 */
@Composable
private fun SearchStateCard(
    title: String,
    subtitle: String,
    actionText: String?,
    dark: Boolean,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HyperOs4.ScreenPaddingH, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = title,
            style = TextStyle(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = HyperOs4.title(dark),
            ),
        )
        Spacer(Modifier.height(6.dp))
        BasicText(
            text = subtitle,
            style = HyperOs4.itemSubtitle(dark),
        )
        if (actionText != null) {
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .clip(HyperOs4.PillShape)
                    .background(HyperOs4.card(dark))
                    .clickable { onAction() }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = actionText,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = HyperOs4.accent(dark),
                    ),
                )
            }
        }
    }
}

/** 毫秒时长格式化为 mm:ss */
private fun formatSearchDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1000L
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "${minutes}:${if (seconds < 10) "0${seconds}" else seconds.toString()}"
}
