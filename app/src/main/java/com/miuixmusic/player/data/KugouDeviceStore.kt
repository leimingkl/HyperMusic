package com.miuixmusic.player.data

import android.content.Context

/**
 * 酷狗设备身份持久化（guid / mid / dfid / dev）。
 *
 * 对齐 md3Music device.rs 与 register_dev.rs 的两段式身份：
 * 1. 本地先按规则生成 guid / mid / dev，dfid 先落一个本地占位值；
 * 2. 调用 `/risk/v2/r_register_dev` 成功后，用上游下发的真实 dfid 覆盖占位值，并标记为已注册。
 *
 * 只有真实 dfid 才能通过酷狗风控，因此 [device] 会明确区分「已注册」与「待注册」，
 * 播放地址取址链路遇到 20028 时据此触发注册再重试。
 */
object KugouDeviceStore {

    /** 与 [KugouAccountStore] 共用同一份配置，避免设备身份在两处各存一套而分叉 */
    private const val PREFS_NAME = "kugou_account_store"
    private const val KEY_GUID = "guid"
    private const val KEY_MID = "mid"
    private const val KEY_DFID = "dfid"
    private const val KEY_DEV = "dev"
    private const val KEY_REGISTERED = "device_registered"

    /**
     * 取设备身份：字段缺失时按 md3Music 规则生成并落盘。
     *
     * 生成后的 dfid 只是本地占位值（md5(uuid)），必须再经 [KugouApi.registerDevice] 换取真实 dfid。
     */
    fun device(context: Context): KugouApi.Device {
        val prefs = prefs(context)
        val guid = prefs.getString(KEY_GUID, null).orEmpty()
        val mid = prefs.getString(KEY_MID, null).orEmpty()
        val dfid = prefs.getString(KEY_DFID, null).orEmpty()
        val dev = prefs.getString(KEY_DEV, null).orEmpty()
        // 任一字段缺失即整体重建，避免拼出半新半旧的设备身份
        if (guid.isEmpty() || mid.isEmpty() || dfid.isEmpty() || dev.isEmpty()) {
            val created = KugouApi.Device.create()
            prefs.edit()
                .putString(KEY_GUID, created.guid)
                .putString(KEY_MID, created.mid)
                .putString(KEY_DFID, created.dfid)
                .putString(KEY_DEV, created.dev)
                .putBoolean(KEY_REGISTERED, false)
                .apply()
            return created
        }
        return KugouApi.Device(guid = guid, mid = mid, dfid = dfid, dev = dev)
    }

    /** 是否已拿到上游下发的真实 dfid */
    fun isRegistered(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REGISTERED, false) && validDfid(context)

    /** 写回注册得到的真实 dfid，并标记设备已注册 */
    fun saveRegisteredDfid(context: Context, dfid: String) {
        val real = dfid.trim()
        if (real.isEmpty() || real == "-") return
        prefs(context).edit()
            .putString(KEY_DFID, real)
            .putBoolean(KEY_REGISTERED, true)
            .apply()
    }

    /** 清空设备注册标记（真实 dfid 保留），供注册失败后重新尝试时使用 */
    fun markUnregistered(context: Context) {
        prefs(context).edit().putBoolean(KEY_REGISTERED, false).apply()
    }

    private fun validDfid(context: Context): Boolean {
        val dfid = prefs(context).getString(KEY_DFID, null).orEmpty().trim()
        return dfid.isNotEmpty() && dfid != "-"
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
