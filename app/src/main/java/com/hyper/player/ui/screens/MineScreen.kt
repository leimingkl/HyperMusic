package com.hyper.player.ui.screens

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyper.player.data.KugouAccountStore
import com.hyper.player.data.KugouApi
import com.hyper.player.data.MyPlaylistStore
import com.hyper.player.player.CloudPlayback
import com.hyper.player.player.PlaybackController
import com.hyper.player.ui.AppIcons
import com.hyper.player.ui.components.AvatarArt
import com.hyper.player.ui.components.RemoteCover
import com.hyper.player.ui.theme.HyperOs4
import kotlinx.coroutines.launch

/**
 * 我的页（HyperOS 4 设置页样式）。
 *
 * 结构：
 * 1. 账户信息项：主标题固定「酷狗概念版账号」，登录态右侧显示酷狗昵称（取不到回退「酷狗用户 + uid 后四位」），未登录显示「未登录」。
 * 2. 歌单分组：独立卡片，点击卡片原地折叠/展开，折叠态显示歌单数量，展开态直接列出云端歌单，不再跳二级页面。
 * 3. 设置分组：独立卡片，点击进入设置二级页。
 *
 * 本页只做展示与导航，不改动任何数据层逻辑。
 */
@Composable
fun MineScreen(
    innerPadding: PaddingValues,
    onOpenAccount: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    val controller = remember { PlaybackController.get(context) }
    val playback by controller.state.collectAsState()

    var nickname by remember { mutableStateOf<String?>(null) }
    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var signedIn by remember { mutableStateOf(false) }

    var playlists by remember { mutableStateOf<List<KugouApi.KugouPlaylist>>(emptyList()) }
    var playlistNotice by remember { mutableStateOf<String?>(null) }
    var playlistsLoading by remember { mutableStateOf(false) }
    var playlistsExpanded by remember { mutableStateOf(false) }
    var playlistReload by remember { mutableIntStateOf(0) }
    // 歌单展开态：同一时间只展开一个歌单，点击歌单行进入/收起其歌曲列表（不再直接播放）
    var expandedListId by remember { mutableStateOf<String?>(null) }
    var playlistSongs by remember { mutableStateOf<List<KugouApi.KugouSong>>(emptyList()) }
    var songsLoading by remember { mutableStateOf(false) }
    var songsFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val uid = KugouAccountStore.userid(context)
        val logged = KugouAccountStore.isLoggedIn(context) && !uid.isNullOrBlank()
        signedIn = logged
        nickname = if (logged) {
            KugouAccountStore.nickname(context)?.takeIf { it.isNotBlank() }
                ?: "酷狗用户 ${uid.orEmpty().takeLast(4)}"
        } else {
            null
        }
        avatarUrl = KugouAccountStore.avatar(context)
    }

    // 启动时账号资料刷新异步落库头像，订阅变化避免页面一直显示占位头像
    LaunchedEffect(Unit) {
        KugouAccountStore.avatarState(context).collect { latest ->
            avatarUrl = latest ?: KugouAccountStore.avatar(context)
        }
    }

    // 歌单数据：先本地缓存兜底，再拉云端覆盖，失败保留缓存并提示
    LaunchedEffect(playlistReload) {
        val uid = KugouAccountStore.userid(context)
        val token = KugouAccountStore.token(context)
        if (uid == null || token == null) {
            playlists = emptyList()
            playlistNotice = "登录酷狗概念版账号后可查看云端歌单"
            return@LaunchedEffect
        }
        val cached = MyPlaylistStore.cachedPlaylists(context, uid).filter { it.isCreated }
        playlists = cached
        playlistsLoading = true
        val remote = runCatching {
            KugouApi.userPlaylists(KugouAccountStore.device(context), uid, token)
        }.getOrNull()
        playlistsLoading = false
        if (remote == null) {
            playlistNotice = if (cached.isEmpty()) "云端歌单加载失败，点击刷新重试" else "云端拉取失败，当前展示上次缓存"
        } else {
            MyPlaylistStore.savePlaylists(context, uid, remote)
            val created = remote.filter { it.isCreated }
            playlists = created
            playlistNotice = if (created.isEmpty()) "还没有创建歌单" else null
        }
    }

    // 点击歌单：首次点开加载曲目并原地展示列表，再次点击收起；播放交给列表内单曲点击
    val onPlaylistClick: (KugouApi.KugouPlaylist) -> Unit = { playlist ->
        when {
            !signedIn -> {
                Toast.makeText(context, "请先登录酷狗概念版账号", Toast.LENGTH_SHORT).show()
            }

            playlist.listId.isBlank() -> {
                Toast.makeText(context, "该歌单暂无可查看曲目", Toast.LENGTH_SHORT).show()
            }

            expandedListId == playlist.listId -> {
                expandedListId = null
            }

            else -> {
                expandedListId = playlist.listId
                playlistSongs = emptyList()
                songsFailed = false
                val uid = KugouAccountStore.userid(context)
                val token = KugouAccountStore.token(context)
                if (uid == null || token == null) {
                    songsFailed = true
                } else {
                    songsLoading = true
                    scope.launch {
                        val songs = runCatching {
                            KugouApi.playlistSongs(
                                KugouAccountStore.device(context),
                                uid,
                                token,
                                playlist.listId,
                            )
                        }.getOrNull()
                        songsLoading = false
                        if (songs == null) {
                            songsFailed = true
                        } else {
                            playlistSongs = songs
                        }
                    }
                }
            }
        }
    }

    val sizeText = "${playlists.size} 个"
    val collapsedHint = when {
        !signedIn -> "未登录"
        playlistsLoading && playlists.isEmpty() -> "加载中…"
        playlists.isEmpty() -> "暂无歌单"
        playlistsExpanded -> "收起"
        else -> sizeText
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HyperOs4.ScreenPaddingH, vertical = HyperOs4.ScreenPaddingTop),
        verticalArrangement = Arrangement.spacedBy(HyperOs4.GroupSpacing),
    ) {
        AccountEntryRow(
            title = "酷狗概念版账号",
            subtitle = if (signedIn) "已连接 · 点击查看签到与账号详情" else "登录酷狗概念版账号",
            valueText = if (signedIn) nickname.orEmpty() else "未登录",
            avatarUrl = avatarUrl,
            dark = dark,
            onClick = onOpenAccount,
        )

        PlaylistSection(
            expanded = playlistsExpanded,
            valueText = collapsedHint,
            playlists = playlists,
            notice = playlistNotice,
            loading = playlistsLoading,
            expandedListId = expandedListId,
            songs = playlistSongs,
            songsLoading = songsLoading,
            songsFailed = songsFailed,
            playingHash = playback.current?.takeIf { it.isCloud }?.hash,
            dark = dark,
            onToggle = { playlistsExpanded = !playlistsExpanded },
            onRefresh = { playlistReload += 1 },
            onPlaylistClick = onPlaylistClick,
            onSongClick = { index ->
                if (playlistSongs.isNotEmpty() && index in playlistSongs.indices) {
                    controller.playCloud(CloudPlayback.toQueue(playlistSongs), index)
                }
            },
        )

        GroupCard(dark = dark) {
            MenuRow(
                title = "设置",
                subtitle = "外观 · 网络与缓存 · 关于",
                dark = dark,
                onClick = onOpenSettings,
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

/**
 * 账户信息项：圆角分组卡片 + 圆形头像 + 主标题/副标题 + 右侧昵称与箭头。
 */
@Composable
private fun AccountEntryRow(
    title: String,
    subtitle: String,
    valueText: String,
    avatarUrl: String?,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(HyperOs4.CardShape)
            .background(HyperOs4.cardSubtle(dark))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarArt(
            url = avatarUrl,
            modifier = Modifier.size(44.dp),
            iconSize = 22.dp,
            background = HyperOs4.placeholder(dark),
            iconTint = HyperOs4.body(dark),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = HyperOs4.title(dark)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = subtitle,
                style = HyperOs4.itemSubtitle(dark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        BasicText(
            text = valueText,
            style = HyperOs4.itemValue(dark),
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Image(
            painter = rememberVectorPainter(AppIcons.ChevronRight),
            contentDescription = null,
            colorFilter = ColorFilter.tint(HyperOs4.arrow(dark)),
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * 歌单分组：标题行原地折叠，展开后列出歌单；点击歌单原地展开其曲目列表，点曲目单曲播放。
 */
@Composable
private fun PlaylistSection(
    expanded: Boolean,
    valueText: String,
    playlists: List<KugouApi.KugouPlaylist>,
    notice: String?,
    loading: Boolean,
    expandedListId: String?,
    songs: List<KugouApi.KugouSong>,
    songsLoading: Boolean,
    songsFailed: Boolean,
    playingHash: String?,
    dark: Boolean,
    onToggle: () -> Unit,
    onRefresh: () -> Unit,
    onPlaylistClick: (KugouApi.KugouPlaylist) -> Unit,
    onSongClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(HyperOs4.CardShape)
            .background(HyperOs4.cardSubtle(dark)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(HyperOs4.RowHeight)
                .clickable { onToggle() }
                .padding(horizontal = HyperOs4.CardPaddingH),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "我的歌单",
                style = HyperOs4.itemTitle(dark),
                modifier = Modifier.weight(1f),
            )
            BasicText(
                text = valueText,
                style = HyperOs4.itemSubtitle(dark),
            )
            Spacer(Modifier.width(6.dp))
            Image(
                painter = rememberVectorPainter(AppIcons.ChevronRight),
                contentDescription = null,
                colorFilter = ColorFilter.tint(HyperOs4.arrow(dark)),
                modifier = Modifier
                    .size(14.dp)
                    .rotate(if (expanded) 90f else 0f),
            )
        }
        if (expanded) {
            val banner = notice
            if (banner != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRefresh() }
                        .padding(horizontal = HyperOs4.CardPaddingH, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = banner,
                        style = HyperOs4.itemSubtitle(dark),
                        modifier = Modifier.weight(1f),
                    )
                    BasicText(
                        text = if (loading) "刷新中…" else "刷新",
                        style = TextStyle(fontSize = 12.sp, color = HyperOs4.accentBlue(dark)),
                    )
                }
            }
            playlists.forEachIndexed { index, playlist ->
                if (index == 0 && banner == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = HyperOs4.CardPaddingH)
                            .height(0.6.dp)
                            .background(HyperOs4.dividerSubtle(dark)),
                    )
                }
                val listExpanded = expandedListId != null && expandedListId == playlist.listId
                PlaylistFoldRow(
                    playlist = playlist,
                    expanded = listExpanded,
                    dark = dark,
                    onClick = { onPlaylistClick(playlist) },
                )
                if (listExpanded) {
                    PlaylistSongsBlock(
                        songs = songs,
                        loading = songsLoading,
                        failed = songsFailed,
                        playingHash = playingHash,
                        dark = dark,
                        onSongClick = onSongClick,
                    )
                }
                if (index != playlists.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 60.dp, end = HyperOs4.CardPaddingH)
                            .height(0.6.dp)
                            .background(HyperOs4.dividerSubtle(dark)),
                    )
                }
            }
        }
    }
}

/** 折叠区内的歌单行：封面 + 名称 + 曲目数，点击进入/收起该歌单歌曲列表 */
@Composable
private fun PlaylistFoldRow(
    playlist: KugouApi.KugouPlaylist,
    expanded: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clickable { onClick() }
            .padding(horizontal = HyperOs4.CardPaddingH),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteCover(
            url = playlist.cover,
            modifier = Modifier.size(40.dp),
            cornerRadius = 10.dp,
            iconSize = 16.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = playlist.name,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = if (expanded) HyperOs4.accent(dark) else HyperOs4.title(dark),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = if (expanded) "收起曲目" else "${playlist.songCount} 首 · 点击查看曲目",
                style = HyperOs4.itemSubtitle(dark),
                maxLines = 1,
            )
        }
        Image(
            painter = rememberVectorPainter(AppIcons.ChevronRight),
            contentDescription = null,
            colorFilter = ColorFilter.tint(HyperOs4.arrow(dark)),
            modifier = Modifier
                .size(14.dp)
                .rotate(if (expanded) 90f else 0f),
        )
    }
}

/** 歌单曲目列表：封面 + 歌名 + 歌手，单点播放该曲 */
@Composable
private fun PlaylistSongsBlock(
    songs: List<KugouApi.KugouSong>,
    loading: Boolean,
    failed: Boolean,
    playingHash: String?,
    dark: Boolean,
    onSongClick: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 60.dp, end = HyperOs4.CardPaddingH, bottom = 8.dp)
            .clip(HyperOs4.InnerShape)
            .background(HyperOs4.card(dark)),
    ) {
        when {
            loading -> PlaylistSongsHint(text = "曲目加载中…", dark = dark)
            failed -> PlaylistSongsHint(text = "曲目加载失败，点击歌单名重试", dark = dark)
            songs.isEmpty() -> PlaylistSongsHint(text = "该歌单暂无曲目", dark = dark)
            else -> Column {
                songs.forEachIndexed { index, song ->
                    val current = playingHash != null && playingHash == song.hash
                    PlaylistSongRow(
                        song = song,
                        index = index + 1,
                        current = current,
                        dark = dark,
                        onClick = { onSongClick(index) },
                    )
                    if (index != songs.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp)
                                .height(0.6.dp)
                                .background(HyperOs4.dividerSubtle(dark)),
                        )
                    }
                }
            }
        }
    }
}

/** 曲目加载中的占位提示 */
@Composable
private fun PlaylistSongsHint(text: String, dark: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = text,
            style = HyperOs4.itemSubtitle(dark),
        )
    }
}

/** 歌单内单曲行：序号或播放态 + 歌名 + 歌手 */
@Composable
private fun PlaylistSongRow(
    song: KugouApi.KugouSong,
    index: Int,
    current: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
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
                    text = index.toString(),
                    style = TextStyle(fontSize = 11.sp, color = HyperOs4.hint(dark)),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = song.name,
                style = TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    color = if (current) HyperOs4.accent(dark) else HyperOs4.title(dark),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                text = song.artist.ifBlank { "未知歌手" },
                style = HyperOs4.itemSubtitle(dark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        BasicText(
            text = formatSongDuration(song.durationSec),
            style = TextStyle(fontSize = 11.sp, color = HyperOs4.hint(dark)),
        )
    }
}

/** 秒数格式化为 m:ss，歌单内展示用 */
private fun formatSongDuration(seconds: Int): String {
    if (seconds <= 0) return "--:--"
    val m = seconds / 60
    val s = seconds % 60
    return "${m}:${if (s < 10) "0${s}" else s.toString()}"
}

/** 单行菜单卡片（设置分组用） */
@Composable
private fun GroupCard(
    dark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(HyperOs4.CardShape)
            .background(HyperOs4.cardSubtle(dark)),
    ) {
        content()
    }
}

/** 带副标题的菜单行 */
@Composable
private fun MenuRow(
    title: String,
    subtitle: String,
    dark: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clickable { onClick() }
            .padding(horizontal = HyperOs4.CardPaddingH),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(text = title, style = HyperOs4.itemTitle(dark), maxLines = 1)
            Spacer(Modifier.height(2.dp))
            BasicText(
                text = subtitle,
                style = HyperOs4.itemSubtitle(dark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Image(
            painter = rememberVectorPainter(AppIcons.ChevronRight),
            contentDescription = null,
            colorFilter = ColorFilter.tint(HyperOs4.arrow(dark)),
            modifier = Modifier.size(16.dp),
        )
    }
}
