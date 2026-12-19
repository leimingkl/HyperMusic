package com.miuixmusic.player.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 本地音乐扫描结果的持久化存储（SharedPreferences + JSON）。
 * 扫描成功后调用 [save]，App 启动时用 [load] 恢复上次结果。
 */
object LocalAudioStore {

    private const val PREFS_NAME = "local_audio_store"
    private const val KEY_LIST = "audios"
    private const val KEY_SCANNED_AT = "scanned_at"

    fun save(context: Context, audios: List<LocalAudio>) {
        val array = JSONArray()
        audios.forEach { audio ->
            array.put(
                JSONObject().apply {
                    put("id", audio.id)
                    put("title", audio.title)
                    put("artist", audio.artist)
                    put("album", audio.album)
                    put("durationMs", audio.durationMs)
                    put("uri", audio.uri)
                    put("path", audio.path ?: JSONObject.NULL)
                },
            )
        }
        prefs(context).edit()
            .putString(KEY_LIST, array.toString())
            .putLong(KEY_SCANNED_AT, System.currentTimeMillis())
            .apply()
    }

    fun load(context: Context): List<LocalAudio> {
        val raw = prefs(context).getString(KEY_LIST, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    add(
                        LocalAudio(
                            id = o.optLong("id"),
                            title = o.optString("title", "未知曲目"),
                            artist = o.optString("artist", "未知艺术家"),
                            album = o.optString("album", "未知专辑"),
                            durationMs = o.optLong("durationMs"),
                            uri = o.optString("uri"),
                            path = if (o.isNull("path")) null else o.optString("path"),
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** 上次扫描时间，0 表示从未扫描 */
    fun scannedAt(context: Context): Long = prefs(context).getLong(KEY_SCANNED_AT, 0L)

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_LIST).remove(KEY_SCANNED_AT).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
