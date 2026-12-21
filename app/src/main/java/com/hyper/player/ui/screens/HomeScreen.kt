package com.hyper.player.ui.screens

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyper.player.data.CloudDiscoveryRepository
import com.hyper.player.data.KugouAccountStore
import com.hyper.player.data.KugouApi
import com.hyper.player.data.LocalAudio
import com.hyper.player.data.LocalAudioStore
import com.hyper.player.player.CloudPlayback
import com.hyper.player.player.PlaybackController
import com.hyper.player.ui.AppIcons
import com.hyper.player.ui.components.AvatarArt
import com.hyper.player.ui.components.PullRefreshIndicator
import com.hyper.player.ui.components.RemoteCover
import com.hyper.player.ui.components.rememberPullRefresh
import com.hyper.player.ui.theme.HyperOs4
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * 进程内发现页缓存。
 *
 * 冷启动 / 进程重建后 [loaded] 为 false，首次进入发现页会真正请求云端；
 * 之后切换 tab 再回来、或从后台返回（进程未重建）都直接复用缓存，不再重复刷新。
 */
private object DiscoveryCache {
    var feed: CloudDiscoveryRepository.Feed? = null
    var localAudios: List<LocalAudio> = emptyList()
    var queue: List<LocalAudio> = emptyList()
    var loaded = false
}

/**
 * 发现页（首页），HyperOS 4 风格。
 *
 * 数据全部来自 [CloudDiscoveryRepository]：推荐歌曲（home.rs）、新歌速递（top.rs）、
 * 榜单目录（rank.rs）、推荐卡片族（discovery_card.rs）。
 * 页面结构：问候 + 每日推荐 / 私人雷达双卡 + 榜单横滑 + 推荐卡片组 + 为你推荐列表。
 * 云端为空或失败时回退本地扫描结果，并保留空态 / 失败态提示与重试入口。
 */
@Composable
fun HomeScreen(innerPadding: PaddingValues) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    val controller = remember { PlaybackController.get(context) }
    val playback by controller.state.collectAsState()

    var nickname by remember { mutableStateOf<String?>(null) }
    var avatarUrl by remember { mutableStateOf<String?>(null) }

    var feed by remember { mutableStateOf<CloudDiscoveryRepository.Feed?>(DiscoveryCache.feed) }
    var loading by remember { mutableStateOf(!DiscoveryCache.loaded) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    // 云端为空时用于兜底的本地歌曲
    var localAudios by remember { mutableStateOf<List<LocalAudio>>(DiscoveryCache.localAudios) }
    // 双卡「播放全部」使用的队列：优先云端推荐，其次新歌，最后本地
    var queue by remember { mutableStateOf<List<LocalAudio>>(DiscoveryCache.queue) }
    var playingRankId by remember { mutableStateOf<Int?>(null) }

    // 发现页搜索：true 时整页切换为云端搜索结果页（与本地音乐页搜索状态完全独立）
    var searchActive by remember { mutableStateOf(false) }
    // 下拉刷新态与首屏加载态分离：刷新时保留当前内容，只在顶部显示提示条
    var refreshing by remember { mutableStateOf(false) }
    val pullRefresh = rememberPullRefresh {
        refreshing = true
        reload += 1
    }

    LaunchedEffect(reload) {
        val uid = KugouAccountStore.userid(context)
        nickname = if (KugouAccountStore.isLoggedIn(context) && uid != null) {
            KugouAccountStore.nickname(context)?.takeIf { it.isNotBlank() }
                ?: "酷狗用户 ${uid.takeLast(4)}"
        } else {
            null
        }
        avatarUrl = KugouAccountStore.avatar(context)

        // 冷启动 / 进程重建后首次进入才联网刷新；从后台返回、切换 tab 回来直接复用进程缓存
        if (reload == 0 && DiscoveryCache.loaded) {
            loading = false
            refreshing = false
            pullRefresh.reset()
            return@LaunchedEffect
        }

        loading = true
        failed = false

        val result = runCatching { CloudDiscoveryRepository.load(context, withCards = true) }.getOrNull()
        feed = result
        failed = result == null
        localAudios = LocalAudioStore.load(context)
        val cloud = result?.recommend.orEmpty().ifEmpty { result?.newSongs.orEmpty() }
        queue = if (cloud.isNotEmpty()) CloudPlayback.toQueue(cloud) else localAudios
        loading = false
        refreshing = false
        pullRefresh.reset()

        // 只缓存成功结果，失败时下次进入仍会重试
        if (result != null) {
            DiscoveryCache.feed = result
            DiscoveryCache.localAudios = localAudios
            DiscoveryCache.queue = queue
            DiscoveryCache.loaded = true
        }
    }

    // 账号头像在启动时的资料刷新里异步落库，订阅变化避免首帧读空后一直停在占位图
    LaunchedEffect(Unit) {
        KugouAccountStore.avatarState(context).collect { latest ->
            avatarUrl = latest ?: KugouAccountStore.avatar(context)
        }
    }

    // 云端搜索：整页切到结果页，返回后回到发现页原内容（搜索词与结果不跨页泄漏）
    if (searchActive) {
        CloudSearchScreen(
            innerPadding = innerPadding,
            onBack = { searchActive = false },
        )
        return
    }

    val safeFeed = feed
    val recommend = safeFeed?.recommend.orEmpty()
    val newSongs = safeFeed?.newSongs.orEmpty()
    val ranks = safeFeed?.ranks.orEmpty()
    val cards = safeFeed?.cards.orEmpty()
    val cloudEmpty = recommend.isEmpty() && newSongs.isEmpty() && ranks.isEmpty() && cards.isEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HyperOs4.background(dark))
            .padding(innerPadding)
            .nestedScroll(pullRefresh),
        contentPadding = PaddingValues(
            start = HyperOs4.ScreenPaddingH,
            end = HyperOs4.ScreenPaddingH,
            top = HyperOs4.ScreenPaddingTop,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 下拉刷新提示条：高度随下拉位移增长，松手过阈值即刷新
        item(key = "pullRefresh") {
            PullRefreshIndicator(
                pull = pullRefresh.pull,
                refreshing = refreshing,
                armed = pullRefresh.armed,
                dark = dark,
            )
        }

        // 顶部问候
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = greetingText(),
                        style = HyperOs4.pageTitle(dark),
                    )
                    Spacer(Modifier.height(6.dp))
                    BasicText(
                        text = nickname ?: "未登录 · 点击我的完成登录",
                        style = HyperOs4.pageSubtitle(dark),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                AvatarArt(
                    url = avatarUrl,
                    modifier = Modifier.size(40.dp),
                    iconSize = 20.dp,
                    background = HyperOs4.placeholder(dark),
                    iconTint = HyperOs4.body(dark),
                )
            }
        }

        // 搜索入口：点击进入云端搜索结果页，本页只提供入口，搜索态由结果页自己维护
        item(key = "searchEntry") {
            HomeSearchEntry(dark = dark, onClick = { searchActive = true })
        }

        // 每日推荐 / 私人雷达
        item(key = "topCards") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeRecommendCard(
                    title = "每日推荐",
                    subtitle = recommend.firstOrNull()?.name ?: (localAudios.firstOrNull()?.title ?: "暂无推荐"),
                    hint = if (queue.isEmpty()) "去本地音乐扫描" else "为你精选 ${queue.size} 首",
                    darkBrush = HyperOs4.recommendBrush(),
                    onClick = {
                        if (queue.isNotEmpty()) {
                            controller.playAll(queue, 0)
                        } else {
                            Toast.makeText(context, "暂无可播放曲目", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                HomeRecommendCard(
                    title = "私人雷达",
                    subtitle = newSongs.firstOrNull()?.name ?: "根据你的收藏生成",
                    hint = "随机播放",
                    darkBrush = HyperOs4.radarBrush(),
                    onClick = {
                        if (queue.isNotEmpty()) {
                            controller.playAll(queue.shuffled(), 0)
                        } else {
                            Toast.makeText(context, "暂无可播放曲目", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 加载 / 失败提示
        if (loading) {
            item(key = "loading") {
                StateCard(text = "正在拉取云端推荐…", dark = dark)
            }
        } else if (failed) {
            item(key = "failed") {
                StateCard(
                    text = "云端推荐加载失败，当前展示本地内容",
                    actionText = "重试",
                    dark = dark,
                    onAction = { reload += 1 },
                )
            }
        }

        // 榜单
        if (ranks.isNotEmpty()) {
            item(key = "rankTitle") {
                SectionHeader(title = "排行榜", subtitle = "实时更新的官方榜单", dark = dark)
            }
            item(key = "rankList") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(ranks, key = { index, rank -> "rank_${rank.rankId}_$index" }) { _, rank ->
                        RankCard(
                            rank = rank,
                            loading = playingRankId == rank.rankId,
                            dark = dark,
                            onClick = {
                                if (playingRankId != null) return@RankCard
                                if (rank.rankId <= 0) {
                                    Toast.makeText(context, "该榜单暂不可播放", Toast.LENGTH_SHORT).show()
                                } else {
                                    playingRankId = rank.rankId
                                    scope.launch {
                                        val songs = runCatching {
                                            KugouApi.rankSongs(
                                                KugouAccountStore.device(context),
                                                KugouAccountStore.userid(context).orEmpty(),
                                                KugouAccountStore.token(context).orEmpty(),
                                                rank.rankId,
                                            )
                                        }.getOrNull()
                                        playingRankId = null
                                        if (songs.isNullOrEmpty()) {
                                            Toast.makeText(context, "榜单加载失败，请稍后重试", Toast.LENGTH_SHORT).show()
                                        } else {
                                            controller.playCloud(CloudPlayback.toQueue(songs), 0)
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        // 推荐卡片族
        cards.forEach { card ->
            if (card.songs.isNotEmpty()) {
                item(key = "cardTitle_${card.cardId}") {
                    SectionHeader(title = card.module, subtitle = "编辑精选", dark = dark)
                }
                item(key = "cardRow_${card.cardId}") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(
                            card.songs.take(10),
                            key = { index, song -> "card_${card.cardId}_${index}_${song.hash}" },
                        ) { _, song ->
                            SongTile(
                                song = song,
                                dark = dark,
                                onClick = {
                                    val songs = card.songs
                                    val index = songs.indexOf(song).coerceAtLeast(0)
                                    controller.playCloud(CloudPlayback.toQueue(songs), index)
                                },
                            )
                        }
                    }
                }
            }
        }

        // 为你推荐
        val listSongs = when {
            recommend.isNotEmpty() -> recommend
            newSongs.isNotEmpty() -> newSongs
            else -> emptyList()
        }
        item(key = "recommendTitle") {
            SectionHeader(
                title = "为你推荐",
                subtitle = if (listSongs.isEmpty()) "云端暂无数据，展示本地歌曲" else "根据你的收听习惯生成",
                dark = dark,
            )
        }

        if (cloudEmpty) {
            itemsIndexed(
                localAudios.take(30),
                key = { index, audio -> "local_${index}_${audio.id}" },
            ) { _, audio ->
                SongRow(
                    title = audio.title,
                    artist = audio.artist,
                    coverUrl = audio.coverUrl,
                    tailText = if (playback.current?.id == audio.id && playback.isPlaying) {
                        "播放中"
                    } else {
                        formatDuration(audio.durationMs)
                    },
                    highlight = playback.current?.id == audio.id,
                    dark = dark,
                    onClick = {
                        val index = localAudios.indexOfFirst { it.id == audio.id }
                        controller.playAll(localAudios, if (index >= 0) index else 0)
                    },
                )
            }
        } else {
            itemsIndexed(
                listSongs.take(30),
                key = { index, song -> "rec_${index}_${song.hash}" },
            ) { index, song ->
                val playingSong = playback.current
                SongRow(
                    title = song.name,
                    artist = song.artist,
                    coverUrl = song.cover,
                    tailText = formatDuration(song.durationSec * 1000L),
                    highlight = playingSong?.isCloud == true && playingSong.hash == song.hash && song.hash.isNotBlank(),
                    dark = dark,
                    onClick = {
                        controller.playCloud(CloudPlayback.toQueue(listSongs), index)
                    },
                )
            }
        }
    }
}

/** 区块标题：主标题 + 说明 */
@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    dark: Boolean,
) {
    Column {
        BasicText(
            text = title,
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = HyperOs4.title(dark)),
        )
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = subtitle,
            style = HyperOs4.caption(dark),
        )
    }
}

/** 状态提示卡（加载 / 失败） */
@Composable
private fun StateCard(
    text: String,
    dark: Boolean,
    actionText: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HyperOs4.ItemShape)
            .background(HyperOs4.cardSubtle(dark))
            .clickable(enabled = actionText != null) { onAction() }
            .padding(horizontal = HyperOs4.CardPaddingH, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = text,
            style = HyperOs4.itemSubtitle(dark),
            modifier = Modifier.weight(1f),
        )
        if (actionText != null) {
            Spacer(Modifier.width(10.dp))
            BasicText(
                text = actionText,
                style = TextStyle(fontSize = 12.sp, color = HyperOs4.accentBlue(dark)),
            )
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(132.dp)
            .clip(HyperOs4.CardShape)
            .background(darkBrush)
            .clickable { onClick() }
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(
            text = title,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = HyperOs4.onBrushTitle),
        )
        Column {
            BasicText(
                text = subtitle,
                style = TextStyle(fontSize = 12.sp, color = HyperOs4.onBrushBody),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            BasicText(
                text = hint,
                style = TextStyle(fontSize = 11.sp, color = HyperOs4.onBrushHint),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 榜单卡：封面 + 榜单名 + 曲目数，点击加载并播放 */
@Composable
private fun RankCard(
    rank: KugouApi.CloudRank,
    loading: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(104.dp)
            .clip(HyperOs4.CardShape)
            .clickable { onClick() },
    ) {
        RemoteCover(
            url = rank.cover,
            modifier = Modifier.size(104.dp),
            cornerRadius = 14.dp,
        )
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = rank.rankName,
            style = TextStyle(fontSize = 13.sp, color = HyperOs4.title(dark)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        BasicText(
            text = if (loading) "加载中…" else "${rank.songCount} 首",
            style = HyperOs4.caption(dark),
            maxLines = 1,
        )
    }
}

/** 卡片族里的歌曲方块：封面 + 曲名 + 歌手 */
@Composable
private fun SongTile(
    song: KugouApi.KugouSong,
    dark: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(108.dp)
            .clip(HyperOs4.CardShape)
            .clickable { onClick() },
    ) {
        RemoteCover(
            url = song.cover,
            modifier = Modifier.size(108.dp),
            cornerRadius = 14.dp,
        )
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = song.name,
            style = TextStyle(fontSize = 13.sp, color = HyperOs4.title(dark)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        BasicText(
            text = song.artist,
            style = HyperOs4.caption(dark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 列表行：封面 + 曲名 + 歌手 + 尾部时长/状态 */
@Composable
private fun SongRow(
    title: String,
    artist: String,
    coverUrl: String?,
    tailText: String,
    highlight: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(HyperOs4.ItemShape)
            .background(HyperOs4.cardSubtle(dark))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteCover(
            url = coverUrl,
            modifier = Modifier.size(44.dp),
            cornerRadius = 10.dp,
            iconSize = 18.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (highlight) HyperOs4.accent(dark) else HyperOs4.title(dark),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = artist.ifBlank { "未知歌手" },
                style = HyperOs4.caption(dark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        BasicText(
            text = tailText,
            style = HyperOs4.caption(dark),
        )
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

/** 发现页顶部搜索入口：柔光玻璃胶囊，点击整页切到云端搜索结果页 */
@Composable
private fun HomeSearchEntry(dark: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(HyperOs4.PillShape)
            .background(HyperOs4.glassField(dark))
            .border(0.8.dp, HyperOs4.glassBorder(dark), HyperOs4.PillShape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = rememberVectorPainter(AppIcons.Search),
            contentDescription = "搜索",
            colorFilter = ColorFilter.tint(HyperOs4.hint(dark)),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        BasicText(
            text = "搜索歌曲、歌手",
            style = HyperOs4.itemSubtitle(dark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
