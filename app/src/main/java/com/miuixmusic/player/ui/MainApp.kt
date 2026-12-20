package com.miuixmusic.player.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import com.miuixmusic.player.ui.components.MiniPlayer
import com.miuixmusic.player.ui.screens.AccountScreen
import com.miuixmusic.player.ui.screens.HomeScreen
import com.miuixmusic.player.ui.screens.LocalMusicScreen
import com.miuixmusic.player.ui.screens.MineScreen
import com.miuixmusic.player.ui.screens.NetworkCacheScreen
import com.miuixmusic.player.ui.screens.PlayerDetailScreen
import com.miuixmusic.player.ui.screens.SettingsScreen
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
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

    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(
            onBack = { showSettings = false },
            onOpenNetworkCache = { showNetworkCache = true },
        )
        return
    }

    if (showPlayerDetail) {
        BackHandler { showPlayerDetail = false }
        PlayerDetailScreen(onBack = { showPlayerDetail = false })
        return
    }

    Scaffold(
        bottomBar = {
            Column {
                MiniPlayer(onOpenPlayer = { showPlayerDetail = true })
                NavigationBar {
                    bottomTabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedIndex == index,
                            onClick = { selectedIndex = index },
                            icon = tab.icon,
                            label = tab.label,
                        )
                    }
                }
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
            )
        }
    }
}
