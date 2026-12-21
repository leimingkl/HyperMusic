package com.hyper.player.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyper.player.ui.theme.HyperOs4

/** 悬浮底栏单个 tab */
data class GlassBarItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * HyperOS4 柔光玻璃悬浮底栏。
 *
 * 视觉要点：
 * - 左右内缩 [HyperOs4.GlassBarMarginH]、圆角 [HyperOs4.GlassBarShape]，脱离屏幕底边形成悬浮块；
 * - 半透明渐变玻璃底 + 上沿柔光 + 高光描边 + 投影，背后内容可透出；
 * - 选中 tab 用 [HyperOs4.glassSelected] 高亮胶囊 + 强调色图标/文字。
 *
 * 位置与留白由调用方（MainApp 的 bottomBar）负责，本组件只画底栏本体。
 */
@Composable
fun GlassBottomBar(
    items: List<GlassBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HyperOs4.GlassBarHeight)
            .shadow(
                elevation = 18.dp,
                shape = HyperOs4.GlassBarShape,
                clip = false,
                ambientColor = HyperOs4.glassShadow(dark),
                spotColor = HyperOs4.glassShadow(dark),
            )
            .clip(HyperOs4.GlassBarShape)
            .background(HyperOs4.glassBar(dark))
            .background(HyperOs4.glassGlow(dark))
            .border(
                width = 0.8.dp,
                color = HyperOs4.glassBorder(dark),
                shape = HyperOs4.GlassBarShape,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEachIndexed { index, item ->
                GlassTab(
                    item = item,
                    selected = index == selectedIndex,
                    dark = dark,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 底栏内的单个 tab：上层图标 + 下层文字，选中时整块高亮 */
@Composable
private fun GlassTab(
    item: GlassBarItem,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) HyperOs4.accent(dark) else HyperOs4.hint(dark)
    Column(
        modifier = modifier
            .height(46.dp)
            .clip(HyperOs4.PillShape)
            .background(if (selected) HyperOs4.glassSelected(dark) else Color.Transparent)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = rememberVectorPainter(item.icon),
            contentDescription = item.label,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        BasicText(
            text = item.label,
            style = TextStyle(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = tint,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
