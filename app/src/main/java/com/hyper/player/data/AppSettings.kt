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

    /** 偏好存储文件名与各设置项键名 */
    const val PREFS_NAME = "hyper_app_settings"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_FOLLOW_SYSTEM = "follow_system_dark"
    const val KEY_PLAY_QUALITY = "play_quality"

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

    private val _themeMode = MutableStateFlow(THEME_SYSTEM)
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _followSystemDark = MutableStateFlow(true)
    val followSystemDark: StateFlow<Boolean> = _followSystemDark.asStateFlow()

    private val _quality = MutableStateFlow(QUALITY_STANDARD)
    val quality: StateFlow<String> = _quality.asStateFlow()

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
