package com.miuixmusic.player.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.data.KugouAccountStore
import com.miuixmusic.player.data.KugouApi
import com.miuixmusic.player.data.MyPlaylistStore
import com.miuixmusic.player.player.CloudPlayback
import com.miuixmusic.player.player.PlaybackController
import com.miuixmusic.player.ui.AppIcons
import kotlinx.coroutines.launch

/**
 * 「我的」页云端二级页：收藏 / 歌单 / 歌单详情。
 *
 * 数据来源对齐 md3Music：
 * - 列表：KugouApi.userPlaylists（/v7/get_all_list），成功写 MyPlaylistStore，失败回退缓存；
 * - 歌曲：KugouApi.playlistSongs（/v4/get_list_all_file），分页加载；
 * - 分类：type==1 进收藏页（含 source==2 的收藏专辑），type==0 进歌单页。
 */

/** 歌单歌曲分页大小 */
private const val SONG_PAGE_SIZE = 100

/** 收藏页：云端「收藏的歌单 + 收藏的专辑」（type == 1） */
@Composable
fun MyFavoriteScreen(onBack: () -> Unit) {
    CloudPlaylistPage(
        title = "我的收藏",
        emptyHint = "还没有收藏的歌单或专辑",
        filter = { it.isFavorite },
        onBack = onBack,
    )
}

/** 歌单页：云端自建歌单（type == 0） */
@Composable
fun MyPlaylistScreen(onBack: () -> Unit) {
    CloudPlaylistPage(
        title = "我的歌单",
        emptyHint = "还没有创建歌单",
        filter = { it.isCreated },
        onBack = onBack,
    )
}

@Composable
private fun CloudPlaylistPage(
    title: String,
    emptyHint: String,
    filter: (KugouApi.KugouPlaylist) -> Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF121212) else Color(0xFFF7F7F8)

    var playlists by remember { mutableStateOf<List<KugouApi.KugouPlaylist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf<String?>(null) }
    var fromCache by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<KugouApi.KugouPlaylist?>(null) }

    LaunchedEffect(reloadTick) {
        loading = true
        val result = loadCloudPlaylists(context, title, filter)
        playlists = result.items
        notice = result.notice
        fromCache = result.fromCache
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .statusBarsPadding(),
    ) {
        PageTopBar(title = title, onBack = onBack)
        val current = selected
        if (current != null) {
            PlaylistDetail(
                playlist = current,
                onBackToList = { selected = null },
                modifier = Modifier.weight(1f),
            )
        } else {
            PlaylistListBody(
                playlists = playlists,
                loading = loading,
                notice = notice,
                fromCache = fromCache,
                emptyHint = emptyHint,
                onRetry = { reloadTick += 1 },
                onSelect = { selected = it },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private data class PlaylistLoadResult(
    val items: List<KugouApi.KugouPlaylist>,
    val notice: String? = null,
    val fromCache: Boolean = false,
)

private suspend fun loadCloudPlaylists(
    context: Context,
    title: String,
    filter: (KugouApi.KugouPlaylist) -> Boolean,
): PlaylistLoadResult {
    val userid = KugouAccountStore.userid(context)
    val token = KugouAccountStore.token(context)
    if (userid == null || token == null) {
        return PlaylistLoadResult(emptyList(), "登录酷狗账号后可查看云端$title")
    }
    val cached = MyPlaylistStore.cachedPlaylists(context, userid).filter(filter)
    val remote = runCatching {
        KugouApi.userPlaylists(KugouAccountStore.device(context), userid, token)
    }.getOrNull()
    if (remote == null) {
        return if (cached.isEmpty()) {
            PlaylistLoadResult(emptyList(), "云端${title}加载失败，请检查网络后重试")
        } else {
            PlaylistLoadResult(cached, "云端拉取失败，当前展示上次缓存", fromCache = true)
        }
    }
    MyPlaylistStore.savePlaylists(context, userid, remote)
    return PlaylistLoadResult(remote.filter(filter))
}

@Composable
private fun PageTopBar(title: String, onBack: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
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
            text = title,
            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = titleColor),
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(58.dp))
    }
}

@Composable
private fun PlaylistListBody(
    playlists: List<KugouApi.KugouPlaylist>,
    loading: Boolean,
    notice: String?,
    fromCache: Boolean,
    emptyHint: String,
    onRetry: () -> Unit,
    onSelect: (KugouApi.KugouPlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val bodyColor = if (dark) Color(0xFFB8B8B8) else Color(0xFF6B6B6B)

    if (loading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BasicText(
                text = "正在加载…",
                style = TextStyle(fontSize = 13.sp, color = bodyColor),
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        notice?.let { tip ->
            item {
                NoticeBar(
                    text = tip,
                    showRetry = !fromCache,
                    onRetry = onRetry,
                )
            }
        }
        if (playlists.isEmpty()) {
            item { EmptyBar(text = emptyHint) }
        }
        items(
            items = playlists,
            key = { "${it.id}|${it.listId}|${it.name}" },
        ) { playlist ->
            PlaylistRow(playlist = playlist, onClick = { onSelect(playlist) })
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: KugouApi.KugouPlaylist,
    onClick: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val cardColor = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val itemColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFF8F8F8F) else Color(0xFF8A8F98)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverPlaceholder(size = 44.dp, dark = dark)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = playlist.name,
                style = TextStyle(fontSize = 14.sp, color = itemColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = buildString {
                    append("${playlist.songCount} 首")
                    if (playlist.isFavoriteAlbum) append(" · 专辑")
                },
                style = TextStyle(fontSize = 11.sp, color = bodyColor),
            )
        }
        Spacer(Modifier.width(8.dp))
        Image(
            painter = rememberVectorPainter(AppIcons.ChevronRight),
            contentDescription = null,
            colorFilter = ColorFilter.tint(if (dark) Color(0xFF6E6E6E) else Color(0xFFB4B4B4)),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun PlaylistDetail(
    playlist: KugouApi.KugouPlaylist,
    onBackToList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val cardColor = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val itemColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFF8F8F8F) else Color(0xFF8A8F98)

    var songs by remember(playlist.id, playlist.listId) {
        mutableStateOf<List<KugouApi.KugouSong>>(emptyList())
    }
    var loading by remember(playlist.id, playlist.listId) { mutableStateOf(true) }
    var loadingMore by remember(playlist.id, playlist.listId) { mutableStateOf(false) }
    var endReached by remember(playlist.id, playlist.listId) { mutableStateOf(false) }
    var page by remember(playlist.id, playlist.listId) { mutableIntStateOf(1) }
    var reloadTick by remember(playlist.id, playlist.listId) { mutableIntStateOf(0) }
    var notice by remember(playlist.id, playlist.listId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val controller = remember { PlaybackController.get(context) }
    val playState by controller.state.collectAsState()
    val playError by controller.lastError.collectAsState()

    // 取地址 / 播放失败：Toast 明确告知，不静默失败
    LaunchedEffect(playError) {
        val message = playError ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        controller.clearError()
    }

    /** 点击歌曲：取播放地址交给播放器；失败给出可见提示 */
    fun playSong(song: KugouApi.KugouSong) {
        if (!KugouAccountStore.isLoggedIn(context)) {
            Toast.makeText(context, "请先登录酷狗概念版账号", Toast.LENGTH_SHORT).show()
            return
        }
        if (song.hash.isBlank()) {
            Toast.makeText(context, "该歌曲缺少播放标识，无法在线播放", Toast.LENGTH_SHORT).show()
            return
        }
        val playable = songs.filter { it.hash.isNotBlank() }
        if (playable.isEmpty()) {
            Toast.makeText(context, "该歌单暂无可播放的歌曲", Toast.LENGTH_SHORT).show()
            return
        }
        val startIndex = playable.indexOfFirst { it.hash == song.hash }.coerceAtLeast(0)
        controller.playCloud(CloudPlayback.toQueue(playable), startIndex)
    }

    // 详情内返回：回到歌单列表，而不是退出整个「我的」二级页
    BackHandler { onBackToList() }

    LaunchedEffect(playlist.id, playlist.listId, reloadTick) {
        loading = true
        notice = null
        val userid = KugouAccountStore.userid(context)
        val token = KugouAccountStore.token(context)
        if (userid == null || token == null) {
            notice = "登录酷狗账号后可查看歌单歌曲"
            loading = false
            return@LaunchedEffect
        }
        val list = runCatching {
            KugouApi.playlistSongs(
                device = KugouAccountStore.device(context),
                userid = userid,
                token = token,
                listId = playlist.requestListId,
                page = 1,
                pagesize = SONG_PAGE_SIZE,
            )
        }.getOrNull()
        if (list == null) {
            notice = "歌单歌曲加载失败，请稍后重试"
        } else {
            songs = list
            endReached = list.size < SONG_PAGE_SIZE
            if (list.isEmpty()) notice = "该歌单还没有歌曲"
        }
        page = 1
        loading = false
    }

    fun loadMore() {
        if (loadingMore || endReached) return
        val userid = KugouAccountStore.userid(context) ?: return
        val token = KugouAccountStore.token(context) ?: return
        loadingMore = true
        scope.launch {
            val next = page + 1
            val list = runCatching {
                KugouApi.playlistSongs(
                    device = KugouAccountStore.device(context),
                    userid = userid,
                    token = token,
                    listId = playlist.requestListId,
                    page = next,
                    pagesize = SONG_PAGE_SIZE,
                )
            }.getOrNull()
            if (list == null) {
                Toast.makeText(context, "加载更多失败，请稍后重试", Toast.LENGTH_SHORT).show()
            } else {
                songs = songs + list
                page = next
                endReached = list.size < SONG_PAGE_SIZE
            }
            loadingMore = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = playlist.name,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = itemColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            BasicText(
                text = "${playlist.songCount} 首",
                style = TextStyle(fontSize = 11.sp, color = bodyColor),
            )
        }

        val noticeText = notice
        when {
            loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = "正在加载歌曲…",
                        style = TextStyle(fontSize = 13.sp, color = bodyColor),
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (noticeText != null) {
                        item {
                            NoticeBar(
                                text = noticeText,
                                showRetry = true,
                                onRetry = { reloadTick += 1 },
                            )
                        }
                    }
                    items(songs) { song ->
                        val playingThis = playState.current?.isCloud == true &&
                            playState.current?.hash == song.hash
                        SongRow(
                            song = song,
                            cardColor = cardColor,
                            isCurrent = playingThis,
                            isPlaying = playingThis && playState.isPlaying,
                            onClick = { playSong(song) },
                        )
                    }
                    if (songs.isNotEmpty() && !endReached) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText(
                                    text = if (loadingMore) "正在加载…" else "加载更多",
                                    style = TextStyle(fontSize = 12.sp, color = bodyColor),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { loadMore() }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SongRow(
    song: KugouApi.KugouSong,
    cardColor: Color,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    onClick: () -> Unit = {},
) {
    val dark = isSystemInDarkTheme()
    val accentColor = if (dark) Color(0xFF3ED0AB) else Color(0xFF26A98B)
    val itemColor = if (isCurrent) accentColor else if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFF8F8F8F) else Color(0xFF8A8F98)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = song.name,
                style = TextStyle(fontSize = 13.sp, color = itemColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = buildString {
                    append(song.artist)
                    if (song.durationSec > 0) append(" · ${formatDuration(song.durationSec)}")
                },
                style = TextStyle(fontSize = 11.sp, color = bodyColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Spacer(Modifier.width(8.dp))
            BasicText(
                text = if (isPlaying) "正在播放" else "已暂停",
                style = TextStyle(fontSize = 11.sp, color = accentColor),
            )
        }
    }
}

@Composable
private fun NoticeBar(
    text: String,
    showRetry: Boolean,
    onRetry: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val bodyColor = if (dark) Color(0xFFB8B8B8) else Color(0xFF6B6B6B)
    val cardColor = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val accentColor = if (dark) Color(0xFF5B9BFF) else Color(0xFF2F6BFF)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = text,
            style = TextStyle(fontSize = 12.sp, color = bodyColor),
            modifier = Modifier.weight(1f),
        )
        if (showRetry) {
            Spacer(Modifier.width(10.dp))
            BasicText(
                text = "重试",
                style = TextStyle(fontSize = 12.sp, color = accentColor),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onRetry() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun EmptyBar(text: String) {
    val dark = isSystemInDarkTheme()
    val bodyColor = if (dark) Color(0xFF8F8F8F) else Color(0xFF8A8F98)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 60.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(fontSize = 13.sp, color = bodyColor),
        )
    }
}

@Composable
private fun CoverPlaceholder(size: Dp, dark: Boolean) {
    val placeholderColor = if (dark) Color(0xFF2A2A2A) else Color(0xFFE4E7EB)
    val iconColor = if (dark) Color(0xFF6E6E6E) else Color(0xFFA3A9B3)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(placeholderColor),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = rememberVectorPainter(AppIcons.MusicNote),
            contentDescription = null,
            colorFilter = ColorFilter.tint(iconColor),
            modifier = Modifier.size(size * 0.45f),
        )
    }
}

/** 秒数格式化为 m:ss */
private fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val minute = safe / 60
    val second = safe % 60
    return "$minute:${second.toString().padStart(2, '0')}"
}
