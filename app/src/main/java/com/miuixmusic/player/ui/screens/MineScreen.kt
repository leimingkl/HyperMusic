package com.miuixmusic.player.ui.screens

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
import com.miuixmusic.player.data.KugouAccountStore
import com.miuixmusic.player.data.KugouApi
import com.miuixmusic.player.data.MyPlaylistStore
import com.miuixmusic.player.player.CloudPlayback
import com.miuixmusic.player.player.PlaybackController
import com.miuixmusic.player.ui.AppIcons
import com.miuixmusic.player.ui.components.AvatarArt
import com.miuixmusic.player.ui.components.RemoteCover
import com.miuixmusic.player.ui.theme.HyperOs4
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

    var nickname by remember { mutableStateOf<String?>(null) }
    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var signedIn by remember { mutableStateOf(false) }

    var playlists by remember { mutableStateOf<List<KugouApi.KugouPlaylist>>(emptyList()) }
    var playlistNotice by remember { mutableStateOf<String?>(null) }
    var playlistsLoading by remember { mutableStateOf(false) }
    var playlistsExpanded by remember { mutableStateOf(false) }
    var playlistReload by remember { mutableIntStateOf(0) }
    var playingListId by remember { mutableStateOf<String?>(null) }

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
            playingListId = playingListId,
            dark = dark,
            onToggle = { playlistsExpanded = !playlistsExpanded },
            onRefresh = { playlistReload += 1 },
            onPlaylistClick = { playlist ->
                if (!signedIn) {
                    Toast.makeText(context, "请先登录酷狗概念版账号", Toast.LENGTH_SHORT).show()
                } else if (playlist.listId.isBlank()) {
                    Toast.makeText(context, "该歌单暂无可播放曲目", Toast.LENGTH_SHORT).show()
                } else {
                    playingListId = playlist.listId
                    scope.launch {
                        val uid = KugouAccountStore.userid(context)
                        val token = KugouAccountStore.token(context)
                        val songs = if (uid == null || token == null) {
                            null
                        } else {
                            runCatching {
                                KugouApi.playlistSongs(
                                    KugouAccountStore.device(context),
                                    uid,
                                    token,
                                    playlist.listId,
                                )
                            }.getOrNull()
                        }
                        playingListId = null
                        if (songs.isNullOrEmpty()) {
                            Toast.makeText(context, "歌单曲目加载失败，请稍后重试", Toast.LENGTH_SHORT).show()
                        } else {
                            controller.playAll(CloudPlayback.toQueue(songs), 0)
                        }
                    }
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
 * 歌单分组：标题行原地折叠，展开后直接列出歌单（封面 + 名称 + 曲目数），点击即播。
 */
@Composable
private fun PlaylistSection(
    expanded: Boolean,
    valueText: String,
    playlists: List<KugouApi.KugouPlaylist>,
    notice: String?,
    loading: Boolean,
    playingListId: String?,
    dark: Boolean,
    onToggle: () -> Unit,
    onRefresh: () -> Unit,
    onPlaylistClick: (KugouApi.KugouPlaylist) -> Unit,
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
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(HyperOs4.placeholder(dark)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = rememberVectorPainter(AppIcons.MusicNote),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(HyperOs4.body(dark)),
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            BasicText(
                text = "歌单",
                style = HyperOs4.itemTitle(dark),
                modifier = Modifier.weight(1f),
            )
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
                modifier = Modifier
                    .size(16.dp)
                    .rotate(if (expanded) 90f else 0f),
            )
        }

        if (expanded) {
            val banner = notice
            if (banner != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = HyperOs4.CardPaddingH)
                        .height(0.6.dp)
                        .background(HyperOs4.dividerSubtle(dark)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRefresh() }
                        .padding(horizontal = HyperOs4.CardPaddingH, vertical = 12.dp),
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
                PlaylistFoldRow(
                    playlist = playlist,
                    playing = playingListId != null && playingListId == playlist.listId,
                    dark = dark,
                    onClick = { onPlaylistClick(playlist) },
                )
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

/** 折叠区内的歌单行：封面 + 名称 + 曲目数，点击播放 */
@Composable
private fun PlaylistFoldRow(
    playlist: KugouApi.KugouPlaylist,
    playing: Boolean,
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
                    color = if (playing) HyperOs4.accent(dark) else HyperOs4.title(dark),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = if (playing) "正在加载曲目…" else "${playlist.songCount} 首",
                style = HyperOs4.itemSubtitle(dark),
                maxLines = 1,
            )
        }
    }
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
