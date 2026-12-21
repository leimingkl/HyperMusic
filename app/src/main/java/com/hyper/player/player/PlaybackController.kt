package com.hyper.player.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.hyper.player.data.AudioCacheManager
import com.hyper.player.data.KugouApi
import com.hyper.player.data.LocalAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
 * 基础播放控制：基于 Media3 ExoPlayer。
 *
 * - 本地音频：content:// URI，整队列顺序 + 循环播放（原有行为保持不变）
 * - 云端音频：点击时才按质量档位取一次播放地址，交给 ExoPlayer 在线播放，
 *   **不落盘**；队列索引由控制器自己维护，播完一首再取下一首地址
 * - 取地址失败写入 [lastError]，由迷你播放条 / 歌单页给出可见提示，不静默失败、不崩溃
 */
class PlaybackController private constructor(context: Context) {

    private val appContext: Context = context.applicationContext

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val player: ExoPlayer = ExoPlayer.Builder(appContext).build().apply {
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

    /** 当前队列是否为云端队列（true 时索引由 [cloudIndex] 维护） */
    private var isCloudQueue: Boolean = false

    private var cloudIndex: Int = -1

    /** 取地址请求序号：只让最后一次请求的结果生效，避免快速切歌时旧地址覆盖新歌 */
    private var resolveSeq: Int = 0

    /** 最近一次播放失败的可见提示（云端取地址 / 播放器错误） */
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                push()
                // 播放开始即拉起前台媒体服务，通知栏显示当前歌曲并接管播控
                if (isPlaying) PlaybackService.ensureRunning(appContext)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // 云端队列用单条目播放，一首播完（STATE_ENDED）由控制器推进下一首
                if (isCloudQueue && playbackState == Player.STATE_ENDED) {
                    advanceCloud(forward = true, auto = true)
                }
                push()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = push()

            override fun onPlayerError(error: PlaybackException) {
                if (isCloudQueue) {
                    val title = queue.getOrNull(cloudIndex)?.title.orEmpty()
                    _lastError.value = if (title.isBlank()) {
                        "播放失败，请稍后重试"
                    } else {
                        "《${title}》播放失败，请稍后重试"
                    }
                }
                push()
            }
        })
    }

    /** 以整份列表为播放队列，从 [startIndex] 开始播放（本地音频） */
    fun playAll(audios: List<LocalAudio>, startIndex: Int) {
        if (audios.isEmpty()) return
        val index = startIndex.coerceIn(0, audios.lastIndex)
        // 云端条目没有本地 uri，走 MediaItem.fromUri("") 只会静默失败、也写不出错误提示，
        // 表现就是「点了没反应」。因此队列里只要含云端条目，就统一交给 playCloud 按需取地址，
        // 本地曲目在云队列里也能直接播（resolveAndPlay 内有本地分支）。
        if (audios.any { it.isCloud }) {
            playCloud(audios, index)
            return
        }
        isCloudQueue = false
        cloudIndex = -1
        val sameQueue = queue.map { it.uri } == audios.map { it.uri }
        queue = audios
        player.repeatMode = Player.REPEAT_MODE_ALL
        if (!sameQueue || player.mediaItemCount != audios.size) {
            player.setMediaItems(audios.map { MediaItem.fromUri(it.uri) })
        }
        player.seekTo(index, 0L)
        player.prepare()
        player.play()
        push()
    }

    /**
     * 以云端歌曲列表为播放队列，从 [startIndex] 开始播放。
     *
     * 只解析当前这一首的播放地址，后续曲目在切换时按需解析。
     */
    fun playCloud(audios: List<LocalAudio>, startIndex: Int) {
        if (audios.isEmpty()) {
            _lastError.value = "播放队列为空，无法在线播放"
            push()
            return
        }
        val index = startIndex.coerceIn(0, audios.lastIndex)
        isCloudQueue = true
        queue = audios
        _lastError.value = null
        // 云端队列单条目播放，靠 STATE_ENDED 推进，故关闭循环复用
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.stop()
        player.clearMediaItems()
        cloudIndex = index
        resolveAndPlay(index)
        push()
    }

    /** 云端队列内跳到指定下标播放 */
    fun playCloudAt(index: Int) {
        if (!isCloudQueue || queue.isEmpty()) return
        cloudIndex = index.coerceIn(0, queue.lastIndex)
        _lastError.value = null
        resolveAndPlay(cloudIndex)
        push()
    }

    /** 重试当前云端歌曲（取地址失败后由 UI 触发） */
    fun retryCurrent() {
        if (isCloudQueue && cloudIndex >= 0) {
            _lastError.value = null
            resolveAndPlay(cloudIndex)
            push()
        }
    }

    /** 清除错误提示 */
    fun clearError() {
        _lastError.value = null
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
        if (isCloudQueue) {
            advanceCloud(forward = true, auto = false)
            return
        }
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
        if (isCloudQueue) {
            if (player.currentPosition > 3_000L) {
                player.seekTo(0L)
                push()
            } else {
                advanceCloud(forward = false, auto = false)
            }
            return
        }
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
        val index = if (isCloudQueue) cloudIndex else player.currentMediaItemIndex
        val current = queue.getOrNull(index)
        _state.value = PlaybackState(
            current = current,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = if (duration > 0) duration else (current?.durationMs ?: 0L),
            queueSize = queue.size,
            index = index,
            queue = queue,
        )
    }

    fun release() {
        player.release()
    }

    private fun push() {
        syncProgress()
    }

    /** 云端队列换曲：自动播完或用户手动切换，越界时循环到另一端 */
    private fun advanceCloud(forward: Boolean, auto: Boolean) {
        if (!isCloudQueue || queue.isEmpty()) return
        val target = if (forward) {
            if (cloudIndex >= queue.lastIndex) 0 else cloudIndex + 1
        } else {
            if (cloudIndex <= 0) queue.lastIndex else cloudIndex - 1
        }
        // 自动播完到队列末尾时停在最后一首，避免无意义地重新取地址
        if (auto && !forward) return
        cloudIndex = target
        _lastError.value = null
        resolveAndPlay(cloudIndex)
        push()
    }

    /** 解析指定下标的播放地址并播放；失败写入可见提示 */
    private fun resolveAndPlay(index: Int) {
        val target = queue.getOrNull(index) ?: return
        if (!target.isCloud) {
            // 混合队列里夹带的本地曲目：不改变 isCloudQueue，播完仍由 advanceCloud 推进下一首
            if (target.uri.isBlank()) {
                _lastError.value = "《${target.title}》缺少本地地址，无法播放"
                push()
                return
            }
            player.repeatMode = if (isCloudQueue) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ALL
            player.setMediaItem(MediaItem.fromUri(target.uri))
            player.prepare()
            player.play()
            push()
            return
        }
        if (target.hash.isBlank()) {
            _lastError.value = "《${target.title}》缺少播放标识，无法在线播放"
            push()
            return
        }
        val seq = ++resolveSeq
        scope.launch {
            // 播放前先按「缓存天数 + 1GB 上限」清一次（内部走 IO 线程，不阻塞主线程）
            AudioCacheManager.cleanup(appContext)
            if (seq != resolveSeq) return@launch

            val quality = CloudPlayback.quality.value
            val cached = AudioCacheManager.find(appContext, target, quality)
            if (seq != resolveSeq) return@launch
            if (cached != null) {
                startPlayback(Uri.fromFile(cached).toString())
                push()
                return@launch
            }

            val fetch = CloudPlayback.resolve(appContext, target)
            // 期间用户又切了歌：丢弃过期结果，避免旧地址盖掉新歌
            if (seq != resolveSeq) return@launch
            if (fetch !is KugouApi.SongUrlFetch.SongUrlOk) {
                val reason = (fetch as? KugouApi.SongUrlFetch.SongUrlFail)?.message.orEmpty()
                _lastError.value = if (reason.isBlank()) {
                    "《${target.title}》获取播放地址失败，请稍后重试"
                } else {
                    "《${target.title}》获取播放地址失败：$reason"
                }
                push()
                return@launch
            }
            val resolved = fetch.info
            // 先落盘再播放；下载失败（网络异常 / 磁盘不可写）回退直连，不影响本次播放
            val saved = AudioCacheManager.save(appContext, target, resolved.quality, resolved.url)
            if (seq != resolveSeq) return@launch
            val playUri = saved?.let { Uri.fromFile(it).toString() } ?: resolved.url
            startPlayback(playUri)
            push()
        }
    }

    /** 把地址交给播放器开始播放（缓存文件走 file:// ，未缓存走网络地址） */
    private fun startPlayback(uri: String) {
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()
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
