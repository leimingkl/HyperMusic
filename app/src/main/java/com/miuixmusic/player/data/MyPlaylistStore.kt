package com.miuixmusic.player.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 「我的」页歌单 / 收藏本地缓存。
 *
 * 对齐 md3Music `data/repositories/favorite_lists_cache.dart`：
 * - 按账号隔离（key 后缀带 userid），退出登录互不影响；
 * - 云端拉取成功后整表覆盖写入，云端失败时由页面回退这里的历史快照；
 * - 只缓存列表元信息（id / 名称 / 封面 / 曲目数 / 分类），歌曲列表按需实时拉取。
 */
object MyPlaylistStore {

    private const val PREFS_NAME = "kugou_my_playlist_store"
    private const val KEY_PREFIX = "playlists_"
    private const val MAX_CACHED = 500

    fun cachedPlaylists(context: Context, userid: String): List<KugouApi.KugouPlaylist> {
        if (userid.isBlank()) return emptyList()
        val raw = prefs(context).getString(KEY_PREFIX + userid, null)
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<KugouApi.KugouPlaylist>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val cover = item.optString("cover").takeIf { it.isNotBlank() }
                result.add(
                    KugouApi.KugouPlaylist(
                        id = item.optString("id"),
                        listId = item.optString("listId"),
                        name = item.optString("name"),
                        cover = cover,
                        songCount = item.optInt("songCount", 0),
                        type = item.optInt("type", 0),
                        source = item.optInt("source", 0),
                    ),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    fun savePlaylists(
        context: Context,
        userid: String,
        items: List<KugouApi.KugouPlaylist>,
    ) {
        if (userid.isBlank()) return
        val array = JSONArray()
        items.take(MAX_CACHED).forEach { playlist ->
            array.put(
                JSONObject()
                    .put("id", playlist.id)
                    .put("listId", playlist.listId)
                    .put("name", playlist.name)
                    .put("cover", playlist.cover ?: "")
                    .put("songCount", playlist.songCount)
                    .put("type", playlist.type)
                    .put("source", playlist.source),
            )
        }
        prefs(context).edit().putString(KEY_PREFIX + userid, array.toString()).apply()
    }

    /** 退出登录时清掉该账号缓存，避免换号后短暂串数据 */
    fun clear(context: Context, userid: String) {
        if (userid.isBlank()) return
        prefs(context).edit().remove(KEY_PREFIX + userid).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
