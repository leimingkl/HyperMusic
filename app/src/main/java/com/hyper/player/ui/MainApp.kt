package com.hyper.player.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.hyper.player.ui.components.BottomBarTab
import com.hyper.player.ui.components.MiniPlayer
import com.hyper.player.ui.components.MiuixBottomBar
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.dp
import com.hyper.player.data.AppSettings
import com.hyper.player.ui.components.BottomBarConfig
import com.hyper.player.ui.components.bottomBarBackgroundPresets
import com.hyper.player.ui.components.bottomBarSelectedPresets
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 三个主 tab：发现 / 本地音乐 / 我的，图标统一来自 [AppIcons] */
private val bottomTabs = listOf(
    BottomBarTab("发现", AppIcons.Home),
    BottomBarTab("本地音乐", AppIcons.LocalMusic),
    BottomBarTab("我的", AppIcons.Mine),
)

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

    // ---- 底栏外观：全部读自「我的-设置-外观-底栏」，改动通过 StateFlow 即时重组生效 ----
    val dark = AppSettings.isDark(isSystemInDarkTheme())
    val barStyle by AppSettings.barStyle.collectAsState()
    val barDisplayMode by AppSettings.barDisplayMode.collectAsState()
    val barColorMode by AppSettings.barColorMode.collectAsState()
    val barColorPreset by AppSettings.barColorPreset.collectAsState()
    val barSelectedColorMode by AppSettings.barSelectedColorMode.collectAsState()
    val barSelectedColorPreset by AppSettings.barSelectedColorPreset.collectAsState()
    val barCornerIndex by AppSettings.barCornerRadiusIndex.collectAsState()
    val barMarginIndex by AppSettings.barMarginIndex.collectAsState()
    val barShadowIndex by AppSettings.barShadowIndex.collectAsState()
    val barShowDivider by AppSettings.barShowDivider.collectAsState()
    val barWindowInsets by AppSettings.barWindowInsets.collectAsState()

    val barFloating = barStyle != AppSettings.BAR_STYLE_STANDARD
    // 底色：跟随主题时传 null 交由 Miuix 主题默认色，容器色取 surfaceContainer，预设色按深浅主题取值
    val barBackground = when (barColorMode) {
        AppSettings.BAR_COLOR_CONTAINER -> MiuixTheme.colorScheme.surfaceContainer
        AppSettings.BAR_COLOR_PRESET ->
            bottomBarBackgroundPresets.getOrNull(barColorPreset)?.let { if (dark) it.dark else it.light }
        else -> null
    }
    val barSelectedColor = if (barSelectedColorMode == AppSettings.BAR_SELECTED_COLOR_PRESET) {
        bottomBarSelectedPresets.getOrNull(barSelectedColorPreset)?.let { if (dark) it.dark else it.light }
    } else {
        null
    }
    val barDisplay = when (barDisplayMode) {
        AppSettings.BAR_MODE_ICON_ONLY -> NavigationBarDisplayMode.IconOnly
        AppSettings.BAR_MODE_ICON_SELECTED -> NavigationBarDisplayMode.IconWithSelectedLabel
        else -> NavigationBarDisplayMode.IconAndText
    }
    val barConfig = BottomBarConfig(
        floating = barFloating,
        displayMode = barDisplay,
        color = barBackground,
        cornerRadius = AppSettings.barCornerRadiusValues.getOrElse(barCornerIndex) { 28f }.dp,
        horizontalOutSidePadding = AppSettings.barMarginValues.getOrElse(barMarginIndex) { 36f }.dp,
        shadowElevation = AppSettings.barShadowValues.getOrElse(barShadowIndex) { 1f }.dp,
        showDivider = barShowDivider,
        windowInsetsPadding = barWindowInsets,
        selectedContentColor = barSelectedColor,
    )

    Scaffold(
        bottomBar = {
            // 底栏区域：MiniPlayer + Miuix 底栏。
            // 悬浮式的左右内缩交给 horizontalOutSidePadding，常规式则贴满屏幕宽度；
            // 窗口内边距完全由底栏组件的 defaultWindowInsetsPadding 决定：
            // 开启时组件自身避让系统导航栏，关闭时底栏贴到屏幕最底部（用户显式选择）。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = HyperOs4.GlassBarGap),
                verticalArrangement = Arrangement.spacedBy(HyperOs4.GlassBarGap),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = HyperOs4.GlassBarMarginH),
                ) {
                    MiniPlayer(onOpenPlayer = { showPlayerDetail = true })
                }
                MiuixBottomBar(
                    tabs = bottomTabs,
                    selectedIndex = selectedIndex,
                    onSelect = { selectedIndex = it },
                    config = barConfig,
                )
            }
        }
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
