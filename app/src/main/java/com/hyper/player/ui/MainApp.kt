package com.hyper.player.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.hyper.player.ui.components.GlassBarItem
import com.hyper.player.ui.components.GlassBottomBar
import com.hyper.player.ui.components.MiniPlayer
import com.hyper.player.ui.screens.AccountScreen
import com.hyper.player.ui.screens.AppearanceSettingsScreen
import com.hyper.player.ui.screens.HomeScreen
import com.hyper.player.ui.screens.LocalMusicScreen
import com.hyper.player.ui.screens.MineScreen
import com.hyper.player.ui.screens.MyPlaylistDetailScreen
import com.hyper.player.ui.screens.NetworkCacheScreen
import com.hyper.player.ui.screens.PlayerDetailScreen
import com.hyper.player.ui.screens.PlaybackSettingsScreen
import com.hyper.player.ui.screens.SettingsScreen
import com.hyper.player.ui.theme.HyperOs4
import top.yukonga.miuix.kmp.basic.Scaffold

private data class BottomTab(
    val label: String,
    val icon: ImageVector,
)

private val bottomTabs = listOf(
    BottomTab("发现", AppIcons.Home),
    BottomTab("本地音乐", AppIcons.LocalMusic),
    BottomTab("我的", AppIcons.Mine),
)

/** 悬浮玻璃底栏的 tab 数据（由 [bottomTabs] 派生，保证文字与图标一致） */
private val glassBarItems = bottomTabs.map { tab ->
    GlassBarItem(label = tab.label, icon = tab.icon)
}

/**
 * 应用主框架：底部导航栏 + 迷你播放条 + 三个页面。
 */
@Composable
fun MainApp() {
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    var showPlayerDetail by rememberSaveable { mutableStateOf(false) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showNetworkCache by rememberSaveable { mutableStateOf(false) }
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    var showPlaybackSettings by rememberSaveable { mutableStateOf(false) }

    // 歌单二级页：从「我的」页点击歌单进入，返回时回到我的页（空串表示当前不在该页）
    var playlistDetailId by rememberSaveable { mutableStateOf("") }
    var playlistDetailTitle by rememberSaveable { mutableStateOf("") }
    var playlistDetailCover by rememberSaveable { mutableStateOf("") }
    var playlistDetailCount by rememberSaveable { mutableIntStateOf(0) }

    if (playlistDetailId.isNotBlank()) {
        BackHandler { playlistDetailId = "" }
        MyPlaylistDetailScreen(
            playlistId = playlistDetailId,
            title = playlistDetailTitle,
            cover = playlistDetailCover.takeIf { it.isNotBlank() },
            songCount = playlistDetailCount,
            onBack = { playlistDetailId = "" },
        )
        return
    }

    if (showAccount) {
        BackHandler { showAccount = false }
        AccountScreen(onBack = { showAccount = false })
        return
    }

    // 三级页：设置 → 网络与缓存，返回时回到设置页而不是直接回首页
    if (showNetworkCache) {
        BackHandler { showNetworkCache = false }
        NetworkCacheScreen(onBack = { showNetworkCache = false })
        return
    }

    // 三级页：设置 → 外观 / 播放，返回时回到设置页
    if (showAppearance) {
        BackHandler { showAppearance = false }
        AppearanceSettingsScreen(onBack = { showAppearance = false })
        return
    }

    if (showPlaybackSettings) {
        BackHandler { showPlaybackSettings = false }
        PlaybackSettingsScreen(onBack = { showPlaybackSettings = false })
        return
    }

    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(
            onBack = { showSettings = false },
            onOpenNetworkCache = { showNetworkCache = true },
            onOpenAppearance = { showAppearance = true },
            onOpenPlayback = { showPlaybackSettings = true },
        )
        return
    }

    if (showPlayerDetail) {
        BackHandler { showPlayerDetail = false }
        PlayerDetailScreen(onBack = { showPlayerDetail = false })
        return
    }

    val dark = isSystemInDarkTheme()
    Scaffold(
        bottomBar = {
            // 悬浮玻璃底栏：左右内缩 + 圆角，配合 navigationBarsPadding 上浮，脱离屏幕底边
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        start = HyperOs4.GlassBarMarginH,
                        end = HyperOs4.GlassBarMarginH,
                        bottom = HyperOs4.GlassBarGap,
                    ),
                verticalArrangement = Arrangement.spacedBy(HyperOs4.GlassBarGap),
            ) {
                MiniPlayer(onOpenPlayer = { showPlayerDetail = true })
                GlassBottomBar(
                    items = glassBarItems,
                    selectedIndex = selectedIndex,
                    onSelect = { selectedIndex = it },
                    dark = dark,
                )
            }
        },
    ) { innerPadding ->
        when (selectedIndex) {
            0 -> HomeScreen(innerPadding)
            1 -> LocalMusicScreen(innerPadding)
            else -> MineScreen(
                innerPadding = innerPadding,
                onOpenAccount = { showAccount = true },
                onOpenSettings = { showSettings = true },
                onOpenPlaylist = { playlist ->
                    playlistDetailTitle = playlist.name
                    playlistDetailCover = playlist.cover.orEmpty()
                    playlistDetailCount = playlist.songCount
                    playlistDetailId = playlist.listId
                },
            )
        }
    }
}
