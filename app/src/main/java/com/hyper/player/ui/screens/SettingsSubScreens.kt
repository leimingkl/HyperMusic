package com.hyper.player.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hyper.player.data.AppSettings
import com.hyper.player.player.CloudPlayback
import com.hyper.player.ui.components.SegmentedControl
import com.hyper.player.ui.components.SettingsNote
import com.hyper.player.ui.components.SwitchSettingRow
import com.hyper.player.ui.theme.HyperOs4

/**
 * 三级页：外观。
 *
 * 深浅色用 HyperOS 4 风格的分段控件选择，"跟随系统"用开关控制；
 * 两者都会写入 AppSettings 并同步全局 StateFlow，主界面无需重建即可即时换肤。
 */
@Composable
fun AppearanceSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // dark 用设置值决定，切换后本页自身也立刻跟着变
    val dark = AppSettings.isDark(isSystemInDarkTheme())
    val followSystem by AppSettings.followSystemDark.collectAsState()
    val themeMode by AppSettings.themeMode.collectAsState()
    val manualIndex = if (themeMode == AppSettings.THEME_DARK) 1 else 0

    SettingsPageScaffold(title = "外观", dark = dark, onBack = onBack, modifier = modifier) {
        SettingGroup(dark = dark, title = "深浅色") {
            SettingCard(dark = dark) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(HyperOs4.CardPaddingH),
                ) {
                    SegmentedControl(
                        options = listOf("浅色", "深色"),
                        selectedIndex = manualIndex,
                        dark = dark,
                        onSelected = { index ->
                            val mode = if (index == 1) AppSettings.THEME_DARK else AppSettings.THEME_LIGHT
                            AppSettings.setThemeMode(context, mode)
                            // 手动选择必须同时关闭跟随系统，否则选择不会生效
                            if (followSystem) AppSettings.setFollowSystemDark(context, false)
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    BasicText(
                        text = "选中后立即生效，并保存为下次启动的默认外观。",
                        style = HyperOs4.caption(dark),
                    )
                }
                SettingDivider(HyperOs4.dividerSubtle(dark))
                SwitchSettingRow(
                    title = "跟随系统深浅色",
                    subtitle = if (followSystem) {
                        "已开启 · 深浅色由系统设置决定"
                    } else {
                        "已关闭 · 使用上方手动选择"
                    },
                    checked = followSystem,
                    dark = dark,
                    onCheckedChange = { AppSettings.setFollowSystemDark(context, it) },
                )
            }
        }

        SettingGroup(dark = dark, title = "说明") {
            SettingCard(dark = dark) {
                SettingsNote(
                    text = "跟随系统开启时以上手动选择会被忽略；关闭后按手动选择固定深浅色。所有页面背景与文字颜色都取同一套令牌，切换后立即同步。",
                    dark = dark,
                )
            }
        }
    }
}

/**
 * 三级页：播放（音质档位）。
 *
 * 档位取值与 KugouApi 实际可选档位一致，选择结果写入 AppSettings 并同步 CloudPlayback，
 * 之后每次云端取播放地址都会带上该档位。
 */
@Composable
fun PlaybackSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = AppSettings.isDark(isSystemInDarkTheme())
    val qualityValue by AppSettings.quality.collectAsState()

    SettingsPageScaffold(title = "播放", dark = dark, onBack = onBack, modifier = modifier) {
        SettingGroup(dark = dark, title = "音质") {
            SettingCard(dark = dark) {
                AppSettings.qualityOptions.forEachIndexed { index, option ->
                    SettingRow(
                        title = option.title,
                        subtitle = option.subtitle,
                        valueText = if (option.value == qualityValue) "已选" else "",
                        showArrow = false,
                        dark = dark,
                        onClick = {
                            AppSettings.setQuality(context, option.value)
                            // 持久化之外同步云端解析入口，下一次取地址即用新档位
                            CloudPlayback.setQuality(option.value)
                        },
                    )
                    if (index != AppSettings.qualityOptions.lastIndex) {
                        SettingDivider(HyperOs4.dividerSubtle(dark))
                    }
                }
            }
        }

        SettingGroup(dark = dark, title = "说明") {
            SettingCard(dark = dark) {
                SettingsNote(
                    text = "音质在云端歌曲取播放地址时生效；账号没有对应权限时接口会自动回落到较低档位，不影响播放。缓存按档位区分，切换档位不会复用旧档位的缓存文件。",
                    dark = dark,
                )
            }
        }
    }
}
