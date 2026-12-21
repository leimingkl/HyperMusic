package com.hyper.player.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyper.player.ui.theme.HyperOs4

/**
 * 分段选择器：胶囊轨道 + 滑动高亮块，对齐 HyperOS 4 设置页的分段控件观感。
 * 所有取色与圆角均来自 HyperOs4 令牌，切主题时自动跟随。
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    dark: Boolean,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(HyperOs4.PillShape)
            .background(HyperOs4.glassField(dark)),
    ) {
        val itemWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = itemWidth * safeIndex,
            animationSpec = tween(durationMillis = 220),
            label = "segment-indicator",
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(itemWidth)
                .fillMaxHeight()
                .padding(3.dp)
                .clip(HyperOs4.PillShape)
                .background(HyperOs4.card(dark)),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelected(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = label,
                        style = if (index == safeIndex) {
                            HyperOs4.itemTitle(dark)
                        } else {
                            HyperOs4.itemSubtitle(dark)
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 开关控件：轨道 + 滑动圆钮，选中态用 HyperOs4 强调色 */
@Composable
fun HyperSwitch(
    checked: Boolean,
    dark: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackWidth = 48.dp
    val trackHeight = 28.dp
    val thumbSize = 22.dp
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - 3.dp else 3.dp,
        animationSpec = tween(durationMillis = 180),
        label = "switch-thumb",
    )
    Box(
        modifier = modifier
            .width(trackWidth)
            .height(trackHeight)
            .clip(HyperOs4.PillShape)
            .background(if (checked) HyperOs4.accent(dark) else HyperOs4.dividerSubtle(dark))
            .clickable { onCheckedChange(!checked) },
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 3.dp)
                .size(thumbSize)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/** 设置项风格的一行：左标题副标题 + 右开关，与设置页 SettingRow 视觉一致 */
@Composable
fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    dark: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(HyperOs4.RowHeight)
            .padding(horizontal = HyperOs4.CardPaddingH),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = HyperOs4.itemTitle(dark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            BasicText(
                text = subtitle,
                style = HyperOs4.itemSubtitle(dark),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        HyperSwitch(
            checked = checked,
            dark = dark,
            onCheckedChange = onCheckedChange,
        )
    }
}

/** 说明段落：用于三级设置页里解释某一项的作用 */
@Composable
fun SettingsNote(
    text: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    BasicText(
        text = text,
        style = HyperOs4.caption(dark),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HyperOs4.CardPaddingH, vertical = 10.dp),
    )
}
