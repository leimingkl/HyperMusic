package com.hyper.player.player

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 前台媒体播放服务：持有媒体通知，并把通知栏 / 锁屏的播控动作转发给 [PlaybackController]。
 *
 * 本地队列与云端队列共用同一服务实例：播放开始时由控制器拉起，暂停后退出前台态
 * 但保留通知，便于从通知栏继续控制。
 */
class PlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateJob: Job? = null
    private lateinit var controller: PlaybackController

    override fun onCreate() {
        super.onCreate()
        controller = PlaybackController.get(this)
        PlaybackNotificationManager.ensureChannel(this)
        PlaybackNotificationManager.ensureSession(this, controller)

        // 前台服务必须在 5 秒内进入前台，先用当前状态挂一条通知
        startForegroundCompat(PlaybackNotificationManager.build(this, controller.state.value))

        stateJob = scope.launch {
            controller.state.collect { state ->
                val notification = PlaybackNotificationManager.build(this@PlaybackService, state)
                if (state.isPlaying) {
                    startForegroundCompat(notification)
                } else {
                    // 暂停：退出前台态但保留通知，用户仍可从通知栏恢复播放
                    ServiceCompat.stopForeground(this@PlaybackService, ServiceCompat.STOP_FOREGROUND_DETACH)
                    notificationManager().notify(PlaybackNotificationManager.NOTIFICATION_ID, notification)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREVIOUS -> controller.previous()
            ACTION_TOGGLE -> controller.toggle()
            ACTION_NEXT -> controller.next()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stateJob?.cancel()
        scope.cancel()
        PlaybackNotificationManager.release()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                PlaybackNotificationManager.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            ServiceCompat.startForeground(
                this,
                PlaybackNotificationManager.NOTIFICATION_ID,
                notification,
                0,
            )
        }
    }

    private fun notificationManager(): NotificationManager =
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val ACTION_PREVIOUS = "com.hyper.player.action.PREVIOUS"
        const val ACTION_TOGGLE = "com.hyper.player.action.TOGGLE"
        const val ACTION_NEXT = "com.hyper.player.action.NEXT"

        /** 播放开始时拉起前台服务；已运行时等价于刷新一次通知 */
        fun ensureRunning(context: Context) {
            val intent = Intent(context, PlaybackService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }
}
