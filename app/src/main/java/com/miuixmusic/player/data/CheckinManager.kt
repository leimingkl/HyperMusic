package com.miuixmusic.player.data

import android.content.Context
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 概念版每日签到，链路对齐 md3Music（lib/providers/kugou_provider.dart + kugou_api_server/rust/src/modules/youth.rs）。
 *
 * 流程：
 * 1. 取服务器时间 /server_now，得到 receive_day（yyyy-MM-dd）
 * 2. 领取畅听 VIP：POST /youth/v1/recharge/receive_vip_listen_song（source_id=90139, receive_day）
 * 3. 升级概念版：POST /youth/v1/listen_song/upgrade_vip_reward（kugouid, ad_type=1）
 * 4. 刷新概念版会员到期时间
 *
 * 与 KGM-AUTO-CHECKIN 的差异：不再走听歌上报 + 广告循环领取，改为官方两个领取接口，一次一领，重复调用的错误码按“已领取”处理。
 */
object CheckinManager {

    /** 登录成功后延时自动签到（对齐 md3Music 的 kPostLoginSignInDelay） */
    const val POST_LOGIN_DELAY_MS = 10_000L

    private const val CODE_OK = 0
    private const val CODE_TOKEN_INVALID = 20018
    private const val CODE_RISK = 20006
    private const val CODE_VERIFY = 20028
    private const val CODE_ALREADY_CLAIMED = 131001

    private val CLAIM_ALREADY_CODES = setOf(CODE_OK, CODE_ALREADY_CLAIMED)
    private val UPGRADE_ALREADY_CODES = setOf(CODE_OK, 20030, CODE_ALREADY_CLAIMED, 297002)
    private val UPGRADE_ALREADY_TEXTS = listOf("已升级", "已领取", "已是", "already")

    data class Result(
        val success: Boolean,
        val claimed: Int,
        val message: String,
        val vipEnd: String?,
    )

    /** 今天是否已完成签到（本地日历记录） */
    fun checkedInToday(context: Context): Boolean = KugouAccountStore.isSignedOn(context, today())

    /** 启动时静默补齐签到 */
    suspend fun autoCheckinIfNeeded(context: Context) {
        val appContext = context.applicationContext
        if (!KugouAccountStore.isLoggedIn(appContext)) return
        if (checkedInToday(appContext)) return
        run(appContext)
    }

    /** 登录成功后的延时签到，避免与登录态写入竞争 */
    suspend fun scheduleAfterLogin(context: Context) {
        val appContext = context.applicationContext
        delay(POST_LOGIN_DELAY_MS)
        autoCheckinIfNeeded(appContext)
    }

    suspend fun run(context: Context, onProgress: (String) -> Unit = {}): Result {
        val token = KugouAccountStore.token(context)
        val userid = KugouAccountStore.userid(context)
        if (token.isNullOrBlank() || userid.isNullOrBlank()) {
            return Result(false, 0, "未登录酷狗账号", null)
        }
        val device = KugouAccountStore.device(context)

        onProgress("获取服务器时间")
        val serverTs = KugouApi.serverNow(device, userid, token)
        val timestamp = serverTs ?: (System.currentTimeMillis() / 1000L)
        val receiveDay = formatDay(timestamp)

        onProgress("领取畅听VIP")
        val claim = KugouApi.dayVip(device, userid, token, receiveDay)
            ?: return Result(false, 0, "领取失败：网络无响应", null)
        val claimCode = errorCodeOf(claim)
        if (claimCode == CODE_TOKEN_INVALID) {
            return Result(false, 0, "登录凭证已失效，请重新登录", null)
        }
        if (claimCode == CODE_VERIFY) {
            return Result(false, 0, "需要完成滑块验证后才能领取，请到官方 App 完成验证", null)
        }
        if (claimCode == CODE_RISK) {
            return Result(false, 0, "触发风控限制，请稍后再试", null)
        }
        val claimOk = statusOk(claim) || claimCode in CLAIM_ALREADY_CODES

        onProgress("升级概念版VIP")
        val upgrade = KugouApi.dayVipUpgrade(device, userid, token)
        val upgradeCode = errorCodeOf(upgrade)
        val upgradeOk = upgrade != null && (
            statusOk(upgrade) ||
                upgradeCode in UPGRADE_ALREADY_CODES ||
                UPGRADE_ALREADY_TEXTS.any { text ->
                    messageOf(upgrade).contains(text, ignoreCase = true)
                }
            )

        var claimed = 0
        if (claimOk) claimed += 1
        if (upgradeOk) claimed += 1

        val vipEnd = KugouApi.unionVipEnd(device, userid, token)
        if (vipEnd != null) KugouAccountStore.saveVipEnd(context, vipEnd)

        val message = buildString {
            if (claimOk && upgradeOk) {
                append("签到完成：畅听VIP已领取，概念版已升级")
            } else if (claimOk) {
                append("畅听VIP已领取，但升级概念版失败")
                val reason = messageOf(upgrade).ifBlank { "错误码 $upgradeCode" }
                append("：").append(reason)
            } else if (upgradeOk) {
                append("畅听VIP领取失败")
                val reason = messageOf(claim).ifBlank { "错误码 $claimCode" }
                append("（").append(reason).append("），概念版已升级")
            } else {
                append("签到失败")
                val claimReason = messageOf(claim).ifBlank { "错误码 $claimCode" }
                append("：").append(claimReason)
                if (upgrade != null) {
                    append("；升级失败：").append(messageOf(upgrade).ifBlank { "错误码 $upgradeCode" })
                }
            }
        }

        val success = claimOk && upgradeOk
        if (success) {
            KugouAccountStore.saveCheckinResult(context, receiveDay, message)
        }
        onProgress(message)
        return Result(success, claimed, message, vipEnd)
    }

    private fun today(): String = formatDay(System.currentTimeMillis() / 1000L)

    private fun formatDay(seconds: Long): String {
        val date = Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()).toLocalDate()
        return date.format(DateTimeFormatter.ISO_DATE)
    }

    private fun statusOk(json: JSONObject?): Boolean = json?.optInt("status", 0) == 1

    private fun errorCodeOf(json: JSONObject?): Int = json?.optInt("error_code", -1) ?: -1

    private fun messageOf(json: JSONObject?): String {
        if (json == null) return ""
        val candidates = listOf("error_msg", "msg", "message")
        for (key in candidates) {
            val value = json.optString(key)
            if (value.isNotBlank()) return value
        }
        return ""
    }
}
