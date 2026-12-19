package com.miuixmusic.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 概念版每日自动签到（听歌 + 看广告领 VIP）。
 *
 * 流程参考 KGM-AUTO-CHECKIN：
 * 1. 听歌签到 /youth/v2/report/listen_song
 * 2. 最多 8 次领取 /youth/v1/ad/play_report，间隔 30 秒，30002 表示当日次数用完
 * 3. 查询 union vip 到期时间
 */
object CheckinManager {

    private const val MAX_CLAIMS = 8
    private const val CLAIM_INTERVAL_MS = 30_000L
    private const val CODE_OK = 0
    private const val CODE_NO_TIMES = 30002
    private const val CODE_TOKEN_INVALID = 20018
    private const val CODE_RISK = 20006

    data class Result(
        val success: Boolean,
        val claimed: Int,
        val message: String,
        val vipEnd: String?,
    )

    /** 今日是否已完成签到 */
    fun checkedInToday(context: Context): Boolean {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        return KugouAccountStore.lastCheckinDate(context) == today
    }

    /** 启动时自动签到：已登录且今天未签到才执行，静默进行 */
    suspend fun autoCheckinIfNeeded(context: Context) {
        val appContext = context.applicationContext
        if (!KugouAccountStore.isLoggedIn(appContext)) return
        if (checkedInToday(appContext)) return
        run(appContext)
    }

    suspend fun run(context: Context, onProgress: (String) -> Unit = {}): Result {
        val token = KugouAccountStore.token(context)
        val userid = KugouAccountStore.userid(context)
        if (token.isNullOrBlank() || userid.isNullOrBlank()) {
            return Result(false, 0, "未登录酷狗账号", null)
        }
        val device = KugouAccountStore.device(context)

        onProgress("正在听歌签到")
        val listenCode = KugouApi.listenSong(device, userid, token)
        if (listenCode == CODE_TOKEN_INVALID) {
            return Result(false, 0, "登录凭据已失效，请重新登录", null)
        }

        var claimed = 0
        var stopReason = ""
        // 听歌签到失败也继续尝试领取，尽力拿今日额度
        for (index in 1..MAX_CLAIMS) {
            onProgress("正在领取第 $index/$MAX_CLAIMS 次 VIP")
            val code = KugouApi.claimVip(device, userid, token)
            when {
                code == CODE_OK -> {
                    claimed += 1
                    if (index < MAX_CLAIMS) delay(CLAIM_INTERVAL_MS)
                }
                code == CODE_NO_TIMES -> {
                    stopReason = "今日领取次数已用完"
                    break
                }
                code == CODE_TOKEN_INVALID -> {
                    stopReason = "登录凭据已失效，请重新登录"
                    break
                }
                code == CODE_RISK -> {
                    stopReason = "触发风控限制，请稍后再试"
                    break
                }
                else -> {
                    stopReason = "领取失败（错误码 $code）"
                    break
                }
            }
        }

        val vipEnd = KugouApi.unionVipEnd(device, userid, token)
        if (vipEnd != null) KugouAccountStore.saveVipEnd(context, vipEnd)

        val message = buildString {
            append("听歌签到")
            append(if (listenCode == CODE_OK) "成功" else "失败（错误码 $listenCode）")
            append("，领取 $claimed 次 VIP")
            if (stopReason.isNotBlank()) append("，$stopReason")
        }
        val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        val success = claimed > 0 || listenCode == CODE_OK
        if (success || claimed > 0) {
            KugouAccountStore.saveCheckinResult(context, today, message)
        }
        onProgress(message)
        return Result(success, claimed, message, vipEnd)
    }
}
