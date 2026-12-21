package com.hyper.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import com.hyper.player.data.AppSettings
import com.hyper.player.data.AudioCacheManager
import com.hyper.player.data.CheckinManager
import com.hyper.player.data.KugouAccountSync
import com.hyper.player.player.CloudPlayback
import com.hyper.player.player.PlaybackNotificationManager
import com.hyper.player.ui.MainApp
import com.hyper.player.ui.theme.HyperMiuixDarkColors
import com.hyper.player.ui.theme.HyperMiuixLightColors
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 通知渠道尽早建好，播放时前台服务才能直接挂出媒体通知
        PlaybackNotificationManager.ensureChannel(applicationContext)
        // 冷启动先载入偏好，再把持久化的音质档位同步给云端解析入口
        AppSettings.init(applicationContext)
        CloudPlayback.setQuality(AppSettings.quality.value)
        setContent {
            // 外观偏好：followSystemDark 优先，其次由 themeMode 决定手动浅/深
            val followSystemDark by AppSettings.followSystemDark.collectAsState()
            val themeMode by AppSettings.themeMode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            // AppSettings.isDark 已经把「跟随系统」与「手动模式」合并成最终深色判定
            val dark = AppSettings.isDark(systemDark)
            val colorSchemeMode = when {
                // 跟随系统：交给 Miuix 的 System 模式，系统切换深浅时自动跟随
                followSystemDark -> ColorSchemeMode.System
                // 手动模式：直接用 isDark 的结果锁定，避免再次被系统设置覆盖
                dark -> ColorSchemeMode.Dark
                else -> ColorSchemeMode.Light
            }
            // 偏好变更即重建控制器（themeMode 作为 key 一起读取，保证手动切换立即生效）
            val controller = remember(colorSchemeMode, themeMode) {
                ThemeController(
                    colorSchemeMode = colorSchemeMode,
                    lightColors = HyperMiuixLightColors,
                    darkColors = HyperMiuixDarkColors,
                )
            }
            // Android 13+ 通知需要运行时授权，否则媒体通知不显示
            val notificationPermission = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        applicationContext,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            LaunchedEffect(Unit) {
                // 启动即按缓存天数与容量上限清理一次（IO 线程，不阻塞首屏）
                launch { AudioCacheManager.cleanup(applicationContext) }
                launch { CheckinManager.autoCheckinIfNeeded(applicationContext) }
                // 冷启动刷新昵称 / 头像 / 会员到期时间：数据落库后各页面直接读缓存，无需各自请求
                launch { KugouAccountSync.refresh(applicationContext) }
            }
            MiuixTheme(controller = controller) {
                MainApp()
            }
        }
    }
}
