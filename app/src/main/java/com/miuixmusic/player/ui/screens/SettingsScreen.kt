package com.miuixmusic.player.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.miuixmusic.player.ui.AppIcons

/** 设置条目数据 */
private data class SettingEntry(
    val title: String,
    val subtitle: String,
)

/** 设置分组数据 */
private data class SettingGroup(val entries: List<SettingEntry>)

private val settingGroups = listOf(
    SettingGroup(
        listOf(
            SettingEntry("外观", "跟随系统 · 主题/取色/模糊"),
            SettingEntry("播放", "音质 极高 · 播放行为"),
            SettingEntry("歌词", "字号/对齐/翻译/辉光"),
        ),
    ),
    SettingGroup(
        listOf(
            SettingEntry("隐私与手势", "无痕模式 · 下滑收起"),
            SettingEntry("网络与缓存", "下载/清理缓存"),
            SettingEntry("备用音源", "未启用 · 解锁无版权歌曲"),
        ),
    ),
    SettingGroup(
        listOf(
            SettingEntry("背屏", "亮屏自动投射 · 虚拟屏"),
        ),
    ),
    SettingGroup(
        listOf(
            SettingEntry("关于 HyperMusic", "版本 0.1.0 · 作者 leimingkl"),
        ),
    ),
)

/**
 * 设置二级页。
 *
 * 布局对齐目标图：大标题 + 副标题，四组圆角卡片，条目右侧箭头。
 * 顶栏做状态栏避让，避免与状态栏文字重叠。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF121212) else Color(0xFFF7F7F8)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFF9A9A9A) else Color(0xFF7C7C7C)
    val cardColor = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val dividerColor = if (dark) Color(0xFF2B2B2B) else Color(0xFFEEEEEE)
    val arrowColor = if (dark) Color(0xFF6E6E6E) else Color(0xFFB4B4B4)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = rememberVectorPainter(AppIcons.Back),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(titleColor),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                BasicText(
                    text = "返回",
                    style = TextStyle(fontSize = 13.sp, color = titleColor),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = "设置",
                style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = titleColor),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = "个性化你的 HyperMusic",
                style = TextStyle(fontSize = 13.sp, color = bodyColor),
            )

            settingGroups.forEach { group ->
                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardColor),
                ) {
                    group.entries.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Toast.makeText(context, "${entry.title} 暂未接入", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = entry.title,
                                    style = TextStyle(fontSize = 15.sp, color = titleColor),
                                )
                                Spacer(Modifier.height(4.dp))
                                BasicText(
                                    text = entry.subtitle,
                                    style = TextStyle(fontSize = 12.sp, color = bodyColor),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Image(
                                painter = rememberVectorPainter(AppIcons.ChevronRight),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(arrowColor),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (index != group.entries.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp)
                                    .height(0.6.dp)
                                    .background(dividerColor),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
