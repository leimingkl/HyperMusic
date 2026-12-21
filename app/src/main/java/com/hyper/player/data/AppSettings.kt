package com.hyper.player.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 全局偏好设置：外观深浅色 / 播放音质。
 *
 * 持久化统一走 SharedPreferences（键名集中在本文件常量中），
 * 内存侧用 StateFlow 暴露，页面可直接 collectAsState 订阅，实现"切换即时生效"。
 * 冷启动时由 MainActivity 调用 [init] 载入一次。
 */
object AppSettings {

    // ---- 外观深浅色 ----
    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    // ---- 播放音质（取值与 KugouApi.QUALITIES 的下标档位对齐）----
    const val QUALITY_STANDARD = "128"
    const val QUALITY_HIGH = "320"
    const val QUALITY_LOSSLESS = "flac"
    const val QUALITY_HIRES = "high"

    // ---- 底栏样式（对应 Miuix FloatingNavigationBar / NavigationBar）----
    const val BAR_STYLE_FLOATING = "floating"
    const val BAR_STYLE_STANDARD = "standard"

    // ---- 底栏显示模式（仅常规式 NavigationBar 生效）----
    const val BAR_MODE_ICON_TEXT = "icon_text"
    const val BAR_MODE_ICON_ONLY = "icon_only"
    const val BAR_MODE_ICON_SELECTED = "icon_selected"

    // ---- 底栏背景配色来源 ----
    const val BAR_COLOR_THEME = "theme"
    const val BAR_COLOR_CONTAINER = "container"
    const val BAR_COLOR_PRESET = "preset"

    // ---- 底栏选中图标颜色来源 ----
    const val BAR_SELECTED_COLOR_THEME = "theme"
    const val BAR_SELECTED_COLOR_PRESET = "preset"

    /** 偏好存储文件名与各设置项键名 */
    const val PREFS_NAME = "hyper_app_settings"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_FOLLOW_SYSTEM = "follow_system_dark"
    const val KEY_PLAY_QUALITY = "play_quality"

    // ---- 底栏设置键名 ----
    const val KEY_BAR_STYLE = "bar_style"
    const val KEY_BAR_DISPLAY_MODE = "bar_display_mode"
    const val KEY_BAR_COLOR_MODE = "bar_color_mode"
    const val KEY_BAR_COLOR_PRESET = "bar_color_preset"
    const val KEY_BAR_SELECTED_COLOR_MODE = "bar_selected_color_mode"
    const val KEY_BAR_SELECTED_COLOR_PRESET = "bar_selected_color_preset"
    const val KEY_BAR_CORNER_RADIUS = "bar_corner_radius_index"
    const val KEY_BAR_MARGIN = "bar_margin_index"
    const val KEY_BAR_SHADOW = "bar_shadow_index"
    const val KEY_BAR_SHOW_DIVIDER = "bar_show_divider"
    const val KEY_BAR_WINDOW_INSETS = "bar_window_insets"

    /** 音质档位：value 为请求酷狗接口时使用的档位标识 */
    data class QualityOption(
        val value: String,
        val title: String,
        val subtitle: String,
    )

    val qualityOptions = listOf(
        QualityOption(QUALITY_STANDARD, "标准", "128kbps · 省流量，弱网优先"),
        QualityOption(QUALITY_HIGH, "较高", "320kbps · 音质与流量均衡"),
        QualityOption(QUALITY_LOSSLESS, "无损", "FLAC · 需要账号无损权限"),
        QualityOption(QUALITY_HIRES, "Hi-Res", "母带级 · 需要会员权限"),
    )

    fun qualityTitleOf(value: String): String =
        qualityOptions.firstOrNull { it.value == value }?.title ?: qualityOptions.first().title

    // ------------------------------------------------------------------
    // 底栏外观选项表：options 存真实值，labels 为设置页展示文案，二者下标严格对齐
    // ------------------------------------------------------------------
    val barStyleOptions = listOf(BAR_STYLE_FLOATING, BAR_STYLE_STANDARD)
    val barStyleLabels = listOf("悬浮式（浮动胶囊）", "常规式（贴底通栏）")

    val barDisplayModeOptions = listOf(BAR_MODE_ICON_TEXT, BAR_MODE_ICON_ONLY, BAR_MODE_ICON_SELECTED)
    val barDisplayModeLabels = listOf("图标 + 文字", "仅图标", "图标 + 选中文字")

    val barColorModeOptions = listOf(BAR_COLOR_THEME, BAR_COLOR_CONTAINER, BAR_COLOR_PRESET)
    val barColorModeLabels = listOf("跟随主题", "主题容器色", "自定义预设色")

    /** 自定义背景预设色（与 MiuixBottomBar 中的 bottomBarBackgroundPresets 一一对应） */
    val barColorPresetLabels = listOf("云雾白", "晨曦灰", "浅碧", "暗夜黑", "品牌绿")

    val barSelectedColorModeOptions = listOf(BAR_SELECTED_COLOR_THEME, BAR_SELECTED_COLOR_PRESET)
    val barSelectedColorModeLabels = listOf("跟随主题", "自定义选中色")

    /** 自定义选中图标色（与 MiuixBottomBar 中的 bottomBarSelectedPresets 一一对应） */
    val barSelectedColorPresetLabels = listOf("Hyper 绿", "天青蓝", "暖橙", "紫罗兰", "纯白")

    /** 圆角候选值（dp），仅悬浮式底栏生效 */
    val barCornerRadiusValues = listOf(0f, 16f, 24f, 28f, 36f)
    val barCornerRadiusLabels = listOf("0 dp（直角）", "16 dp", "24 dp", "28 dp（默认）", "36 dp")

    /** 水平外边距候选值（dp），仅悬浮式底栏生效 */
    val barMarginValues = listOf(0f, 8f, 12f, 20f, 36f)
    val barMarginLabels = listOf("0 dp（满宽）", "8 dp", "12 dp", "20 dp", "36 dp（默认）")

    /** 阴影高度候选值（dp），仅悬浮式底栏生效 */
    val barShadowValues = listOf(0f, 1f, 4f, 8f, 12f)
    val barShadowLabels = listOf("无阴影", "1 dp（默认）", "4 dp", "8 dp", "12 dp")

    private val _themeMode = MutableStateFlow(THEME_SYSTEM)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _followSystemDark = MutableStateFlow(true)
    val followSystemDark: StateFlow<Boolean> = _followSystemDark.asStateFlow()

    private val _quality = MutableStateFlow(QUALITY_STANDARD)
    val quality: StateFlow<String> = _quality.asStateFlow()

    // ---- 底栏外观状态（默认值与 Miuix 组件默认表现一致）----
    private val _barStyle = MutableStateFlow(BAR_STYLE_FLOATING)
    val barStyle: StateFlow<String> = _barStyle.asStateFlow()

    private val _barDisplayMode = MutableStateFlow(BAR_MODE_ICON_TEXT)
    val barDisplayMode: StateFlow<String> = _barDisplayMode.asStateFlow()

    private val _barColorMode = MutableStateFlow(BAR_COLOR_THEME)
    val barColorMode: StateFlow<String> = _barColorMode.asStateFlow()

    private val _barColorPreset = MutableStateFlow(0)
    val barColorPreset: StateFlow<Int> = _barColorPreset.asStateFlow()

    private val _barSelectedColorMode = MutableStateFlow(BAR_SELECTED_COLOR_THEME)
    val barSelectedColorMode: StateFlow<String> = _barSelectedColorMode.asStateFlow()

    private val _barSelectedColorPreset = MutableStateFlow(0)
    val barSelectedColorPreset: StateFlow<Int> = _barSelectedColorPreset.asStateFlow()

    private val _barCornerRadiusIndex = MutableStateFlow(3)
    val barCornerRadiusIndex: StateFlow<Int> = _barCornerRadiusIndex.asStateFlow()

    private val _barMarginIndex = MutableStateFlow(4)
    val barMarginIndex: StateFlow<Int> = _barMarginIndex.asStateFlow()

    private val _barShadowIndex = MutableStateFlow(1)
    val barShadowIndex: StateFlow<Int> = _barShadowIndex.asStateFlow()

    private val _barShowDivider = MutableStateFlow(false)
    val barShowDivider: StateFlow<Boolean> = _barShowDivider.asStateFlow()

    private val _barWindowInsets = MutableStateFlow(true)
    val barWindowInsets: StateFlow<Boolean> = _barWindowInsets.asStateFlow()

    fun barCornerRadiusDp(): Float = barCornerRadiusValues.getOrElse(_barCornerRadiusIndex.value) { 28f }

    fun barMarginDp(): Float = barMarginValues.getOrElse(_barMarginIndex.value) { 36f }

    fun barShadowDp(): Float = barShadowValues.getOrElse(_barShadowIndex.value) { 1f }

    /** 设置页「外观」入口的摘要文案 */
    fun bottomBarLabel(): String {
        val styleLabel = barStyleLabels.getOrElse(barStyleOptions.indexOf(_barStyle.value)) { barStyleLabels.first() }
        val modeLabel = barDisplayModeLabels.getOrElse(barDisplayModeOptions.indexOf(_barDisplayMode.value)) { barDisplayModeLabels.first() }
        return if (_barStyle.value == BAR_STYLE_STANDARD) "$styleLabel · $modeLabel" else styleLabel
    }

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 冷启动载入磁盘值，需在 setContent 之前调用 */
    fun init(context: Context) {
        val p = prefs(context)
        val storedMode = p.getString(KEY_THEME_MODE, null)
        _themeMode.value = if (storedMode == THEME_LIGHT || storedMode == THEME_DARK) storedMode else THEME_SYSTEM
        _followSystemDark.value = p.getBoolean(KEY_FOLLOW_SYSTEM, true)
        val storedQuality = p.getString(KEY_PLAY_QUALITY, null)
        _quality.value = if (qualityOptions.any { it.value == storedQuality }) {
            storedQuality ?: QUALITY_STANDARD
        } else {
            QUALITY_STANDARD
        }
        loadBottomBarSettings(p)
    }

    /** 读取底栏设置，非法值回退默认值 */
    private fun loadBottomBarSettings(p: android.content.SharedPreferences) {
        val style = p.getString(KEY_BAR_STYLE, null)
        _barStyle.value = if (style != null && style in barStyleOptions) style else BAR_STYLE_FLOATING

        val displayMode = p.getString(KEY_BAR_DISPLAY_MODE, null)
        _barDisplayMode.value =
            if (displayMode != null && displayMode in barDisplayModeOptions) displayMode else BAR_MODE_ICON_TEXT

        val colorMode = p.getString(KEY_BAR_COLOR_MODE, null)
        _barColorMode.value =
            if (colorMode != null && colorMode in barColorModeOptions) colorMode else BAR_COLOR_THEME

        val selectedColorMode = p.getString(KEY_BAR_SELECTED_COLOR_MODE, null)
        _barSelectedColorMode.value =
            if (selectedColorMode != null && selectedColorMode in barSelectedColorModeOptions) {
                selectedColorMode
            } else {
                BAR_SELECTED_COLOR_THEME
            }

        _barColorPreset.value = p.getInt(KEY_BAR_COLOR_PRESET, 0)
            .coerceIn(0, barColorPresetLabels.lastIndex.coerceAtLeast(0))
        _barSelectedColorPreset.value = p.getInt(KEY_BAR_SELECTED_COLOR_PRESET, 0)
            .coerceIn(0, barSelectedColorPresetLabels.lastIndex.coerceAtLeast(0))
        _barCornerRadiusIndex.value = p.getInt(KEY_BAR_CORNER_RADIUS, 3)
            .coerceIn(0, barCornerRadiusValues.lastIndex)
        _barMarginIndex.value = p.getInt(KEY_BAR_MARGIN, 4)
            .coerceIn(0, barMarginValues.lastIndex)
        _barShadowIndex.value = p.getInt(KEY_BAR_SHADOW, 1)
            .coerceIn(0, barShadowValues.lastIndex)
        _barShowDivider.value = p.getBoolean(KEY_BAR_SHOW_DIVIDER, false)
        _barWindowInsets.value = p.getBoolean(KEY_BAR_WINDOW_INSETS, true)
    }

    /** 手动选择深浅色：同时关闭"跟随系统"，否则手动选择不会生效 */
    fun setThemeMode(context: Context, mode: String) {
        val normalized = when (mode) {
            THEME_DARK -> THEME_DARK
            THEME_LIGHT -> THEME_LIGHT
            else -> THEME_SYSTEM
        }
        _themeMode.value = normalized
        prefs(context).edit().putString(KEY_THEME_MODE, normalized).apply()
    }

    fun setFollowSystemDark(context: Context, follow: Boolean) {
        _followSystemDark.value = follow
        prefs(context).edit().putBoolean(KEY_FOLLOW_SYSTEM, follow).apply()
    }

    /** 音质：非法档位直接忽略，避免把脏值写进缓存键导致取地址失败 */
    fun setQuality(context: Context, quality: String) {
        if (qualityOptions.none { it.value == quality }) return
        _quality.value = quality
        prefs(context).edit().putString(KEY_PLAY_QUALITY, quality).apply()
    }

    // ---------------- 底栏外观 setter ----------------

    fun setBarStyle(context: Context, style: String) {
        val normalized = if (style in barStyleOptions) style else BAR_STYLE_FLOATING
        _barStyle.value = normalized
        prefs(context).edit().putString(KEY_BAR_STYLE, normalized).apply()
    }

    fun setBarDisplayMode(context: Context, mode: String) {
        val normalized = if (mode in barDisplayModeOptions) mode else BAR_MODE_ICON_TEXT
        _barDisplayMode.value = normalized
        prefs(context).edit().putString(KEY_BAR_DISPLAY_MODE, normalized).apply()
    }

    fun setBarColorMode(context: Context, mode: String) {
        val normalized = if (mode in barColorModeOptions) mode else BAR_COLOR_THEME
        _barColorMode.value = normalized
        prefs(context).edit().putString(KEY_BAR_COLOR_MODE, normalized).apply()
    }

    fun setBarColorPreset(context: Context, index: Int) {
        val normalized = index.coerceIn(0, barColorPresetLabels.lastIndex.coerceAtLeast(0))
        _barColorPreset.value = normalized
        prefs(context).edit().putInt(KEY_BAR_COLOR_PRESET, normalized).apply()
    }

    fun setBarSelectedColorMode(context: Context, mode: String) {
        val normalized = if (mode in barSelectedColorModeOptions) mode else BAR_SELECTED_COLOR_THEME
        _barSelectedColorMode.value = normalized
        prefs(context).edit().putString(KEY_BAR_SELECTED_COLOR_MODE, normalized).apply()
    }

    fun setBarSelectedColorPreset(context: Context, index: Int) {
        val normalized = index.coerceIn(0, barSelectedColorPresetLabels.lastIndex.coerceAtLeast(0))
        _barSelectedColorPreset.value = normalized
        prefs(context).edit().putInt(KEY_BAR_SELECTED_COLOR_PRESET, normalized).apply()
    }

    fun setBarCornerRadiusIndex(context: Context, index: Int) {
        val normalized = index.coerceIn(0, barCornerRadiusValues.lastIndex)
        _barCornerRadiusIndex.value = normalized
        prefs(context).edit().putInt(KEY_BAR_CORNER_RADIUS, normalized).apply()
    }

    fun setBarMarginIndex(context: Context, index: Int) {
        val normalized = index.coerceIn(0, barMarginValues.lastIndex)
        _barMarginIndex.value = normalized
        prefs(context).edit().putInt(KEY_BAR_MARGIN, normalized).apply()
    }

    fun setBarShadowIndex(context: Context, index: Int) {
        val normalized = index.coerceIn(0, barShadowValues.lastIndex)
        _barShadowIndex.value = normalized
        prefs(context).edit().putInt(KEY_BAR_SHADOW, normalized).apply()
    }

    fun setBarShowDivider(context: Context, show: Boolean) {
        _barShowDivider.value = show
        prefs(context).edit().putBoolean(KEY_BAR_SHOW_DIVIDER, show).apply()
    }

    fun setBarWindowInsets(context: Context, enabled: Boolean) {
        _barWindowInsets.value = enabled
        prefs(context).edit().putBoolean(KEY_BAR_WINDOW_INSETS, enabled).apply()
    }

    /** 当前是否深色：跟随系统时用系统值，否则用手动选择的档位 */
    fun isDark(systemDark: Boolean): Boolean =
        if (_followSystemDark.value) systemDark else _themeMode.value == THEME_DARK

    /** 外观设置的一行摘要文案，供设置首页入口副标题使用 */
    fun appearanceLabel(): String = when {
        _followSystemDark.value -> "跟随系统"
        _themeMode.value == THEME_DARK -> "深色"
        else -> "浅色"
    }
}
