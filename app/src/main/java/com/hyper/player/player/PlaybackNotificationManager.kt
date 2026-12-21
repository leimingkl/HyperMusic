package com.hyper.player.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import android.support.v4.media.session.MediaSessionCompat
import com.hyper.player.MainActivity
import com.hyper.player.R

/**
 * 小米 / Android 媒体通知与会话管理。
 *
 * 结构：MediaSessionCompat 负责锁屏与系统媒体面板，NotificationCompat + MediaStyle
 * 负责通知栏样式，[PlaybackService] 持有前台服务并驱动通知更新。
 * 本地播放与云端播放共用同一套通知，控制项直接转发给 [PlaybackController]。
 */
object PlaybackNotificationManager {

    /** 通知渠道：Android 8+ 必须先建渠道才会有通知 */
    const val CHANNEL_ID = "hyper_music_playback"
    private const val CHANNEL_NAME = "播放控制"
    private const val CHANNEL_DESC = "显示当前播放歌曲，并提供播放、暂停、上一首、下一首控制"

    /** 前台服务与通知共用同一 ID，暂停后通知仍留在通知栏 */
    const val NOTIFICATION_ID = 1001

    private var session: MediaSessionCompat? = null

    /** 建立通知渠道（重复调用安全） */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW).apply {
            description = CHANNEL_DESC
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    /** 建立（或复用）媒体会话，锁屏与耳机按键的播控都走这里 */
    fun ensureSession(context: Context, controller: PlaybackController): MediaSessionCompat {
        session?.let { return it }
        val created = MediaSessionCompat(context.applicationContext, "HyperMusic").apply {
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS,
            )
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    // 会话只有 play/pause 两个意图，播放态由控制器自身维护
                    if (!controller.state.value.isPlaying) controller.toggle()
                }

                override fun onPause() {
                    controller.pause()
                }

                override fun onSkipToNext() {
                    controller.next()
                }

                override fun onSkipToPrevious() {
                    controller.previous()
                }

                override fun onSeekTo(pos: Long) {
                    controller.seekTo(pos)
                }

                override fun onStop() {
                    controller.pause()
                }
            })
            isActive = true
        }
        session = created
        return created
    }

    /** 释放媒体会话 */
    fun release() {
        session?.let {
            it.isActive = false
            it.release()
        }
        session = null
    }

    /** 按当前播放态构建通知：标题、歌手、三个控制按钮与进度 */
    fun build(context: Context, state: PlaybackState): Notification {
        ensureChannel(context)
        val current = state.current
        val title = current?.title?.takeIf { it.isNotBlank() } ?: "HyperMusic"
        val artist = current?.artist?.takeIf { it.isNotBlank() } ?: "未在播放"
        val playing = state.isPlaying

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(playing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_media_previous,
                    "上一首",
                    serviceIntent(context, PlaybackService.ACTION_PREVIOUS, 1),
                ),
            )
            .addAction(
                NotificationCompat.Action(
                    if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    if (playing) "暂停" else "播放",
                    serviceIntent(context, PlaybackService.ACTION_TOGGLE, 2),
                ),
            )
            .addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_media_next,
                    "下一首",
                    serviceIntent(context, PlaybackService.ACTION_NEXT, 3),
                ),
            )
            .setStyle(
                MediaNotificationCompat.MediaStyle()
                    .setMediaSession(session?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )

        if (state.durationMs > 0L) {
            builder.setProgress(
                state.durationMs.toInt(),
                state.positionMs.coerceIn(0L, state.durationMs).toInt(),
                false,
            )
        }

        return builder.build()
    }

    /** 通知按钮动作：统一下发给前台服务处理 */
    private fun serviceIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, PlaybackService::class.java).setAction(action)
        // 通知按钮要能把已被系统回收的前台服务重新拉起，必须用 getForegroundService
        return PendingIntent.getForegroundService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
