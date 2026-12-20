package com.miuixmusic.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * 云端歌曲音频缓存。
 *
 * 设计对齐 md3Music 的 remote_download_cache：
 * - 落盘目录在应用私有缓存目录 `cacheDir/audio_cache`，不被媒体库扫描
 * - 文件名用 `hash + 音质档位` 的 SHA-1 摘要命名，同曲不同档位互不覆盖
 * - 下载先写 `.part` 临时文件，校验非空后原子重命名，避免半截文件被当成缓存命中
 * - 元数据（最近使用时间、文件大小、音质档位、歌名/歌手）写在 `index.json`
 * - 清理按「缓存天数」过期淘汰，再按最近使用时间淘汰至总容量上限 [MAX_TOTAL_BYTES]
 *
 * 所有磁盘操作都在 [Dispatchers.IO] 上执行，调用方可以直接在协程里使用。
 */
object AudioCacheManager {

    /** 「永久保留」对应的天数取值 */
    const val DAYS_FOREVER: Int = 0

    /** 默认缓存天数 */
    const val DEFAULT_DAYS: Int = 7

    /** 可选缓存天数（0 表示永久保留），顺序即设置页展示顺序 */
    val DAY_OPTIONS: List<Int> = listOf(1, 3, 7, 15, 30, DAYS_FOREVER)

    /** 总容量上限：1GB，超出后按最近使用时间淘汰 */
    const val MAX_TOTAL_BYTES: Long = 1024L * 1024L * 1024L

    private const val PREFS_NAME = "hyper_music_cache"
    private const val KEY_DAYS = "audio_cache_days"
    private const val DIR_NAME = "audio_cache"
    private const val INDEX_NAME = "index.json"
    private const val TEMP_SUFFIX = ".part"
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val HEX = "0123456789abcdef"
    private const val MAX_DIGEST_PREFIX = 24

    /** 目录索引的读写互斥，避免并发下载 / 清理写坏 index.json */
    private val lock = Mutex()

    // ---------------------------------------------------------------- 设置项

    /** 当前缓存天数（0 表示永久保留） */
    fun cacheDays(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val days = prefs.getInt(KEY_DAYS, DEFAULT_DAYS)
        return if (days in DAY_OPTIONS) days else DEFAULT_DAYS
    }

    /** 写入缓存天数，非法取值回落到默认 7 天 */
    fun setCacheDays(context: Context, days: Int) {
        val value = if (days in DAY_OPTIONS) days else DEFAULT_DAYS
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_DAYS, value)
            .apply()
    }

    /** 天数展示文案 */
    fun cacheDaysLabel(days: Int): String =
        if (days == DAYS_FOREVER) "永久保留" else "${days} 天"

    /** 字节数展示文案 */
    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        if (mb >= 1024.0) return String.format(Locale.US, "%.2f GB", mb / 1024.0)
        if (mb >= 1.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.0f KB", bytes.toDouble() / 1024.0)
    }

    // ---------------------------------------------------------------- 读取 / 写入

    /**
     * 查找可直接播放的缓存文件。
     *
     * 先按「hash + 当前音质档位」精确命中；精确档位缺失时回退到同曲任意档位，
     * 因为取地址时档位可能被上游回退（如 VIP 档位无权限），此时缓存仍可复用。
     * 命中会刷新最近使用时间，过期文件顺手删除，均不抛异常。
     */
    suspend fun find(context: Context, audio: LocalAudio, quality: String): File? =
        withContext(Dispatchers.IO) {
            if (!audio.isCloud || audio.hash.isBlank()) return@withContext null
            lock.withLock {
                val dir = cacheDir(context)
                if (!dir.isDirectory) return@withLock null
                val index = readIndex(dir)
                val key = cacheKey(audio.hash, quality)
                val resolvedKey = if (index.optJSONObject(key) != null) key else matchKeyByHash(index, audio.hash)
                if (resolvedKey == null) return@withLock null
                val entry = index.optJSONObject(resolvedKey) ?: return@withLock null
                val file = File(dir, entry.optString("file"))
                val days = cacheDays(context)
                val lastUsed = entry.optLong("lastUsed", 0L)
                if (!file.isFile || file.length() <= 0L) {
                    index.remove(resolvedKey)
                    writeIndex(dir, index)
                    return@withLock null
                }
                if (isExpired(lastUsed, file.lastModified(), days)) {
                    file.delete()
                    index.remove(resolvedKey)
                    writeIndex(dir, index)
                    return@withLock null
                }
                entry.put("lastUsed", System.currentTimeMillis())
                index.put(resolvedKey, entry)
                writeIndex(dir, index)
                file
            }
        }

    /**
     * 把播放地址下载进缓存目录。
     *
     * 文件名用「音质档位 + hash/档位摘要」，扩展名取自地址后缀；下载失败（网络异常、
     * 非 2xx、空文件）返回 null，调用方回退为直连播放。
     */
    suspend fun save(
        context: Context,
        audio: LocalAudio,
        quality: String,
        url: String,
    ): File? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        if (!audio.isCloud || audio.hash.isBlank()) return@withContext null
        val dir = cacheDir(context)
        if (!dir.isDirectory && !dir.mkdirs()) return@withContext null
        val key = cacheKey(audio.hash, quality)
        val target = File(dir, fileNameFor(audio.hash, quality, url))
        val temp = File(dir, target.name + TEMP_SUFFIX)
        if (temp.exists()) temp.delete()
        val downloaded = runCatching { downloadTo(url, temp) }.getOrDefault(false)
        if (!downloaded || !temp.isFile || temp.length() <= 0L) {
            temp.delete()
            return@withContext null
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            return@withContext null
        }
        val size = target.length()
        lock.withLock {
            val index = readIndex(dir)
            index.put(
                key,
                JSONObject()
                    .put("file", target.name)
                    .put("size", size)
                    .put("lastUsed", System.currentTimeMillis())
                    .put("quality", quality)
                    .put("hash", audio.hash)
                    .put("title", audio.title)
                    .put("artist", audio.artist),
            )
            writeIndex(dir, index)
        }
        target
    }

    /** 当前缓存占用字节数（不含下载中的 .part 文件） */
    suspend fun totalSize(context: Context): Long = withContext(Dispatchers.IO) {
        val dir = cacheDir(context)
        if (!dir.isDirectory) return@withContext 0L
        val files = dir.listFiles() ?: return@withContext 0L
        files.filter { it.isFile && !it.name.endsWith(TEMP_SUFFIX) }.sumOf { it.length() }
    }

    // ---------------------------------------------------------------- 清理

    /**
     * 清理缓存：先删过期文件，再按最近使用时间淘汰到 1GB 以内。
     *
     * 返回清理后的总占用字节数。整个过程在 IO 线程完成，不遍历 UI 线程。
     */
    suspend fun cleanup(context: Context): Long = withContext(Dispatchers.IO) {
        lock.withLock {
            val dir = cacheDir(context)
            if (!dir.isDirectory) return@withLock 0L
            val days = cacheDays(context)
            val index = readIndex(dir)
            val now = System.currentTimeMillis()

            val keys = mutableListOf<String>()
            val iterator = index.keys()
            while (iterator.hasNext()) keys.add(iterator.next())

            val alive = mutableListOf<AliveEntry>()
            for (key in keys) {
                val entry = index.optJSONObject(key) ?: continue
                val file = File(dir, entry.optString("file"))
                val lastUsed = entry.optLong("lastUsed", 0L)
                if (!file.isFile || file.length() <= 0L || isExpired(lastUsed, file.lastModified(), days)) {
                    file.delete()
                    index.remove(key)
                    continue
                }
                alive.add(AliveEntry(key, file, lastUsed, file.length()))
            }

            // 清理上次异常退出留下的临时文件与被删条目的孤儿文件
            val keepNames = alive.map { it.file.name }.toSet()
            dir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                if (file.name == INDEX_NAME) return@forEach
                if (file.name.endsWith(TEMP_SUFFIX)) {
                    if (now - file.lastModified() > DAY_MS) file.delete()
                } else if (file.name !in keepNames) {
                    file.delete()
                }
            }

            var total = alive.sumOf { it.size }
            if (total > MAX_TOTAL_BYTES) {
                val sorted = alive.sortedBy { it.lastUsed }
                for (item in sorted) {
                    if (total <= MAX_TOTAL_BYTES) break
                    if (item.file.delete()) {
                        total -= item.size
                        index.remove(item.key)
                    }
                }
            }
            writeIndex(dir, index)
            total
        }
    }

    /** 立即清空全部缓存（设置页「清理缓存」入口） */
    suspend fun clearAll(context: Context): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val dir = cacheDir(context)
            if (!dir.isDirectory) return@withLock true
            dir.listFiles()?.forEach { it.delete() }
            true
        }
    }

    // ---------------------------------------------------------------- 内部实现

    private class AliveEntry(
        val key: String,
        val file: File,
        val lastUsed: Long,
        val size: Long,
    )

    private fun cacheDir(context: Context): File = File(context.cacheDir, DIR_NAME)

    private fun cacheKey(hash: String, quality: String): String = "${hash}|${quality}"

    private fun isExpired(lastUsed: Long, fallbackTime: Long, days: Int): Boolean {
        if (days == DAYS_FOREVER) return false
        val reference = if (lastUsed > 0L) lastUsed else fallbackTime
        if (reference <= 0L) return false
        return System.currentTimeMillis() - reference > days.toLong() * DAY_MS
    }

    private fun matchKeyByHash(index: JSONObject, hash: String): String? {
        val iterator = index.keys()
        while (iterator.hasNext()) {
            val key = iterator.next()
            if (key.startsWith("${hash}|")) return key
        }
        return null
    }

    /** 文件名：音质档位 + hash/档位摘要 + 地址后缀，同曲不同档位互不覆盖 */
    private fun fileNameFor(hash: String, quality: String, url: String): String {
        val digest = sha1Hex(cacheKey(hash, quality)).take(MAX_DIGEST_PREFIX)
        val safeQuality = quality.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")
        return "${safeQuality}_${digest}${extensionOf(url)}"
    }

    private fun extensionOf(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val dotIndex = clean.lastIndexOf('.')
        if (dotIndex < 0 || dotIndex == clean.lastIndex) return ".audio"
        val suffix = clean.substring(dotIndex + 1).lowercase(Locale.US)
        val allowed = setOf("mp3", "flac", "m4a", "aac", "ogg", "wav", "ape", "wma", "opus")
        return if (suffix in allowed) ".${suffix}" else ".audio"
    }

    private fun sha1Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            builder.append(HEX[value ushr 4]).append(HEX[value and 0x0F])
        }
        return builder.toString()
    }

    private fun readIndex(dir: File): JSONObject {
        val file = File(dir, INDEX_NAME)
        if (!file.isFile) return JSONObject()
        return runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
    }

    private fun writeIndex(dir: File, index: JSONObject) {
        runCatching {
            if (!dir.isDirectory) dir.mkdirs()
            val temp = File(dir, INDEX_NAME + ".tmp")
            temp.writeText(index.toString(), Charsets.UTF_8)
            val target = File(dir, INDEX_NAME)
            if (target.exists()) target.delete()
            temp.renameTo(target)
        }
    }

    /** 同步下载到临时文件，失败返回 false（不抛异常） */
    private fun downloadTo(url: String, temp: File): Boolean {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "HyperMusic/0.1.0")
            }
            val code = connection.responseCode
            if (code < 200 || code > 299) return false
            connection.inputStream.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            return temp.length() > 0L
        } catch (throwable: Throwable) {
            return false
        } finally {
            runCatching { connection?.disconnect() }
        }
    }
}
