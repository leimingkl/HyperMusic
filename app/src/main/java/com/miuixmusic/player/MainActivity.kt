package com.miuixmusic.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.miuixmusic.player.data.AudioCacheManager
import com.miuixmusic.player.data.CheckinManager
import com.miuixmusic.player.data.KugouAccountSync
import com.miuixmusic.player.ui.MainApp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val controller = remember { ThemeController(ColorSchemeMode.System) }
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
