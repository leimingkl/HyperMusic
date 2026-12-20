package com.miuixmusic.player.player

import android.content.Context
import com.miuixmusic.player.data.KugouAccountStore
import com.miuixmusic.player.data.KugouApi
import com.miuixmusic.player.data.LocalAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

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
     * 为单曲取播放地址。
     *
     * 失败（未登录 / 缺 hash / 无版权 / 网络异常）一律返回 null，不抛异常，
     * 由调用方决定可见提示。
     */
    suspend fun resolveUrl(
        context: Context,
        audio: LocalAudio,
        quality: String = _quality.value,
    ): KugouApi.KugouSongUrl? {
        if (!audio.isCloud) return null
        if (audio.hash.isBlank()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                KugouApi.songPlayUrl(
                    device = KugouAccountStore.device(context),
                    userid = KugouAccountStore.userid(context),
                    token = KugouAccountStore.token(context),
                    hash = audio.hash,
                    albumAudioId = audio.albumAudioId,
                    quality = quality,
                )
            }.getOrNull()
        }
    }
}
