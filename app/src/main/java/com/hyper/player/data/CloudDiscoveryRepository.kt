package com.hyper.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * 发现页云端数据仓库。
 *
 * 只负责「取云端数据 + 给出模型」，不持有 UI 状态，也不做展示层拼装，
 * 便于 UI 侧按自己的排版消费；全部接口口径对齐 md3Music 的 Rust 模块：
 * - 每日推荐：everyday.rs（/everyday_song_recommend → everydayrec.service.kugou.com）
 * - 私人雷达（私人 FM）：fm.rs（/v2/personal_recommend → persnfm.service.kugou.com）
 * - 推荐歌曲：home.rs（/homediscoverrec/v1/client/home_discover_rec）
 * - 新歌速递：top.rs（/musicadservice/container/v1/newsong_publish）
 * - 推荐卡片族：discovery_card.rs（/youth/v1/song/single_card_recommend）
 *
 * 任一接口失败（未登录、风控、网络异常）只让该路数据为空，不影响其余几路；
 * 调用方可据 [Feed.isEmpty] 决定回退本地库。
 */
object CloudDiscoveryRepository {

    /** 首页推荐默认拉取条数（对齐 home.rs 的 pagesize=4 起步，这里取一屏更实用的量） */
    private const val RECOMMEND_PAGE_SIZE = 20

    /** 推荐卡片拉取顺序（discovery_card.rs DISCOVERY_CARD_LIST 的前段常用卡） */
    private val DISCOVERY_CARDS = listOf(3007, 3014, 3032, 3101, 3102, 3001, 3006, 3004, 3005)

    /** 发现页聚合数据模型 */
    data class Feed(
        val daily: List<KugouApi.KugouSong> = emptyList(),
        val radar: List<KugouApi.KugouSong> = emptyList(),
        val recommend: List<KugouApi.KugouSong> = emptyList(),
        val newSongs: List<KugouApi.KugouSong> = emptyList(),
        val cards: List<KugouApi.DiscoveryCard> = emptyList(),
    ) {
        val isEmpty: Boolean
            get() = daily.isEmpty() && radar.isEmpty() && recommend.isEmpty() &&
                newSongs.isEmpty() && cards.isEmpty()
    }

    /**
     * 拉取发现页数据。
     *
     * @param withCards 是否额外拉取推荐卡片族（每张卡片一次请求，首屏不需要时可关闭）
     */
    suspend fun load(context: Context, withCards: Boolean = false): Feed = withContext(Dispatchers.IO) {
        val device = KugouDeviceStore.device(context)
        val userid = KugouAccountStore.userid(context).orEmpty()
        val token = KugouAccountStore.token(context).orEmpty()
        coroutineScope {
            val daily = async {
                if (userid.isBlank()) {
                    emptyList()
                } else {
                    runCatching { KugouApi.everydayRecommend(device, userid, token) }.getOrNull()
                        .orEmpty()
                }
            }
            val radar = async {
                if (userid.isBlank()) {
                    emptyList()
                } else {
                    runCatching { KugouApi.personalRadarSongs(device, userid, token) }
                        .getOrNull()
                        .orEmpty()
                        .take(RECOMMEND_PAGE_SIZE)
                }
            }
            val recommend = async {
                runCatching {
                    KugouApi.homeDiscover(device, userid, token, pagesize = RECOMMEND_PAGE_SIZE)
                }.getOrDefault(emptyList())
            }
            val newSongs = async {
                runCatching { KugouApi.newSongs(device, userid, token) }.getOrDefault(emptyList())
            }
            val cards = async {
                if (!withCards) {
                    emptyList()
                } else {
                    DISCOVERY_CARDS.mapNotNull { cardId ->
                        runCatching { KugouApi.discoveryCard(device, userid, token, cardId, 10) }.getOrNull()
                    }.filter { it.songs.isNotEmpty() }
                }
            }
            Feed(
                daily = daily.await(),
                radar = radar.await(),
                recommend = recommend.await(),
                newSongs = newSongs.await(),
                cards = cards.await(),
            )
        }
    }
}
