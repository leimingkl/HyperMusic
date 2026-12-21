package com.hyper.player.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 酷狗账号与设备指纹持久化。
 *
 * 设备指纹对齐 md3Music device.rs：guid / mid / dfid / dev 首次生成后长期复用，
 * 任一字段缺失则整体重建，避免同一账号在不同字段间拼凑出半新半旧的设备身份。
 */
object KugouAccountStore {

    private const val PREFS_NAME = "kugou_account_store"
    private const val KEY_TOKEN = "token"
    private const val KEY_USERID = "userid"
    private const val KEY_VIP_END = "vip_end"
    private const val KEY_NICKNAME = "nickname"

    /** 账号头像地址：登录/刷新资料后落库的已归一化 https 直链，供图片层与 UI 共用 */
    private const val KEY_AVATAR = "avatar"
    private const val KEY_CHECKIN_DATE = "checkin_date"
    private const val KEY_CHECKIN_SUMMARY = "checkin_summary"
    private const val KEY_CHECKIN_AT = "checkin_at"
    private const val KEY_SIGNED_DAYS_PREFIX = "signed_days_"

    private const val MAX_SIGNED_DAYS = 60

    /** 头像观察状态：登录 / 资料刷新落库后即时推给 UI，避免界面停在首帧的空头像 */
    private val _avatarFlow = MutableStateFlow<String?>(null)

    /**
     * 取头像的可观察状态。
     *
     * 首次调用时用本地落库值补齐初值，之后 [saveAvatar] / [logout] 会即时推送，
     * 界面侧用 `collectAsState()` 订阅即可自动刷新，无需重进页面。
     */
    fun avatarState(context: Context): StateFlow<String?> {
        val stored = avatar(context)
        if (_avatarFlow.value != stored) _avatarFlow.value = stored
        return _avatarFlow.asStateFlow()
    }

    /**
     * 设备身份统一由 [KugouDeviceStore] 维护：guid / mid / dev 本地生成，
     * dfid 需经设备注册接口换取真实值后才能通过风控。
     */
    fun device(context: Context): KugouApi.Device = KugouDeviceStore.device(context)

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
            .remove(KEY_AVATAR)
            .remove(KEY_CHECKIN_DATE)
            .remove(KEY_CHECKIN_SUMMARY)
            .remove(KEY_CHECKIN_AT)
            .apply()
        _avatarFlow.value = null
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

    fun avatar(context: Context): String? =
        prefs(context).getString(KEY_AVATAR, null)?.takeIf { it.isNotBlank() }

    fun saveAvatar(context: Context, value: String?) {
        val stored = value?.takeIf { it.isNotBlank() }
        prefs(context).edit().putString(KEY_AVATAR, stored ?: "").apply()
        _avatarFlow.value = stored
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
