package com.miuixmusic.player.player

import android.content.Context
import com.miuixmusic.player.data.KugouAccountStore
import com.miuixmusic.player.data.KugouApi
import com.miuixmusic.player.data.KugouDeviceStore
import com.miuixmusic.player.data.LocalAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 云端歌曲播放支撑。
 *
 * 职责：
 * - 把歌单 / 收藏里的 [KugouApi.KugouSong] 转换成播放队列条目（[LocalAudio]，isCloud = true）
 * - 通过 [KugouApi.songPlayUrl] 按质量档位取播放地址
 *
 * 说明：云端播放只把临时地址交给 ExoPlayer 在线播放，**不落盘**；
 * 地址按档位获取的入口（[quality] / [setQuality] / [resolveUrl] 的 quality 参数）
 * 已为后续缓存任务预留。
 */
object CloudPlayback {

    /** 当前取地址质量档位，默认 128（对齐 md3Music 默认档位） */
    private val _quality = MutableStateFlow(KugouApi.QUALITY_DEFAULT)
    val quality: StateFlow<String> = _quality.asStateFlow()

    /** 设备注册失败后的重新尝试间隔（10 分钟），避免每首歌都打一次注册接口 */
    private const val REGISTER_RETRY_INTERVAL_MS = 10 * 60 * 1000L

    private val registering = AtomicBoolean(false)

    @Volatile
    private var lastRegisterAttemptAt = 0L

    /** 预留：后续「音质设置 / 缓存档位设置」可直接写入 */
    fun setQuality(value: String) {
        if (value.isBlank()) return
        _quality.value = value
    }

    /**
     * 歌单歌曲 → 播放队列条目。
     *
     * 条目 uri 留空，真正的播放地址在 [PlaybackController] 播放到该条目时按档位解析，
     * 这样一次点击只取当前歌曲地址，不会为整份歌单发起上百次请求。
     */
    fun toQueue(songs: List<KugouApi.KugouSong>): List<LocalAudio> =
        songs.mapIndexed { index, song ->
            LocalAudio(
                id = -(index + 1L),
                title = song.name,
                artist = song.artist,
                album = song.album,
                durationMs = song.durationSec * 1000L,
                uri = "",
                path = null,
                isCloud = true,
                hash = song.hash,
                albumAudioId = song.albumAudioId,
                albumId = song.albumId,
                coverUrl = song.cover.orEmpty(),
            )
        }

    /** 队列中是否存在可播放的云端条目（有 hash 才算可取地址） */
    fun hasPlayable(songs: List<KugouApi.KugouSong>): Boolean =
        songs.any { it.hash.isNotBlank() }

    /**
     * 为单曲取播放地址，并保留失败原因（设备注册失败 / 无版权 / 网络异常）。
     *
     * 取址前先确保设备已注册：酷狗播放地址接口会对未注册的 dfid 返回 20028，
     * 未注册时这里先换真实 dfid；[KugouApi.songPlayUrlResult] 内部仍保留 20028 兜底重试。
     */
    suspend fun resolve(
        context: Context,
        audio: LocalAudio,
        quality: String = _quality.value,
    ): KugouApi.SongUrlFetch {
        if (!audio.isCloud) {
            return KugouApi.SongUrlFetch.SongUrlFail(KugouApi.ERR_EMPTY_HASH, "不是云端歌曲")
        }
        if (audio.hash.isBlank()) {
            return KugouApi.SongUrlFetch.SongUrlFail(KugouApi.ERR_EMPTY_HASH, "歌曲缺少 hash，无法获取播放地址")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val device = ensureRegistered(context)
                KugouApi.songPlayUrlResult(
                    device = device,
                    userid = KugouAccountStore.userid(context),
                    token = KugouAccountStore.token(context),
                    hash = audio.hash,
                    albumAudioId = audio.albumAudioId,
                    albumId = audio.albumId,
                    quality = quality,
                )
            }.getOrElse {
                KugouApi.SongUrlFetch.SongUrlFail(KugouApi.ERR_NETWORK, "网络异常，请稍后重试")
            }
        }
    }

    /**
     * 为单曲取播放地址。
     *
     * 失败一律返回 null，不抛异常，由调用方决定可见提示。
     */
    suspend fun resolveUrl(
        context: Context,
        audio: LocalAudio,
        quality: String = _quality.value,
    ): KugouApi.KugouSongUrl? = resolve(context, audio, quality).url

    /**
     * 确保设备已拿到真实 dfid。
     *
     * 注册失败时按 [REGISTER_RETRY_INTERVAL_MS] 限频，避免每首歌都打一次注册接口；
     * 注册成功即写盘，后续启动直接复用。
     */
    private suspend fun ensureRegistered(context: Context): KugouApi.Device {
        val device = KugouDeviceStore.device(context)
        if (KugouDeviceStore.isRegistered(context)) return device
        val now = System.currentTimeMillis()
        if (now - lastRegisterAttemptAt < REGISTER_RETRY_INTERVAL_MS) return device
        if (!registering.compareAndSet(false, true)) return device
        lastRegisterAttemptAt = now
        return try {
            val result = KugouApi.registerDevice(
                device = device,
                userid = KugouAccountStore.userid(context),
                token = KugouAccountStore.token(context),
            )
            val registered = result.device
            if (registered != null) {
                KugouDeviceStore.saveRegisteredDfid(context, registered.dfid)
                registered
            } else {
                device
            }
        } catch (e: Exception) {
            device
        } finally {
            registering.set(false)
        }
    }
}
