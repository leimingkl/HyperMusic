package com.miuixmusic.player.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.miuixmusic.player.data.LocalAudio
import com.miuixmusic.player.ui.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** 无封面时的底色与音符颜色 */
private val PlaceholderBackground = Color(0xFF3A3A3A)
private val PlaceholderIcon = Color(0xFFBDBDBD)

/** 封面内存缓存，key 为音频 uri 或云端封面地址，value 为 null 表示「确认无封面」 */
private val coverCache = HashMap<String, Bitmap?>()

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

/** 读取云端封面；超时或解析失败返回 null，由 UI 回退占位图 */
private fun decodeNetworkCover(url: String): Bitmap? = runCatching {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 10_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Mozilla/5.0")
    }
    try {
        connection.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
    } finally {
        runCatching { connection.disconnect() }
    }
}.getOrNull()

/**
 * 音频封面。
 *
 * 优先读取音频内嵌封面；读取中或没有封面时，显示深灰底色 + 浅灰音符占位。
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
    val cacheKey = if (coverUrl.isNotBlank()) "url:$coverUrl" else uri

    val bitmap by produceState<Bitmap?>(
        initialValue = cacheKey?.let { coverCache[it] },
        key1 = cacheKey,
    ) {
        if (cacheKey == null) {
            value = null
            return@produceState
        }
        if (coverCache.containsKey(cacheKey)) {
            value = coverCache[cacheKey]
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            if (coverUrl.isNotBlank()) {
                decodeNetworkCover(coverUrl)
            } else {
                decodeEmbeddedCover(context, uri)
            }
        }
        coverCache[cacheKey] = loaded
        value = loaded
    }

    val shape = RoundedCornerShape(cornerRadius)
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(PlaceholderBackground),
        contentAlignment = Alignment.Center,
    ) {
        val iconSize = maxWidth * 0.46f
        val current = bitmap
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
                colorFilter = ColorFilter.tint(PlaceholderIcon),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
