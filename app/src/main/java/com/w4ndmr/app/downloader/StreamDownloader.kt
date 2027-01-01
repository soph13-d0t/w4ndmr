package com.w4ndmr.app.downloader

import android.content.Context
import com.w4ndmr.app.data.db.DownloadDao
import com.w4ndmr.app.data.db.DownloadTask
import com.w4ndmr.app.data.net.DEFAULT_USER_AGENT
import com.w4ndmr.app.data.net.DownloadSpec
import com.w4ndmr.app.data.net.HlsKey
import com.w4ndmr.app.data.net.HlsSegment
import com.w4ndmr.app.data.net.StreamProbe
import com.w4ndmr.app.data.net.StreamType
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.data.security.SecretStore
import com.w4ndmr.app.data.repo.DownloadDirs
import com.w4ndmr.app.util.mimeFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.coroutineContext

class StreamDownloader(
    private val context: Context,
    private val client: OkHttpClient,
    private val downloadDao: DownloadDao,
    private val speedLimiter: SpeedLimiter,
    private val settings: () -> AppSettings,
    private val secrets: SecretStore
) {

    suspend fun download(task: DownloadTask) = withContext(Dispatchers.IO) {
        when (StreamType.from(task.streamType)) {
            StreamType.HLS -> downloadHls(task)
            StreamType.DASH -> downloadDash(task)
            StreamType.FILE -> throw IOException("Not a stream task")
        }
    }

    private suspend fun downloadHls(task: DownloadTask) {
        val meta = metaFor(task)
        if (meta.optBoolean("mux", false)) {
            val audioUrl = meta.optString("audioUrl").takeIf { it.isNotBlank() }
                ?: throw IOException("Muxed HLS download is missing its audio playlist")
            downloadHlsMux(task, audioUrl)
        } else {
            downloadHlsSingle(task)
        }
    }

    private suspend fun downloadDash(task: DownloadTask) {
        val meta = metaFor(task)
        if (meta.optBoolean("mux", false)) {
            val videoId = meta.optString("representationId").takeIf { it.isNotBlank() }
                ?: throw IOException("Muxed DASH download is missing its video representation")
            val audioId = meta.optString("audioRepresentationId").takeIf { it.isNotBlank() }
                ?: throw IOException("Muxed DASH download is missing its audio representation")
            downloadDashMux(task, videoId, audioId)
        } else {
            downloadDashSingle(task)
        }
    }

    private fun metaFor(task: DownloadTask): JSONObject =
        runCatching { JSONObject(task.streamMeta ?: "{}") }.getOrElse { JSONObject() }

    private suspend fun downloadHlsSingle(task: DownloadTask) {
        val parts = partsDir(task.id).apply { mkdirs() }
        StorageGuard.requireSpace(parts, task.totalBytes.takeIf { it > 0 } ?: -1L)
        val playlist = StreamProbe.loadHls(client, specFor(task))
        if (playlist.drm) throw IOException("DRM-protected HLS streams are playback-only")
        if (playlist.segments.isEmpty()) throw IOException("HLS playlist has no media segments")

        val state = openPart(task)
        var index = state.index
        var downloaded = state.downloaded
        var speed = 0L
        var sampleBytes = downloaded
        var sampleTime = System.currentTimeMillis()

        try {
            if (index == 0) {
                playlist.initSegment?.let { init ->
                    val bytes = fetchHlsSegment(task, init)
                    state.file.seek(downloaded)
                    state.file.write(bytes)
                    downloaded += bytes.size
                }
            }

            for (i in index until playlist.segments.size) {
                coroutineContext.ensureActive()
                val segment = playlist.segments[i]
                var bytes = fetchHlsSegment(task, segment)
                playlist.keys[i]?.let { key ->
                    bytes = decrypt(bytes, key, segment, task)
                }
                state.file.seek(downloaded)
                state.file.write(bytes)
                downloaded += bytes.size
                index = i + 1

                val now = System.currentTimeMillis()
                if (now - sampleTime >= 400) {
                    speed = ((downloaded - sampleBytes) * 1000L / (now - sampleTime)).coerceAtLeast(0L)
                    sampleBytes = downloaded
                    sampleTime = now
                }
                persist(task, downloaded, index, speed, task.totalBytes)
            }
            state.file.close()
            finalize(task, downloaded)
        } finally {
            runCatching { state.file.close() }
        }
    }

    private suspend fun downloadDashSingle(task: DownloadTask) {
        val parts = partsDir(task.id).apply { mkdirs() }
        StorageGuard.requireSpace(parts, task.totalBytes.takeIf { it > 0 } ?: -1L)
        val meta = runCatching { JSONObject(task.streamMeta ?: "{}") }.getOrElse { JSONObject() }
        val representationId = meta.optString("representationId")
        if (representationId.isBlank()) throw IOException("Missing DASH representation")
        val representation = StreamProbe.loadDash(client, specFor(task), representationId)
        if (representation.drm) throw IOException("DRM-protected DASH streams are playback-only")
        if (representation.segments.isEmpty()) throw IOException("DASH representation has no media segments")

        val state = openPart(task)
        var index = state.index
        var downloaded = state.downloaded
        var speed = 0L
        var sampleBytes = downloaded
        var sampleTime = System.currentTimeMillis()
        val total = task.totalBytes.takeIf { it > 0 }
            ?: representation.bandwidth?.let { bw ->
                representation.durationSeconds?.let { duration -> bw * duration / 8 }
            }?.takeIf { it > 0 }

        if (total != null && total != task.totalBytes) downloadDao.updateTotal(task.id, total)

        try {
            if (index == 0) {
                representation.initUrl?.let { initUrl ->
                    val bytes = fetch(task, initUrl, null, MAX_SEGMENT_BYTES).bytes
                    state.file.seek(downloaded)
                    state.file.write(bytes)
                    downloaded += bytes.size
                }
            }

            for (i in index until representation.segments.size) {
                coroutineContext.ensureActive()
                val segment = representation.segments[i]
                val rangeHeader = segment.range?.let { "bytes=$it" }
                val fetched = fetch(task, segment.url, rangeHeader, MAX_SEGMENT_BYTES)
                if (rangeHeader != null && fetched.code == 206) {
                    val expected = parseRangeHeader(rangeHeader)
                        ?: throw IOException("Invalid DASH range: $rangeHeader")
                    validateContentRange(
                        fetched.contentRange,
                        expected.first,
                        expected.second,
                        fetched.bytes.size.toLong(),
                        exactEnd = true
                    )
                }
                val bytes = if (rangeHeader != null && fetched.code == 200) {
                    sliceRange(fetched.bytes, rangeHeader)
                } else {
                    fetched.bytes
                }
                state.file.seek(downloaded)
                state.file.write(bytes)
                downloaded += bytes.size
                index = i + 1

                val now = System.currentTimeMillis()
                if (now - sampleTime >= 400) {
                    speed = ((downloaded - sampleBytes) * 1000L / (now - sampleTime)).coerceAtLeast(0L)
                    sampleBytes = downloaded
                    sampleTime = now
                }
                persist(task, downloaded, index, speed, total ?: -1L)
            }
            state.file.close()
            finalize(task, downloaded)
        } finally {
            runCatching { state.file.close() }
        }
    }

    private suspend fun fetchHlsSegment(task: DownloadTask, segment: HlsSegment): ByteArray {
        val range = parseHlsRange(segment.range)
        val fetched = fetch(task, segment.url, range?.header, MAX_SEGMENT_BYTES)
        if (range != null && fetched.code == 206) {
            validateContentRange(
                fetched.contentRange,
                range.offset,
                range.offset + range.length - 1,
                fetched.bytes.size.toLong(),
                exactEnd = true
            )
        }
        return if (range != null && fetched.code == 200) {
            sliceRange(fetched.bytes, range.header)
        } else {
            fetched.bytes
        }
    }

    private suspend fun fetch(
        task: DownloadTask,
        url: String,
        rangeHeader: String?,
        maxBytes: Long = MAX_SEGMENT_BYTES
    ): Fetched {
        val builder = Request.Builder().url(url).get()
        builder.header("User-Agent", task.userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT)
        builder.header("Accept", "*/*")
        builder.header("Accept-Encoding", "identity")
        task.referer?.takeIf { it.isNotBlank() }?.let { builder.header("Referer", it) }
        secrets.decrypt(task.cookies)
            ?.takeIf { it.isNotBlank() }
            ?.let { builder.header("Cookie", it) }
        rangeHeader?.let { builder.header("Range", it) }

        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response")
            if (body.contentLength() > maxBytes) throw IOException("Stream segment is too large")
            val output = ByteArrayOutputStream()
            body.byteStream().use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                var total = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) throw IOException("Stream segment is too large")
                    speedLimiter.acquire(read)
                    output.write(buffer, 0, read)
                }
            }
            return Fetched(response.code, output.toByteArray(), response.header("Content-Range"))
        }
    }

    private suspend fun decrypt(
        bytes: ByteArray,
        key: HlsKey,
        segment: HlsSegment,
        task: DownloadTask
    ): ByteArray {
        if (!key.method.equals("AES-128", true)) {
            throw IOException("Unsupported HLS encryption: ${key.method}")
        }
        val uri = key.uri ?: throw IOException("HLS key URI is missing")
        val keyBytes = keyCache[uri] ?: fetch(task, uri, null, MAX_KEY_BYTES).bytes.also {
            if (keyCache.size >= MAX_KEY_CACHE) keyCache.clear()
            keyCache[uri] = it
        }
        if (keyBytes.size != 16) throw IOException("Invalid HLS AES key length")
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            IvParameterSpec(parseIv(key.iv, segment.sequence))
        )
        return cipher.doFinal(bytes)
    }

    private fun parseIv(value: String?, sequence: Long): ByteArray {
        if (!value.isNullOrBlank() && value.startsWith("0x", true)) {
            val hex = value.substring(2).padStart(32, '0').takeLast(32)
            return ByteArray(16) { index ->
                hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        }
        return ByteArray(16).also { iv ->
            for (index in 0..7) {
                iv[15 - index] = ((sequence shr (8 * index)) and 0xFF).toByte()
            }
        }
    }

    private fun openPart(task: DownloadTask): PartState {
        val dir = partsDir(task.id).apply { mkdirs() }
        val file = File(dir, "stream.part")
        val raf = RandomAccessFile(file, "rw")
        val persisted = task.downloadedBytes
        val index = task.streamIndex
        val resumable = index > 0 && persisted > 0 && raf.length() >= persisted
        return if (resumable) {
            raf.setLength(persisted)
            raf.seek(persisted)
            PartState(raf, index, persisted)
        } else {
            raf.setLength(0)
            raf.seek(0)
            PartState(raf, 0, 0)
        }
    }

    private suspend fun persist(
        task: DownloadTask,
        downloaded: Long,
        index: Int,
        speed: Long,
        total: Long
    ) {
        downloadDao.updateStreamProgress(
            task.id,
            downloaded,
            speed,
            total,
            index,
            System.currentTimeMillis()
        )
    }

    private suspend fun downloadHlsMux(task: DownloadTask, audioUrl: String) {
        val parts = partsDir(task.id).apply { mkdirs() }
        StorageGuard.requireSpace(parts, task.totalBytes.takeIf { it > 0 } ?: -1L)
        val videoPlaylist = StreamProbe.loadHls(client, specFor(task))
        val audioPlaylist = StreamProbe.loadHls(client, specFor(task).copy(url = audioUrl))
        if (videoPlaylist.drm || audioPlaylist.drm) {
            throw IOException("DRM-protected HLS streams are playback-only")
        }
        if (videoPlaylist.segments.isEmpty() || audioPlaylist.segments.isEmpty()) {
            throw IOException("HLS playlist has no media segments")
        }

        val videoFile = File(parts, "video.part")
        val audioFile = File(parts, "audio.part")
        var videoBytes = 0L
        downloadHlsPlaylist(task, videoPlaylist, videoFile) { bytes ->
            videoBytes = bytes
            persist(task, bytes, 0, 0, task.totalBytes)
        }
        downloadHlsPlaylist(task, audioPlaylist, audioFile) { bytes ->
            persist(task, videoBytes + bytes, 0, 0, task.totalBytes)
        }

        val output = File(parts, "stream.part")
        StreamMuxer.mux(videoFile, audioFile, output)
        finalize(task, output.length(), output)
    }

    private suspend fun downloadHlsPlaylist(
        task: DownloadTask,
        playlist: com.w4ndmr.app.data.net.HlsMediaPlaylist,
        output: File,
        onProgress: suspend (Long) -> Unit
    ): Long {
        var downloaded = 0L
        RandomAccessFile(output, "rw").use { file ->
            file.setLength(0)
            file.seek(0)
            playlist.initSegment?.let { init ->
                val bytes = fetchHlsSegment(task, init)
                file.write(bytes)
                downloaded += bytes.size
            }
            for (index in playlist.segments.indices) {
                coroutineContext.ensureActive()
                val segment = playlist.segments[index]
                var bytes = fetchHlsSegment(task, segment)
                playlist.keys[index]?.let { key ->
                    bytes = decrypt(bytes, key, segment, task)
                }
                file.write(bytes)
                downloaded += bytes.size
                onProgress(downloaded)
            }
        }
        return downloaded
    }

    private suspend fun downloadDashMux(task: DownloadTask, videoId: String, audioId: String) {
        val parts = partsDir(task.id).apply { mkdirs() }
        StorageGuard.requireSpace(parts, task.totalBytes.takeIf { it > 0 } ?: -1L)
        val videoRep = StreamProbe.loadDash(client, specFor(task), videoId)
        val audioRep = StreamProbe.loadDash(client, specFor(task), audioId)
        if (videoRep.drm || audioRep.drm) {
            throw IOException("DRM-protected DASH streams are playback-only")
        }
        if (videoRep.segments.isEmpty() || audioRep.segments.isEmpty()) {
            throw IOException("DASH representation has no media segments")
        }

        val videoFile = File(parts, "video.part")
        val audioFile = File(parts, "audio.part")
        var videoBytes = 0L
        downloadDashRepresentation(task, videoRep, videoFile) { bytes ->
            videoBytes = bytes
            persist(task, bytes, 0, 0, task.totalBytes)
        }
        downloadDashRepresentation(task, audioRep, audioFile) { bytes ->
            persist(task, videoBytes + bytes, 0, 0, task.totalBytes)
        }

        val output = File(parts, "stream.part")
        StreamMuxer.mux(videoFile, audioFile, output)
        finalize(task, output.length(), output)
    }

    private suspend fun downloadDashRepresentation(
        task: DownloadTask,
        representation: com.w4ndmr.app.data.net.DashRepresentation,
        output: File,
        onProgress: suspend (Long) -> Unit
    ): Long {
        var downloaded = 0L
        RandomAccessFile(output, "rw").use { file ->
            file.setLength(0)
            file.seek(0)
            representation.initUrl?.let { initUrl ->
                val bytes = fetch(task, initUrl, null, MAX_SEGMENT_BYTES).bytes
                file.write(bytes)
                downloaded += bytes.size
            }
            for (index in representation.segments.indices) {
                coroutineContext.ensureActive()
                val segment = representation.segments[index]
                val rangeHeader = segment.range?.let { "bytes=$it" }
                val fetched = fetch(task, segment.url, rangeHeader, MAX_SEGMENT_BYTES)
                if (rangeHeader != null && fetched.code == 206) {
                    val expected = parseRangeHeader(rangeHeader)
                        ?: throw IOException("Invalid DASH range: $rangeHeader")
                    validateContentRange(
                        fetched.contentRange,
                        expected.first,
                        expected.second,
                        fetched.bytes.size.toLong(),
                        exactEnd = true
                    )
                }
                val bytes = if (rangeHeader != null && fetched.code == 200) {
                    sliceRange(fetched.bytes, rangeHeader)
                } else {
                    fetched.bytes
                }
                file.write(bytes)
                downloaded += bytes.size
                onProgress(downloaded)
            }
        }
        return downloaded
    }

    private suspend fun finalize(
        task: DownloadTask,
        downloaded: Long,
        partFile: File? = null
    ) {
        if (downloadDao.get(task.id)?.state != com.w4ndmr.app.data.db.DownloadState.RUNNING) {
            throw CancellationException("Canceled")
        }
        val part = partFile ?: File(partsDir(task.id), "stream.part")
        if (!part.exists()) throw IOException("Missing stream part")
        val destinationDir = File(
            task.dirPath ?: DownloadDirs.root(context, settings().downloadSubdir).absolutePath
        )
        val hashes = runCatching { HashUtils.compute(part) }.getOrNull()
        val published = FilePublisher.publish(
            context,
            part,
            task.fileName,
            task.mimeType ?: mimeFor(task.fileName),
            task.category,
            destinationDir
        )
        val updated = downloadDao.markCompleted(
            task.id,
            downloaded,
            published.path,
            published.mediaUri,
            hashes?.md5,
            hashes?.sha256,
            System.currentTimeMillis()
        )
        if (updated == 0) throw CancellationException("Canceled")
        part.delete()
        partsDir(task.id).deleteRecursively()
    }

    private fun specFor(task: DownloadTask): DownloadSpec = DownloadSpec(
        url = task.url,
        referer = task.referer,
        userAgent = task.userAgent,
        cookies = secrets.decrypt(task.cookies)
    )

    private fun parseHlsRange(raw: String?): HlsRange? {
        if (raw.isNullOrBlank()) return null
        val length = raw.substringBefore('@').trim().toLongOrNull() ?: return null
        val offset = raw.substringAfter('@', "0").trim().toLongOrNull() ?: 0L
        if (length <= 0 || length > MAX_SEGMENT_BYTES || offset < 0 ||
            offset > Long.MAX_VALUE - length
        ) {
            throw IOException("Invalid HLS byte range")
        }
        return HlsRange("bytes=$offset-${offset + length - 1}", offset, length)
    }

    private fun parseRangeHeader(raw: String): Pair<Long, Long>? {
        val value = raw.removePrefix("bytes=").trim()
        val start = value.substringBefore('-').toLongOrNull() ?: return null
        val end = value.substringAfter('-', "").toLongOrNull() ?: return null
        if (end < start || end - start >= MAX_SEGMENT_BYTES) return null
        return start to end
    }

    private fun sliceRange(bytes: ByteArray, raw: String): ByteArray {
        val value = raw.removePrefix("bytes=")
        val start = value.substringBefore('-').trim().toLongOrNull()
            ?: throw IOException("Invalid byte range: $raw")
        val endInclusive = value.substringAfter('-', "").trim().toLongOrNull()
            ?: throw IOException("Invalid byte range: $raw")
        if (endInclusive == Long.MAX_VALUE) throw IOException("Invalid byte range")
        val end = endInclusive + 1
        if (start < 0 || end <= start || start >= bytes.size || end > bytes.size) {
            throw IOException("Byte range outside response")
        }
        return bytes.copyOfRange(start.toInt(), end.toInt())
    }

    private fun partsDir(taskId: Long): File = File(context.cacheDir, "w4ndmr_parts/$taskId")

    private data class Fetched(val code: Int, val bytes: ByteArray, val contentRange: String?)
    private data class HlsRange(val header: String, val offset: Long, val length: Long)
    private data class PartState(val file: RandomAccessFile, val index: Int, val downloaded: Long)

    private val keyCache = mutableMapOf<String, ByteArray>()

    companion object {
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_SEGMENT_BYTES = 64L * 1024 * 1024
        private const val MAX_KEY_BYTES = 1024L
        private const val MAX_KEY_CACHE = 64
    }
}
