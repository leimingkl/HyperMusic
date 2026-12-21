package com.hyper.player.ui.components

import androidx.compose.runtime.getValue
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hyper.player.data.KugouImageUrls
import com.hyper.player.data.LocalAudio
import com.hyper.player.ui.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.foundation.isSystemInDarkTheme
import com.hyper.player.ui.theme.HyperOs4

/** 无封面时的底色与音符颜色 */

/** 图片下载 UA：酷狗图床对 UA 有校验，空 UA 或 Java 默认 UA 会被判为异常流量 */
private const val UA_IMAGE = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

/** 失败最短缓存时长：60 秒内不重复请求同一张坏图，过期后允许重试，避免坏链永久占位 */
private const val FAIL_TTL_MS = 60_000L

/** 缓存条目上限，防止长时间使用后无限增长（图片本身由系统 GC 释放） */
private const val MAX_CACHE_ENTRIES = 256

/** 成功加载的图片缓存：key 为「cover:地址」或「avatar:地址」，只存成功结果 */
private val imageCache = HashMap<String, Bitmap>()

/** 失败记录：key → 失败时间戳，仅用于短期抑制重复请求 */
private val imageFailAt = HashMap<String, Long>()

/** 本地音频内嵌封面缓存，key 为音频 uri */
private val embeddedCoverCache = HashMap<String, Bitmap>()

/** 读取本地音频内嵌封面；失败返回 null */
private fun decodeEmbeddedCover(context: Context, uri: String?): Bitmap? {
    if (uri.isNullOrBlank()) return null
    return runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(uri))
            val bytes = retriever.embeddedPicture
            if (bytes != null) BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()
}

/**
 * 下载并解码一张网络图片。
 *
 * 之前直接拿上游原始地址请求，常见失败原因有三类：
 * 1) 地址里带 `{size}` 模板占位或 `stdmusic/{size}` 未替换 → 上游 404；
 * 2) 明文 http / 协议相对地址在部分机型被拦；
 * 3) 请求头过于简陋（只有 `Mozilla/5.0`），酷狗图床判定为异常流量直接拒绝。
 * 现在地址统一交给 [KugouImageUrls] 归一化，并补上浏览器级请求头。
 */
private fun decodeNetworkImage(url: String): Bitmap? = runCatching {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 12_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", UA_IMAGE)
        setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
        setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
        setRequestProperty("Referer", "https://www.kugou.com/")
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) {
            null
        } else {
            BufferedInputStream(connection.inputStream).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    } finally {
        runCatching { connection.disconnect() }
    }
}.getOrNull()

private fun isRecentlyFailed(key: String): Boolean {
    val at = imageFailAt[key] ?: return false
    return System.currentTimeMillis() - at < FAIL_TTL_MS
}

private fun markFailed(key: String) {
    if (imageFailAt.size > MAX_CACHE_ENTRIES) imageFailAt.clear()
    imageFailAt[key] = System.currentTimeMillis()
}

private fun storeImage(key: String, bitmap: Bitmap) {
    if (imageCache.size > MAX_CACHE_ENTRIES) imageCache.clear()
    imageCache[key] = bitmap
    imageFailAt.remove(key)
}

/**
 * 按需加载网络图片（封面 / 头像共用）。
 *
 * 失败不写永久缓存：只记录 60 秒的失败窗口，避免「一次抖动 → 整轮运行都是占位图」。
 */
@Composable
private fun rememberRemoteBitmap(rawUrl: String, isAvatar: Boolean): Bitmap? {
    val key = if (isAvatar) "avatar:$rawUrl" else "cover:$rawUrl"
    val bitmap by produceState<Bitmap?>(
        initialValue = imageCache[key],
        key1 = key,
    ) {
        val cached = imageCache[key]
        if (cached != null) {
            value = cached
            return@produceState
        }
        if (isRecentlyFailed(key)) {
            value = null
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            // 头像的图床路径有多种历史形态（是否带 /v2、c1.kgimg.com 原域名等），
            // 逐个候选尝试，任一成功即用，避免单一形态 404 直接被判失败。
            val candidates = if (isAvatar) {
                KugouImageUrls.avatarCandidates(rawUrl)
            } else {
                KugouImageUrls.cover(rawUrl).let { if (it.isBlank()) emptyList() else listOf(it) }
            }
            var result: Bitmap? = null
            for (url in candidates) {
                result = decodeNetworkImage(url)
                if (result != null) break
            }
            result
        }
        if (loaded != null) {
            storeImage(key, loaded)
        } else {
            markFailed(key)
        }
        value = loaded
    }
    return bitmap
}

/**
 * 音频封面。
 *
 * 优先读取音频内嵌封面；读取中或没有封面时，显示深灰底色 + 浅灰音符占位。
 * 云端歌曲（没有本地文件）走封面地址，地址已归一化，失败后保留占位兜底。
 */
@Composable
fun CoverArt(
    audio: LocalAudio?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
) {
    val context = LocalContext.current
    val uri = audio?.uri
    // 云端歌曲没有本地文件，封面走网络地址；本地歌曲仍读内嵌封面
    val coverUrl = audio?.coverUrl.orEmpty()

    val embedded by produceState<Bitmap?>(
        initialValue = uri?.let { embeddedCoverCache[it] },
        key1 = uri,
        key2 = coverUrl,
    ) {
        if (coverUrl.isNotBlank() || uri.isNullOrBlank()) {
            value = null
            return@produceState
        }
        val cached = embeddedCoverCache[uri]
        if (cached != null) {
            value = cached
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) { decodeEmbeddedCover(context, uri) }
        if (loaded != null) {
            if (embeddedCoverCache.size > MAX_CACHE_ENTRIES) embeddedCoverCache.clear()
            embeddedCoverCache[uri] = loaded
        }
        value = loaded
    }

    val remoteBitmap = if (coverUrl.isNotBlank()) rememberRemoteBitmap(coverUrl, isAvatar = false) else null
    val current = remoteBitmap ?: embedded

    val shape = RoundedCornerShape(cornerRadius)
    val dark = isSystemInDarkTheme()
    val placeholderBackground = HyperOs4.placeholder(dark)
    val placeholderIcon = HyperOs4.placeholderIcon(dark)
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
             .background(placeholderBackground),
        contentAlignment = Alignment.Center,
    ) {
        val iconSize = maxWidth * 0.46f
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = rememberVectorPainter(AppIcons.MusicNote),
                contentDescription = null,
                colorFilter = ColorFilter.tint(placeholderIcon),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * 圆形账号头像。
 *
 * 与 [CoverArt] 共用同一套下载/缓存/重试逻辑，只是把地址按头像口径归一化（尺寸 240），
 * 失败时回退到账号图标占位，不会出现整块空白。
 */
@Composable
fun AvatarArt(
    url: String?,
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp,
    background: Color? = null,
    iconTint: Color? = null,
) {
    val bitmap = if (url.isNullOrBlank()) null else rememberRemoteBitmap(url, isAvatar = true)
    val dark = isSystemInDarkTheme()
    val bgColor = background ?: HyperOs4.placeholder(dark)
    val tintColor = iconTint ?: HyperOs4.placeholderIcon(dark)
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = rememberVectorPainter(AppIcons.Account),
                contentDescription = null,
                colorFilter = ColorFilter.tint(tintColor),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * 网络图片方块封面（歌单 / 榜单 / 推荐卡片共用）。
 *
 * 与 [CoverArt] 的区别：只吃图片地址，不需要 LocalAudio；地址同样按封面口径归一化，
 * 加载中或失败时显示占位底色 + 音符图标，保证空态下不出现破图或留白。
 */
@Composable
fun RemoteCover(
    url: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    iconSize: Dp = 22.dp,
) {
    val bitmap = if (url.isNullOrBlank()) null else rememberRemoteBitmap(url, isAvatar = false)
    val dark = isSystemInDarkTheme()
    val placeholderBackground = HyperOs4.placeholder(dark)
    val placeholderIcon = HyperOs4.placeholderIcon(dark)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(placeholderBackground),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = rememberVectorPainter(AppIcons.MusicNote),
                contentDescription = null,
                colorFilter = ColorFilter.tint(placeholderIcon),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
