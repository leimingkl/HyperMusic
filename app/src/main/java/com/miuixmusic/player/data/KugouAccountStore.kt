package com.miuixmusic.player.data

import android.content.Context

/**
 * 酷狗概念版账号与签到状态的本地持久化。
 *
 * 保存设备标识、登录 token、VIP 到期时间与最近一次签到结果，
 * 便于启动时判断是否需要自动签到。
 */
object KugouAccountStore {

    private const val PREFS_NAME = "kugou_account_store"
    private const val KEY_GUID = "guid"
    private const val KEY_MID = "mid"
    private const val KEY_DFID = "dfid"
    private const val KEY_DEV = "dev"
    private const val KEY_TOKEN = "token"
    private const val KEY_USERID = "userid"
    private const val KEY_VIP_END = "vip_end"
    private const val KEY_CHECKIN_DATE = "checkin_date"
    private const val KEY_CHECKIN_SUMMARY = "checkin_summary"
    private const val KEY_CHECKIN_AT = "checkin_at"

    fun device(context: Context): KugouApi.Device {
        val prefs = prefs(context)
        val guid = prefs.getString(KEY_GUID, null)
        if (guid.isNullOrBlank()) {
            val created = KugouApi.Device.create()
            prefs.edit()
                .putString(KEY_GUID, created.guid)
                .putString(KEY_MID, created.mid)
                .putString(KEY_DFID, created.dfid)
                .putString(KEY_DEV, created.dev)
                .apply()
            return created
        }
        return KugouApi.Device(
            guid = guid,
            mid = prefs.getString(KEY_MID, null) ?: KugouApi.Device.create().mid,
            dfid = prefs.getString(KEY_DFID, null) ?: KugouApi.Device.create().dfid,
            dev = prefs.getString(KEY_DEV, null) ?: KugouApi.Device.create().dev,
        )
    }

    fun token(context: Context): String? = prefs(context).getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun userid(context: Context): String? = prefs(context).getString(KEY_USERID, null)?.takeIf { it.isNotBlank() }

    fun isLoggedIn(context: Context): Boolean = token(context) != null && userid(context) != null

    fun saveLogin(context: Context, token: String, userid: String) {
        prefs(context).edit().putString(KEY_TOKEN, token).putString(KEY_USERID, userid).apply()
    }

    fun logout(context: Context) {
        prefs(context).edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USERID)
            .remove(KEY_VIP_END)
            .remove(KEY_CHECKIN_DATE)
            .remove(KEY_CHECKIN_SUMMARY)
            .remove(KEY_CHECKIN_AT)
            .apply()
    }

    fun vipEnd(context: Context): String? = prefs(context).getString(KEY_VIP_END, null)?.takeIf { it.isNotBlank() }

    fun saveVipEnd(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_VIP_END, value ?: "").apply()
    }

    fun lastCheckinDate(context: Context): String? =
        prefs(context).getString(KEY_CHECKIN_DATE, null)?.takeIf { it.isNotBlank() }

    fun lastCheckinSummary(context: Context): String? =
        prefs(context).getString(KEY_CHECKIN_SUMMARY, null)?.takeIf { it.isNotBlank() }

    fun saveCheckinResult(context: Context, date: String, summary: String) {
        prefs(context).edit()
            .putString(KEY_CHECKIN_DATE, date)
            .putString(KEY_CHECKIN_SUMMARY, summary)
            .putLong(KEY_CHECKIN_AT, System.currentTimeMillis())
            .apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
