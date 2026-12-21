package com.hyper.player.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hyper.player.data.AppSettings
import com.hyper.player.data.AudioCacheManager
import com.hyper.player.ui.AppIcons
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置页通用骨架。
 * 使用 Miuix Scaffold 包裹，因为 OverlayDropdownPreference 的下拉浮层依赖 Scaffold 提供的 MiuixPopupHost，
 * 没有 Scaffold 时下拉菜单不会渲染。
 */
@Composable
internal fun SettingsPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    content: @Composable () -> Unit,
) {
    Scaffold(modifier = modifier.fillMaxSize()) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.background)
                .statusBarsPadding(),
        ) {
            SettingsTopBar(title = title, onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                content()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** 设置页顶栏：返回按钮 + 标题 */
@Composable
internal fun SettingsTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable { onBack() },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(AppIcons.Back),
                contentDescription = "返回",
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onBackground),
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(text = title, style = MiuixTheme.textStyles.title2)
    }
}

/** 设置分组：标题使用 Miuix SmallTitle，内容由调用方填入 Card */
@Composable
internal fun SettingGroup(
    title: String,
    dark: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SmallTitle(text = title)
        content()
    }
}

/** 设置项容器：Miuix Card，内部由 preference 组件自行管理左右内边距 */
@Composable
internal fun SettingCard(
    dark: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        content()
    }
}

/** 说明段落：用于三级设置页解释某一组设置项的作用 */
@Composable
internal fun SettingNote(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onBackgroundVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** 设置首页：全部条目改用 miuix-preference 的 ArrowPreference */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenNetworkCache: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenPlayback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val followSystemDark by AppSettings.followSystemDark.collectAsState()
    val themeMode by AppSettings.themeMode.collectAsState()
    val qualityValue by AppSettings.quality.collectAsState()
    val appearanceValue = when {
        followSystemDark -> "跟随系统"
        themeMode == AppSettings.THEME_DARK -> "深色"
        else -> "浅色"
    }

    var cacheDays by remember { mutableStateOf(AudioCacheManager.cacheDays(context)) }
    var cacheSize by remember { mutableStateOf(-1L) }
    val daysText = AudioCacheManager.cacheDaysLabel(cacheDays)
    val sizeText = if (cacheSize < 0L) "统计中…" else AudioCacheManager.formatSize(cacheSize)
    val notReady: (String) -> Unit = { label ->
        Toast.makeText(context, "$label 暂未接入", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(Unit) {
        cacheDays = AudioCacheManager.cacheDays(context)
        cacheSize = AudioCacheManager.totalSize(context)
    }

    SettingsPageScaffold(title = "设置", onBack = onBack, modifier = modifier) {
        SettingGroup(title = "外观与播放") {
            SettingCard {
                ArrowPreference(
                    title = "外观",
                    summary = "深浅色模式 · ${AppSettings.bottomBarLabel()}",
                    onClick = onOpenAppearance,
                )
                HorizontalDivider()
                ArrowPreference(
                    title = "播放",
                    summary = "音质档位 · ${AppSettings.qualityTitleOf(qualityValue)}",
                    onClick = onOpenPlayback,
                )
            }
        }

        SettingGroup(title = "网络与缓存") {
            SettingCard {
                ArrowPreference(
                    title = "网络与缓存",
                    summary = "缓存 $daysText · 占用 $sizeText",
                    onClick = onOpenNetworkCache,
                )
            }
        }

        SettingGroup(title = "隐私与手势") {
            SettingCard {
                ArrowPreference(
                    title = "隐私与手势",
                    summary = "无痕模式 · 下滑收起",
                    onClick = { notReady("隐私与手势") },
                )
            }
        }

        SettingGroup(title = "关于") {
            SettingCard {
                ArrowPreference(
                    title = "关于 HyperMusic",
                    summary = "版本 0.1.0 · 作者 leimingkl",
                    onClick = { notReady("关于") },
                )
            }
        }

        SettingNote("外观页可调整深浅色与底栏样式；播放页可切换在线音质档位。")
    }
}

/** 网络与缓存：缓存天数改为 OverlayDropdownPreference，占用与清理改为 ArrowPreference */
@Composable
fun NetworkCacheScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cacheDays by remember { mutableStateOf(AudioCacheManager.cacheDays(context)) }
    var cacheSize by remember { mutableStateOf(-1L) }
    var clearing by remember { mutableStateOf(false) }
    val sizeText = if (cacheSize < 0L) "统计中…" else AudioCacheManager.formatSize(cacheSize)
    val dayLabels = remember { AudioCacheManager.DAY_OPTIONS.map { AudioCacheManager.cacheDaysLabel(it) } }

    LaunchedEffect(Unit) {
        cacheDays = AudioCacheManager.cacheDays(context)
        cacheSize = AudioCacheManager.totalSize(context)
    }
    LaunchedEffect(cacheDays) {
        cacheSize = AudioCacheManager.totalSize(context)
    }

    SettingsPageScaffold(title = "网络与缓存", onBack = onBack, modifier = modifier) {
        SettingGroup(title = "缓存策略") {
            SettingCard {
                OverlayDropdownPreference(
                    title = "缓存保留天数",
                    summary = "超过保留天数的缓存会在清理时移除",
                    items = dayLabels,
                    selectedIndex = AudioCacheManager.DAY_OPTIONS.indexOf(cacheDays).coerceAtLeast(0),
                    onSelectedIndexChange = { index ->
                        AudioCacheManager.DAY_OPTIONS.getOrNull(index)?.let { days ->
                            AudioCacheManager.setCacheDays(context, days)
                            cacheDays = days
                        }
                    },
                )
                HorizontalDivider()
                ArrowPreference(
                    title = "当前占用",
                    summary = sizeText,
                    enabled = false,
                    onClick = {},
                )
                HorizontalDivider()
                ArrowPreference(
                    title = if (clearing) "正在清理…" else "立即清理缓存",
                    summary = "只清理超过保留天数的缓存文件",
                    enabled = !clearing,
                    onClick = {
                        clearing = true
                        scope.launch {
                            AudioCacheManager.cleanup(context)
                            cacheSize = AudioCacheManager.totalSize(context)
                            clearing = false
                        }
                    },
                )
            }
        }

        SettingNote("缓存上限 1 GB，超出后优先淘汰最旧的缓存文件；清理只删除过期缓存，不影响本地音乐文件。")
    }
}
