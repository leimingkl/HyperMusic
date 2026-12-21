package com.hyper.player.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hyper.player.data.AppSettings
import com.hyper.player.data.AudioCacheManager
import com.hyper.player.ui.AppIcons
import com.hyper.player.ui.theme.HyperOs4
import kotlinx.coroutines.launch

/**
 * 三级设置页通用骨架：顶栏 + 可滚动内容区，背景、圆角与间距全部沿用设置页令牌。
 * 外观/播放等三级页共用，保证风格与设置首页完全一致。
 */
@Composable
internal fun SettingsPageScaffold(
    title: String,
    dark: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HyperOs4.background(dark))
            .statusBarsPadding(),
    ) {
        SettingsTopBar(title = title, onBack = onBack, dark = dark)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HyperOs4.ScreenPaddingH)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(HyperOs4.GroupSpacing),
        ) {
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}


/** 设置条目数据 */
private data class SettingEntry(
    val title: String,
    val subtitle: String,
)

private val aboutEntries = listOf(
    SettingEntry("关于 HyperMusic", "版本 0.1.0 · 作者 leimingkl"),
)

/**
 * 设置二级页（HyperOS 4 设置样式）。
 *
 * 只保留分组入口：「网络与缓存」不再内联缓存交互，改为单条入口并显示缓存天数与占用摘要，
 * 具体的天数选择 / 占用统计 / 立即清理统一收敛到三级页 [NetworkCacheScreen]。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenNetworkCache: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenPlayback: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val dark = AppSettings.isDark(isSystemInDarkTheme())
    // 外观/音质摘要实时订阅，三级页改动返回本页立即反映最新值
    val followSystemDark by AppSettings.followSystemDark.collectAsState()
    val themeMode by AppSettings.themeMode.collectAsState()
    val qualityValue by AppSettings.quality.collectAsState()
    val appearanceValue = when {
        followSystemDark -> "跟随系统"
        themeMode == AppSettings.THEME_DARK -> "深色"
        else -> "浅色"
    }

    var cacheDays by remember { mutableStateOf(AudioCacheManager.cacheDays(context)) }
    // -1 表示占用大小还没算出来（IO 线程统计，首帧不阻塞）
    var cacheSize by remember { mutableStateOf(-1L) }

    // 每次从三级页返回时本页会重建，摘要随之刷新
    LaunchedEffect(Unit) {
        cacheDays = AudioCacheManager.cacheDays(context)
        cacheSize = AudioCacheManager.totalSize(context)
    }

    val sizeText = if (cacheSize < 0L) "统计中…" else AudioCacheManager.formatSize(cacheSize)
    val daysText = AudioCacheManager.cacheDaysLabel(cacheDays)
    val notReady: (String) -> Unit = { title ->
        Toast.makeText(context, "$title 暂未接入", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HyperOs4.background(dark))
            .statusBarsPadding(),
    ) {
        SettingsTopBar(title = "设置", onBack = onBack, dark = dark)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HyperOs4.ScreenPaddingH)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(HyperOs4.GroupSpacing),
        ) {
            BasicText(
                text = "外观、播放与本地缓存",
                style = HyperOs4.pageSubtitle(dark),
            )

            SettingGroup(dark = dark, title = "外观与播放") {
                SettingCard(dark = dark) {
                    SettingRow(
                        title = "外观",
                        subtitle = "深浅色模式 · 跟随系统",
                        valueText = appearanceValue,
                        dark = dark,
                        onClick = onOpenAppearance,
                    )
                    SettingDivider(HyperOs4.dividerSubtle(dark))
                    SettingRow(
                        title = "播放",
                        subtitle = "音质档位 · 播放行为",
                        valueText = AppSettings.qualityTitleOf(qualityValue),
                        dark = dark,
                        onClick = onOpenPlayback,
                    )
                    SettingDivider(HyperOs4.dividerSubtle(dark))
                    SettingRow(
                        title = "歌词",
                        subtitle = "字号/对齐/翻译/辉光",
                        dark = dark,
                        onClick = { notReady("歌词") },
                    )
                }
            }

            SettingGroup(dark = dark, title = "网络与缓存") {
                SettingCard(dark = dark) {
                    SettingRow(
                        title = "网络与缓存",
                        subtitle = "缓存 $daysText · 占用 $sizeText",
                        dark = dark,
                        onClick = onOpenNetworkCache,
                    )
                }
            }

            SettingGroup(dark = dark, title = "隐私与手势") {
                SettingCard(dark = dark) {
                    SettingRow(
                        title = "隐私与手势",
                        subtitle = "无痕模式 · 下滑收起",
                        dark = dark,
                        onClick = { notReady("隐私与手势") },
                    )
                }
            }

            SettingGroup(dark = dark, title = "关于") {
                SettingCard(dark = dark) {
                    aboutEntries.forEachIndexed { index, entry ->
                        SettingRow(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            dark = dark,
                            onClick = { notReady(entry.title) },
                        )
                        if (index != aboutEntries.lastIndex) {
                            SettingDivider(HyperOs4.dividerSubtle(dark))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * 三级页：网络与缓存。
 *
 * 缓存天数选择、当前占用统计、立即清理三项都收敛在此页，数据全部复用 [AudioCacheManager]，
 * 不改动任何缓存策略本身。
 */
@Composable
fun NetworkCacheScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = isSystemInDarkTheme()

    var cacheDays by remember { mutableStateOf(AudioCacheManager.cacheDays(context)) }
    var cacheSize by remember { mutableStateOf(-1L) }
    var showDaysDialog by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }

    LaunchedEffect(cacheDays) {
        cacheSize = AudioCacheManager.totalSize(context)
    }

    val sizeText = if (cacheSize < 0L) "统计中…" else AudioCacheManager.formatSize(cacheSize)
    val daysText = AudioCacheManager.cacheDaysLabel(cacheDays)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HyperOs4.background(dark))
            .statusBarsPadding(),
    ) {
        SettingsTopBar(title = "网络与缓存", onBack = onBack, dark = dark)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HyperOs4.ScreenPaddingH)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(HyperOs4.GroupSpacing),
        ) {
            SettingGroup(dark = dark, title = "缓存策略") {
                SettingCard(dark = dark) {
                    SettingRow(
                        title = "缓存天数",
                        subtitle = "超过保留天数的缓存会在启动时自动清理",
                        valueText = daysText,
                        dark = dark,
                        onClick = { showDaysDialog = true },
                    )
                    SettingDivider(HyperOs4.dividerSubtle(dark))
                    SettingRow(
                        title = "当前占用",
                        subtitle = "已下载的音频临时文件",
                        valueText = sizeText,
                        showArrow = false,
                        enabled = false,
                        dark = dark,
                        onClick = {},
                    )
                    SettingDivider(HyperOs4.dividerSubtle(dark))
                    SettingRow(
                        title = "立即清理缓存",
                        subtitle = "清空全部已缓存的音频文件",
                        valueText = if (clearing) "清理中…" else "",
                        showArrow = false,
                        dark = dark,
                        onClick = {
                            if (clearing) return@SettingRow
                            clearing = true
                            scope.launch {
                                val ok = runCatching { AudioCacheManager.clearAll(context) }
                                    .getOrDefault(false)
                                cacheSize = AudioCacheManager.totalSize(context)
                                clearing = false
                                Toast.makeText(
                                    context,
                                    if (ok) "缓存已清理" else "清理失败，请稍后重试",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                }
            }

            BasicText(
                text = "缓存仅保存最近播放过的音频临时文件，超出保留天数或总量上限（1 GB）时自动清理，不会影响本地音乐文件。",
                style = HyperOs4.caption(dark),
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDaysDialog) {
        CacheDaysDialog(
            current = cacheDays,
            dark = dark,
            onDismiss = { showDaysDialog = false },
            onSelect = { days ->
                cacheDays = days
                AudioCacheManager.setCacheDays(context, days)
                showDaysDialog = false
            },
        )
    }
}

/** 页面顶栏：返回 + 大标题 */
@Composable
internal fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    dark: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(HyperOs4.InnerShape)
                .clickable { onBack() },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(AppIcons.Back),
                contentDescription = "返回",
                colorFilter = ColorFilter.tint(HyperOs4.title(dark)),
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        BasicText(
            text = title,
            style = HyperOs4.pageTitle(dark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 分组：标题 + 卡片 */
@Composable
internal fun SettingGroup(
    dark: Boolean,
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(
            text = title,
            style = HyperOs4.groupTitle(dark),
            modifier = Modifier.padding(start = 4.dp),
        )
        content()
    }
}

/** 分组卡片容器 */
@Composable
internal fun SettingCard(
    dark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(HyperOs4.CardShape)
            .background(HyperOs4.cardSubtle(dark)),
        content = { content() },
    )
}

/** 单条设置项：标题 + 副标题 + 右侧值 + 箭头 */
@Composable
internal fun SettingRow(
    title: String,
    subtitle: String,
    dark: Boolean,
    onClick: () -> Unit,
    valueText: String = "",
    showArrow: Boolean = true,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HyperOs4.RowHeight)
            .clickable(enabled = enabled) { onClick() }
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
        if (valueText.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            BasicText(
                text = valueText,
                style = HyperOs4.itemValue(dark),
                maxLines = 1,
            )
        }
        if (showArrow) {
            Spacer(Modifier.width(4.dp))
            Image(
                painter = rememberVectorPainter(AppIcons.ChevronRight),
                contentDescription = null,
                colorFilter = ColorFilter.tint(HyperOs4.arrow(dark)),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** 条目之间的细分隔线 */
@Composable
internal fun SettingDivider(color: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = HyperOs4.CardPaddingH)
            .height(0.6.dp)
            .background(color),
    )
}

/** 缓存天数选择弹窗 */
@Composable
private fun CacheDaysDialog(
    current: Int,
    dark: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(HyperOs4.CardShape)
                .background(HyperOs4.card(dark))
                .padding(vertical = 16.dp),
        ) {
            BasicText(
                text = "缓存天数",
                style = HyperOs4.itemTitle(dark).copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(4.dp))
            BasicText(
                text = "超过保留天数的缓存会被自动清理",
                style = HyperOs4.caption(dark),
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(12.dp))
            AudioCacheManager.DAY_OPTIONS.forEach { days ->
                val selected = days == current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clickable { onSelect(days) }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = AudioCacheManager.cacheDaysLabel(days),
                        style = HyperOs4.itemTitle(dark).copy(
                            color = if (selected) HyperOs4.accentBlue(dark) else HyperOs4.title(dark),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        BasicText(
                            text = "已选",
                            style = HyperOs4.caption(dark).copy(color = HyperOs4.accentBlue(dark)),
                        )
                    }
                }
            }
        }
    }
}
