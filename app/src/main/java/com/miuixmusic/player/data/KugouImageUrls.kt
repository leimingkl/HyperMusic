package com.miuixmusic.player.data

/**
 * 酷狗图片地址归一化（数据层 / 图片加载层共用）。
 *
 * 对齐 md3Music `normalizeCoverUrl` / `_stripArtworkUrl` 口径：
 * 1. 去掉响应里混入的反引号与首尾空白——上游偶尔返回 `` `http://...` ``；
 * 2. 协议相对地址 `//imge.kugou.com/...` 补 https；
 * 3. `http://` 明文地址升级为 `https://`（酷狗 CDN 对明文请求会 403 / 302 到空内容）；
 * 4. 旧图片域 `c1.kgimg.com` 迁移到 `imge.kugou.com`；
 * 5. `{size}` 尺寸占位符替换为具体像素——上游常给 `stdmusic/{size}/xxx.jpg` 模板，
 *    原样请求必然 404，这是封面大面积加载失败的主因之一。
 *
 * 对已是合法形态的地址幂等，可重复调用。
 */
object KugouImageUrls {

    /** 封面默认取图尺寸（对齐 md3Music 的 400） */
    const val COVER_SIZE = 400

    /** union_cover 类字段默认尺寸（md3Music 用 480） */
    const val UNION_COVER_SIZE = 480

    /** 头像默认取图尺寸 */
    const val AVATAR_SIZE = 240

    /** 歌曲 / 歌单封面 */
    fun cover(raw: String?, size: Int = COVER_SIZE): String = normalize(raw, size)

    /** trans_param.union_cover 一类的联合封面 */
    fun unionCover(raw: String?, size: Int = UNION_COVER_SIZE): String = normalize(raw, size)

    /** 账号头像 */
    fun avatar(raw: String?, size: Int = AVATAR_SIZE): String = normalize(raw, size)

    /** 通用归一化，非法地址返回空串，由调用方走占位兜底 */
    fun normalize(raw: String?, size: Int = COVER_SIZE): String {
        var url = raw?.trim().orEmpty()
        if (url.isEmpty() || url.equals("null", ignoreCase = true)) return ""
        url = url.replace("`", "").replace("\n", "").replace("\r", "").replace("\t", "").trim()
        if (url.isEmpty()) return ""
        if (url.startsWith("//")) url = "https:$url"
        url = url.replaceFirst("http://", "https://")
        url = url.replaceFirst("c1.kgimg.com", "imge.kugou.com")
        if (url.contains("{size}")) {
            url = url.replace("{size}", size.toString())
        }
        url = url.replace("{$" + "size}", size.toString())
        return if (url.startsWith("https://")) url else ""
    }
}
