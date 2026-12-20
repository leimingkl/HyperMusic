package com.miuixmusic.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 账号资料与会员状态的统一刷新入口。
 *
 * 登录态相关的三份数据（昵称、头像、VIP 到期时间）分散在
 * `/v3/get_my_info`（昵称+头像）与 `/v1/get_union_vip`（会员）两个接口，
 * 之前只在「账号页」里刷新，导致「我的」页在冷启动时读不到昵称、会员到期时间长期为空。
 * 这里把刷新收敛到一个数据层入口，由应用启动与登录成功后调用一次即可。
 */
object KugouAccountSync {

    /** 刷新结果，便于调用方判断是否需要提示或重试 */
    data class Result(val nickname: String?, val avatar: String?, val vipEnd: String?)

    /**
     * 刷新账号资料与会员到期时间。
     *
     * 未登录直接返回 null；两个接口互相独立，任一失败不影响另一个的落库结果。
     */
    suspend fun refresh(context: Context): Result? = withContext(Dispatchers.IO) {
        val uid = KugouAccountStore.userid(context) ?: return@withContext null
        val token = KugouAccountStore.token(context) ?: return@withContext null
        val device = KugouAccountStore.device(context)

        val profile = runCatching { KugouApi.userProfile(device, uid, token) }.getOrNull()
        val nickname = profile?.nickname?.takeIf { it.isNotBlank() }
        val avatar = profile?.avatar?.takeIf { it.isNotBlank() }
        nickname?.let { KugouAccountStore.saveNickname(context, it) }
        avatar?.let { KugouAccountStore.saveAvatar(context, it) }

        val vipEnd = runCatching { KugouApi.unionVipEnd(device, uid, token) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
        vipEnd?.let { KugouAccountStore.saveVipEnd(context, it) }

        Result(nickname = nickname, avatar = avatar, vipEnd = vipEnd)
    }
}
