package com.hyper.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 一个底栏 tab：文案 + 矢量图标 */
data class BottomBarTab(val label: String, val icon: ImageVector)

/**
 * 底栏预设色：light / dark 分别对应浅色与深色主题下的取值。
 * 下标与 AppSettings.barColorPresetLabels / barSelectedColorPresetLabels 严格对齐。
 */
data class BottomBarPresetColor(val light: Color, val dark: Color)

val bottomBarBackgroundPresets = listOf(
    BottomBarPresetColor(Color(0xFFF7F7F7), Color(0xFF1C1C1E)),
    BottomBarPresetColor(Color(0xFFEDEDED), Color(0xFF262629)),
    BottomBarPresetColor(Color(0xFFE7F4EF), Color(0xFF17342C)),
    BottomBarPresetColor(Color(0xFF2C2C2E), Color(0xFF0B0B0C)),
    BottomBarPresetColor(Color(0xFF26A98B), Color(0xFF1F8F76)),
)

val bottomBarSelectedPresets = listOf(
    BottomBarPresetColor(Color(0xFF26A98B), Color(0xFF2FB79A)),
    BottomBarPresetColor(Color(0xFF2C7FB8), Color(0xFF5FB4E6)),
    BottomBarPresetColor(Color(0xFFE08A2E), Color(0xFFF0A552)),
    BottomBarPresetColor(Color(0xFF7C5CD6), Color(0xFF9C82E8)),
    BottomBarPresetColor(Color(0xFFFFFFFF), Color(0xFFFFFFFF)),
)

/**
 * 底栏外观配置，字段与 Miuix NavigationBar / FloatingNavigationBar 的可配参数一一对应。
 * color 为 null 表示沿用 Miuix 主题默认底色，selectedContentColor 为 null 表示沿用主题默认前景色。
 */
data class BottomBarConfig(
    val floating: Boolean = true,
    val displayMode: NavigationBarDisplayMode = NavigationBarDisplayMode.IconAndText,
    val color: Color? = null,
    val cornerRadius: Dp = 28.dp,
    val horizontalOutSidePadding: Dp = 36.dp,
    val shadowElevation: Dp = 1.dp,
    val showDivider: Boolean = false,
    val windowInsetsPadding: Boolean = true,
    val selectedContentColor: Color? = null,
)

/**
 * 底栏：按配置在悬浮式 FloatingNavigationBar 与常规式 NavigationBar 之间切换。
 * 常规式才支持 displayMode（图标+文字 / 仅图标 / 图标+选中文字），悬浮式恒为图标。
 */
@Composable
fun MiuixBottomBar(
    tabs: List<BottomBarTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    config: BottomBarConfig = BottomBarConfig(),
    modifier: Modifier = Modifier,
) {
    val itemColors = NavigationBarDefaults.navigationBarItemColors(
        unselectedContentColor = MiuixTheme.colorScheme.onSurfaceContainer,
        selectedContentColor = config.selectedContentColor ?: MiuixTheme.colorScheme.onSurfaceContainer,
    )
    if (config.floating) {
        FloatingNavigationBar(
            modifier = modifier,
            color = config.color ?: MiuixTheme.colorScheme.surfaceContainer,
            cornerRadius = config.cornerRadius,
            horizontalOutSidePadding = config.horizontalOutSidePadding,
            shadowElevation = config.shadowElevation,
            showDivider = config.showDivider,
            defaultWindowInsetsPadding = config.windowInsetsPadding,
        ) {
            tabs.forEachIndexed { index, tab ->
                FloatingNavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    icon = tab.icon,
                    label = tab.label,
                    colors = itemColors,
                )
            }
        }
    } else {
        NavigationBar(
            modifier = modifier,
            color = config.color ?: MiuixTheme.colorScheme.surface,
            showDivider = config.showDivider,
            defaultWindowInsetsPadding = config.windowInsetsPadding,
            mode = config.displayMode,
        ) {
            tabs.forEachIndexed { index, tab ->
                NavigationBarItem(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    icon = tab.icon,
                    label = tab.label,
                    colors = itemColors,
                )
            }
        }
    }
}
