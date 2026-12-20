package com.miuixmusic.player.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat

/** 一条本地音频记录（MediaStore 扫描结果） */
data class LocalAudio(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: String,
    val path: String?,
    /** 是否为云端歌曲（true 时 uri 为播放期临时地址，不落盘） */
    val isCloud: Boolean = false,
    /** 云端歌曲文件 hash，取播放地址必需 */
    val hash: String = "",
    /** 云端歌曲 album_audio_id，取播放地址时与 hash 一起签发 */
    val albumAudioId: Long = 0L,
    /** 云端歌曲专辑 id */
    val albumId: String = "",
    /** 云端歌曲封面地址（本地歌曲为空） */
    val coverUrl: String = "",
)

/**
 * 本地音频扫描：等价于 md3Music 中本地音乐库的扫描逻辑，
 * 走 MediaStore.Audio，只取 IS_MUSIC 且时长大于 MIN_DURATION 的条目。
 */
object LocalAudioScanner {

    /** 过滤过短的提示音 */
    private const val MIN_DURATION_MS = 30_000L

    /** 当前系统需要的音频读取权限 */
    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, requiredPermission()) ==
            PackageManager.PERMISSION_GRANTED

    /** 扫描本地音频，需在主线程之外调用 */
    fun scan(context: Context): List<LocalAudio> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
        )
        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(MIN_DURATION_MS.toString())
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val result = mutableListOf<LocalAudio>()
        val cursor = try {
            context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
        } catch (e: Exception) {
            null
        } ?: return result

        cursor.use { c ->
            val idIndex = c.getColumnIndex(MediaStore.Audio.Media._ID)
            val titleIndex = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistIndex = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumIndex = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val durationIndex = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val dataIndex = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            while (c.moveToNext()) {
                val id = if (idIndex >= 0) c.getLong(idIndex) else continue
                val title = if (titleIndex >= 0) c.getString(titleIndex) else null
                val artist = if (artistIndex >= 0) c.getString(artistIndex) else null
                val album = if (albumIndex >= 0) c.getString(albumIndex) else null
                val duration = if (durationIndex >= 0) c.getLong(durationIndex) else 0L
                val path = if (dataIndex >= 0) c.getString(dataIndex) else null
                result += LocalAudio(
                    id = id,
                    title = clean(title, "未知曲目").ifEmpty {
                        path?.substringAfterLast('/').orEmpty()
                    },
                    artist = clean(artist, "未知艺术家"),
                    album = clean(album, "未知专辑"),
                    durationMs = duration,
                    uri = ContentUris.withAppendedId(collection, id).toString(),
                    path = path,
                )
            }
        }
        return result
    }

    private fun clean(value: String?, fallback: String): String {
        val v = value?.trim().orEmpty()
        return if (v.isEmpty() || v == "<unknown>" || v == "Unknown") fallback else v
    }
}
