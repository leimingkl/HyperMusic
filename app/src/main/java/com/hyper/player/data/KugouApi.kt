package com.hyper.player.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 酷狗概念版接口封装，签名与请求结构对齐 md3Music（kugou_api_server/rust）。
 *
 * 对齐要点：
 * - 默认参数：dfid / mid / uuid="-" / appid=3116 / clientver=11440 / clienttime，登录后追加 token、userid
 * - Android 签名：MD5(ROUTE + 按 key 排序的 k=v 拼接 + 请求体 + ROUTE)，ROUTE = LnT6...
 * - Web 签名（扫码登录）：MD5(ROUTE_WEB + 排序拼接 + 请求体 + ROUTE_WEB)
 * - 请求头：User-Agent / dfid / mid / clienttime / kg-rc / kg-thash / kg-rec / kg-rf / Cookie
 * - 设备指纹：guid 由 8 段随机 hex 拼接，mid = hex(md5(guid)) 的十进制大整数
 */
object KugouApi {

    const val ROUTE = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
    const val ROUTE_WEB = "NVPh5oo715z5DIWAeQlhMDsWXXQV4hwt"
    const val APPID = "3116"
    const val CLIENTVER = "11440"
    const val SRCAPPID = "2919"
    const val UA_DEFAULT = "Android15-1070-11083-46-0-DiscoveryDRADProtocol-wifi"
    const val UA_REPORT = "Android13-1070-10566-201-0-ReportPlaySongToServerProtocol-wifi"

    const val HOST_GATEWAY = "https://gateway.kugou.com"
    /**
     * 旧版公开搜索服务（mobilecdn）：`/search/song` 无需网关签名。
     *
     * 该域名在部分网络环境已被下线/风控，只作为 [searchSongs] 的兜底通道保留；
     * 主通道是网关 `/song_search_v2`（[ROUTER_SEARCH_SONG]）。
     */
    const val HOST_SEARCH = "https://mobilecdn.kugou.com/api/v3"
    const val HOST_LOGIN = "https://login-user.kugou.com"
    const val HOST_VIP = "https://kugouvip.kugou.com"
    const val ROUTER_USER_CENTER = "usercenter.kugou.com"

    /** 云歌单服务路由：用户歌单列表 / 歌单歌曲（md3Music user.rs、playlist.rs 的 x-router） */
    const val ROUTER_CLOUD_LIST = "cloudlist.service.kugou.com"

    /** 歌曲搜索服务路由：网关 `/song_search_v2` 的 x-router（md3Music search.rs） */
    const val ROUTER_SEARCH_SONG = "songsearch.kugou.com"

    /** 每日推荐服务路由：网关 `/everyday_song_recommend` 的 x-router（md3Music everyday.rs） */
    const val ROUTER_EVERYDAY_REC = "everydayrec.service.kugou.com"

    /** 私人雷达（私人 FM）服务路由：网关 `/v2/personal_recommend` 的 x-router（md3Music fm.rs） */
    const val ROUTER_PERSONAL_FM = "persnfm.service.kugou.com"

    /** 私人雷达请求里上游固定的 fakem 值（md3Music fm.rs build_personal_fm_params 原样透传） */
    private const val FM_FAKEM = "ca981cfc583a4c37f28d2d49000013c16a0a"

    // ==================== 播放地址常量（对齐 md3Music song_url_new.rs） ====================

    /** 取播放地址的签名盐（md3Music helper.rs SIGN_KEY_STR） */
    private const val SIGN_KEY_STR = "185672dd44712f60bb1736df5a377e82"

    /** 播放地址上游主机：/v6/priv_url */
    const val HOST_TRACKER = "https://tracker.kugou.com"

    /** 设备注册主机（md3Music register_dev.rs：POST /risk/v2/r_register_dev） */
    private const val HOST_DEVICE_REGISTER = "https://userservice.kugou.com"

    /** v5/url 上游路由（md3Music song_url.rs 的 x-router） */
    private const val ROUTER_TRACKER_CDN = "trackercdn.kugou.com"

    /** v5/url 请求固定的页面埋点参数（对齐 song_url.rs ppage_id 默认值） */
    private const val TRACKER_PPAGE_ID = "356753938,823673182,967485191"

    /** 风控错误码：设备未注册 / 需要二次验证，需注册设备后重试一次 */
    const val CODE_NEED_DEVICE_REGISTER = 20028

    /** 本地失败码（上游错误码均为正整数，本地原因统一用负数，便于 UI 区分） */
    const val ERR_EMPTY_HASH = -1
    const val ERR_NETWORK = -2
    const val ERR_NO_URL = -3
    const val ERR_REGISTER = -4

    /** 设备注册 AES key 的字符表（对齐 md3Music 随机 6 位小写 key） */
    private const val AES_KEY_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"

    /**
     * 质量档位顺序表。
     *
     * 上游响应 `data.url` 是与该顺序一一对应的地址数组，下标即档位；
     * 后续缓存任务按档位取地址时同样依赖这个顺序。
     */
    val QUALITIES = listOf(
        "128",
        "320",
        "flac",
        "high",
        "multitrack",
        "viper_atmos",
        "viper_tape",
        "viper_clear",
        "super",
    )

    /** 默认取地址档位；缓存任务可按档位替换 */
    const val QUALITY_DEFAULT = "128"

    // ==================== 登录链路常量（对齐 rust login.rs / misc.rs） ====================

    /** login.rs: /v7/login_by_verifycode 上游主机 */
    private const val HOST_LOGIN_SERVICE = "https://loginserviceretry.kugou.com"

    /** misc.rs: /v7/send_mobile_code 上游主机（官方仅开放 HTTP，需网络安全配置放行） */
    private const val HOST_LOGIN_USER = "http://login.user.kugou.com"
    private const val HOST_LOGIN_USER_HTTPS = "https://login.user.kugou.com"

    /** login.rs: 手机号登录 / openplat 登录的固定 UA */
    private const val UA_LOGIN = "Android16-1070-11440-130-0-LOGIN-wifi"

    /** login.rs: 登录请求体固定 gitversion */
    private const val GIT_VERSION = "5f0b7c4"

    /** login.rs: t2 中的固定产品标识段 */
    private const val LITE_DEV_FLAG = "0f607264fc6318a92b9e13c65db7cd3c"

    private const val LITE_T2_KEY = "fd14b35e3f81af3817a20ae7adae7020"
    private const val LITE_T2_IV = "17a20ae7adae7020"
    private const val LITE_T1_KEY = "5e4ef500e9597fe004bd09a46d8add98"
    private const val LITE_T1_IV = "04bd09a46d8add98"

    /** login.rs: 微信 Lite 开放平台凭据 */
    private const val WX_LITE_APPID = "wx72b795aca60ad321"
    private const val WX_LITE_SECRET = "33e486041e5e25729a4e3d2da7502f9a"

    /** login.rs: QQ Lite 开放平台应用 ID 与 APK 签名 MD5 */
    private const val QQ_LITE_APPID = "101706348"
    private const val QQ_APK_SIG_MD5 = "fe4a24d80fcf253a00676a808f62c2c6"
    private const val QQ_PTLOGIN_REFERER = "https://xui.ptlogin2.qq.com/"
    private const val QQ_UA =
        "Mozilla/5.0 (Linux; Android 11; MEIZU 18 Pro Build/RKQ1.201217.002; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/89.0.4389.72 " +
            "Mobile Safari/537.36"

    private const val HEX_UPPER = "0123456789ABCDEF"

    /** md3Music youth.rs: /youth/day/vip 固定 source_id */
    const val SOURCE_ID = "90139"
    const val AD_TYPE = "1"
    const val MIX_SONG_ID = 666075191L
    const val AD_ID = 12307537187L

    private const val KG_THASH = "5d816a0"
    private const val KG_RF = "B9EDA08A64250DEFFBCADDEE00F8F25F"

    /** md3Music crypto.rs: PUBLIC_LITE_RAS_KEY，/v3/get_my_info 的 p 字段使用 */
    private const val PUBLIC_LITE_RSA_KEY =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDECi0Np2UR87scwrvTr72L6oO01rBbbBPriSDFPxr3Z5syug0O24QyQO8bg27+0+4kBzTBTBOZ/WWU0WryL1JSXRTXLgFVxtzIY41Pe7lPOgsfTCn5kZcvKhYKJesKnnJDNr5/abvTGf+rHG3YRwsCHcQ08/q6ifSioBszvb3QiwIDAQAB"

    /** 设备指纹，一次生成、长期复用 */
    data class Device(
        val guid: String,
        val mid: String,
        val dfid: String,
        val dev: String,
    ) {
        companion object {
            fun create(): Device {
                val guid = buildGuid()
                val random = ThreadLocalRandom.current()
                val dev = buildString {
                    repeat(10) { append((65 + random.nextInt(26)).toChar()) }
                }
                return Device(
                    guid = guid,
                    mid = guidToMid(guid),
                    dfid = md5(UUID.randomUUID().toString()),
                    dev = dev,
                )
            }

            /** md3Music util.rs get_guid(): p0p1-p2-p3-p4-p5p6p7 */
            private fun buildGuid(): String {
                val parts = List(8) { randomGuidPart() }
                return "${parts[0]}${parts[1]}-${parts[2]}-${parts[3]}-${parts[4]}-" +
                    "${parts[5]}${parts[6]}${parts[7]}"
            }

            /** ((65536 * (1 + random)) | 0).toString(16).substring(1) */
            private fun randomGuidPart(): String {
                val v = (65536.0 * (1.0 + ThreadLocalRandom.current().nextDouble())).toInt()
                val hex = Integer.toHexString(v)
                return if (hex.length > 1) hex.substring(1) else hex
            }

            /** md3Music calculate_mid: md5(guid) 的十六进制转十进制字符串 */
            private fun guidToMid(guid: String): String {
                val digest = MessageDigest.getInstance("MD5").digest(guid.toByteArray(Charsets.UTF_8))
                return BigInteger(1, digest).toString()
            }
        }
    }

    /** 扫码登录二维码 */
    data class QrCode(val key: String, val imageDataUrl: String?)

    /** 扫码状态 */
    data class QrStatus(val status: Int, val token: String?, val userid: String?)

    // ==================== 登录 ====================

    suspend fun createQrCode(device: Device): QrCode? = withContext(Dispatchers.IO) {
        val params = mutableMapOf(
            "dfid" to device.dfid,
            "mid" to device.mid,
            "uuid" to "-",
            "appid" to "1001",
            "clientver" to CLIENTVER,
            "clienttime" to nowSeconds().toString(),
            "type" to "1",
            "plat" to "4",
            "qrcode_txt" to "https://h5.kugou.com/apps/loginQRCode/html/index.html?appid=1001&",
            "srcappid" to SRCAPPID,
        )
        params["signature"] = signature(params, ROUTE_WEB, "")
        val json = send(
            method = "GET",
            url = "$HOST_LOGIN/v2/qrcode",
            params = params,
            body = null,
            device = device,
            userAgent = UA_DEFAULT,
            signed = false,
        ) ?: return@withContext null
        val data = json.optJSONObject("data") ?: return@withContext null
        val key = data.optString("qrcode")
        if (key.isBlank()) return@withContext null
        QrCode(key = key, imageDataUrl = data.optString("qrcode_img").takeIf { it.isNotBlank() })
    }

    suspend fun checkQrCode(device: Device, key: String): QrStatus? = withContext(Dispatchers.IO) {
        val params = mutableMapOf(
            "dfid" to device.dfid,
            "mid" to device.mid,
            "uuid" to "-",
            "appid" to APPID,
            "clientver" to CLIENTVER,
            "clienttime" to nowSeconds().toString(),
            "plat" to "4",
            "srcappid" to SRCAPPID,
            "qrcode" to key,
            "dev" to device.dev,
        )
        params["signature"] = signature(params, ROUTE_WEB, "")
        val json = send(
            method = "GET",
            url = "$HOST_LOGIN/v2/get_userinfo_qrcode",
            params = params,
            body = null,
            device = device,
            userAgent = UA_DEFAULT,
            signed = false,
        ) ?: return@withContext null
        val data = json.optJSONObject("data") ?: return@withContext null
        QrStatus(
            status = data.optInt("status", -1),
            token = data.optString("token").takeIf { it.isNotBlank() },
            userid = data.optString("userid").takeIf { it.isNotBlank() },
        )
    }

    // ==================== 四路登录：酷狗扫码 / 手机号验证码 / 微信扫码 / QQ 扫码 ====================
    //
    // 口径来源：md3Music lib/services/kugou_api/kugou_api_client.dart（方法）+
    // lib/modules/login/login_page.dart（交互与状态码）+ kugou_api_server/rust/src/modules/login.rs、
    // misc.rs（签名、AES/RSA、上游接口、secu_params）。
    // 本段只负责"拿到 token/userid"；持久化仍由调用方走 KugouAccountStore.saveLogin，
    // 登录后签到仍由 CheckinManager.scheduleAfterLogin 触发，下方签到链路一律不改。

    /** 登录结果：ok=true 已拿到 token/userid；accounts 非空表示手机号绑定多账号需选择 */
    data class LoginResult(
        val ok: Boolean,
        val token: String? = null,
        val userid: String? = null,
        val vipToken: String? = null,
        val accounts: List<LoginAccount> = emptyList(),
        val code: Int = 0,
        val message: String? = null,
    )

    /** 手机号验证码登录的多账号候选（/v7/login_by_verifycode → data.user_list） */
    data class LoginAccount(val userid: String, val nickname: String?, val avatar: String?)

    /** 扫码轮询状态 */
    enum class ScanState { WAITING, SCANNED, EXPIRED, SUCCESS, BLOCKED, ERROR }

    data class ScanResult(
        val state: ScanState,
        val login: LoginResult? = null,
        val message: String? = null,
    )

    /** 微信扫码会话（/login/wx/create） */
    data class WxQrSession(
        val uuid: String,
        val imageBase64: String?,
        val confirmUrl: String,
    )

    /** QQ 扫码会话（/login/qq/qr/create）：轮询时字段必须原样回传 */
    data class QqQrSession(
        val qrcode: String,
        val qrsig: String,
        val ptqrtoken: String,
        val ptLoginSig: String,
        val ptOpenloginData: String,
        val xloginUrl: String,
        val cookie: String,
    ) {
        /** 对齐 rust QqSession::poll_cookie：缺 pt_login_sig 时补进 Cookie */
        fun pollCookie(): String {
            if (ptLoginSig.isBlank() || cookie.contains("pt_login_sig=")) return cookie
            return if (cookie.isBlank()) "pt_login_sig=$ptLoginSig" else "$cookie; pt_login_sig=$ptLoginSig"
        }
    }

    /** 手机号验证码发送：POST /v7/send_mobile_code（body businessid=5 / mobile / plat=3） */
    suspend fun sendLoginCaptcha(device: Device, mobile: String): LoginResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("businessid", 5)
            .put("mobile", mobile)
            .put("plat", 3)
            .toString()
        val cookie = cookieHeader(device, null, null)
        var json: JSONObject? = null
        for (host in listOf(HOST_LOGIN_USER_HTTPS, HOST_LOGIN_USER)) {
            json = signedRequest("POST", "$host/v7/send_mobile_code", baseParams(device), body, device, UA_LOGIN, cookie = cookie)
            if (json != null) break
        }
        val res = json ?: return@withContext LoginResult(ok = false, message = "验证码发送失败，请检查网络")
        if (res.optInt("status", 0) == 1) {
            LoginResult(ok = true, message = "验证码已发送")
        } else {
            LoginResult(ok = false, code = res.optInt("error_code", 0), message = errorMessage(res, "验证码发送失败"))
        }
    }

    /**
     * 手机号 + 验证码登录：POST /v7/login_by_verifycode（上游 host 见 HOST_LOGIN_SERVICE）。
     * body 关键字段：plat=1 / support_multi=1 / t1 / t2 / clienttime_ms / mobile(脱敏) / key / pk / params(AES) / dfid / dev。
     * 一个手机号绑定多个账号时返回 accounts，需携带选中 userid 再调一次。
     */
    suspend fun loginByCellphone(
        device: Device,
        mobile: String,
        code: String,
        userid: String? = null,
    ): LoginResult = withContext(Dispatchers.IO) {
        val dateMs = System.currentTimeMillis()
        val encrypted = aesRandomHex(JSONObject().put("mobile", mobile).put("code", code).toString())
            ?: return@withContext LoginResult(ok = false, message = "本地加密失败")
        val body = JSONObject()
            .put("plat", 1)
            .put("support_multi", 1)
            .put("t1", liteT1("|$dateMs"))
            .put("t2", liteT2("${device.guid}|$LITE_DEV_FLAG||${device.dev}|$dateMs"))
            .put("clienttime_ms", dateMs)
            .put("mobile", maskMobile(mobile))
            .put("key", signParamsKey(dateMs.toString()))
            .put("pk", rsaPk(dateMs, encrypted.second))
            .put("params", encrypted.first)
            .apply { if (!userid.isNullOrBlank()) put("userid", userid) }
            .put("dfid", device.dfid)
            .put("dev", device.dev)
            .put("gitversion", GIT_VERSION)
            .toString()
        val params = baseParams(device).apply { put("clienttime", (dateMs / 1000L).toString()) }
        val json = signedRequest(
            url = "$HOST_LOGIN_SERVICE/v7/login_by_verifycode",
            method = "POST",
            params = params,
            body = body,
            device = device,
            userAgent = UA_LOGIN,
            extraHeaders = mapOf("support-calm" to "1"),
            cookie = cookieHeader(device, null, null),
        ) ?: return@withContext LoginResult(ok = false, message = "登录请求失败，请检查网络")
        parseLoginJson(json, encrypted.second)
    }

    /** 酷狗扫码状态轮询：复用既有 /v2/get_userinfo_qrcode（status 4 成功 / 2 已扫码 / 0·800 过期） */
    suspend fun pollKugouQrCode(device: Device, key: String): ScanResult {
        val status = checkQrCode(device, key) ?: return ScanResult(ScanState.ERROR, message = "网络异常")
        return when (status.status) {
            4 -> {
                val token = status.token
                val uid = status.userid
                if (token.isNullOrBlank() || uid.isNullOrBlank()) {
                    ScanResult(ScanState.ERROR, message = "登录凭证缺失，请重试")
                } else {
                    ScanResult(ScanState.SUCCESS, login = LoginResult(ok = true, token = token, userid = uid))
                }
            }
            2, 803 -> ScanResult(ScanState.SCANNED, message = "已扫码，请在手机上确认")
            0, 800 -> ScanResult(ScanState.EXPIRED, message = "二维码已失效，请刷新")
            else -> ScanResult(ScanState.WAITING)
        }
    }

    /**
     * 微信扫码建码：/login/wx/create。
     * 链路：cgi-bin/token → ticket(type=2) → signature=sha1(appid&noncestr&sdk_ticket&timestamp)
     * → open.weixin.qq.com/connect/sdk/qrconnect 取 uuid 与二维码 base64。
     */
    suspend fun createWxQr(): WxQrSession? = withContext(Dispatchers.IO) {
        val tokenUrl = "https://api.weixin.qq.com/cgi-bin/token?" + encodeQuery(
            linkedMapOf(
                "appid" to WX_LITE_APPID,
                "secret" to WX_LITE_SECRET,
                "grant_type" to "client_credential",
            )
        )
        val accessToken = rawGetJson(tokenUrl)?.optString("access_token").orEmpty()
        if (accessToken.isBlank()) return@withContext null
        val ticketUrl = "https://api.weixin.qq.com/cgi-bin/ticket/getticket?" + encodeQuery(
            linkedMapOf("access_token" to accessToken, "type" to "2")
        )
        val ticketJson = rawGetJson(ticketUrl) ?: return@withContext null
        if (ticketJson.optInt("errcode", -1) != 0) return@withContext null
        val ticket = ticketJson.optString("ticket")
        if (ticket.isBlank()) return@withContext null
        val timestamp = System.currentTimeMillis()
        val nonce = md5(randomLower16())
        val signatureValue = sha1Hex(
            "appid=$WX_LITE_APPID&noncestr=$nonce&sdk_ticket=$ticket&timestamp=$timestamp"
        )
        val connectUrl = "https://open.weixin.qq.com/connect/sdk/qrconnect?" + encodeQuery(
            linkedMapOf(
                "appid" to WX_LITE_APPID,
                "noncestr" to nonce,
                "timestamp" to timestamp.toString(),
                "scope" to "snsapi_userinfo",
                "signature" to signatureValue,
            )
        )
        val connectJson = rawGetJson(connectUrl) ?: return@withContext null
        if (connectJson.optInt("errcode", -1) != 0) return@withContext null
        // 对齐 rust handle_wx_create：uuid 在响应根级，qrcode 对象内是二维码数据
        val qrcode = connectJson.optJSONObject("qrcode")
        val uuid = connectJson.optString("uuid")
            .ifBlank { qrcode?.optString("uuid").orEmpty() }
        if (uuid.isBlank()) return@withContext null
        WxQrSession(
            uuid = uuid,
            imageBase64 = qrcode?.optString("qrcodebase64")?.takeIf { it.isNotBlank() },
            confirmUrl = "https://open.weixin.qq.com/connect/confirm?uuid=$uuid",
        )
    }

    /**
     * 微信扫码状态轮询：/login/wx/check。
     * 408 等待 / 404 已扫码 / 403 取消 / 402 过期 / 405 成功（返回 wx_code）。
     * 成功后 wx_code → api.weixin.qq.com/sns/oauth2/access_token 换 openid+access_token
     * → /v6/login_by_openplat 换酷狗 token。
     */
    suspend fun checkWxQr(device: Device, uuid: String): ScanResult = withContext(Dispatchers.IO) {
        val url = "https://long.open.weixin.qq.com/connect/l/qrconnect?f=json&uuid=" + encodeUriComponent(uuid)
        val resp = rawRequest("GET", url, mapOf("User-Agent" to UA_DEFAULT))
            ?: return@withContext ScanResult(ScanState.ERROR, message = "微信扫码服务不可用")
        val json = runCatching { JSONObject(resp.text()) }.getOrNull()
            ?: return@withContext ScanResult(ScanState.ERROR, message = "微信返回内容无法解析")
        when (val errCode = json.optInt("wx_errcode", -1)) {
            405 -> {
                val wxCode = json.optString("wx_code")
                if (wxCode.isBlank()) {
                    ScanResult(ScanState.ERROR, message = "微信授权码缺失，请刷新重试")
                } else {
                    val login = loginByWxCode(device, wxCode)
                    if (login.ok) ScanResult(ScanState.SUCCESS, login = login)
                    else ScanResult(ScanState.ERROR, login = login, message = login.message)
                }
            }
            408 -> ScanResult(ScanState.WAITING)
            404 -> ScanResult(ScanState.SCANNED, message = "已扫码，请在手机上确认")
            403 -> ScanResult(ScanState.ERROR, message = "已取消登录，请刷新二维码")
            402 -> ScanResult(ScanState.EXPIRED, message = "二维码已失效，请刷新")
            else -> ScanResult(ScanState.ERROR, message = "微信扫码失败（$errCode）")
        }
    }

    /**
     * QQ 扫码建码：/login/qq/qr/create。
     * 链路：openmobile.qq.com/oauth2.0/m_authorize → 提取 xlogin → 合并 Cookie 取 pt_login_sig
     * → xui.ptlogin2.qq.com/ssl/ptqrshow 取二维码图片与 qrsig → ptqrtoken=hash33(qrsig)。
     * pt_openlogin_data = xlogin URL 的 query 原样 encodeURIComponent。
     */
    suspend fun createQqQr(): QqQrSession? = withContext(Dispatchers.IO) {
        val time = nowSeconds()
        val sign = md5("${QQ_APK_SIG_MD5}_$time")
        val authParams = linkedMapOf(
            "cancel_display" to "1",
            "sdkp" to "a",
            "display" to "mobile",
            "format" to "json",
            "sign" to sign,
            "sdkv" to "3.5.11.lite",
            "response_type" to "token",
            "status_os" to "11",
            "client_id" to QQ_LITE_APPID,
            "switch" to "1",
            "status_version" to "30",
            "show_download_ui" to "true",
            "pf" to "openmobile_android",
            "scope" to "all",
            "compat_v" to "1",
            "status_machine" to "MEIZU 18 Pro",
            "style" to "qr",
            "time" to time.toString(),
            "redirect_uri" to "auth://tauth.qq.com/",
        )
        val authResp = rawRequest(
            "GET",
            "https://openmobile.qq.com/oauth2.0/m_authorize?" + encodeQuery(authParams),
            qqHeaders(QQ_PTLOGIN_REFERER),
        ) ?: return@withContext null
        val xloginUrl = extractXloginUrl(authResp.text()) ?: return@withContext null

        val jar = LinkedHashSet<String>()
        if (rawRequest("GET", xloginUrl, qqHeaders(QQ_PTLOGIN_REFERER), cookies = jar) == null) {
            return@withContext null
        }
        val ptLoginSig = cookieValue(jar.toList(), "pt_login_sig").orEmpty()
        val cookieText = jar.joinToString("; ")

        val rand = ThreadLocalRandom.current().nextDouble()
        val qrUrl = "https://xui.ptlogin2.qq.com/ssl/ptqrshow?s=8&e=0&appid=716027609&type=0" +
            "&t=$rand&daid=381&pt_3rd_aid=$QQ_LITE_APPID"
        val qrResp = rawRequest(
            "GET",
            qrUrl,
            qqHeaders(xloginUrl, cookieText),
            cookies = jar,
        ) ?: return@withContext null
        val qrsig = cookieValue(jar.toList(), "qrsig").orEmpty()
        if (qrsig.isBlank()) return@withContext null

        QqQrSession(
            qrcode = Base64.encodeToString(qrResp.bytes, Base64.NO_WRAP),
            qrsig = qrsig,
            ptqrtoken = hash33(qrsig),
            ptLoginSig = ptLoginSig,
            ptOpenloginData = encodeUriComponent(xloginUrl.substringAfter('?', "")),
            xloginUrl = xloginUrl,
            cookie = jar.joinToString("; "),
        )
    }

    /**
     * QQ 扫码状态轮询：/login/qq/qr/check。
     * ptuiCB 码：66 等待 / 67 已扫码 / 65 过期 / 0 成功（从 URL 或跳转中取 openid+access_token
     * → /v6/login_by_openplat，partnerid=1、third_appid=101706348）。
     */
    suspend fun checkQqQr(device: Device, session: QqQrSession): ScanResult = withContext(Dispatchers.IO) {
        if (session.qrsig.isBlank() || session.ptqrtoken.isBlank() || session.cookie.isBlank()) {
            return@withContext ScanResult(
                ScanState.EXPIRED,
                message = "QQ 扫码会话已失效，请刷新二维码",
            )
        }
        val rand = ThreadLocalRandom.current().nextDouble()
        val pollUrl = buildString {
            append("https://xui.ptlogin2.qq.com/ssl/ptqrlogin?u1=")
            append(encodeUriComponent("http://connect.qq.com"))
            append("&from_ui=1&type=1&ptlang=2052&ptqrtoken=")
            append(session.ptqrtoken)
            append("&daid=381&aid=716027609&pt_3rd_aid=")
            append(QQ_LITE_APPID)
            append("&pt_openlogin_data=")
            append(session.ptOpenloginData)
            append("&device=2&ptopt=1&pt_uistyle=35&jsver=v1.36.0&login_sig=")
            append(encodeUriComponent(session.ptLoginSig))
            append("&r=")
            append(rand)
        }
        val cookie = session.pollCookie()
        val referer = session.xloginUrl.ifBlank { QQ_PTLOGIN_REFERER }
        val resp = rawRequest("GET", pollUrl, qqHeaders(referer, cookie), followRedirects = false)
            ?: return@withContext ScanResult(ScanState.BLOCKED, message = "QQ 扫码服务暂时不可用，请稍后重试")
        if (resp.code !in 200..299) {
            return@withContext ScanResult(ScanState.BLOCKED, message = "QQ 扫码被限制（${resp.code}），请稍后重试")
        }
        val cb = parsePtuiCb(resp.text())
            ?: return@withContext ScanResult(ScanState.ERROR, message = "QQ 返回内容无法解析，请刷新二维码")
        when (cb.first) {
            "66" -> ScanResult(ScanState.WAITING)
            "67" -> ScanResult(ScanState.SCANNED, message = "已扫码，请在手机上确认")
            "65" -> ScanResult(ScanState.EXPIRED, message = "二维码已失效，请刷新")
            "0" -> {
                val direct = extractOpenidToken(cb.second)
                val openId: String?
                val accessToken: String?
                if (!direct.first.isNullOrBlank() && !direct.second.isNullOrBlank()) {
                    openId = direct.first
                    accessToken = direct.second
                } else {
                    val followed = followQqRedirect(cb.second, cookie, referer)
                    openId = followed.first
                    accessToken = followed.second
                }
                if (openId.isNullOrBlank() || accessToken.isNullOrBlank()) {
                    ScanResult(ScanState.ERROR, message = "登录成功但未获取到 QQ 凭据，请重试")
                } else {
                    val login = openplatLogin(device, openId, accessToken, partnerid = 1, thirdAppid = QQ_LITE_APPID)
                    if (login.ok) ScanResult(ScanState.SUCCESS, login = login)
                    else ScanResult(ScanState.ERROR, login = login, message = login.message)
                }
            }
            else -> ScanResult(
                ScanState.BLOCKED,
                message = cb.third.ifBlank { "QQ 登录失败（${cb.first}）" },
            )
        }
    }

    /** 微信 wx_code → 开放平台 access_token → 酷狗 openplat 登录（partnerid=36） */
    private fun loginByWxCode(device: Device, wxCode: String): LoginResult {
        val url = "https://api.weixin.qq.com/sns/oauth2/access_token?" + encodeQuery(
            linkedMapOf(
                "secret" to WX_LITE_SECRET,
                "appid" to WX_LITE_APPID,
                "code" to wxCode,
                "grant_type" to "authorization_code",
            )
        )
        val json = rawGetJson(url) ?: return LoginResult(ok = false, message = "微信授权校验失败")
        val openId = json.optString("openid")
        val accessToken = json.optString("access_token")
        if (openId.isBlank() || accessToken.isBlank()) {
            return LoginResult(
                ok = false,
                message = json.optString("errmsg").ifBlank { "微信授权已失效，请刷新二维码" },
            )
        }
        return openplatLogin(device, openId, accessToken, partnerid = 36, thirdAppid = null)
    }

    /** POST /v6/login_by_openplat：微信与 QQ 扫码共用最后一步（t1/t2/t3 + AES params + RSA pk） */
    private fun openplatLogin(
        device: Device,
        openId: String,
        accessToken: String,
        partnerid: Int,
        thirdAppid: String?,
    ): LoginResult {
        val dateMs = System.currentTimeMillis()
        val encrypted = aesRandomHex(JSONObject().put("access_token", accessToken).toString())
            ?: return LoginResult(ok = false, message = "本地加密失败")
        val body = JSONObject()
            .put("dev", device.dev)
            .put("force_login", 1)
            .put("partnerid", partnerid)
            .put("clienttime_ms", dateMs)
            .put("t1", liteT1("|$dateMs"))
            .put("t2", liteT2("${device.guid}|$LITE_DEV_FLAG||${device.dev}|$dateMs"))
            .put("t3", "MCwwLDAsMCwwLDAsMCwwLDA=")
            .apply { if (thirdAppid != null) put("third_appid", thirdAppid) }
            .put("openid", openId)
            .put("params", encrypted.first)
            .put("pk", rsaPk(dateMs, encrypted.second))
            .toString()
        val params = baseParams(device).apply { put("clienttime", (dateMs / 1000L).toString()) }
        val json = signedRequest(
            method = "POST",
            url = "$HOST_GATEWAY/v6/login_by_openplat",
            params = params,
            body = body,
            device = device,
            userAgent = UA_LOGIN,
            extraHeaders = mapOf("x-router" to "login.user.kugou.com"),
            cookie = cookieHeader(device, null, null),
        ) ?: return LoginResult(ok = false, message = "登录请求失败，请检查网络")
        return parseLoginJson(json, encrypted.second)
    }

    /** 解析登录响应：合并 secu_params、识别多账号列表、抽取 token/userid/vip_token */
    private fun parseLoginJson(json: JSONObject, tempKey: String?): LoginResult {
        val data = json.optJSONObject("data") ?: JSONObject()
        mergeSecuParams(data, tempKey)
        val token = data.optString("token").takeIf { it.isNotBlank() && it != "null" }
        val uid = data.optString("userid").takeIf { it.isNotBlank() && it != "null" }
        if (json.optInt("status", 0) == 1 && token != null && uid != null) {
            return LoginResult(
                ok = true,
                token = token,
                userid = uid,
                vipToken = data.optString("vip_token").takeIf { it.isNotBlank() && it != "null" },
            )
        }
        val accounts = parseLoginAccounts(data)
        if (accounts.isNotEmpty()) {
            return LoginResult(ok = false, accounts = accounts, message = "该手机号绑定多个账号，请选择要登录的账号")
        }
        val code = json.optInt("error_code", 0)
        return LoginResult(ok = false, code = code, message = errorMessage(json, "登录失败"))
    }

    /** 对齐 rust apply_secu_params：解出 data.secu_params 后并入 data（object 合并 / string 记为 token） */
    private fun mergeSecuParams(data: JSONObject, tempKey: String?) {
        if (tempKey.isNullOrBlank()) return
        val hex = data.optString("secu_params")
        if (hex.isBlank()) return
        val plain = aesDecryptHex(hex, tempKey)?.trim().orEmpty()
        if (plain.isBlank()) return
        runCatching {
            if (plain.startsWith("{")) {
                val obj = JSONObject(plain)
                for (key in obj.keys()) data.put(key, obj.get(key))
            } else {
                data.put("token", plain.trim('"', '\''))
            }
        }
    }

    /** 多账号列表：兼容 info_list / user_list / userList / lists / list */
    private fun parseLoginAccounts(data: JSONObject): List<LoginAccount> {
        val raw = listOf("info_list", "user_list", "userList", "lists", "list")
            .mapNotNull { data.optJSONArray(it) }
            .firstOrNull() ?: return emptyList()
        val result = mutableListOf<LoginAccount>()
        for (i in 0 until raw.length()) {
            val item = raw.optJSONObject(i) ?: continue
            val uid = firstString(item, "userid", "userId", "id", "user_id")
            if (uid.isBlank()) continue
            result.add(
                LoginAccount(
                    userid = uid,
                    nickname = firstString(item, "nickname", "user_name", "name").takeIf { it.isNotBlank() },
                    // 头像地址同样走归一化：补 https、替换 {size} 占位，避免多账号列表里的头像 404
                    avatar = KugouImageUrls.avatar(firstString(item, "avatar", "pic", "img", "imgurl"))
                        .takeIf { it.isNotBlank() },
                )
            )
        }
        return result
    }

    private fun firstString(json: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = json.optString(key)
            if (value.isNotBlank() && value != "null") return value
        }
        return ""
    }

    private fun errorMessage(json: JSONObject, fallback: String): String {
        val code = json.optInt("error_code", 0)
        val raw = json.optString("error_msg").ifBlank { json.optString("msg") }
        val base = raw.ifBlank { fallback }
        return when (code) {
            20006 -> "$base（签名或风控校验未通过，请稍后重试）"
            20028 -> "$base（需在官方客户端完成安全验证）"
            20018 -> "$base（登录已过期，请重新登录）"
            0 -> base
            else -> "$base（$code）"
        }
    }

    /** login.rs mask_mobile：前 2 位 + ***** + 第 11 位 */
    private fun maskMobile(mobile: String): String {
        if (mobile.length < 11) return mobile
        return mobile.substring(0, 2) + "*****" + mobile[10]
    }

    /** 对齐 login.rs rsa_pk：RSA 加密 {"clienttime_ms","key"}，key 为本次 AES 随机 tempKey */
    private fun rsaPk(dateMs: Long, tempKey: String): String =
        rsaNoPaddingHexUpper(JSONObject().put("clienttime_ms", dateMs).put("key", tempKey).toString())

    private fun signParamsKey(dateTime: String): String = md5(APPID + ROUTE + CLIENTVER + dateTime)

    private fun liteT1(data: String): String = aesCbcHex(data, LITE_T1_KEY, LITE_T1_IV)

    private fun liteT2(data: String): String = aesCbcHex(data, LITE_T2_KEY, LITE_T2_IV)

    private fun aesCbcHex(plain: String, key: String, iv: String): String {
        return try {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"),
                IvParameterSpec(iv.toByteArray(Charsets.UTF_8)),
            )
            hexLower(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)))
        } catch (e: Exception) {
            ""
        }
    }

    /** 对齐 crypto.rs crypto_aes_encrypt：随机 16 位 tempKey，key=md5(tempKey)、iv=key[16..32] */
    private fun aesRandomHex(plain: String): Pair<String, String>? {
        return try {
            val tempKey = randomLower16()
            val md5Key = md5(tempKey)
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(md5Key.toByteArray(Charsets.UTF_8), "AES"),
                IvParameterSpec(md5Key.substring(16, 32).toByteArray(Charsets.UTF_8)),
            )
            hexLower(cipher.doFinal(plain.toByteArray(Charsets.UTF_8))) to tempKey
        } catch (e: Exception) {
            null
        }
    }

    private fun aesDecryptHex(hex: String, tempKey: String): String? {
        return try {
            val md5Key = md5(tempKey)
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(md5Key.toByteArray(Charsets.UTF_8), "AES"),
                IvParameterSpec(md5Key.substring(16, 32).toByteArray(Charsets.UTF_8)),
            )
            String(cipher.doFinal(hexToBytes(hex)), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    private fun hexLower(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            sb.append(HEX_UPPER[value shr 4].lowercaseChar()).append(HEX_UPPER[value and 0x0F].lowercaseChar())
        }
        return sb.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            out[i] = ((Character.digit(clean[i * 2], 16) shl 4) or Character.digit(clean[i * 2 + 1], 16)).toByte()
        }
        return out
    }

    private fun randomLower16(): String {
        val charset = "abcdefghijklmnopqrstuvwxyz0123456789"
        val random = ThreadLocalRandom.current()
        return buildString { repeat(16) { append(charset[random.nextInt(charset.length)]) } }
    }

    private fun sha1Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return hexLower(digest)
    }

    /** JS encodeURIComponent 语义：保留 A-Za-z0-9-_.!~*'()，其余按 UTF-8 百分号编码 */
    private fun encodeUriComponent(value: String): String {
        val sb = StringBuilder()
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            val code = byte.toInt() and 0xFF
            val ch = code.toChar()
            val keep = ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' ||
                ch == '-' || ch == '_' || ch == '.' || ch == '!' || ch == '~' ||
                ch == '*' || ch == '\'' || ch == '(' || ch == ')'
            if (keep) {
                sb.append(ch)
            } else {
                sb.append('%').append(HEX_UPPER[code shr 4]).append(HEX_UPPER[code and 0x0F])
            }
        }
        return sb.toString()
    }

    private fun encodeQuery(params: Map<String, String>): String =
        params.entries.joinToString("&") { "${encodeUriComponent(it.key)}=${encodeUriComponent(it.value)}" }

    /** 对齐 login.rs hash33：t = (t << 5) + t + char，取低 31 位 */
    private fun hash33(input: String): String {
        var hash = 0
        for (ch in input.toCharArray()) {
            hash = (hash shl 5) + hash + ch.code
            hash = hash and 0x7FFFFFFF
        }
        return hash.toString()
    }

    private fun qqHeaders(referer: String, cookie: String? = null): MutableMap<String, String> {
        val headers = mutableMapOf(
            "User-Agent" to QQ_UA,
            "Referer" to referer,
        )
        if (!cookie.isNullOrBlank()) headers["Cookie"] = cookie
        return headers
    }

    private fun cookieValue(cookies: List<String>, name: String): String? {
        for (line in cookies) {
            for (part in line.split(';')) {
                val trimmed = part.trim()
                if (trimmed.startsWith("$name=")) return trimmed.substringAfter('=')
            }
        }
        return null
    }

    /** 把响应 Set-Cookie 的键值并入会话 Cookie 串 */
    private fun mergeCookies(jar: MutableSet<String>, cookies: List<String>) {
        for (line in cookies) {
            for (part in line.split(';')) {
                val trimmed = part.trim()
                if (trimmed.isEmpty() || trimmed.contains('=').not()) continue
                val name = trimmed.substringBefore('=')
                if (name.equals("Path", true) || name.equals("Domain", true) ||
                    name.equals("Expires", true) || name.equals("Max-Age", true)
                ) {
                    continue
                }
                jar.removeAll { it.substringBefore('=') == name }
                jar.add(trimmed)
            }
        }
    }

    /** 对齐 rust unescape_x_escapes：把 `\x3A` / `\u0026` 一类转义还原成真实字符 */
    private fun unescapeJs(text: String): String {
        if (!text.contains('\\')) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length && (text[i + 1] == 'x' || text[i + 1] == 'X')) {
                val hex = text.substring(i + 2, minOf(i + 4, text.length))
                val code = hex.toIntOrNull(16)
                if (code != null && hex.length == 2) {
                    sb.append(code.toChar())
                    i += 4
                    continue
                }
            }
            if (ch == '\\' && i + 1 < text.length && text[i + 1] == 'u') {
                val hex = text.substring(i + 2, minOf(i + 6, text.length))
                val code = hex.toIntOrNull(16)
                if (code != null && hex.length == 4) {
                    sb.append(code.toChar())
                    i += 6
                    continue
                }
            }
            if (ch == '\\' && i + 1 < text.length && text[i + 1] == '/') {
                sb.append('/')
                i += 2
                continue
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun extractXloginUrl(text: String): String? {
        val unescaped = unescapeJs(text)
        val anchors = listOf(
            "https://xui.ptlogin2.qq.com/cgi-bin/xlogin",
            "https://xui.ptlogin2.qq.com/",
            "https://ptlogin2.qq.com/",
        )
        for (anchor in anchors) {
            val index = unescaped.indexOf(anchor)
            if (index < 0) continue
            var end = index
            while (end < unescaped.length && unescaped[end] !in charArrayOf('"', '\'', ' ', '\\', '\n', '\r', ')')) {
                end++
            }
            return unescaped.substring(index, end)
        }
        return null
    }

    private fun parsePtuiCb(text: String): Triple<String, String, String>? {
        val start = text.indexOf("ptuiCB(")
        if (start < 0) return null
        val body = text.substring(start + "ptuiCB(".length).substringBeforeLast(')')
        // 对齐 rust parse_ptui_cb：按单引号切分取奇数下标，要求 parts >= 5，
        // 返回 (code, url, msg) = (parts[0], parts[2], parts[4])
        val parts = body.split('\'').filterIndexed { index, _ -> index % 2 == 1 }
        if (parts.size < 5) return null
        return Triple(parts[0], parts[2], parts[4])
    }

    /** 从 URL query 或跳转地址里取 openid / access_token */
    private fun extractOpenidToken(url: String): Pair<String?, String?> {
        if (url.isBlank()) return null to null
        // 对齐 rust extract_openid_token：有 ? 取其后，否则整串当 query 解析，且不做 URL 解码
        val query = when (val index = url.indexOf('?')) {
            -1 -> url
            else -> url.substring(index + 1)
        }
        if (query.isBlank()) return null to null
        val map = query.split('&').mapNotNull { piece ->
            val index = piece.indexOf('=')
            if (index <= 0) null else piece.substring(0, index) to piece.substring(index + 1)
        }.toMap()
        return map["openid"]?.takeIf { it.isNotBlank() } to
            (map["access_token"] ?: map["accessToken"])?.takeIf { it.isNotBlank() }
    }

    /** 对齐 rust follow_qq_login_redirect：最多 10 跳，逐跳尝试抽取凭据 */
    private fun followQqRedirect(startUrl: String, cookie: String, referer: String): Pair<String?, String?> {
        if (startUrl.isBlank()) return null to null
        var current = if (startUrl.startsWith("http")) startUrl else "https://$startUrl"
        var hops = 0
        while (hops < 10) {
            hops++
            val (openId, accessToken) = extractOpenidToken(current)
            if (!openId.isNullOrBlank() && !accessToken.isNullOrBlank()) return openId to accessToken
            val resp = rawRequest("GET", current, qqHeaders(referer, cookie), followRedirects = false)
                ?: return null to null
            val location = resp.location
            if (resp.code in 300..399 && !location.isNullOrBlank()) {
                current = if (location.startsWith("http")) location else "https://$location"
            } else {
                return extractOpenidToken(resp.text())
            }
        }
        return null to null
    }

    private class RawResponse(
        val code: Int,
        val bytes: ByteArray,
        val location: String?,
    ) {
        fun text(): String = String(bytes, Charsets.UTF_8)
    }

    /**
     * 登录专用裸请求：可自定义 headers、Cookie、是否跟随跳转，并收集 Set-Cookie。
     * 与 send() 分开，避免影响已对齐的签到链路。
     */
    private fun rawRequest(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
        followRedirects: Boolean = true,
        cookies: MutableSet<String>? = null,
    ): RawResponse? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = followRedirects
                connectTimeout = 15_000
                readTimeout = 20_000
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            val setCookies = conn.headerFields.orEmpty()
                .filterKeys { key -> key?.equals("Set-Cookie", ignoreCase = true) == true }
                .values
                .flatten()
            if (cookies != null) mergeCookies(cookies, setCookies)
            val location = conn.getHeaderField("Location")
            conn.disconnect()
            RawResponse(code, bytes, location)
        } catch (e: Exception) {
            null
        }
    }

    private fun rawGetJson(url: String): JSONObject? {
        val resp = rawRequest("GET", url, mapOf("User-Agent" to UA_DEFAULT)) ?: return null
        return runCatching { JSONObject(resp.text()) }.getOrNull()
    }

    /**
     * Android 签名请求：默认参数 + kg-* 请求头 + KUGOU 签名（MD5(ROUTE + 排序参数 + body + ROUTE)）。
     * 仅登录链路使用，签到链路仍走 send()。
     */
    private fun signedRequest(
        method: String,
        url: String,
        params: MutableMap<String, String>,
        body: String,
        device: Device,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
        cookie: String = "",
    ): JSONObject? {
        if (!params.containsKey("clienttime")) params["clienttime"] = nowSeconds().toString()
        params["signature"] = signature(params, ROUTE, body)
        val query = params.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value)}" }
        val target = if (query.isEmpty()) url else "$url?$query"
        val headers = mutableMapOf(
            "User-Agent" to userAgent,
            "dfid" to device.dfid,
            "mid" to device.mid,
            "clienttime" to params["clienttime"].orEmpty(),
            "kg-rc" to "1",
            "kg-thash" to KG_THASH,
            "kg-rec" to "1",
            "kg-rf" to KG_RF,
        )
        if (cookie.isNotBlank()) headers["Cookie"] = cookie
        headers.putAll(extraHeaders)
        val resp = rawRequest(method, target, headers, body) ?: return null
        return runCatching { JSONObject(resp.text()) }.getOrNull()
    }

    // ==================== 账号信息 ====================

    /** md3Music server_now.rs → POST /v1/server_now，返回服务器秒级时间戳 */
    suspend fun serverNow(device: Device, userid: String, token: String): Long? {
        val clienttime = nowSeconds().toString()
        val params = baseParams(device, userid, token).apply {
            put("clienttime", clienttime)
            put("plat", "3")
        }
        val body = JSONObject()
            .put("token", token)
            .put("userid", userid.toLongOrNull() ?: 0L)
            .toString()
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/v1/server_now",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            xRouter = ROUTER_USER_CENTER,
        ) ?: return null
        val data = json.optJSONObject("data")
        val ts = when {
            data != null && data.has("timestamp") -> data.optLong("timestamp", 0L)
            json.has("timestamp") -> json.optLong("timestamp", 0L)
            data != null && data.has("server_time") -> data.optLong("server_time", 0L)
            else -> 0L
        }
        return ts.takeIf { it > 0 }
    }

    /** md3Music user.rs handle_detail → POST /v3/get_my_info */
    suspend fun userDetail(device: Device, userid: String, token: String): JSONObject? {
        val clienttime = nowSeconds().toString()
        val pkPlain = JSONObject()
            .put("clienttime", clienttime)
            .put("token", token)
            .toString()
        val p = rsaNoPaddingHexUpper(pkPlain)
        // 注意：md3Music Rust `handle_detail` 里 dm 只是构造用的局部变量，
        // 转发时 dm 对象本身就是请求体（`Some(dm)`），plat 走 query；
        // 早前这里把 dm 再包一层写进 body，上游按顶层字段取 p/userid 必然取空，
        // 导致 /v3/get_my_info 返回空资料（昵称只能靠登录时落库、头像永远为空）。
        val body = JSONObject()
            .put("visit_time", clienttime)
            .put("usertype", 1)
            .put("p", p)
            .put("userid", userid.toLongOrNull() ?: 0L)
            .toString()
        val params = baseParams(device, userid, token).apply {
            put("clienttime", clienttime)
            put("plat", "1")
        }
        return send(
            method = "POST",
            url = "$HOST_GATEWAY/v3/get_my_info",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            xRouter = ROUTER_USER_CENTER,
        )
    }

    /** 账号资料：昵称 + 头像，供账号页 / 我的页展示 */
    data class UserProfile(val nickname: String?, val avatar: String?)

    /**
     * 账号资料（昵称 + 头像）。
     *
     * 字段口径对齐 md3Music `kugou_models.dart` 的 `KugouUserDetail.fromJson`：
     * `data = json['data'] ?? json`，昵称取 `nickname / username / name`，头像取 `avatar / img / pic`。
     * 另外兼容上游把资料再嵌一层（`user_info` / `base_info` / `account`）的形态，
     * 以及 `/v3/get_my_info` 不同版本把字段放在顶层的情况。
     */
    suspend fun userProfile(device: Device, userid: String, token: String): UserProfile? {
        val json = userDetail(device, userid, token) ?: return null
        val data = json.optJSONObject("data") ?: json
        val holder = optObject(data, "user_info", "userInfo", "base_info", "baseInfo", "account", "info") ?: data
        val nickname = firstString(holder, "nickname", "username", "nick_name", "uname", "name")
            .ifBlank { firstString(data, "nickname", "username", "nick_name", "uname", "name") }
            .ifBlank { firstString(json, "nickname", "username", "name") }
        // 头像字段口径对齐 md3Music `KugouUserDetail.fromJson`：优先 avatar，其次 img，最后才是 pic；
        // `photo` 只是图床文件名（Rust user.rs 上传头像后 photo=file_name、pic=完整 URL），
        // 因此它只作最后兜底，且必须拼成 kugouicon 图床地址才可用。
        val rawAvatar = firstString(holder, "avatar", "img", "pic", "imgurl", "headimg", "head_url")
            .ifBlank { firstString(data, "avatar", "img", "pic", "imgurl", "headimg", "head_url") }
            .ifBlank { firstString(json, "avatar", "img", "pic", "imgurl") }
            .ifBlank { avatarFromPhoto(firstString(holder, "photo").ifBlank { firstString(data, "photo") }) }
        val avatar = KugouImageUrls.avatar(rawAvatar)
        if (nickname.isBlank() && avatar.isBlank()) return null
        return UserProfile(
            nickname = nickname.takeIf { it.isNotBlank() },
            avatar = avatar.takeIf { it.isNotBlank() },
        )
    }

    /**
     * 账号昵称。取不到或为空返回 null，由调用方回退本地文案。
     */
    suspend fun userNickname(device: Device, userid: String, token: String): String? =
        userProfile(device, userid, token)?.nickname

    /**
     * 头像图床兜底：`photo` 只给图床文件名，需拼成 kugouicon 图床地址才能加载；
     * 若它本身已是完整地址则原样返回。
     */
    private fun avatarFromPhoto(photo: String): String {
        val name = photo.trim()
        if (name.isEmpty() || name.equals("null", ignoreCase = true)) return ""
        if (name.startsWith("https://") || name.startsWith("http://") || name.startsWith("//")) return name
        return "https://imge.kugou.com/kugouicon/" + name.trimStart('/')
    }

    /**
     * 账号头像地址（已归一化为 https 可直接加载的完整地址）。取不到返回 null。
     */
    suspend fun userAvatar(device: Device, userid: String, token: String): String? =
        userProfile(device, userid, token)?.avatar

    /**
     * 会员到期时间（md3Music user.rs `handle_vip_detail` → GET /v1/get_union_vip?busi_type=concept）。
     *
     * 该接口返回「总开关 + 分业务线列表」，并没有顶层 `vip_end_time`：
     * `data.busi_vip[]`，每项含 `product_type`（`tvip` / `svip`）、`is_vip`、
     * `vip_begin_time`、`vip_end_time`；Dart 侧 `KugouUserVipDetail.fromJson` 的做法是
     * 遍历列表、跳过 `is_vip != 1` 的项，取所有有效会员里最晚的到期时间（签到赠送的短期
     * 会员不能覆盖已购买的长期会员）。旧实现只读 `data` 顶层字段，因此恒为 null，
     * 这是「VIP 到期时间获取不到」的直接原因。
     */
    suspend fun unionVipEnd(device: Device, userid: String, token: String): String? {
        val params = baseParams(device, userid, token).apply { put("busi_type", "concept") }
        val json = send(
            method = "GET",
            url = "$HOST_VIP/v1/get_union_vip",
            params = params,
            body = null,
            device = device,
            userid = userid,
            token = token,
        ) ?: return null
        val data = json.optJSONObject("data") ?: json
        return pickVipEnd(data) ?: pickVipEnd(json)
    }

    /** 在会员列表容器里取最晚的有效到期时间；无有效项时退回字符串最大项 */
    private fun pickVipEnd(node: JSONObject): String? {
        val containers = listOf(
            "busi_vip",
            "busi_vip_list",
            "main_vip_list",
            "union_vip",
            "vip_list",
            "list",
            "info",
        )
        var activeEnd = ""
        var anyEnd = ""
        for (key in containers) {
            val array = node.optJSONArray(key) ?: continue
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val end = firstString(item, "vip_end_time", "end_time", "vip_end", "expire_time", "expire")
                if (end.isBlank()) continue
                if (end > anyEnd) anyEnd = end
                if (isVipActive(item) && end > activeEnd) activeEnd = end
            }
        }
        if (activeEnd.isNotBlank()) return activeEnd
        if (anyEnd.isNotBlank()) return anyEnd
        // 兼容扁平结构：data 顶层直接给到期字段
        val flat = firstString(node, "vip_end_time", "end_time", "vip_end", "expire_time")
        return flat.takeIf { it.isNotBlank() }
    }

    /** 会员项是否有效：`is_vip == 1`；字段缺失时按有效处理（部分业务线不返回该字段） */
    private fun isVipActive(item: JSONObject): Boolean {
        if (!item.has("is_vip")) return true
        return item.optInt("is_vip", 0) == 1
    }

    /** 多候选 key 取嵌套对象 */
    private fun optObject(json: JSONObject?, vararg keys: String): JSONObject? {
        if (json == null) return null
        for (key in keys) {
            val value = json.optJSONObject(key)
            if (value != null) return value
        }
        return null
    }

    // ==================== 每日签到（md3Music youth.rs） ====================

    /**
     * 领取畅听 VIP：POST /youth/v1/recharge/receive_vip_listen_song
     * params: source_id=90139 & receive_day=yyyy-MM-dd，body: {"receive_day": "yyyy-MM-dd"}
     */
    suspend fun dayVip(
        device: Device,
        userid: String,
        token: String,
        receiveDay: String,
    ): JSONObject? {
        val params = baseParams(device, userid, token).apply {
            put("source_id", SOURCE_ID)
            put("receive_day", receiveDay)
        }
        val body = JSONObject().put("receive_day", receiveDay).toString()
        return send(
            method = "POST",
            url = "$HOST_GATEWAY/youth/v1/recharge/receive_vip_listen_song",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
        )
    }

    /**
     * 畅听 VIP 升级概念版：POST /youth/v1/listen_song/upgrade_vip_reward
     * params: kugouid=<userid> & ad_type=1
     */
    suspend fun dayVipUpgrade(device: Device, userid: String, token: String): JSONObject? {
        val params = baseParams(device, userid, token).apply {
            put("kugouid", userid)
            put("ad_type", AD_TYPE)
        }
        return send(
            method = "POST",
            url = "$HOST_GATEWAY/youth/v1/listen_song/upgrade_vip_reward",
            params = params,
            body = null,
            device = device,
            userid = userid,
            token = token,
        )
    }

    /** 概念版 VIP 月度领取记录 */
    suspend fun monthVipRecord(device: Device, userid: String, token: String): JSONObject? {
        val params = baseParams(device, userid, token)
        return send(
            method = "GET",
            url = "$HOST_GATEWAY/youth/month/vip/record",
            params = params,
            body = null,
            device = device,
            userid = userid,
            token = token,
        )
    }

    // ==================== 我的：用户歌单 / 歌单歌曲 ====================
    //
    // 对齐 md3Music：
    // - user.rs   handle_playlist_list → POST /v7/get_all_list        （x-router: cloudlist.service.kugou.com）
    // - playlist.rs handle_list_all_file → POST /v4/get_list_all_file
    // 分类口径（favorites_page.dart / song_picker_sheet.dart）：
    //   type == 0            → 自建歌单
    //   type == 1            → 收藏集合（收藏的歌单 + 收藏的专辑）
    //   type == 1 && source == 2 → 收藏的专辑

    /** 用户歌单 / 收藏集合条目 */
    data class KugouPlaylist(
        /** 云端全局 id（specialid / global_collection_id），收藏专辑详情按此查询 */
        val id: String,
        /** 歌单列表 id（listid），自建歌单歌曲列表按此查询；收藏类可能为空 */
        val listId: String,
        val name: String,
        val cover: String?,
        val songCount: Int,
        /** 0 = 自建歌单，1 = 收藏集合 */
        val type: Int,
        /** 收藏专辑为 2 */
        val source: Int,
    ) {
        /** 收藏的专辑：type==1 且 source==2 */
        val isFavoriteAlbum: Boolean get() = type == 1 && source == 2

        /** 收藏页口径：全部 type==1（含收藏的专辑） */
        val isFavorite: Boolean get() = type == 1

        /** 歌单页口径：全部 type==0 */
        val isCreated: Boolean get() = type == 0

        /** 取歌曲时使用的列表 id：自建歌单优先 listid，缺失回退全局 id */
        val requestListId: String get() = listId.ifBlank { id }
    }

    /** 歌单内歌曲（列表展示字段 + 取播放地址所需标识） */
    data class KugouSong(
        val name: String,
        val artist: String,
        /** 时长（秒），上游毫秒值已归一化 */
        val durationSec: Int,
        val cover: String?,
        /** 文件 hash（md5），取播放地址必需 */
        val hash: String = "",
        /** 音频 id（album_audio_id），与 hash 一起参与取地址 */
        val albumAudioId: Long = 0L,
        /** 专辑 id */
        val albumId: String = "",
        /** 专辑名，播放详情页展示 */
        val album: String = "",
    )

    /**
     * 播放地址结果。
     *
     * 对齐 md3Music song_url_new.rs：返回实际命中的档位地址与码率信息，
     * 同时保留上游全档位地址列表，供后续缓存任务按档位落盘复用。
     */
    data class KugouSongUrl(
        /** 可直接交给 ExoPlayer 的播放地址 */
        val url: String,
        /** 实际命中的质量档位，可能因回退与请求档位不同 */
        val quality: String,
        /** 实际码率（kbps），由 fileSize*8/timeLength 反算，取不到时为 0 */
        val bitrateKbps: Int,
        /** 文件字节数（缓存任务用） */
        val fileSize: Long,
        /** 时长（秒，缓存任务用） */
        val durationSec: Int,
        /** 上游返回的全部档位地址，下标同 [QUALITIES]，空串表示该档位不可用 */
        val urlList: List<String>,
    )

    /**
     * 用户歌单列表。失败（网络 / 签名 / 未登录）返回 null，由调用方回退本地缓存。
     *
     * md3Music user.rs：Query 带通用参数与 plat=1/userid/token，
     * Body 固定 `total_ver=979, type=2`，`type=2` 表示「歌单 + 收藏」全量。
     */
    suspend fun userPlaylists(
        device: Device,
        userid: String,
        token: String,
        page: Int = 1,
        pagesize: Int = 100,
    ): List<KugouPlaylist>? {
        val body = JSONObject()
            .put("userid", userid)
            .put("token", token)
            .put("total_ver", 979)
            .put("type", 2)
            .put("page", page)
            .put("pagesize", pagesize)
            .toString()
        val params = baseParams(device, userid, token).apply {
            put("plat", "1")
            put("userid", userid)
            put("token", token)
        }
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/v7/get_all_list",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            xRouter = ROUTER_CLOUD_LIST,
        ) ?: return null
        val array = playlistArray(json) ?: return null
        val result = ArrayList<KugouPlaylist>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            parsePlaylist(item)?.let { result.add(it) }
        }
        return result
    }

    /**
     * 云端歌曲搜索：keyword + page + pagesize 分页，结果复用 [songListOf] 的防御式解析，
     * 保证与发现页 / 歌单的歌曲结构一致。
     *
     * 通道顺序（对齐 md3Music search.rs）：
     * 1. 主通道 `GET {gateway}/song_search_v2`，header `x-router: songsearch.kugou.com`，
     *    `platform=WebFilter` 且带 Android 网关签名；
     * 2. 主通道无数据时回退旧版 `GET {mobilecdn}/search/song`。
     *
     * 返回值语义：`null` 表示两个通道都请求失败（网络异常 / 风控），空列表表示确实无命中，
     * 调用方据此区分「网络异常」与「没有找到相关歌曲」。
     */
    suspend fun searchSongs(
        device: Device,
        keyword: String,
        page: Int = 1,
        pagesize: Int = 30,
    ): List<KugouSong>? {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return emptyList()
        val gatewayResult = searchSongsGateway(device, trimmed, page, pagesize)
        if (!gatewayResult.isNullOrEmpty()) return gatewayResult
        val legacyResult = searchSongsLegacy(device, trimmed, page, pagesize)
        if (!legacyResult.isNullOrEmpty()) return legacyResult
        // 主通道成功但确实无命中时保留空列表，只有主通道失败才回落到兜底通道的结果
        if (gatewayResult != null) return gatewayResult
        return legacyResult
    }

    /** 搜索主通道：网关 `/song_search_v2`（md3Music search.rs handle） */
    private suspend fun searchSongsGateway(
        device: Device,
        keyword: String,
        page: Int,
        pagesize: Int,
    ): List<KugouSong>? {
        val params = baseParams(device, null, null).apply {
            put("keyword", keyword)
            put("page", page.toString())
            put("pagesize", pagesize.toString())
            put("platform", "WebFilter")
            put("iscorrection", "1")
            put("albumhide", "0")
            put("nocollect", "0")
        }
        val json = send(
            method = "GET",
            url = "$HOST_GATEWAY/song_search_v2",
            params = params,
            body = null,
            device = device,
            xRouter = ROUTER_SEARCH_SONG,
        ) ?: return null
        // 上游业务失败（status=0，如风控 / 参数被拒）时不能当作「无结果」
        if (isUpstreamFailure(json)) return null
        return songListOf(json)
    }

    /** 搜索兜底通道：旧版 mobilecdn `/search/song`（无需网关签名） */
    private suspend fun searchSongsLegacy(
        device: Device,
        keyword: String,
        page: Int,
        pagesize: Int,
    ): List<KugouSong>? {
        val params = baseParams(device, null, null).apply {
            put("keyword", keyword)
            put("page", page.toString())
            put("pagesize", pagesize.toString())
            put("showtype", "1")
        }
        val json = send(
            method = "GET",
            url = "$HOST_SEARCH/search/song",
            params = params,
            body = null,
            device = device,
            signed = false,
        ) ?: return null
        if (isUpstreamFailure(json)) return null
        return songListOf(json)
    }

    /**
     * 每日推荐：POST `{gateway}/everyday_song_recommend`
     *
     * 对齐 md3Music everyday.rs / recommend_songs.js：body 只有 platform / userid，
     * header `x-router: everydayrec.service.kugou.com`，走 Android 网关签名；
     * 未登录（userid 为空）时按上游口径传 0。失败返回 null（区分于「当日无推荐」）。
     */
    suspend fun everydayRecommend(
        device: Device,
        userid: String,
        token: String,
    ): List<KugouSong>? {
        val params = baseParams(device, userid, token)
        val body = JSONObject()
            .put("platform", "android")
            .put("userid", userid.ifBlank { "0" })
            .toString()
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/everyday_song_recommend",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            xRouter = ROUTER_EVERYDAY_REC,
        ) ?: return null
        if (isUpstreamFailure(json)) return null
        return songListOf(json)
    }

    /**
     * 私人雷达（私人 FM）：POST `{gateway}/v2/personal_recommend`
     *
     * 对齐 md3Music fm.rs `build_personal_fm_params` / `handle_personal_fm`：
     * params 含 appid=3116、clienttime（毫秒）、mid、action=play、platform=ios、
     * area_code=1、m_type=1、mode=normal、fakem 固定值，`key` 为
     * md5(appid + ROUTE + clientver + clienttimeMs)（helper.rs sign_params_key），
     * header `x-router: persnfm.service.kugou.com`。
     *
     * 返回体歌曲数组位于 `data.song_list` / `data.songs` / `data.list` / `data.info`，
     * [songListOf] 已覆盖这些键位。该接口需要登录态，未登录返回 null。
     */
    suspend fun personalRadarSongs(
        device: Device,
        userid: String,
        token: String,
    ): List<KugouSong>? {
        if (userid.isBlank()) return null
        val clientMs = System.currentTimeMillis().toString()
        val params = baseParams(device, userid, token).apply {
            // 该接口的 clienttime 口径是毫秒（其余网关接口为秒），会覆盖 baseParams 的秒值
            put("clienttime", clientMs)
            put("action", "play")
            put("recommend_source_locked", "0")
            put("song_pool_id", "0")
            put("callerid", "0")
            put("m_type", "1")
            put("platform", "ios")
            put("area_code", "1")
            put("remain_songcnt", "0")
            put("is_overplay", "0")
            put("mode", "normal")
            put("fakem", FM_FAKEM)
            put("key", signParamsKey(clientMs))
            put("kguid", userid)
            put("vip_type", "0")
        }
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/v2/personal_recommend",
            params = params,
            body = null,
            device = device,
            userid = userid,
            token = token,
            xRouter = ROUTER_PERSONAL_FM,
        ) ?: return null
        if (isUpstreamFailure(json)) return null
        return songListOf(json)
    }

    /**
     * 歌单内歌曲。失败返回 null（区分于「歌单为空」的 emptyList），由调用方回退/提示。
     *
     * md3Music playlist.rs：Body 含 listid/userid/token/area_code/show_relate_goods/
     * pagesize/allplatform/show_cover/type/page。
     */
    suspend fun playlistSongs(
        device: Device,
        userid: String,
        token: String,
        listId: String,
        page: Int = 1,
        pagesize: Int = 100,
    ): List<KugouSong>? {
        if (listId.isBlank()) return emptyList()
        val body = JSONObject()
            .put("listid", listId)
            .put("userid", userid)
            .put("token", token)
            .put("area_code", 1)
            .put("show_relate_goods", 0)
            .put("pagesize", pagesize)
            .put("allplatform", 1)
            .put("show_cover", 1)
            .put("type", 0)
            .put("page", page)
            .toString()
        val params = baseParams(device, userid, token)
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/v4/get_list_all_file",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            xRouter = ROUTER_CLOUD_LIST,
        ) ?: return null
        val array = songArray(json) ?: return emptyList()
        val result = ArrayList<KugouSong>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            parseSong(item)?.let { result.add(it) }
        }
        return result
    }

    /** 歌单列表响应里的数组：`result.data` 可能是数组，也可能是 `{ info / list }` */
    private fun playlistArray(json: JSONObject): JSONArray? {
        val result = json.optJSONObject("result") ?: json
        val data = result.opt("data") ?: return null
        return when (data) {
            is JSONArray -> data
            is JSONObject -> data.optJSONArray("info")
                ?: data.optJSONArray("list")
                ?: data.optJSONArray("data")
            else -> null
        }
    }

    /** 歌单歌曲响应里的数组：候选键 data / songs / info / list，允许一层对象嵌套 */
    private fun songArray(json: JSONObject): JSONArray? {
        val result = json.optJSONObject("result") ?: json
        for (key in listOf("data", "songs", "info", "list")) {
            when (val value = result.opt(key)) {
                is JSONArray -> return value
                is JSONObject -> {
                    val nested = value.optJSONArray("songs")
                        ?: value.optJSONArray("info")
                        ?: value.optJSONArray("list")
                        ?: value.optJSONArray("data")
                    if (nested != null) return nested
                }
                else -> Unit
            }
        }
        return null
    }

    private fun parsePlaylist(json: JSONObject): KugouPlaylist? {
        val name = optText(json, "specialname", "name").trim()
        val listId = optText(json, "listid", "list_create_listid").trim()
        val id = optText(json, "specialid", "id", "global_collection_id", "gid").trim()
        if (name.isEmpty() && listId.isEmpty() && id.isEmpty()) return null
        val transParam = json.optJSONObject("trans_param")
        val cover = optText(
            json,
            "sizable_cover",
            "imgurl",
            "img",
            "pic",
            "cover_url",
            "cover",
        ).ifBlank { optText(transParam, "union_cover", "cover") }
        return KugouPlaylist(
            id = id.ifBlank { listId },
            listId = listId,
            name = name.ifBlank { "未命名歌单" },
            cover = cover.takeIf { it.isNotBlank() },
            songCount = optInt(json, 0, "songcount", "song_count", "count", "total"),
            type = optInt(json, 0, "type"),
            source = optInt(json, 0, "source"),
        )
    }

    // ==================== 云端播放：取播放地址 ====================

    /** 取址失败原因，供 UI 区分「设备未注册 / 无版权 / 网络异常」 */
    sealed interface SongUrlFetch {
        /** 成功命中的地址与档位信息 */
        data class SongUrlOk(val info: KugouSongUrl) : SongUrlFetch

        /** 失败：code 为上游错误码（本地错误用负数），message 面向用户 */
        data class SongUrlFail(val code: Int, val message: String) : SongUrlFetch

        /** 成功时返回地址，失败为 null */
        val url: KugouSongUrl?
            get() = (this as? SongUrlOk)?.info
    }

    /** 设备注册结果：device 为注册成功后的新身份（真实 dfid），失败时为 null */
    data class DeviceRegisterResult(
        val device: Device?,
        val code: Int,
        val message: String,
    )

    /**
     * 取云端歌曲播放地址（统一出口）。
     *
     * 主链路对齐 md3Music song_url.rs → GET trackercdn `/v5/url`：按单一质量档位请求，
     * 拿到链接即代表该档位可用；设备未注册时上游返回 20028，这里自动注册设备换真实 dfid 后重试一次。
     * 有登录态且目标是高音质档位时，再尝试 `/v6/priv_url` 取 VIP 无损地址，失败静默回退主链路结果。
     *
     * 任意失败（未注册 / 无版权 / 网络 / 解析）返回 null，不抛异常，由调用方给出可见提示。
     */
    suspend fun songPlayUrl(
        device: Device,
        userid: String?,
        token: String?,
        hash: String,
        albumAudioId: Long = 0L,
        albumId: String = "",
        quality: String = QUALITY_DEFAULT,
    ): KugouSongUrl? = songPlayUrlResult(
        device = device,
        userid = userid,
        token = token,
        hash = hash,
        albumAudioId = albumAudioId,
        albumId = albumId,
        quality = quality,
    ).url

    /**
     * 取播放地址并保留失败原因，让调用方能按原因给出不同提示。
     */
    suspend fun songPlayUrlResult(
        device: Device,
        userid: String?,
        token: String?,
        hash: String,
        albumAudioId: Long = 0L,
        albumId: String = "",
        quality: String = QUALITY_DEFAULT,
    ): SongUrlFetch {
        val realHash = hash.trim()
        if (realHash.isEmpty()) {
            return SongUrlFetch.SongUrlFail(ERR_EMPTY_HASH, "歌曲缺少 hash，无法获取播放地址")
        }
        var activeDevice = device
        var fetched = v5Url(activeDevice, userid, token, realHash, albumAudioId, albumId, quality)
        // 20028：设备指纹未通过风控，注册设备换真实 dfid 后重试一次（只重试一次，避免死循环）
        if (fetched is SongUrlFetch.SongUrlFail && fetched.code == CODE_NEED_DEVICE_REGISTER) {
            val registered = registerDevice(activeDevice, userid, token)
            val next = registered.device
            if (next != null) {
                activeDevice = next
                fetched = v5Url(next, userid, token, realHash, albumAudioId, albumId, quality)
            }
        }
        // VIP 高音质补充：仅登录用户、且目标为高音质档位时才走 priv_url，失败不覆盖主链路结果
        if (!token.isNullOrBlank() && QUALITIES.indexOf(quality) >= 3) {
            val vip = privUrl(
                device = activeDevice,
                userid = userid,
                token = token,
                hash = realHash,
                albumAudioId = albumAudioId,
                quality = quality,
            )
            if (vip is SongUrlFetch.SongUrlOk) return vip
        }
        return fetched
    }

    /**
     * 主链路：GET trackercdn `/v5/url`（对齐 md3Music song_url.rs）。
     *
     * key = md5(hash + SIGN_KEY_STR + appid + mid + userid)，与上游 encrypt_key 规则一致；
     * album_audio_id / album_id 一律按字符串传，避免上游把数值解析成非法参数。
     */
    private suspend fun v5Url(
        device: Device,
        userid: String?,
        token: String?,
        realHash: String,
        albumAudioId: Long,
        albumId: String,
        quality: String,
    ): SongUrlFetch {
        val uid = userid?.takeIf { it.isNotBlank() } ?: "0"
        val params = baseParams(device, userid, token).apply {
            put("album_id", albumId.trim().ifBlank { "0" })
            put("album_audio_id", if (albumAudioId > 0L) albumAudioId.toString() else "0")
            put("area_code", "1")
            put("hash", realHash)
            put("ssa_flag", "is_fromtrack")
            put("version", "11430")
            put("clientver", "11430")
            put("page_id", "967177915")
            put("quality", quality)
            put("behavior", "play")
            put("pid", "411")
            put("cmd", "26")
            put("pidversion", "3001")
            put("IsFreePart", "0")
            put("ppage_id", TRACKER_PPAGE_ID)
            put("cdnBackup", "1")
            put("module", "")
            put("key", md5(realHash + SIGN_KEY_STR + APPID + device.mid.ifBlank { "-" } + uid))
        }
        val json = send(
            method = "GET",
            url = "$HOST_TRACKER/v5/url",
            params = params,
            body = null,
            device = device,
            userid = userid,
            token = token,
            xRouter = ROUTER_TRACKER_CDN,
            withDeviceIdentity = true,
        ) ?: return SongUrlFetch.SongUrlFail(ERR_NETWORK, "网络异常，未取到播放地址")
        val code = optInt(json, 0, "errcode", "err_code", "code")
        if (code != 0) {
            return SongUrlFetch.SongUrlFail(code, optText(json, "error", "msg", "errmsg"))
        }
        val parsed = parseSongUrl(json, quality)
            ?: return SongUrlFetch.SongUrlFail(ERR_NO_URL, "当前音质暂无可用地址")
        return SongUrlFetch.SongUrlOk(parsed)
    }

    /**
     * 设备注册：POST userservice `/risk/v2/r_register_dev`（对齐 md3Music register_dev.rs）。
     *
     * 流程：设备信息 JSON → AES（随机 6 位 key，md5(key) 前后 16 字节作 AES key / IV）得到 body；
     * `p = rsa_pkcs1(aes_key + uid + token)`；响应为二进制，用同一 key 解密后取 `data.dfid`。
     */
    suspend fun registerDevice(
        device: Device,
        userid: String?,
        token: String?,
    ): DeviceRegisterResult {
        val uid = userid?.takeIf { it.isNotBlank() } ?: "0"
        val dataJson = JSONObject().apply {
            put("availableRamSize", 512 * 1024 * 1024L)
            put("availableRomSize", 64L * 1024 * 1024 * 1024)
            put("availableSDSize", 64L * 1024 * 1024 * 1024)
            put("basebandVer", "")
            put("batteryLevel", 100)
            put("batteryStatus", 3)
            put("brand", "Xiaomi")
            put("buildSerial", "unknown")
            put("device", "diting")
            put("imei", "")
            put("imsi", "")
            put("manufacturer", "Xiaomi")
            put("uuid", device.guid)
            // 传感器字段：上游只校验字段存在与类型，固定值即可
            put("accelerometer", true)
            put("accelerometerValue", "0.0,0.0,0.0")
            put("gravity", true)
            put("gravityValue", "0.0,0.0,0.0")
            put("gyroscope", true)
            put("gyroscopeValue", "0.0,0.0,0.0")
            put("light", true)
            put("lightValue", "0.0")
            put("magnetic", true)
            put("magneticValue", "0.0,0.0,0.0")
            put("orientation", true)
            put("orientationValue", "0.0,0.0,0.0")
            put("pressure", true)
            put("pressureValue", "0.0")
            put("proximity", true)
            put("proximityValue", "0.0")
            put("step_counter", true)
            put("step_counterValue", "0")
            put("temperature", true)
            put("temperatureValue", "0.0")
        }.toString()
        val payload = playlistAesEncrypt(dataJson)
        val p = rsaPkcs1Hex(
            JSONObject()
                .put("aes", payload.key)
                .put("uid", uid)
                .put("token", token.orEmpty())
                .toString(),
        )
        if (p.isEmpty()) {
            return DeviceRegisterResult(null, ERR_REGISTER, "设备注册加密失败")
        }
        val params = baseParams(device, userid, token).apply {
            put("part", "1")
            put("platid", "1")
            put("p", p)
        }
        val bytes = sendBytes(
            method = "POST",
            url = "$HOST_DEVICE_REGISTER/risk/v2/r_register_dev",
            params = params,
            body = payload.body,
            device = device,
            userid = userid,
            token = token,
            withDeviceIdentity = true,
        ) ?: return DeviceRegisterResult(null, ERR_REGISTER, "设备注册请求失败，请检查网络")
        val json = runCatching { JSONObject(playlistAesDecrypt(payload.key, bytes)) }.getOrNull()
            ?: return DeviceRegisterResult(null, ERR_REGISTER, "设备注册响应解析失败")
        val dfid = optText(json.optJSONObject("data"), "dfid").trim()
        val code = optInt(json, 0, "errcode", "err_code", "code")
        if (optInt(json, 0, "status") != 1 || dfid.isEmpty() || dfid == "-") {
            val reason = optText(json, "error", "msg", "errmsg").ifBlank { "设备注册未通过" }
            return DeviceRegisterResult(null, code, reason)
        }
        return DeviceRegisterResult(
            device = Device(guid = device.guid, mid = device.mid, dfid = dfid, dev = device.dev),
            code = 0,
            message = "",
        )
    }

    /** AES 加密结果：key 为 6 位随机串（解密与 p 参数都要用），body 为 base64 密文 */
    private class AesPayload(val key: String, val body: String)

    /** md3Music crypto.rs playlist_aes_encrypt：md5(key) 前 16 字节作 AES key、后 16 字节作 IV */
    private fun playlistAesEncrypt(plain: String): AesPayload {
        val key = (1..6)
            .map { AES_KEY_ALPHABET[ThreadLocalRandom.current().nextInt(AES_KEY_ALPHABET.length)] }
            .joinToString("")
        val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray(Charsets.UTF_8))
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(digest.copyOfRange(0, 16), "AES"),
            IvParameterSpec(digest.copyOfRange(16, 32)),
        )
        val out = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return AesPayload(key, Base64.encodeToString(out, Base64.NO_WRAP))
    }

    /** md3Music crypto.rs playlist_aes_decrypt：响应是二进制密文，base64 编码后用同一 key 解密 */
    private fun playlistAesDecrypt(key: String, payload: ByteArray): String {
        return try {
            if (payload.isEmpty()) return ""
            val cipherText = runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull()
            val source = if (cipherText != null && cipherText.size % 16 == 0) cipherText else payload
            val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray(Charsets.UTF_8))
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(digest.copyOfRange(0, 16), "AES"),
                IvParameterSpec(digest.copyOfRange(16, 32)),
            )
            String(cipher.doFinal(source), Charsets.UTF_8)
        } catch (e: Exception) {
            ""
        }
    }

    /** md3Music crypto.rs rsa_encrypt2：PKCS#1 v1.5 填充加密，输出小写 hex */
    private fun rsaPkcs1Hex(plain: String): String {
        return try {
            val spec = X509EncodedKeySpec(Base64.decode(PUBLIC_LITE_RSA_KEY, Base64.DEFAULT))
            val publicKey = KeyFactory.getInstance("RSA").generatePublic(spec)
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, publicKey)
            val out = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            buildString {
                for (byte in out) {
                    append(String.format("%02x", byte))
                }
            }
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * 补充链路：POST `/v6/priv_url`（对齐 md3Music song_url_new.rs），仅用于换取 VIP 高音质地址。
     */
    private suspend fun privUrl(
        device: Device,
        userid: String?,
        token: String?,
        hash: String,
        albumAudioId: Long = 0L,
        quality: String = QUALITY_DEFAULT,
        collectListId: Long = 3L,
    ): SongUrlFetch {
        val realHash = hash.trim()
        if (realHash.isEmpty()) {
            return SongUrlFetch.SongUrlFail(ERR_EMPTY_HASH, "歌曲缺少 hash，无法获取播放地址")
        }
        val uid = userid?.takeIf { it.isNotBlank() } ?: "0"
        val tokenText = token.orEmpty()
        val clienttimeMs = nowSeconds() * 1000L
        val resource = JSONObject().apply {
            // album_audio_id 必须是字符串：上游按 Long 解析会判定参数非法
            if (albumAudioId > 0L) put("album_audio_id", albumAudioId.toString())
            put("collect_list_id", collectListId.toString())
            put("collect_time", clienttimeMs)
            put("hash", realHash)
            put("id", 0)
            put("page_id", 1)
            put("type", "audio")
        }
        // 对齐 song_url_new.rs：key = md5(hash + 固定串 + appid + mid + userid)
        val mid = device.mid.ifBlank { "undefined" }
        val trackerParam = JSONObject()
            .put("all_m", 1)
            .put("auth", "")
            .put("is_free_part", 0)
            .put("key", md5(realHash + SIGN_KEY_STR + APPID + mid + uid))
            .put("module_id", 0)
            .put("need_climax", 1)
            .put("need_xcdn", 1)
            .put("open_time", "")
            .put("pid", "411")
            .put("pidversion", "3001")
            .put("priv_vip_type", "6")
            .put("viptoken", tokenText)
        val qualities = JSONArray()
        QUALITIES.forEach { qualities.put(it) }
        val body = JSONObject()
            .put("area_code", "1")
            .put("behavior", "play")
            .put("qualities", qualities)
            .put("resource", resource)
            .put("token", tokenText)
            .put("tracker_param", trackerParam)
            .put("userid", uid)
            .put("vip", if (tokenText.isBlank()) 0 else 6)
            .toString()
        val params = baseParams(device, userid, token)
        val json = send(
            method = "POST",
            url = "$HOST_TRACKER/v6/priv_url",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            withDeviceIdentity = true,
        ) ?: return SongUrlFetch.SongUrlFail(ERR_NETWORK, "网络异常，未取到播放地址")
        val code = optInt(json, 0, "errcode", "err_code", "code")
        if (code != 0) {
            return SongUrlFetch.SongUrlFail(code, optText(json, "error", "msg", "errmsg"))
        }
        val parsed = parseSongUrl(json, quality)
            ?: return SongUrlFetch.SongUrlFail(ERR_NO_URL, "当前音质暂无可用地址")
        return SongUrlFetch.SongUrlOk(parsed)
    }

    /** 解析取地址响应：按目标档位取 url，缺失则向前回退，并反算实际码率 */
    private fun parseSongUrl(json: JSONObject, quality: String): KugouSongUrl? {
        val data = json.optJSONObject("data")
            ?: json.optJSONArray("data")?.optJSONObject(0)
            ?: json
        val urlList = songUrlCandidates(data)
        if (urlList.isEmpty()) return null
        val targetIndex = QUALITIES.indexOf(quality).let { if (it >= 0) it else 0 }
        var hitIndex = -1
        var cursor = targetIndex.coerceAtMost(urlList.lastIndex)
        while (cursor >= 0) {
            if (urlList.getOrNull(cursor)?.isNotBlank() == true) {
                hitIndex = cursor
                break
            }
            cursor -= 1
        }
        if (hitIndex < 0) hitIndex = urlList.indexOfFirst { it.isNotBlank() }
        if (hitIndex < 0) return null
        val url = urlList[hitIndex]
        val fileSize = optLong(data, 0L, "fileSize", "file_size", "filesize")
        val durationSec = normalizeDurationSec(
            optInt(data, 0, "timeLength", "time_length", "timelength", "duration"),
        )
        val rawBitRate = optInt(data, 0, "bitRate", "bit_rate", "bitrate")
        var bitrateKbps = 0
        if (fileSize > 0L && durationSec > 0) {
            bitrateKbps = (fileSize * 8L / durationSec / 1000L).toInt()
        }
        if (bitrateKbps <= 0 && rawBitRate > 0) {
            bitrateKbps = if (rawBitRate > 1000) rawBitRate / 1000 else rawBitRate
        }
        val hitQuality = if (urlList.size > 1 && hitIndex == targetIndex && hitIndex < QUALITIES.size) {
            quality
        } else {
            qualityFromBitrate(bitrateKbps, optText(data, "extName", "ext_name", "extname"))
        }
        return KugouSongUrl(
            url = url,
            quality = hitQuality,
            bitrateKbps = bitrateKbps,
            fileSize = fileSize,
            durationSec = durationSec,
            urlList = urlList,
        )
    }

    /** 上游 url 字段可能是字符串或数组，统一成按档位下标排列的列表 */
    private fun songUrlCandidates(data: JSONObject?): List<String> {
        if (data == null) return emptyList()
        val raw = data.opt("url") ?: data.opt("urls")
        return when (raw) {
            is JSONArray -> (0 until raw.length()).map { raw.optString(it).orEmpty().trim() }
            is String -> listOf(raw.trim())
            null -> emptyList()
            else -> listOf(raw.toString().trim())
        }
    }

    /** 未命中目标档位时按码率与扩展名推断实际档位（对齐 song_url_new.rs quality_from_bitrate） */
    private fun qualityFromBitrate(bitrateKbps: Int, extName: String): String {
        val ext = extName.trim().lowercase()
        // 有损容器不可能是无损档位，用它兜住码率异常
        if (ext == "ogg" || ext == "mp3" || ext == "aac" || ext == "m4a" || ext == "wma") {
            return if (bitrateKbps <= 200) "128" else "320"
        }
        return when {
            bitrateKbps <= 0 -> QUALITY_DEFAULT
            bitrateKbps <= 200 -> "128"
            bitrateKbps <= 500 -> "320"
            bitrateKbps > 1500 -> "high"
            else -> "flac"
        }
    }

    /** 取字段长整数：兼容 String / Int / Long，缺失或非数字返回 fallback */
    private fun optLong(json: JSONObject?, fallback: Long, vararg keys: String): Long {
        if (json == null) return fallback
        for (key in keys) {
            if (!json.has(key)) continue
            val text = json.optString(key).trim()
            if (text.isEmpty() || text == "null") continue
            text.toLongOrNull()?.let { return it }
            text.toDoubleOrNull()?.let { return it.toLong() }
        }
        return fallback
    }

    /**
     * 把「歌手1、歌手2-歌曲名字」这类整体串拆成（歌手, 歌名）。
     *
     * 只有分隔符左侧明显是歌手串（含顿号 / & / 斜杠 / 逗号）时才拆，
     * 或由调用方用 [force] 明确这是「歌手 - 歌名」形态（如 filename），
     * 避免把「Rain - 2002」这类自带连字符的歌名拆坏。
     */
    private fun splitArtistAndTitle(raw: String, force: Boolean = false): Pair<String, String>? {
        val text = raw.trim()
        if (text.length < 3) return null
        var cut = -1
        for (i in 1 until text.length - 1) {
            val ch = text[i]
            if (ch == '-' || ch == '－' || ch == '—' || ch == '–') {
                cut = i
            }
        }
        if (cut <= 0) return null
        val left = text.substring(0, cut).trim()
        val right = text.substring(cut + 1).trim()
        if (left.isEmpty() || right.isEmpty()) return null
        if (!force) {
            val looksLikeArtist = left.contains("、") || left.contains("&") ||
                left.contains("/") || left.contains(",") || left.contains("，")
            if (!looksLikeArtist) return null
        }
        return left to right
    }

    private fun parseSong(json: JSONObject): KugouSong? {
        val albumInfo = json.optJSONObject("album_info")
        val audioInfo = json.optJSONObject("audio_info")
        val transParam = json.optJSONObject("trans_param")
        var title = optText(json, "songname", "SongName", "name", "ori_audio_name", "audio_name").trim()
        var artist = optText(json, "singername", "SingerName", "author_name", "artist_name").trim()
        // `/song_search_v2` 等接口只下发歌手数组（Singers / singerinfo / authors），需拼成一行
        if (artist.isEmpty()) {
            artist = singerNamesOf(json)
        }
        // 该接口常见只有 filename（形如「歌手 - 歌名.mp3」），缺歌名时按分隔符拆解
        val fileName = optText(json, "filename", "FileName")
        if (title.isEmpty() && fileName.isNotEmpty()) {
            val base = fileName.substringBeforeLast('.', fileName).trim()
            val split = splitArtistAndTitle(base, force = true)
            if (split != null) {
                if (artist.isEmpty()) artist = split.first
                title = split.second
            } else {
                title = base
            }
        }
        // 部分云端接口把「歌手1、歌手2-歌曲名字」整串塞进歌名，
        // 直接展示会造成歌单/搜索结果标题与歌手错位，这里统一再做一次拆分纠正。
        splitArtistAndTitle(title)?.let { split ->
            if (artist.isEmpty()) artist = split.first
            title = split.second
        }
        // 歌名已单独下发、歌手却为空时，用 filename（形如「歌手 - 歌名.mp3」）补齐歌手，
        // 且仅在拆出的歌名与当前歌名一致时才采纳，避免把不同的歌硬扣到别人名下。
        if (artist.isEmpty() && fileName.isNotEmpty()) {
            val base = fileName.substringBeforeLast('.', fileName).trim()
            splitArtistAndTitle(base, force = true)?.let { split ->
                if (split.second.trim() == title.trim()) artist = split.first
            }
        }
        if (title.isEmpty() && artist.isEmpty()) return null
        val rawDuration = optInt(
            json,
            0,
            "timelen",
            "time_length",
            "timelength",
            "duration",
            "Duration",
        ).let { if (it > 0) it else optInt(audioInfo, 0, "timelength", "duration") }
        // 封面统一走 KugouImageUrls：补 https、替换 {size} 尺寸占位、修正旧图片域。
        // 上游常见形态 stdmusic/{size}/xxx.jpg 原样下发给图片加载层必然 404。
        val cover = KugouImageUrls.cover(
            optText(json, "sizable_cover", "img", "Image", "image", "imgurl", "cover_url", "cover")
        )
            .ifBlank { KugouImageUrls.cover(optText(albumInfo, "sizable_cover", "img", "cover")) }
            .ifBlank { KugouImageUrls.unionCover(optText(transParam, "union_cover", "cover")) }
        // 取播放地址所需的标识：顶层缺失时从 audio_info / album_info 兜底
        val hash = optText(json, "hash", "FileHash", "Hash", "hash_128", "hash_320", "hash_flac")
            .ifBlank { optText(audioInfo, "hash", "hash_128") }
            .ifBlank { optText(albumInfo, "hash") }
            .ifBlank { optText(transParam, "hash") }
        val albumAudioId = optLong(
            json,
            0L,
            "album_audio_id",
            "albumaudioid",
            "AlbumAudioID",
            "EMixSongID",
            "MixSongID",
            "audioid",
            "Audioid",
        ).let { if (it > 0L) it else optLong(audioInfo, 0L, "album_audio_id", "audioid") }
            .let { if (it > 0L) it else optLong(albumInfo, 0L, "album_audio_id", "audioid") }
        val albumId = optText(json, "album_id", "AlbumID", "AlbumId", "albumid")
            .ifBlank { optText(audioInfo, "album_id") }
            .ifBlank { optText(albumInfo, "album_id") }
            .ifBlank { optText(albumInfo, "id") }
        val album = optText(json, "album_name", "albumname", "AlbumName")
            .ifBlank { optText(albumInfo, "album_name", "albumname", "name") }
        return KugouSong(
            name = title.ifBlank { "未知歌曲" },
            artist = artist.ifBlank { "未知歌手" },
            durationSec = normalizeDurationSec(rawDuration),
            cover = cover.takeIf { it.isNotBlank() },
            hash = hash,
            albumAudioId = albumAudioId,
            albumId = albumId,
            album = album,
        )
    }

    /** 上游时长字段单位不统一：> 10000 视为毫秒，统一归一到秒 */
    private fun normalizeDurationSec(raw: Int): Int = when {
        raw <= 0 -> 0
        raw > 10_000 -> raw / 1000
        else -> raw
    }

    /**
     * 从歌手数组拼接歌手名（对齐 Dart `KugouSongDetail.fromJson`）：
     * 支持 `Singers / singers / singerinfo / authors` 四种键，元素可能是对象（取 name/Name）或纯字符串。
     */
    private fun singerNamesOf(json: JSONObject): String {
        val array = listOf("Singers", "singers", "singerinfo", "authors")
            .mapNotNull { json.optJSONArray(it) }
            .firstOrNull() ?: return ""
        val names = mutableListOf<String>()
        for (index in 0 until array.length()) {
            when (val item = array.opt(index)) {
                is JSONObject -> {
                    val name = optText(item, "name", "Name", "singername", "author_name")
                    if (name.isNotEmpty()) names.add(name)
                }
                null -> Unit
                else -> {
                    val text = item.toString().trim()
                    if (text.isNotEmpty() && text != "null") names.add(text)
                }
            }
        }
        return names.joinToString("、")
    }

    /** 取字段文本：兼容 String / Int / Long，缺失或 "null" 一律视为空 */
    private fun optText(json: JSONObject?, vararg keys: String): String {
        if (json == null) return ""
        for (key in keys) {
            if (!json.has(key)) continue
            val value = json.opt(key) ?: continue
            if (value == JSONObject.NULL) continue
            val text = value.toString().trim()
            if (text.isNotEmpty() && text != "null") return text
        }
        return ""
    }

    /** 取整数字段：兼容 String / Number，解析失败用 fallback */
    private fun optInt(json: JSONObject?, fallback: Int, vararg keys: String): Int {
        if (json == null) return fallback
        for (key in keys) {
            if (!json.has(key)) continue
            val value = json.opt(key) ?: continue
            if (value == JSONObject.NULL) continue
            val parsed = if (value is Number) value.toInt() else value.toString().trim().toIntOrNull()
            if (parsed != null) return parsed
        }
        return fallback
    }

    /**
     * 上游业务失败判定：酷狗网关用 `status`（偶发 `err_code`）标记业务结果，
     * `status=0` 表示风控 / 参数被拒等失败。此时不能当作「成功但无结果」，
     * 否则前端会误报「没有找到相关歌曲」。
     */
    private fun isUpstreamFailure(json: JSONObject): Boolean {
        if (json.has("status")) {
            val status = optInt(json, 1, "status")
            return status == 0
        }
        val errCode = optInt(json, 0, "err_code", "errcode")
        return errCode != 0 && json.optJSONObject("data") == null
    }

    // ==================== 内部实现 ====================

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L

    private fun baseParams(
        device: Device,
        userid: String? = null,
        token: String? = null,
    ): MutableMap<String, String> {
        val map = mutableMapOf(
            "dfid" to device.dfid,
            "mid" to device.mid,
            "uuid" to "-",
            "appid" to APPID,
            "clientver" to CLIENTVER,
            "clienttime" to nowSeconds().toString(),
        )
        if (!token.isNullOrBlank()) map["token"] = token
        if (!userid.isNullOrBlank() && userid != "0") map["userid"] = userid
        return map
    }

    private fun signature(params: Map<String, String>, salt: String, body: String): String {
        val plain = params.entries
            .sortedBy { it.key }
            .joinToString(separator = "") { "${it.key}=${it.value}" }
        return md5(salt + plain + body + salt)
    }

    private fun cookieHeader(
        device: Device,
        userid: String?,
        token: String?,
        withDeviceIdentity: Boolean = false,
    ): String {
        val parts = mutableListOf("dfid=${device.dfid}", "KUGOU_API_MID=${device.mid}")
        if (!token.isNullOrBlank()) parts.add("token=$token")
        if (!userid.isNullOrBlank()) parts.add("userid=$userid")
        // 取播放地址与设备注册额外要求完整设备身份 Cookie（对齐 song_url.rs / register_dev.rs）
        if (withDeviceIdentity) {
            parts.add("uuid=${device.guid}")
            parts.add("KUGOU_API_GUID=${device.guid}")
            parts.add("KUGOU_API_DEV=${device.dev}")
            parts.add("KUGOU_API_MAC=${md5(device.guid)}")
        }
        return parts.joinToString("; ")
    }

    private suspend fun send(
        method: String,
        url: String,
        params: MutableMap<String, String>,
        body: String?,
        device: Device,
        userid: String? = null,
        token: String? = null,
        userAgent: String = UA_DEFAULT,
        xRouter: String? = null,
        signed: Boolean = true,
        withDeviceIdentity: Boolean = false,
        extraHeaders: Map<String, String> = emptyMap(),
    ): JSONObject? {
        val bytes = sendBytes(
            method = method,
            url = url,
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            userAgent = userAgent,
            xRouter = xRouter,
            signed = signed,
            withDeviceIdentity = withDeviceIdentity,
            extraHeaders = extraHeaders,
        )
        val text = bytes?.toString(Charsets.UTF_8).orEmpty()
        return if (text.isBlank()) null else runCatching { JSONObject(text) }.getOrNull()
    }

    /**
     * 原始响应发送：[send] 的二进制版本，设备注册接口返回的是加密后的 arraybuffer。
     */
    private suspend fun sendBytes(
        method: String,
        url: String,
        params: MutableMap<String, String>,
        body: String?,
        device: Device,
        userid: String? = null,
        token: String? = null,
        userAgent: String = UA_DEFAULT,
        xRouter: String? = null,
        signed: Boolean = true,
        withDeviceIdentity: Boolean = false,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (!params.containsKey("clienttime")) {
            params["clienttime"] = nowSeconds().toString()
        }
        val payload = body.orEmpty()
        if (signed && !params.containsKey("signature")) {
            params["signature"] = signature(params, ROUTE, payload)
        }
        val query = params.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value)}" }
        val target = if (query.isEmpty()) url else "$url?$query"
        val clienttime = params["clienttime"].orEmpty()
        try {
            val conn = (URL(target).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("dfid", device.dfid)
                setRequestProperty("mid", device.mid)
                setRequestProperty("clienttime", clienttime)
                setRequestProperty("kg-rc", "1")
                setRequestProperty("kg-thash", KG_THASH)
                setRequestProperty("kg-rec", "1")
                setRequestProperty("kg-rf", KG_RF)
                setRequestProperty("Cookie", cookieHeader(device, userid, token, withDeviceIdentity))
                if (!xRouter.isNullOrBlank()) setRequestProperty("x-router", xRouter)
                for ((name, value) in extraHeaders) {
                    if (name.isNotBlank()) setRequestProperty(name, value)
                }
            }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bytes = stream?.use { it.readBytes() }
            conn.disconnect()
            bytes
        } catch (e: Exception) {
            null
        }
    }

    /** md3Music crypto.rs rsa_raw_encrypt：零填充到模长后做裸 RSA，输出大写 hex */
    private fun rsaNoPaddingHexUpper(plain: String): String {
        return try {
            val spec = X509EncodedKeySpec(Base64.decode(PUBLIC_LITE_RSA_KEY, Base64.DEFAULT))
            val publicKey = KeyFactory.getInstance("RSA").generatePublic(spec) as RSAPublicKey
            val modLength = (publicKey.modulus.bitLength() + 7) / 8
            val input = plain.toByteArray(Charsets.UTF_8)
            val padded = ByteArray(modLength)
            System.arraycopy(input, 0, padded, 0, minOf(input.size, modLength))
            val cipher = Cipher.getInstance("RSA/ECB/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, publicKey)
            val out = cipher.doFinal(padded)
            buildString {
                for (byte in out) {
                    append(String.format("%02X", byte))
                }
            }
        } catch (e: Exception) {
            ""
        }
    }

    // ==================== 发现页云端数据（md3Music home.rs / discovery_card.rs / rank.rs / newsong.rs） ====================

    /** 云端榜单条目（rank.rs handle_list → /ocean/v6/rank/list） */
    data class CloudRank(val rankId: Int, val rankName: String, val cover: String?, val songCount: Int)

    /** 发现页推荐卡片（discovery_card.rs build_sub） */
    data class DiscoveryCard(val cardId: Int, val module: String, val songs: List<KugouSong>)

    /**
     * 首页发现 / 为你推荐：POST /homediscoverrec/v1/client/home_discover_rec
     *
     * 对齐 home.rs：走默认网关、不加 x-router；`clientver` 必须覆盖为 20809，
     * 概念版默认值 11440 会被上游静默判为不支持（返回空 data 而不报错）。
     */
    suspend fun homeDiscover(
        device: Device,
        userid: String,
        token: String,
        pagesize: Int = 4,
        page: Int = 0,
    ): List<KugouSong> {
        val params = baseParams(device, userid, token).apply {
            put("clientver", "20809")
            put("module_key", "home_discover_rec")
            put("module_id", "1")
            put("area_code", "1")
            put("platform", "android")
            if (page > 0) put("page", page.toString())
        }
        val goKyExtra = JSONArray()
            .put(JSONObject().put("network", "2"))
            .put(JSONObject().put("play_mode", "2"))
            .put(JSONObject().put("no_mv_ret", "1"))
        val body = JSONObject()
            .put("support", "only_song")
            .put("userid", userid.toLongOrNull() ?: 0L)
            .put("recall_type", "song")
            .put("today_play_num", 0)
            .put("pagesize", pagesize)
            .put("go_ky_extra", goKyExtra)
            .toString()
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/homediscoverrec/v1/client/home_discover_rec",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
        ) ?: return emptyList()
        return songListOf(json)
    }

    /**
     * 新歌速递：POST /musicadservice/container/v1/newsong_publish
     *
     * 对齐 top.rs handle_song：rank_id 即榜单类型（默认 21608 为新歌榜），
     * body 走 page / pagesize / tags，tags 为空数组表示不过滤。
     */
    suspend fun newSongs(
        device: Device,
        userid: String,
        token: String,
        type: Int = 21608,
        page: Int = 1,
        pagesize: Int = 30,
    ): List<KugouSong> {
        val params = baseParams(device, userid, token)
        val body = JSONObject()
            .put("rank_id", type)
            .put("userid", userid.toLongOrNull() ?: 0L)
            .put("page", page)
            .put("pagesize", pagesize)
            .put("tags", JSONArray())
            .toString()
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/musicadservice/container/v1/newsong_publish",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
        ) ?: return emptyList()
        return songListOf(json)
    }

    /**
     * 榜单目录：GET /ocean/v6/rank/list?plat=2&withsong=1&parentid=0
     *
     * 对齐 rank.rs handle_list；封面字段在列表里叫 imgurl / img_9 / banner_9，需单独归一化。
     */
    suspend fun rankList(device: Device, userid: String, token: String): List<CloudRank> {
        val params = baseParams(device, userid, token).apply {
            put("plat", "2")
            put("withsong", "1")
            put("parentid", "0")
        }
        val json = send(
            method = "GET",
            url = "$HOST_GATEWAY/ocean/v6/rank/list",
            params = params,
            body = null,
            device = device,
            userid = userid,
            token = token,
        ) ?: return emptyList()
        val data = json.optJSONObject("data") ?: json
        val array = listOf("info", "list", "ranks")
            .mapNotNull { data.optJSONArray(it) }
            .firstOrNull() ?: return emptyList()
        val result = mutableListOf<CloudRank>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val rankId = optInt(item, 0, "rankid", "id", "rank_id")
            val name = optText(item, "rankname", "name")
            if (rankId <= 0 || name.isBlank()) continue
            result.add(
                CloudRank(
                    rankId = rankId,
                    rankName = name,
                    cover = KugouImageUrls.cover(
                        optText(item, "imgurl", "img_9", "banner_9", "bannerurl", "cover_url", "ImgUrl")
                    ).takeIf { it.isNotBlank() },
                    songCount = optInt(item, 0, "songcount", "song_count"),
                )
            )
        }
        return result
    }

    /**
     * 榜单歌曲：POST /openapi/kmr/v2/rank/audio
     *
     * 对齐 rank.rs handle_audio，上游会把歌曲字段重塑成扁平结构（songname / author_name / hash /
     * sizable_cover），[parseSong] 已能直接解析。
     */
    suspend fun rankSongs(
        device: Device,
        userid: String,
        token: String,
        rankId: Int,
        page: Int = 1,
        pagesize: Int = 30,
    ): List<KugouSong> {
        val params = baseParams(device, userid, token)
        val body = JSONObject()
            .put("show_portrait_mv", 1)
            .put("show_type_total", 1)
            .put("filter_original_remarks", 1)
            .put("area_code", "1")
            .put("pagesize", pagesize)
            .put("rank_cid", rankId.toString())
            .put("type", 1)
            .put("page", page)
            .put("rank_id", rankId.toString())
            .toString()
        val json = send(
            method = "POST",
            url = "$HOST_GATEWAY/openapi/kmr/v2/rank/audio",
            params = params,
            body = body,
            device = device,
            userid = userid,
            token = token,
            extraHeaders = mapOf("kg-tid" to "369"),
        ) ?: return emptyList()
        return songListOf(json)
    }

    /**
     * 发现页推荐卡片：GET /youth/v1/song/single_card_recommend
     *
     * 对齐 discovery_card.rs 的「单曲类卡片」分支：概念版身份 appid=3116 / clientver=11621，
     * 携带 ver=v2、module_id=1、card_id 与 pagesize；3004 / 3006 上游限制 pagesize 为 10。
     * 余下形态（频道 3104 / 长音频 3105 / 实验室 3106 / AI 3107）body 结构不同，当前不在此封装。
     */
    suspend fun discoveryCard(
        device: Device,
        userid: String,
        token: String,
        cardId: Int,
        pagesize: Int = 30,
    ): DiscoveryCard? {
        val module = cardModule(cardId) ?: return null
        val size = if (cardId == 3004 || cardId == 3006) minOf(pagesize, 10) else pagesize
        val params = baseParams(device, userid, token).apply {
            put("clientver", "11621")
            put("area_code", "1")
            put("platform", "android")
            put("ver", "v2")
            put("module_id", "1")
            put("card_id", cardId.toString())
            put("pagesize", size.toString())
        }
        val json = send(
            method = "GET",
            url = "$HOST_GATEWAY/youth/v1/song/single_card_recommend",
            params = params,
            body = null,
            device = device,
            userid = userid,
            token = token,
        ) ?: return null
        return DiscoveryCard(cardId = cardId, module = module, songs = songListOf(json))
    }

    /** 卡片 id → 上游模块键（discovery_card.rs card_module） */
    fun cardModule(cardId: Int): String? = when (cardId) {
        3001 -> "y_song_module_1"
        3004 -> "y_song_module_4"
        3005 -> "y_song_module_5"
        3006 -> "y_song_module_6"
        3007 -> "y_song_module_7"
        3014 -> "y_song_module_14"
        3032 -> "y_song_module_32"
        3101 -> "y_hot"
        3102 -> "y_tag"
        3103 -> "y_style"
        3104 -> "y_channel"
        3105 -> "y_longaudio"
        3106 -> "y_lab"
        3107 -> "y_aisong"
        else -> null
    }

    /**
     * 防御式歌曲列表解析（对齐 Dart `KugouSearchResult.fromJson` / `parseHomeDiscoverSongs`）：
     * `data` 可能直接是数组，也可能再裹一层 `lists / song_list / songs / list / info / data / items`；
     * `/song_search_v2`、`/everyday_song_recommend` 的歌曲数组键为 `lists`，必须包含。
     * 单个条目解析失败只跳过该条，不影响同批其它歌曲。
     */
    private fun songListOf(json: JSONObject): List<KugouSong> {
        val arrays = mutableListOf<JSONArray>()
        fun take(value: Any?) {
            when (value) {
                is JSONArray -> arrays.add(value)
                is JSONObject -> {
                    for (key in listOf(
                        "lists",
                        "song_list",
                        "songs",
                        "list",
                        "info",
                        "data",
                        "items",
                        "songlist",
                    )) {
                        val inner = value.opt(key)
                        if (inner is JSONArray) {
                            arrays.add(inner)
                            return
                        }
                        // data.lists 之类的两层嵌套再取一层数组
                        if (inner is JSONObject) {
                            val deep = listOf("lists", "song_list", "songs", "list", "info", "items")
                                .mapNotNull { inner.optJSONArray(it) }
                                .firstOrNull()
                            if (deep != null) {
                                arrays.add(deep)
                                return
                            }
                        }
                    }
                }
            }
        }
        take(json.opt("data"))
        take(json.opt("result"))
        take(json.opt("info"))
        if (arrays.isEmpty()) take(json)
        val songs = mutableListOf<KugouSong>()
        for (array in arrays) {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val song = runCatching { parseSong(item) }.getOrNull() ?: continue
                songs.add(song)
            }
        }
        return songs
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

}

/** md5 小写十六进制，供签名与设备指纹共用 */
private fun md5(input: String): String {
    val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
    return buildString {
        for (byte in digest) {
            append(String.format("%02x", byte))
        }
    }
}
