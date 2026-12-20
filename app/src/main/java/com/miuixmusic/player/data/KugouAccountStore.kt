package com.miuixmusic.player.data

import android.content.Context

/**
 * 酷狗账号与设备指纹持久化。
 *
 * 设备指纹对齐 md3Music device.rs：guid / mid / dfid / dev 首次生成后长期复用，
 * 任一字段缺失则整体重建，避免同一账号在不同字段间拼凑出半新半旧的设备身份。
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
    private const val KEY_NICKNAME = "nickname"
    private const val KEY_CHECKIN_DATE = "checkin_date"
    private const val KEY_CHECKIN_SUMMARY = "checkin_summary"
    private const val KEY_CHECKIN_AT = "checkin_at"
    private const val KEY_SIGNED_DAYS_PREFIX = "signed_days_"

    private const val MAX_SIGNED_DAYS = 60

    fun device(context: Context): KugouApi.Device {
        val prefs = prefs(context)
        val guid = prefs.getString(KEY_GUID, null).orEmpty()
        val mid = prefs.getString(KEY_MID, null).orEmpty()
        val dfid = prefs.getString(KEY_DFID, null).orEmpty()
        val dev = prefs.getString(KEY_DEV, null).orEmpty()
        if (guid.isEmpty() || mid.isEmpty() || dfid.isEmpty() || dev.isEmpty()) {
            val created = KugouApi.Device.create()
            prefs.edit()
                .putString(KEY_GUID, created.guid)
                .putString(KEY_MID, created.mid)
                .putString(KEY_DFID, created.dfid)
                .putString(KEY_DEV, created.dev)
                .apply()
            return created
        }
        return KugouApi.Device(guid = guid, mid = mid, dfid = dfid, dev = dev)
    }

    fun token(context: Context): String? =
        prefs(context).getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun userid(context: Context): String? =
        prefs(context).getString(KEY_USERID, null)?.takeIf { it.isNotBlank() }

    fun isLoggedIn(context: Context): Boolean = token(context) != null && userid(context) != null

    fun saveLogin(context: Context, token: String, userid: String) {
        prefs(context).edit().putString(KEY_TOKEN, token).putString(KEY_USERID, userid).apply()
    }

    fun logout(context: Context) {
        prefs(context).edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USERID)
            .remove(KEY_VIP_END)
            .remove(KEY_NICKNAME)
            .remove(KEY_CHECKIN_DATE)
            .remove(KEY_CHECKIN_SUMMARY)
            .remove(KEY_CHECKIN_AT)
            .apply()
    }

    fun vipEnd(context: Context): String? =
        prefs(context).getString(KEY_VIP_END, null)?.takeIf { it.isNotBlank() }

    fun saveVipEnd(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_VIP_END, value ?: "").apply()
    }

    fun nickname(context: Context): String? =
        prefs(context).getString(KEY_NICKNAME, null)?.takeIf { it.isNotBlank() }

    fun saveNickname(context: Context, value: String?) {
        prefs(context).edit().putString(KEY_NICKNAME, value ?: "").apply()
    }

    fun lastCheckinDate(context: Context): String? =
        prefs(context).getString(KEY_CHECKIN_DATE, null)?.takeIf { it.isNotBlank() }

    fun lastCheckinSummary(context: Context): String? =
        prefs(context).getString(KEY_CHECKIN_SUMMARY, null)?.takeIf { it.isNotBlank() }

    /** 按账号记录已签到日期（对齐 md3Music settings_signed_days_$userid） */
    fun isSignedOn(context: Context, date: String): Boolean {
        val uid = userid(context) ?: return false
        return signedDays(context, uid).contains(date)
    }

    fun signedDays(context: Context, userid: String): Set<String> {
        val raw = prefs(context).getString(KEY_SIGNED_DAYS_PREFIX + userid, null) ?: return emptySet()
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun markSigned(context: Context, date: String) {
        val uid = userid(context) ?: return
        val days = (signedDays(context, uid) + date).sorted().takeLast(MAX_SIGNED_DAYS)
        prefs(context).edit().putString(KEY_SIGNED_DAYS_PREFIX + uid, days.joinToString(",")).apply()
    }

    fun saveCheckinResult(context: Context, date: String, summary: String) {
        markSigned(context, date)
        prefs(context).edit()
            .putString(KEY_CHECKIN_DATE, date)
            .putString(KEY_CHECKIN_SUMMARY, summary)
            .putLong(KEY_CHECKIN_AT, System.currentTimeMillis())
            .apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
