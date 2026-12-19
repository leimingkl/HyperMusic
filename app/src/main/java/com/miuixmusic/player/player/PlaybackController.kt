package com.miuixmusic.player.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.AudioAttributes
import androidx.media3.exoplayer.ExoPlayer
import com.miuixmusic.player.data.LocalAudio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 播放状态快照 */
data class PlaybackState(
    val current: LocalAudio? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queueSize: Int = 0,
    val index: Int = -1,
    val queue: List<LocalAudio> = emptyList(),
)

/**
 * 基础播放控制：基于 Media3 ExoPlayer，播放本地音频（content:// URI）。
 * 全应用单例，跟随本地音乐列表做整队列播放（循环）。
 */
class PlaybackController private constructor(context: Context) {

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        repeatMode = Player.REPEAT_MODE_ALL
    }

    private var queue: List<LocalAudio> = emptyList()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = push()

            override fun onPlaybackStateChanged(playbackState: Int) = push()

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = push()
        })
    }

    /** 以整份列表为播放队列，从 [startIndex] 开始播放 */
    fun playAll(audios: List<LocalAudio>, startIndex: Int) {
        if (audios.isEmpty()) return
        val index = startIndex.coerceIn(0, audios.lastIndex)
        val sameQueue = queue.map { it.uri } == audios.map { it.uri }
        queue = audios
        if (!sameQueue || player.mediaItemCount != audios.size) {
            player.setMediaItems(audios.map { MediaItem.fromUri(it.uri) })
        }
        player.seekTo(index, 0L)
        player.prepare()
        player.play()
        push()
    }

    fun toggle() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
        push()
    }

    fun pause() {
        player.pause()
        push()
    }

    fun next() {
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        } else if (queue.isNotEmpty()) {
            player.seekTo(0, 0L)
            player.play()
        }
        push()
    }

    fun previous() {
        if (player.currentPosition > 3_000L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
            player.play()
        } else if (queue.isNotEmpty()) {
            player.seekTo(queue.lastIndex, 0L)
            player.play()
        }
        push()
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs.coerceAtLeast(0L))
        push()
    }

    /** 进度刷新（由 UI 定时调用） */
    fun syncProgress() {
        val duration = player.duration
        val current = queue.getOrNull(player.currentMediaItemIndex)
        _state.value = PlaybackState(
            current = current,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = if (duration > 0) duration else (current?.durationMs ?: 0L),
            queueSize = queue.size,
            index = player.currentMediaItemIndex,
            queue = queue,
        )
    }

    fun release() {
        player.release()
    }

    private fun push() {
        syncProgress()
    }

    companion object {
        @Volatile
        private var instance: PlaybackController? = null

        fun get(context: Context): PlaybackController =
            instance ?: synchronized(this) {
                instance ?: PlaybackController(context).also { instance = it }
            }
    }
}
