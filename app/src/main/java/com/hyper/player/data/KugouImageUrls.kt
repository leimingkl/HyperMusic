package com.hyper.player.data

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

    /** 头像默认取图尺寸（对齐 md3Music 的 400；240 在部分图床上没有对应尺寸，会 404） */
    const val AVATAR_SIZE = 400

    /** 歌曲 / 歌单封面 */
    fun cover(raw: String?, size: Int = COVER_SIZE): String = normalize(raw, size)

    /** trans_param.union_cover 一类的联合封面 */
    fun unionCover(raw: String?, size: Int = UNION_COVER_SIZE): String = normalize(raw, size)

    /** 账号头像 */
    fun avatar(raw: String?, size: Int = AVATAR_SIZE): String = normalize(raw, size)

    /**
     * 头像候选地址：归一化可能产生多种图床路径形态，供图片层依次尝试直到加载成功。
     *
     * 参考实现里账号头像既有 `c1.kgimg.com/v2/kugouicon/...`，也有归一化后的
     * `imge.kugou.com/kugouicon/...`；域名迁移后 `/v2` 前缀不一定仍然有效，
     * 因此同时给出「去掉 /v2」「保留原域名」两种兜底形态。
     */
    fun avatarCandidates(raw: String?, size: Int = AVATAR_SIZE): List<String> {
        val primary = avatar(raw, size)
        if (primary.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        out.add(primary)
        if (primary.contains("/v2/kugouicon/")) {
            out.add(primary.replace("/v2/kugouicon/", "/kugouicon/"))
        }
        val cleaned = raw?.trim().orEmpty()
            .replace("`", "").replace("\n", "").replace("\r", "").replace("\t", "").trim()
        val rawHttps = when {
            cleaned.startsWith("//") -> "https:${cleaned}"
            cleaned.startsWith("http://") -> cleaned.replaceFirst("http://", "https://")
            else -> cleaned
        }
        if (rawHttps.startsWith("https://") && rawHttps != primary) {
            out.add(if (rawHttps.contains("{size}")) rawHttps.replace("{size}", size.toString()) else rawHttps)
        }
        return out.toList()
    }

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
