package com.miuixmusic.player.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.Dialog
import com.miuixmusic.player.data.AudioCacheManager
import com.miuixmusic.player.ui.AppIcons
import kotlinx.coroutines.launch

/** 设置条目数据 */
private data class SettingEntry(
    val title: String,
    val subtitle: String,
)

private val appearanceEntries = listOf(
    SettingEntry("外观", "跟随系统 · 主题/取色/模糊"),
    SettingEntry("播放", "音质 极高 · 播放行为"),
    SettingEntry("歌词", "字号/对齐/翻译/辉光"),
)

private val privacyEntries = listOf(
    SettingEntry("隐私与手势", "无痕模式 · 下滑收起"),
    SettingEntry("备用音源", "未启用 · 解锁无版权歌曲"),
)

private val screenEntries = listOf(
    SettingEntry("背屏", "亮屏自动投射 · 虚拟屏"),
)

private val aboutEntries = listOf(
    SettingEntry("关于 HyperMusic", "版本 0.1.0 · 作者 leimingkl"),
)

/**
 * 设置二级页。
 *
 * 布局对齐目标图：大标题 + 副标题，圆角卡片分组，条目右侧箭头。
 * 其中「网络与缓存」为真实交互分组：缓存天数选择、当前占用、立即清理。
 * 顶栏做状态栏避让，避免与状态栏文字重叠。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF121212) else Color(0xFFF7F7F8)
    val titleColor = if (dark) Color(0xFFEDEDED) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFF9A9A9A) else Color(0xFF7C7C7C)
    val cardColor = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val dividerColor = if (dark) Color(0xFF2B2B2B) else Color(0xFFEEEEEE)
    val arrowColor = if (dark) Color(0xFF6E6E6E) else Color(0xFFB4B4B4)

    var cacheDays by remember { mutableStateOf(AudioCacheManager.cacheDays(context)) }
    // -1 表示占用大小还没算出来（IO 线程统计，首帧不阻塞）
    var cacheSize by remember { mutableStateOf(-1L) }
    var showDaysDialog by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }

    LaunchedEffect(cacheDays) {
        cacheSize = AudioCacheManager.totalSize(context)
    }

    val sizeText = if (cacheSize < 0L) "统计中…" else AudioCacheManager.formatSize(cacheSize)
    val daysText = AudioCacheManager.cacheDaysLabel(cacheDays)
    val notReady: (String) -> Unit = { title ->
        Toast.makeText(context, "${title} 暂未接入", Toast.LENGTH_SHORT).show()
    }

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

            Spacer(Modifier.height(16.dp))
            SettingCard(
                entries = appearanceEntries,
                titleColor = titleColor,
                bodyColor = bodyColor,
                cardColor = cardColor,
                dividerColor = dividerColor,
                arrowColor = arrowColor,
                onClick = notReady,
            )

            Spacer(Modifier.height(16.dp))
            CacheCard(
                daysText = daysText,
                sizeText = sizeText,
                clearing = clearing,
                titleColor = titleColor,
                bodyColor = bodyColor,
                cardColor = cardColor,
                dividerColor = dividerColor,
                arrowColor = arrowColor,
                onPickDays = { showDaysDialog = true },
                onRefreshSize = {
                    scope.launch { cacheSize = AudioCacheManager.totalSize(context) }
                },
                onClear = {
                    if (!clearing) {
                        clearing = true
                        scope.launch {
                            AudioCacheManager.clearAll(context)
                            cacheSize = AudioCacheManager.totalSize(context)
                            clearing = false
                            Toast.makeText(context, "缓存已清理", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
            )

            Spacer(Modifier.height(16.dp))
            SettingCard(
                entries = privacyEntries,
                titleColor = titleColor,
                bodyColor = bodyColor,
                cardColor = cardColor,
                dividerColor = dividerColor,
                arrowColor = arrowColor,
                onClick = notReady,
            )

            Spacer(Modifier.height(16.dp))
            SettingCard(
                entries = screenEntries,
                titleColor = titleColor,
                bodyColor = bodyColor,
                cardColor = cardColor,
                dividerColor = dividerColor,
                arrowColor = arrowColor,
                onClick = notReady,
            )

            Spacer(Modifier.height(16.dp))
            SettingCard(
                entries = aboutEntries,
                titleColor = titleColor,
                bodyColor = bodyColor,
                cardColor = cardColor,
                dividerColor = dividerColor,
                arrowColor = arrowColor,
                onClick = notReady,
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showDaysDialog) {
        CacheDaysDialog(
            current = cacheDays,
            dark = dark,
            onDismiss = { showDaysDialog = false },
            onPick = { days ->
                showDaysDialog = false
                cacheDays = days
                AudioCacheManager.setCacheDays(context, days)
                // 改完天数立即按新策略清一次，避免旧缓存继续占用空间
                scope.launch {
                    cacheSize = AudioCacheManager.cleanup(context)
                }
            },
        )
    }
}

/** 普通设置分组卡片：条目点击统一走上层回调 */
@Composable
private fun SettingCard(
    entries: List<SettingEntry>,
    titleColor: Color,
    bodyColor: Color,
    cardColor: Color,
    dividerColor: Color,
    arrowColor: Color,
    onClick: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor),
    ) {
        entries.forEachIndexed { index, entry ->
            SettingRow(
                title = entry.title,
                subtitle = entry.subtitle,
                titleColor = titleColor,
                bodyColor = bodyColor,
                arrowColor = arrowColor,
                onClick = { onClick(entry.title) },
            )
            if (index != entries.lastIndex) {
                SettingDivider(dividerColor = dividerColor)
            }
        }
    }
}

/** 「网络与缓存」分组：缓存天数、当前占用、立即清理 */
@Composable
private fun CacheCard(
    daysText: String,
    sizeText: String,
    clearing: Boolean,
    titleColor: Color,
    bodyColor: Color,
    cardColor: Color,
    dividerColor: Color,
    arrowColor: Color,
    onPickDays: () -> Unit,
    onRefreshSize: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor),
    ) {
        SettingRow(
            title = "网络与缓存",
            subtitle = "已播放的云端歌曲缓存在本地，缓存上限 1GB",
            titleColor = titleColor,
            bodyColor = bodyColor,
            arrowColor = arrowColor,
            showArrow = false,
            onClick = onRefreshSize,
        )
        SettingDivider(dividerColor = dividerColor)
        SettingRow(
            title = "缓存天数",
            subtitle = "超过所选天数的缓存会自动清理",
            titleColor = titleColor,
            bodyColor = bodyColor,
            arrowColor = arrowColor,
            trailing = daysText,
            onClick = onPickDays,
        )
        SettingDivider(dividerColor = dividerColor)
        SettingRow(
            title = "缓存占用",
            subtitle = "超出上限时按最近使用时间淘汰",
            titleColor = titleColor,
            bodyColor = bodyColor,
            arrowColor = arrowColor,
            trailing = sizeText,
            showArrow = false,
            onClick = onRefreshSize,
        )
        SettingDivider(dividerColor = dividerColor)
        SettingRow(
            title = "立即清理缓存",
            subtitle = if (clearing) "正在清理…" else "删除全部已缓存音频，不影响歌单与收藏",
            titleColor = titleColor,
            bodyColor = bodyColor,
            arrowColor = arrowColor,
            showArrow = false,
            onClick = onClear,
        )
    }
}

/** 单条设置项：左侧标题 + 副标题，右侧可选数值与箭头 */
@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    titleColor: Color,
    bodyColor: Color,
    arrowColor: Color,
    trailing: String = "",
    showArrow: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = TextStyle(fontSize = 15.sp, color = titleColor),
            )
            Spacer(Modifier.height(4.dp))
            BasicText(
                text = subtitle,
                style = TextStyle(fontSize = 12.sp, color = bodyColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            BasicText(
                text = trailing,
                style = TextStyle(fontSize = 13.sp, color = bodyColor),
            )
        }
        if (showArrow) {
            Spacer(Modifier.width(8.dp))
            Image(
                painter = rememberVectorPainter(AppIcons.ChevronRight),
                contentDescription = null,
                colorFilter = ColorFilter.tint(arrowColor),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** 卡片内分隔线 */
@Composable
private fun SettingDivider(dividerColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(0.6.dp)
            .background(dividerColor),
    )
}

/** 缓存天数选择弹窗，样式与设置页卡片保持一致，深浅色跟随系统 */
@Composable
private fun CacheDaysDialog(
    current: Int,
    dark: Boolean,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val cardColor = if (dark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val titleColor = if (dark) Color(0xFFF2F2F2) else Color(0xFF1A1A1A)
    val bodyColor = if (dark) Color(0xFF9A9A9A) else Color(0xFF7C7C7C)
    val dividerColor = if (dark) Color(0xFF2B2B2B) else Color(0xFFEEEEEE)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardColor)
                .padding(vertical = 18.dp),
        ) {
            BasicText(
                text = "缓存天数",
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = titleColor),
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = "超期缓存会在启动与播放前自动清理",
                style = TextStyle(fontSize = 12.sp, color = bodyColor),
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(10.dp))
            AudioCacheManager.DAY_OPTIONS.forEach { days ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(days) }
                        .padding(horizontal = 22.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = AudioCacheManager.cacheDaysLabel(days),
                        style = TextStyle(fontSize = 15.sp, color = titleColor),
                        modifier = Modifier.weight(1f),
                    )
                    if (days == current) {
                        BasicText(
                            text = "✓",
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = titleColor),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.6.dp)
                    .background(dividerColor),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDismiss() }
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                BasicText(
                    text = "取消",
                    style = TextStyle(fontSize = 15.sp, color = bodyColor),
                )
            }
        }
    }
}
