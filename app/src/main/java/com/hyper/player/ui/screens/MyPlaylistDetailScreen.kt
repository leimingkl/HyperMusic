package com.hyper.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyper.player.data.AppSettings
import com.hyper.player.data.KugouAccountStore
import com.hyper.player.data.KugouApi
import com.hyper.player.player.CloudPlayback
import com.hyper.player.player.PlaybackController
import com.hyper.player.ui.AppIcons
import com.hyper.player.ui.components.RemoteCover
import com.hyper.player.ui.components.SegmentedControl
import com.hyper.player.ui.components.SettingsNote
import com.hyper.player.ui.theme.HyperOs4
import java.text.Collator
import java.util.Locale

/** 排序方式：0 默认顺序（接口原始顺序）/ 1 歌名 / 2 歌手 / 3 时长 */
internal const val PLAYLIST_SORT_DEFAULT = 0
internal const val PLAYLIST_SORT_NAME = 1
internal const val PLAYLIST_SORT_ARTIST = 2
internal const val PLAYLIST_SORT_DURATION = 3

private val playlistSortOptions = listOf("顺序", "歌名", "歌手", "时长")

/** 中文按拼音排序，英文按字母，数字混排在字母前，符合歌单常见预期 */
private val titleCollator: Collator = Collator.getInstance(Locale.CHINA).apply {
    strength = Collator.PRIMARY
}

/**
 * 二级页：我的歌单曲目。
 *
 * 只接收歌单标识与展示信息（不传整个歌单对象），便于宿主用可保存状态持有路由参数；
 * 曲目在进入页面时按歌单 id 拉一次，切换排序方式只在本地对已解析的歌曲重排，不再请求网络。
 */
@Composable
fun MyPlaylistDetailScreen(
    playlistId: String,
    title: String,
    cover: String?,
    songCount: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = AppSettings.isDark(isSystemInDarkTheme())
    val controller = remember { PlaybackController.get(context) }
    val playback by controller.state.collectAsState()

    var songs by remember(playlistId) { mutableStateOf<List<KugouApi.KugouSong>>(emptyList()) }
    var loading by remember(playlistId) { mutableStateOf(true) }
    var failed by remember(playlistId) { mutableStateOf(false) }
    var reload by remember(playlistId) { mutableIntStateOf(0) }
    var sortIndex by remember(playlistId) { mutableIntStateOf(PLAYLIST_SORT_DEFAULT) }

    // 曲目只在进入页面或手动重试时请求一次
    LaunchedEffect(playlistId, reload) {
        val uid = KugouAccountStore.userid(context)
        val token = KugouAccountStore.token(context)
        if (uid == null || token == null) {
            loading = false
            failed = true
            return@LaunchedEffect
        }
        loading = true
        failed = false
        val result = runCatching {
            KugouApi.playlistSongs(
                KugouAccountStore.device(context),
                uid,
                token,
                playlistId,
            )
        }.getOrNull()
        loading = false
        if (result == null) {
            failed = true
        } else {
            songs = result
        }
    }

    // 排序在本地完成：仅对已解析歌曲重排，不触发任何网络请求
    val ordered = remember(songs, sortIndex) {
        when (sortIndex) {
            PLAYLIST_SORT_NAME -> songs.sortedWith(Comparator { a, b ->
                titleCollator.compare(a.name, b.name)
            })

            PLAYLIST_SORT_ARTIST -> songs.sortedWith(Comparator { a, b ->
                val left = titleCollator.compare(a.artist.ifBlank { "未知歌手" }, b.artist.ifBlank { "未知歌手" })
                if (left != 0) left else titleCollator.compare(a.name, b.name)
            })

            PLAYLIST_SORT_DURATION -> songs.sortedWith(Comparator { a, b ->
                a.durationSec.compareTo(b.durationSec)
            })

            else -> songs
        }
    }

    val playingHash = playback.current?.takeIf { it.isCloud }?.hash
    val countText = when {
        loading -> "加载中…"
        songs.isNotEmpty() -> "${songs.size} 首"
        songCount > 0 -> "${songCount} 首"
        else -> "暂无曲目"
    }

    SettingsPageScaffold(
        title = title.ifBlank { "我的歌单" },
        dark = dark,
        onBack = onBack,
        modifier = modifier,
    ) {
        PlaylistHeaderCard(
            title = title.ifBlank { "我的歌单" },
            cover = cover,
            countText = countText,
            dark = dark,
        )

        SettingGroup(dark = dark, title = "排序方式") {
            SettingCard(dark = dark) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(HyperOs4.CardPaddingH),
                ) {
                    SegmentedControl(
                        options = playlistSortOptions,
                        selectedIndex = sortIndex,
                        dark = dark,
                        onSelected = { index -> sortIndex = index },
                    )
                    Spacer(Modifier.height(8.dp))
                    BasicText(
                        text = "排序只在本地对已加载曲目重排，不会重新请求歌单数据。",
                        style = HyperOs4.caption(dark),
                    )
                }
            }
        }

        SettingGroup(dark = dark, title = "曲目") {
            SettingCard(dark = dark) {
                when {
                    loading -> PlaylistHint(text = "曲目加载中…", dark = dark)

                    failed -> PlaylistHint(
                        text = "曲目加载失败，点击重试",
                        dark = dark,
                        onClick = {
                            reload += 1
                        },
                    )

                    ordered.isEmpty() -> PlaylistHint(text = "该歌单暂无曲目", dark = dark)

                    else -> PlaylistSongList(
                        songs = ordered,
                        playingHash = playingHash,
                        dark = dark,
                        onSongClick = { index ->
                            if (index in ordered.indices) {
                                controller.playCloud(CloudPlayback.toQueue(ordered), index)
                            }
                        },
                    )
                }
            }
        }

        SettingGroup(dark = dark, title = "说明") {
            SettingCard(dark = dark) {
                SettingsNote(
                    text = "歌名与歌手已按云端原始信息纠正：形如「歌手1、歌手2-歌曲名字」的整串标题会拆成歌手与歌名分别展示。点击任意曲目即从该曲开始播放，当前播放曲目高亮显示。",
                    dark = dark,
                )
            }
        }
    }
}

/** 歌单信息卡：封面 + 歌单名 + 曲目数 */
@Composable
private fun PlaylistHeaderCard(
    title: String,
    cover: String?,
    countText: String,
    dark: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HyperOs4.CardShape)
            .background(HyperOs4.cardSubtle(dark))
            .padding(horizontal = HyperOs4.CardPaddingH, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteCover(
            url = cover,
            modifier = Modifier.size(52.dp),
            cornerRadius = 14.dp,
            iconSize = 20.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = HyperOs4.title(dark),
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = countText,
                style = HyperOs4.itemSubtitle(dark),
                maxLines = 1,
            )
        }
    }
}

/** 曲目列表：序号或播放态 + 歌名 + 歌手 + 时长 */
@Composable
private fun PlaylistSongList(
    songs: List<KugouApi.KugouSong>,
    playingHash: String?,
    dark: Boolean,
    onSongClick: (Int) -> Unit,
) {
    Column {
        songs.forEachIndexed { index, song ->
            val current = playingHash != null && playingHash == song.hash
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clickable { onSongClick(index) }
                    .padding(horizontal = HyperOs4.CardPaddingH),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                    if (current) {
                        Image(
                            painter = rememberVectorPainter(AppIcons.MusicNote),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(HyperOs4.accent(dark)),
                            modifier = Modifier.size(13.dp),
                        )
                    } else {
                        BasicText(
                            text = (index + 1).toString(),
                            style = TextStyle(fontSize = 11.sp, color = HyperOs4.hint(dark)),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = song.name,
                        style = TextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            color = if (current) HyperOs4.accent(dark) else HyperOs4.title(dark),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        text = song.artist.ifBlank { "未知歌手" },
                        style = HyperOs4.itemSubtitle(dark),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                BasicText(
                    text = formatPlaylistDuration(song.durationSec),
                    style = TextStyle(fontSize = 11.sp, color = HyperOs4.hint(dark)),
                )
            }
            if (index != songs.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = HyperOs4.CardPaddingH + 32.dp, end = HyperOs4.CardPaddingH)
                        .height(0.6.dp)
                        .background(HyperOs4.dividerSubtle(dark)),
                )
            }
        }
    }
}

/** 加载中 / 失败 / 空列表提示 */
@Composable
private fun PlaylistHint(
    text: String,
    dark: Boolean,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = HyperOs4.CardPaddingH, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = text,
            style = HyperOs4.itemSubtitle(dark),
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            BasicText(
                text = "重试",
                style = TextStyle(fontSize = 12.sp, color = HyperOs4.accentBlue(dark)),
            )
        }
    }
}

/** 秒数格式化为 m:ss */
private fun formatPlaylistDuration(seconds: Int): String {
    if (seconds <= 0) return "--:--"
    val m = seconds / 60
    val s = seconds % 60
    return "${m}:${if (s < 10) "0${s}" else s.toString()}"
}
