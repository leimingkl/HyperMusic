package com.hyper.player.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem

/** 底栏单个 tab 的数据：文案 + 图标（图标复用 [com.hyper.player.ui.AppIcons]） */
data class BottomBarTab(
    val label: String,
    val icon: ImageVector,
)

/**
 * Miuix 悬浮底栏：直接复用官方 [FloatingNavigationBar]，
 * 选中态完全由外部 [selectedIndex] 驱动，点击通过 [onSelect] 回抛给调用方，
 * 因此页面切换逻辑与迁移前保持一致。
 */
@Composable
fun MiuixBottomBar(
    tabs: List<BottomBarTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FloatingNavigationBar(modifier = modifier) {
        tabs.forEachIndexed { index, tab ->
            FloatingNavigationBarItem(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                icon = tab.icon,
                label = tab.label,
            )
        }
    }
}
