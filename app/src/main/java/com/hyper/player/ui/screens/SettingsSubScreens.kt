package com.hyper.player.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.hyper.player.data.AppSettings
import com.hyper.player.player.CloudPlayback
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 外观三级页：深浅色 + 底栏外观。
 * 底栏分组覆盖 Miuix NavigationBar / FloatingNavigationBar 的全部可配参数，
 * 每个改动都写入 AppSettings，MainApp 读取后即时作用到真实底栏。
 */
@Composable
fun AppearanceSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val followSystem by AppSettings.followSystemDark.collectAsState()
    val themeMode by AppSettings.themeMode.collectAsState()

    val barStyle by AppSettings.barStyle.collectAsState()
    val barDisplayMode by AppSettings.barDisplayMode.collectAsState()
    val barColorMode by AppSettings.barColorMode.collectAsState()
    val barColorPreset by AppSettings.barColorPreset.collectAsState()
    val barSelectedColorMode by AppSettings.barSelectedColorMode.collectAsState()
    val barSelectedColorPreset by AppSettings.barSelectedColorPreset.collectAsState()
    val barCornerRadiusIndex by AppSettings.barCornerRadiusIndex.collectAsState()
    val barMarginIndex by AppSettings.barMarginIndex.collectAsState()
    val barShadowIndex by AppSettings.barShadowIndex.collectAsState()
    val barShowDivider by AppSettings.barShowDivider.collectAsState()
    val barWindowInsets by AppSettings.barWindowInsets.collectAsState()

    val floating = barStyle != AppSettings.BAR_STYLE_STANDARD

    SettingsPageScaffold(title = "外观", onBack = onBack, modifier = modifier) {
        // ---------------- 深浅色 ----------------
        SettingGroup(title = "深浅色") {
            SettingCard {
                SwitchPreference(
                    title = "跟随系统深浅色",
                    summary = "开启后忽略下面的手动选择",
                    checked = followSystem,
                    onCheckedChange = { AppSettings.setFollowSystemDark(context, it) },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "手动选择深浅色",
                    summary = if (followSystem) "跟随系统时该项不生效" else "只在关闭跟随系统后生效",
                    items = listOf("浅色", "深色"),
                    selectedIndex = if (themeMode == AppSettings.THEME_DARK) 1 else 0,
                    enabled = !followSystem,
                    onSelectedIndexChange = { index ->
                        val mode = if (index == 1) AppSettings.THEME_DARK else AppSettings.THEME_LIGHT
                        AppSettings.setThemeMode(context, mode)
                    },
                )
            }
        }

        // ---------------- 底栏 ----------------
        SettingGroup(title = "底栏") {
            SettingCard {
                OverlayDropdownPreference(
                    title = "底栏样式",
                    summary = if (floating) "悬浮式：浮动胶囊，可调圆角/外边距/阴影" else "常规式：贴底通栏",
                    items = AppSettings.barStyleLabels,
                    selectedIndex = AppSettings.barStyleOptions.indexOf(barStyle).coerceAtLeast(0),
                    onSelectedIndexChange = { index ->
                        AppSettings.barStyleOptions.getOrNull(index)?.let { AppSettings.setBarStyle(context, it) }
                    },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "显示模式",
                    summary = if (floating) "仅常规式底栏生效" else "常规式底栏的图标与文字排布",
                    items = AppSettings.barDisplayModeLabels,
                    selectedIndex = AppSettings.barDisplayModeOptions.indexOf(barDisplayMode).coerceAtLeast(0),
                    enabled = !floating,
                    onSelectedIndexChange = { index ->
                        AppSettings.barDisplayModeOptions.getOrNull(index)
                            ?.let { AppSettings.setBarDisplayMode(context, it) }
                    },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "背景配色",
                    summary = when (barColorMode) {
                        AppSettings.BAR_COLOR_CONTAINER -> "使用主题容器色"
                        AppSettings.BAR_COLOR_PRESET -> "使用下方选择的自定义预设色"
                        else -> "沿用 Miuix 主题默认底色"
                    },
                    items = AppSettings.barColorModeLabels,
                    selectedIndex = AppSettings.barColorModeOptions.indexOf(barColorMode).coerceAtLeast(0),
                    onSelectedIndexChange = { index ->
                        AppSettings.barColorModeOptions.getOrNull(index)
                            ?.let { AppSettings.setBarColorMode(context, it) }
                    },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "自定义底色",
                    summary = "背景配色选择「自定义预设色」时生效",
                    items = AppSettings.barColorPresetLabels,
                    selectedIndex = barColorPreset,
                    enabled = barColorMode == AppSettings.BAR_COLOR_PRESET,
                    onSelectedIndexChange = { AppSettings.setBarColorPreset(context, it) },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "圆角",
                    summary = if (floating) "悬浮式底栏的圆角半径" else "仅悬浮式底栏生效",
                    items = AppSettings.barCornerRadiusLabels,
                    selectedIndex = barCornerRadiusIndex,
                    enabled = floating,
                    onSelectedIndexChange = { AppSettings.setBarCornerRadiusIndex(context, it) },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "水平外边距",
                    summary = if (floating) "悬浮式底栏距屏幕左右边缘的距离" else "仅悬浮式底栏生效",
                    items = AppSettings.barMarginLabels,
                    selectedIndex = barMarginIndex,
                    enabled = floating,
                    onSelectedIndexChange = { AppSettings.setBarMarginIndex(context, it) },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "阴影高度",
                    summary = if (floating) "悬浮式底栏的投影高度" else "仅悬浮式底栏生效",
                    items = AppSettings.barShadowLabels,
                    selectedIndex = barShadowIndex,
                    enabled = floating,
                    onSelectedIndexChange = { AppSettings.setBarShadowIndex(context, it) },
                )
                HorizontalDivider()
                SwitchPreference(
                    title = "显示分隔线",
                    summary = "在底栏边缘绘制一条分隔线",
                    checked = barShowDivider,
                    onCheckedChange = { AppSettings.setBarShowDivider(context, it) },
                )
                HorizontalDivider()
                SwitchPreference(
                    title = "自动避让窗口内边距",
                    summary = "关闭后底栏不再为系统导航栏留出内边距",
                    checked = barWindowInsets,
                    onCheckedChange = { AppSettings.setBarWindowInsets(context, it) },
                )
                HorizontalDivider()
                OverlayDropdownPreference(
                    title = "选中图标颜色",
                    summary = "决定选中项图标与文字的颜色",
                    items = AppSettings.barSelectedColorModeLabels,
                    selectedIndex = AppSettings.barSelectedColorModeOptions.indexOf(barSelectedColorMode)
                        .coerceAtLeast(0),
                    onSelectedIndexChange = { index ->
                        AppSettings.barSelectedColorModeOptions.getOrNull(index)
                            ?.let { AppSettings.setBarSelectedColorMode(context, it) }
                    },
                )
                if (barSelectedColorMode == AppSettings.BAR_SELECTED_COLOR_PRESET) {
                    HorizontalDivider()
                    OverlayDropdownPreference(
                        title = "自定义选中色",
                        items = AppSettings.barSelectedColorPresetLabels,
                        selectedIndex = barSelectedColorPreset,
                        onSelectedIndexChange = { AppSettings.setBarSelectedColorPreset(context, it) },
                    )
                }
            }
        }

        SettingGroup(title = "说明") {
            SettingCard {
                SettingNote("底栏设置全部即时生效并持久化：悬浮式支持圆角、水平外边距与阴影，常规式为贴底通栏并支持三种显示模式。")
            }
        }
    }
}

/** 播放三级页：音质档位改为 OverlayDropdownPreference */
@Composable
fun PlaybackSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val quality by AppSettings.quality.collectAsState()

    SettingsPageScaffold(title = "播放", onBack = onBack, modifier = modifier) {
        SettingGroup(title = "音质") {
            SettingCard {
                OverlayDropdownPreference(
                    title = "在线播放音质",
                    summary = AppSettings.qualityOptions.firstOrNull { it.value == quality }?.subtitle
                        ?: "切换后下一次请求云端地址时按新档位取流",
                    items = AppSettings.qualityOptions.map { it.title },
                    selectedIndex = AppSettings.qualityOptions.indexOfFirst { it.value == quality }.coerceAtLeast(0),
                    onSelectedIndexChange = { index ->
                        AppSettings.qualityOptions.getOrNull(index)?.let { option ->
                            AppSettings.setQuality(context, option.value)
                            CloudPlayback.setQuality(option.value)
                        }
                    },
                )
            }
        }

        SettingGroup(title = "说明") {
            SettingCard {
                SettingNote("部分档位（无损、Hi-Res）需要账号具备对应权限，无权限时会自动回退到标准音质。")
            }
        }
    }
}
