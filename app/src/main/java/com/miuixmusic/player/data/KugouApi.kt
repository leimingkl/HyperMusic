package com.miuixmusic.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom

/**
 * 酷狗概念版接口直连封装。
 *
 * 签名与参数规则参考 KGM-AUTO-CHECKIN（qfmc7040）与 md3Music 的请求层：
 * - 默认参数：dfid / mid / uuid / appid / clientver / clienttime，登录后追加 token、userid
 * - web 签名（扫码登录）：MD5(盐 + 按 key 排序的 k=v 拼接 + body + 盐)
 * - android 签名（签到等）：同上，盐取概念版 lite 盐
 */
object KugouApi {

    private const val SALT_LITE = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
    private const val SALT_WEB = "NVPh5oo715z5DIWAeQlhMDsWXXQV4hwt"
    private const val APPID = "3116"
    private const val CLIENTVER = "11440"
    private const val SRCAPPID = "2919"
    private const val UA_DEFAULT = "Android15-1070-11083-46-0-DiscoveryDRADProtocol-wifi"
    private const val UA_REPORT = "Android13-1070-10566-201-0-ReportPlaySongToServerProtocol-wifi"

    private const val HOST_GATEWAY = "https://gateway.kugou.com"
    private const val HOST_LOGIN = "https://login-user.kugou.com"
    private const val HOST_VIP = "https://kugouvip.kugou.com"
    private const val AD_ID = 12307537187L
    private const val MIX_SONG_ID = 666075191L

    /** 设备标识，一次生成、长期复用，保证账号环境稳定 */
    data class Device(
        val guid: String,
        val mid: String,
        val dfid: String,
        val dev: String,
    ) {
        companion object {
            fun create(): Device {
                val guid = UUID.randomUUID().toString()
                val random = ThreadLocalRandom.current()
                val dev = (1..10)
                    .map { ('A' + random.nextInt(26)).toString() }
                    .joinToString("")
                return Device(
                    guid = guid,
                    mid = md5(guid),
                    dfid = md5(UUID.randomUUID().toString()),
                    dev = dev,
                )
            }
        }
    }

    /** 扫码登录二维码 */
    data class QrCode(val key: String, val imageDataUrl: String?)

    /** 扫码轮询结果：status 0 过期 / 1 待扫描 / 2 待确认 / 4 登录成功 */
    data class QrStatus(val status: Int, val token: String?, val userid: String?)

    suspend fun createQrCode(device: Device): QrCode? = withContext(Dispatchers.IO) {
        val params = baseParams(device)
        params["appid"] = "1001"
        params["type"] = "1"
        params["plat"] = "4"
        params["qrcode_txt"] = "https://h5.kugou.com/apps/loginQRCode/html/index.html?appid=1001&"
        params["srcappid"] = SRCAPPID
        params["signature"] = signature(params, SALT_WEB, "")
        val json = httpGet("$HOST_LOGIN/v2/qrcode", params, device, UA_DEFAULT) ?: return@withContext null
        val data = json.optJSONObject("data") ?: return@withContext null
        val key = data.optString("qrcode")
        if (key.isBlank()) return@withContext null
        QrCode(key = key, imageDataUrl = data.optString("qrcode_img").takeIf { it.isNotBlank() })
    }

    suspend fun checkQrCode(device: Device, key: String): QrStatus? = withContext(Dispatchers.IO) {
        val params = baseParams(device)
        params["plat"] = "4"
        params["appid"] = APPID
        params["srcappid"] = SRCAPPID
        params["qrcode"] = key
        params["dev"] = device.dev
        params["signature"] = signature(params, SALT_WEB, "")
        val json = httpGet("$HOST_LOGIN/v2/get_userinfo_qrcode", params, device, UA_DEFAULT)
            ?: return@withContext null
        val data = json.optJSONObject("data") ?: return@withContext null
        QrStatus(
            status = data.optInt("status", -1),
            token = data.optString("token").takeIf { it.isNotBlank() },
            userid = data.optString("userid").takeIf { it.isNotBlank() },
        )
    }

    /** 听歌签到：POST /youth/v2/report/listen_song */
    suspend fun listenSong(device: Device, userid: String, token: String): Int =
        withContext(Dispatchers.IO) {
            val params = authParams(device, userid, token)
            params["clientver"] = "10566"
            val body = JSONObject().put("mixsongid", MIX_SONG_ID)
            post("$HOST_GATEWAY/youth/v2/report/listen_song", params, body, device, UA_REPORT)
        }

    /** 领取 VIP：POST /youth/v1/ad/play_report；30002 表示当日次数已用完 */
    suspend fun claimVip(device: Device, userid: String, token: String): Int =
        withContext(Dispatchers.IO) {
            val params = authParams(device, userid, token)
            val now = System.currentTimeMillis()
            val body = JSONObject()
                .put("ad_id", AD_ID)
                .put("play_end", now)
                .put("play_start", now - 30_000L)
            post("$HOST_GATEWAY/youth/v1/ad/play_report", params, body, device, UA_DEFAULT)
        }

    /** 查询概念版 VIP 到期时间，失败返回 null */
    suspend fun unionVipEnd(device: Device, userid: String, token: String): String? =
        withContext(Dispatchers.IO) {
            val params = authParams(device, userid, token)
            params["busi_type"] = "concept"
            params["signature"] = signature(params, SALT_LITE, "")
            val json = httpGet("$HOST_VIP/v1/get_union_vip", params, device, UA_DEFAULT) ?: return@withContext null
            val data = json.optJSONObject("data") ?: return@withContext null
            sequenceOf("vip_end_time", "end_time", "vip_end", "expire_time")
                .map { data.optString(it) }
                .firstOrNull { it.isNotBlank() }
        }

    // ---- 内部实现 ----

    private fun baseParams(device: Device): MutableMap<String, String> = mutableMapOf(
        "dfid" to device.dfid,
        "mid" to device.mid,
        "uuid" to "-",
        "appid" to APPID,
        "clientver" to CLIENTVER,
        "clienttime" to (System.currentTimeMillis() / 1000L).toString(),
    )

    private fun authParams(device: Device, userid: String, token: String): MutableMap<String, String> =
        baseParams(device).apply {
            put("token", token)
            if (userid.isNotBlank() && userid != "0") put("userid", userid)
        }

    /** 签名：MD5(盐 + 排序后的 k=v 串 + body + 盐) */
    private fun signature(params: Map<String, String>, salt: String, body: String): String {
        val plain = params.entries
            .sortedBy { it.key }
            .joinToString(separator = "") { "${it.key}=${it.value}" }
        return md5(salt + plain + body + salt)
    }

    private fun httpGet(
        url: String,
        params: MutableMap<String, String>,
        device: Device,
        userAgent: String,
    ): JSONObject? {
        val query = params.entries.joinToString("&") { "${it.key}=${encode(it.value)}" }
        return try {
            val conn = (URL("$url?$query").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("dfid", device.dfid)
                setRequestProperty("mid", device.mid)
                setRequestProperty("clienttime", params["clienttime"].orEmpty())
            }
            readJson(conn)
        } catch (e: Exception) {
            null
        }
    }

    private fun post(
        url: String,
        params: MutableMap<String, String>,
        body: JSONObject,
        device: Device,
        userAgent: String,
    ): Int {
        return try {
            val raw = body.toString()
            params["signature"] = signature(params, SALT_LITE, raw)
            val query = params.entries.joinToString("&") { "${it.key}=${encode(it.value)}" }
            val conn = (URL("$url?$query").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("dfid", device.dfid)
                setRequestProperty("mid", device.mid)
                setRequestProperty("clienttime", params["clienttime"].orEmpty())
            }
            conn.outputStream.use { it.write(raw.toByteArray()) }
            readJson(conn)?.optInt("error_code", -1) ?: -1
        } catch (e: Exception) {
            -1
        }
    }

    private fun readJson(conn: HttpURLConnection): JSONObject? {
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (text.isBlank()) null else JSONObject(text)
        } catch (e: Exception) {
            null
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun md5(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray())
        val builder = StringBuilder()
        for (byte in digest) builder.append(String.format("%02x", byte))
        return builder.toString()
    }
}
