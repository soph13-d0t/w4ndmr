package com.w4ndmr.app.downloader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.w4ndmr.app.data.db.DownloadDao
import com.w4ndmr.app.data.db.DownloadSegment
import com.w4ndmr.app.data.db.DownloadState
import com.w4ndmr.app.data.db.DownloadTask
import com.w4ndmr.app.data.db.SegmentDao
import com.w4ndmr.app.data.net.DEFAULT_USER_AGENT
import com.w4ndmr.app.data.net.DestinationPolicy
import com.w4ndmr.app.data.net.DownloadSpec
import com.w4ndmr.app.data.net.FileNames
import com.w4ndmr.app.data.net.HeaderPolicy
import com.w4ndmr.app.data.net.MediaProbe
import com.w4ndmr.app.data.net.PolicyViolationException
import com.w4ndmr.app.data.net.ProbeResult
import com.w4ndmr.app.data.net.ResourceChangedException
import com.w4ndmr.app.data.net.StorageException
import com.w4ndmr.app.data.net.StreamType
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.data.prefs.SettingsRepository
import com.w4ndmr.app.data.security.SecretStore
import com.w4ndmr.app.data.repo.DownloadDirs
import com.w4ndmr.app.util.categoryFor
import com.w4ndmr.app.util.mimeFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLongArray
import kotlin.coroutines.coroutineContext
import kotlin.math.min

class DownloadEngine(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val segmentDao: SegmentDao,
    private val settingsRepository: SettingsRepository,
    private val client: OkHttpClient,
    private val secrets: SecretStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val meters = ConcurrentHashMap<Long, SpeedMeter>()
    private val pumpMutex = Mutex()
    private val speedLimiter = SpeedLimiter()

    @Volatile
    private var settings = AppSettings()

    @Volatile
    private var httpClient: OkHttpClient = client

    @Volatile
    private var httpTimeoutSeconds = 0

    init {
        scope.launch {
            settingsRepository.settings.collect { current ->
                settings = current
                speedLimiter.limitBytesPerSec = current.speedLimitKbps * 1024L
                applyConnectionTimeout(current.connectionTimeoutSeconds)
                pump()
            }
        }
        scope.launch { recoverInterrupted() }
        scope.launch { pruneExpiredLinks() }
        registerNetworkCallback()
        registerBatteryCallback()
    }

    private suspend fun recoverInterrupted() {
        downloadDao.byState(DownloadState.RUNNING).forEach { task ->
            downloadDao.setState(task.id, DownloadState.QUEUED, null)
        }
        val tasks = downloadDao.all()
        val ids = tasks.mapTo(HashSet()) { it.id }
        partsRoot().listFiles()?.forEach { dir ->
            val id = dir.name.toLongOrNull()
            if (id == null || id !in ids) dir.deleteRecursively()
        }
        mergeDir().listFiles()?.forEach { file ->
            val id = file.name.substringBefore('.').toLongOrNull()
            if (id == null || id !in ids) file.delete()
        }
        tasks.forEach { task ->
            val cookies = task.cookies
            val headers = task.headersJson
            val encryptedCookies = if (cookies != null && !secrets.isEncrypted(cookies)) {
                secrets.encrypt(cookies)
            } else {
                cookies
            }
            val encryptedHeaders = if (headers != null && !secrets.isEncrypted(headers)) {
                secrets.encrypt(headers)
            } else {
                headers
            }
            if (encryptedCookies != cookies || encryptedHeaders != headers) {
                downloadDao.updateSecrets(task.id, encryptedCookies, encryptedHeaders)
            }
        }
        tasks.filter { it.state == DownloadState.FAILED || it.state == DownloadState.CANCELED }
            .forEach(::deletePlaceholder)
    }

    suspend fun restoreQueue(): Boolean = withContext(Dispatchers.IO) {
        downloadDao.byState(DownloadState.RUNNING)
            .filter { jobs[it.id]?.isActive != true }
            .forEach { downloadDao.setState(it.id, DownloadState.QUEUED, null) }
        val pending = downloadDao.byStates(listOf(DownloadState.QUEUED)).isNotEmpty()
        if (pending) pump()
        pending
    }

    private fun registerNetworkCallback() {
        runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    pump()
                }
            })
        }
    }

    private fun applyConnectionTimeout(seconds: Int) {
        val normalized = seconds.coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS)
        if (normalized == httpTimeoutSeconds) return
        httpTimeoutSeconds = normalized
        httpClient = client.newBuilder()
            .connectTimeout(normalized.toLong(), TimeUnit.SECONDS)
            .build()
    }

    private fun registerBatteryCallback() {
        runCatching {
            ContextCompat.registerReceiver(
                context,
                object : BroadcastReceiver() {
                    override fun onReceive(receiverContext: Context?, intent: Intent?) {
                        pump()
                    }
                },
                IntentFilter().apply {
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    private fun batteryState(): BatteryState {
        val status = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return BatteryState.UNKNOWN
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val plug = status.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = plug == BatteryManager.BATTERY_STATUS_CHARGING ||
            plug == BatteryManager.BATTERY_STATUS_FULL
        return BatteryState(percent, charging)
    }

    private data class BatteryState(val percent: Int, val charging: Boolean) {
        companion object {
            val UNKNOWN = BatteryState(-1, false)
        }
    }

    suspend fun pruneExpiredLinks(): Int = withContext(Dispatchers.IO) {
        val days = settingsRepository.settings.first().removeLinksAfterDays
        if (days <= 0) return@withContext 0
        val expired = DownloadAutomationPolicy.expiredLinkIds(downloadDao.all(), System.currentTimeMillis(), days)
        expired.forEach { id ->
            segmentDao.deleteForTask(id)
            downloadDao.deleteById(id)
        }
        expired.size
    }

    /** Drops a finished list row and keeps the published file. */
    suspend fun dropFinishedLink(id: Long) = withContext(Dispatchers.IO) {
        val task = downloadDao.get(id) ?: return@withContext
        if (!DownloadAutomationPolicy.shouldDropAfterCompletion(task.state, true)) return@withContext
        segmentDao.deleteForTask(id)
        downloadDao.deleteById(id)
    }

    suspend fun enqueue(spec: DownloadSpec): Long = withContext(Dispatchers.IO) {
        val requestUrl = spec.url.toHttpUrlOrNull()
            ?: throw PolicyViolationException("Invalid download URL")
        DestinationPolicy.check(requestUrl)
        val current = settingsRepository.settings.first()
        val isStream = spec.streamType != StreamType.FILE
        val probe = if (isStream) {
            ProbeResult(spec.url, spec.totalBytes ?: -1L, false, spec.mimeType, spec.fileName, spec.url)
        } else {
            runCatching { MediaProbe.probe(httpClient, spec) }.getOrElse { error ->
                if (error is PolicyViolationException) throw error
                ProbeResult(spec.url, -1L, false, spec.mimeType, spec.fileName, spec.url)
            }
        }
        val rawName = spec.fileName ?: probe.fileName ?: FileNames.fromUrl(probe.finalUrl) ?: "download"
        val fileName = FileNames.sanitize(rawName)
        val mimeType = probe.mimeType ?: spec.mimeType
        val category = categoryFor(fileName, mimeType)
        val root = DownloadDirs.root(context, current.downloadSubdir)
        val categoryDir = File(root, category.folder).apply { mkdirs() }
        val reserved = FileNames.reserve(categoryDir, fileName)
        val task = try {
            DownloadTask(
                url = spec.url,
                fileName = reserved.name,
                mimeType = mimeType,
                dirPath = categoryDir.absolutePath,
                totalBytes = spec.totalBytes ?: probe.totalBytes,
                state = DownloadState.QUEUED,
                supportsRanges = !isStream && probe.supportsRanges,
                category = category.folder,
                headersJson = secrets.encrypt(encodeHeaders(HeaderPolicy.sanitize(spec.extraHeaders))),
                cookies = secrets.encrypt(spec.cookies),
                userAgent = spec.userAgent,
                referer = spec.referer,
                etag = probe.etag,
                lastModified = probe.lastModified,
                streamType = spec.streamType.name,
                streamMeta = spec.streamMeta,
                streamIndex = 0,
                wifiOnly = spec.wifiOnly
            )
        } catch (error: Exception) {
            reserved.delete()
            throw error
        }
        val id = try {
            downloadDao.insert(task)
        } catch (error: Exception) {
            reserved.delete()
            throw error
        }
        val segmentCount = if (!isStream && probe.supportsRanges && probe.totalBytes >= MIN_MULTI_PART_BYTES && current.segments > 1) {
            min(current.segments, MAX_SEGMENTS)
        } else {
            1
        }
        segmentDao.upsertAll(buildSegments(id, spec.totalBytes ?: probe.totalBytes, segmentCount))
        downloadDao.updateSegmentCount(id, segmentCount)
        DownloadScheduler.ensureRunning(context)
        pump()
        id
    }

    fun pump() {
        scope.launch {
            pumpMutex.withLock {
                val limit = settings.maxConcurrent.coerceIn(1, 8)
                var slots = limit - jobs.values.count { it.isActive }
                if (slots <= 0) return@withLock
                val queued = downloadDao.byState(DownloadState.QUEUED)
                for (task in queued) {
                    if (slots <= 0) break
                    if (!canStartNow(task)) continue
                    start(task)
                    slots--
                }
            }
        }
    }

    private fun start(task: DownloadTask) {
        if (jobs[task.id]?.isActive == true) return
        val job = scope.launch {
            try {
                downloadDao.setState(task.id, DownloadState.RUNNING, null)
                meters[task.id] = SpeedMeter()
                runTask(task)
                downloadDao.updateRetryCount(task.id, 0)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error is ResourceChangedException || error is StorageException) resetForRestart(task)
                val attempt = (downloadDao.get(task.id)?.retryCount ?: task.retryCount) + 1
                downloadDao.updateRetryCount(task.id, attempt)
                val shouldRetry = DownloadRetryPolicy.canRetryTask(error, attempt, settings.maxRetries) &&
                    downloadDao.get(task.id)?.state == DownloadState.RUNNING
                if (shouldRetry) {
                    downloadDao.setState(task.id, DownloadState.QUEUED, error.message)
                    scope.launch {
                        delay(DownloadRetryPolicy.taskDelayMillis(attempt))
                        pump()
                    }
                } else {
                    downloadDao.setState(task.id, DownloadState.FAILED, error.message ?: error.javaClass.simpleName)
                    deletePlaceholder(task)
                }
            } finally {
                jobs.remove(task.id)
                meters.remove(task.id)
                val latest = downloadDao.get(task.id)
                if (latest != null && latest.state == DownloadState.RUNNING) {
                    downloadDao.setState(latest.id, DownloadState.FAILED, "Interrupted")
                    deletePlaceholder(task)
                }
                pump()
            }
        }
        jobs[task.id] = job
    }

    private suspend fun runTask(task: DownloadTask) {
        if (StreamType.from(task.streamType) != StreamType.FILE) {
            StreamDownloader(context, httpClient, downloadDao, speedLimiter, { settings }, secrets).download(task)
            return
        }
        val segments = segmentDao.getForTask(task.id)
        val parts = partsDir(task.id).apply { mkdirs() }
        if (segments.size <= 1) {
            downloadSingle(task, segments.firstOrNull(), parts)
        } else {
            downloadParallel(task, segments, parts)
        }
        finalize(task)
    }

    private suspend fun downloadSingle(task: DownloadTask, segment: DownloadSegment?, dir: File) {
        StorageGuard.requireSpace(dir, task.totalBytes.takeIf { it > 0 } ?: -1L)
        val part = File(dir, "part_0")
        var start = segment?.downloaded ?: 0L
        if (start > 0 && (!part.exists() || part.length() < start)) {
            start = 0
            segmentDao.updateProgress(task.id, 0, 0)
        }
        val builder = Request.Builder().url(task.url).get()
        applyTaskHeaders(builder, task)
        if (start > 0) {
            builder.header("Range", "bytes=$start-")
            resumeValidator(task)?.let { builder.header("If-Range", it) }
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            if (start > 0 && response.code != 206) {
                throw ResourceChangedException("Server ignored the resume range")
            }
            validateContentRange(
                response,
                start,
                Long.MAX_VALUE,
                expectedTotal = task.totalBytes.takeIf { it > 0 }
            )
            if (start > 0 && response.code == 206) validateResumeIdentity(task, response)
            updateValidators(task, response)
            val body = response.body ?: throw IOException("Empty response body")
            val total = if (task.totalBytes > 0) task.totalBytes else body.contentLength()
            if (total > 0 && total != task.totalBytes) downloadDao.updateTotal(task.id, total)
            val offset = start
            RandomAccessFile(part, "rw").use { raf ->
                raf.setLength(offset)
                raf.seek(offset)
                var downloaded = offset
                var lastPersist = 0L
                val meter = meters.getOrPut(task.id) { SpeedMeter() }
                var lastSpeed = 0L
                body.byteStream().use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (task.totalBytes > 0 && read > task.totalBytes - downloaded) {
                            throw IOException("Response exceeded the expected download size")
                        }
                        speedLimiter.acquire(read)
                        raf.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastPersist > 400) {
                            val sample = meter.sample(downloaded)
                            if (sample >= 0) lastSpeed = sample
                            downloadDao.updateProgress(task.id, downloaded, lastSpeed, total, now)
                            segmentDao.updateProgress(task.id, 0, downloaded)
                            lastPersist = now
                        }
                    }
                }
                downloadDao.updateProgress(task.id, downloaded, 0, if (total > 0) total else downloaded, System.currentTimeMillis())
                segmentDao.updateProgress(task.id, 0, downloaded)
            }
        }
    }

    private suspend fun downloadParallel(task: DownloadTask, segments: List<DownloadSegment>, dir: File) = coroutineScope {
        StorageGuard.requireSpace(dir, task.totalBytes.takeIf { it > 0 } ?: -1L)
        val totals = AtomicLongArray(segments.size)
        segments.forEach { totals.set(it.idx, it.downloaded) }
        val meter = meters.getOrPut(task.id) { SpeedMeter() }
        var lastSpeed = 0L
        val progressJob = launch {
            while (isActive) {
                delay(500)
                val downloaded = (0 until totals.length()).sumOf { totals.get(it) }
                val sample = meter.sample(downloaded)
                if (sample >= 0) lastSpeed = sample
                downloadDao.updateProgress(task.id, downloaded, lastSpeed, task.totalBytes, System.currentTimeMillis())
            }
        }
        try {
            segments.map { segment ->
                async(Dispatchers.IO) { downloadSegmentWithRetry(task, segment, dir, totals) }
            }.awaitAll()
        } finally {
            progressJob.cancelAndJoin()
        }
    }

    private suspend fun downloadSegmentWithRetry(
        task: DownloadTask,
        segment: DownloadSegment,
        dir: File,
        totals: AtomicLongArray
    ) {
        var attempt = 0
        while (true) {
            try {
                downloadSegment(task, segment, dir, totals)
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val nextAttempt = attempt + 1
                if (!DownloadRetryPolicy.canRetryPiece(error, nextAttempt, settings.maxRetries)) throw error
                attempt = nextAttempt
                delay(DownloadRetryPolicy.pieceDelayMillis(attempt))
            }
        }
    }

    private suspend fun downloadSegment(
        task: DownloadTask,
        segment: DownloadSegment,
        dir: File,
        totals: AtomicLongArray
    ) {
        var already = segment.downloaded
        val part = File(dir, "part_${segment.idx}")
        if (already > 0 && (!part.exists() || part.length() < already)) {
            already = 0
            segmentDao.updateProgress(task.id, segment.idx, 0)
        }
        if (segment.end >= 0 && already >= segment.length) {
            if (part.exists() && part.length() >= segment.length) {
                totals.set(segment.idx, already)
                return
            }
            already = 0
            segmentDao.updateProgress(task.id, segment.idx, 0)
        }
        val rangeStart = segment.start + already
        val rangeEnd = if (segment.end >= 0) segment.end else Long.MAX_VALUE
        val builder = Request.Builder().url(task.url).get()
        applyTaskHeaders(builder, task)
        builder.header("Range", "bytes=$rangeStart-$rangeEnd")
        if (already > 0L) resumeValidator(task)?.let { builder.header("If-Range", it) }

        httpClient.newCall(builder.build()).execute().use { response ->
            if (response.code != 206) throw ResourceChangedException("Server ignored the range request")
            validateContentRange(
                response,
                rangeStart,
                rangeEnd,
                exactEnd = true,
                expectedTotal = task.totalBytes.takeIf { it > 0 }
            )
            if (already > 0L) validateResumeIdentity(task, response)
            val body = response.body ?: throw IOException("Empty response body")
            RandomAccessFile(part, "rw").use { raf ->
                raf.setLength(already)
                raf.seek(already)
                var written = already
                var lastPersist = 0L
                body.byteStream().use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (segment.length > 0 && read > segment.length - written) {
                            throw IOException("Segment exceeded the expected size")
                        }
                        speedLimiter.acquire(read)
                        raf.write(buffer, 0, read)
                        written += read
                        totals.set(segment.idx, written)
                        val now = System.currentTimeMillis()
                        if (now - lastPersist > 700) {
                            segmentDao.updateProgress(task.id, segment.idx, written)
                            lastPersist = now
                        }
                    }
                }
                segmentDao.updateProgress(task.id, segment.idx, written)
                totals.set(segment.idx, written)
            }
        }
    }

    private suspend fun finalize(task: DownloadTask) {
        val latest = downloadDao.get(task.id) ?: throw CancellationException("Canceled")
        if (latest.state != DownloadState.RUNNING) throw CancellationException("Canceled")
        val segments = segmentDao.getForTask(task.id)
        val parts = partsDir(task.id)
        val merged = File(mergeDir(), "${task.id}.download")
        merged.parentFile?.mkdirs()
        StorageGuard.requireSpace(merged.parentFile ?: mergeDir(), latest.totalBytes.takeIf { it > 0 } ?: -1L)
        var total = 0L
        merged.outputStream().buffered().use { output ->
            for (segment in segments.sortedBy { it.idx }) {
                val part = File(parts, "part_${segment.idx}")
                if (!part.exists()) throw IOException("Missing part ${segment.idx}")
                part.inputStream().use { input -> input.copyTo(output, BUFFER_SIZE) }
                total += part.length()
            }
        }
        if (latest.totalBytes > 0 && total != latest.totalBytes) {
            throw IOException("Size mismatch: got $total, expected ${latest.totalBytes}")
        }
        if (downloadDao.get(task.id)?.state != DownloadState.RUNNING) throw CancellationException("Canceled")
        val destinationDir = File(task.dirPath ?: DownloadDirs.root(context, settings.downloadSubdir).absolutePath)
        val hashes = runCatching { HashUtils.compute(merged) }.getOrNull()
        val published = FilePublisher.publish(
            context,
            merged,
            task.fileName,
            task.mimeType ?: mimeFor(task.fileName),
            task.category,
            destinationDir
        )
        merged.delete()
        parts.deleteRecursively()
        val updated = downloadDao.markCompleted(
            task.id,
            total,
            published.path,
            published.mediaUri,
            hashes?.md5,
            hashes?.sha256,
            System.currentTimeMillis()
        )
        if (updated == 0) throw CancellationException("Canceled")
    }

    fun pause(id: Long) {
        scope.launch {
            downloadDao.setState(id, DownloadState.PAUSED, null)
            jobs[id]?.cancelAndJoin()
        }
    }

    fun resume(id: Long) {
        scope.launch {
            val task = downloadDao.get(id) ?: return@launch
            if (task.state == DownloadState.RUNNING || task.state == DownloadState.QUEUED) return@launch
            downloadDao.updateRetryCount(id, 0)
            if (task.filePath == null) {
                val dir = File(task.dirPath ?: DownloadDirs.root(context, settings.downloadSubdir).absolutePath)
                if (!File(dir, task.fileName).exists()) {
                    val reserved = runCatching { FileNames.reserve(dir, task.fileName) }.getOrElse {
                        downloadDao.setState(id, DownloadState.FAILED, "Unable to reserve a filename")
                        return@launch
                    }
                    downloadDao.update(task.copy(fileName = reserved.name))
                }
            }
            if (segmentDao.getForTask(id).isEmpty()) {
                segmentDao.upsertAll(buildSegments(id, task.totalBytes, 1))
            }
            downloadDao.setState(id, DownloadState.QUEUED, null)
            DownloadScheduler.ensureRunning(context)
            pump()
        }
    }

    fun retry(id: Long) = resume(id)

    fun cancel(id: Long) {
        scope.launch {
            downloadDao.setState(id, DownloadState.CANCELED, null)
            jobs[id]?.cancelAndJoin()
            partsDir(id).deleteRecursively()
            File(mergeDir(), "$id.download").delete()
            downloadDao.get(id)?.let(::deletePlaceholder)
            segmentDao.getForTask(id).forEach { segmentDao.updateProgress(id, it.idx, 0) }
            pump()
        }
    }

    suspend fun deleteTask(task: DownloadTask, deleteFile: Boolean) {
        downloadDao.setState(task.id, DownloadState.CANCELED, null)
        jobs[task.id]?.cancelAndJoin()
        if (deleteFile) {
            task.mediaUri?.let { uri ->
                runCatching { context.contentResolver.delete(Uri.parse(uri), null, null) }
            }
            task.filePath?.let { path -> runCatching { File(path).delete() } }
        }
        deletePlaceholder(task)
        partsDir(task.id).deleteRecursively()
        File(mergeDir(), "${task.id}.download").delete()
        segmentDao.deleteForTask(task.id)
        downloadDao.deleteById(task.id)
        pump()
    }

    private fun resumeValidator(task: DownloadTask): String? =
        task.etag?.takeIf { !it.startsWith("W/", ignoreCase = true) } ?: task.lastModified

    private fun validateResumeIdentity(task: DownloadTask, response: Response) {
        val etag = response.header("ETag")
        if (task.etag != null && etag != null && etag != task.etag) {
            throw ResourceChangedException("The remote file changed while it was being resumed")
        }
        val lastModified = response.header("Last-Modified")
        if (task.etag == null && task.lastModified != null && lastModified != null &&
            lastModified != task.lastModified
        ) {
            throw ResourceChangedException("The remote file changed while it was being resumed")
        }
    }

    private suspend fun resetForRestart(task: DownloadTask) {
        val latest = downloadDao.get(task.id) ?: task
        partsDir(task.id).deleteRecursively()
        File(mergeDir(), "${task.id}.download").delete()
        downloadDao.updateValidators(task.id, null, null)
        if (StreamType.from(latest.streamType) == StreamType.FILE) {
            segmentDao.getForTask(task.id).forEach { segmentDao.updateProgress(task.id, it.idx, 0) }
            downloadDao.updateProgress(task.id, 0, 0, latest.totalBytes, System.currentTimeMillis())
        } else {
            downloadDao.updateStreamProgress(
                task.id,
                0,
                0,
                latest.totalBytes,
                0,
                System.currentTimeMillis()
            )
        }
    }

    private suspend fun updateValidators(task: DownloadTask, response: Response) {
        val etag = response.header("ETag")
        val lastModified = response.header("Last-Modified")
        if (etag != null || lastModified != null) {
            downloadDao.updateValidators(task.id, etag ?: task.etag, lastModified ?: task.lastModified)
        }
    }

    private fun deletePlaceholder(task: DownloadTask) {
        if (task.filePath != null) return
        val dir = task.dirPath ?: return
        val file = File(dir, task.fileName)
        if (file.isFile && file.length() == 0L) file.delete()
    }

    private fun canStartNow(task: DownloadTask): Boolean {
        val current = settings
        if (!networkAllows(current, task)) return false
        val battery = batteryState()
        return !DownloadPowerPolicy.shouldHoldForBattery(
            battery.percent,
            battery.charging,
            current.batteryPauseBelowPercent
        )
    }

    private fun networkAllows(current: AppSettings, task: DownloadTask): Boolean {
        if (!current.wifiOnly && !task.wifiOnly) return true
        return runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }.getOrDefault(false)
    }

    private fun buildSegments(taskId: Long, total: Long, count: Int): List<DownloadSegment> {
        if (total <= 0 || count <= 1) {
            return listOf(DownloadSegment(taskId, 0, 0, if (total > 0) total - 1 else -1, 0))
        }
        val chunk = total / count
        return (0 until count).map { index ->
            val start = index.toLong() * chunk
            val end = if (index == count - 1) total - 1 else start + chunk - 1
            DownloadSegment(taskId, index, start, end, 0)
        }
    }

    fun headersFor(task: DownloadTask): Map<String, String> = decodeHeaders(task.headersJson)

    suspend fun updateRequest(taskId: Long, userAgent: String?, headers: Map<String, String>) {
        withContext(Dispatchers.IO) {
            val clean = HeaderPolicy.sanitize(headers)
            downloadDao.updateRequest(
                taskId,
                userAgent?.trim()?.takeIf { it.isNotEmpty() },
                secrets.encrypt(encodeHeaders(clean))
            )
        }
    }

    suspend fun computeHashes(taskId: Long) = withContext(Dispatchers.IO) {
        val task = downloadDao.get(taskId) ?: throw IOException("Download not found")
        val path = task.filePath ?: throw IOException("File is not available")
        val hashes = HashUtils.compute(File(path))
        downloadDao.updateHashes(taskId, hashes.md5, hashes.sha256)
    }

    private fun applyTaskHeaders(builder: Request.Builder, task: DownloadTask) {
        builder.header("User-Agent", task.userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT)
        builder.header("Accept", "*/*")
        builder.header("Accept-Encoding", "identity")
        task.referer?.takeIf { it.isNotBlank() }?.let { builder.header("Referer", it) }
        secrets.decrypt(task.cookies)?.takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }
        decodeHeaders(task.headersJson).forEach { (key, value) -> builder.header(key, value) }
    }

    private fun encodeHeaders(headers: Map<String, String>): String? {
        if (headers.isEmpty()) return null
        return runCatching {
            val obj = JSONObject()
            headers.forEach { (key, value) -> obj.put(key, value) }
            obj.toString()
        }.getOrNull()
    }

    private fun decodeHeaders(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(secrets.decrypt(json) ?: return emptyMap())
            HeaderPolicy.sanitize(buildMap {
                obj.keys().forEach { key -> put(key, obj.optString(key)) }
            })
        }.getOrDefault(emptyMap())
    }

    private fun partsRoot(): File = File(context.cacheDir, "w4ndmr_parts").apply { mkdirs() }

    private fun partsDir(taskId: Long): File = File(partsRoot(), taskId.toString())

    private fun mergeDir(): File = File(context.cacheDir, "w4ndmr_merge").apply { mkdirs() }

    private class SpeedMeter {
        private var lastBytes = 0L
        private var lastTime = 0L

        fun sample(bytes: Long): Long {
            val now = System.currentTimeMillis()
            if (lastTime == 0L) {
                lastBytes = bytes
                lastTime = now
                return -1L
            }
            val elapsed = now - lastTime
            if (elapsed < 250) return -1L
            val speed = ((bytes - lastBytes) * 1000L / elapsed).coerceAtLeast(0L)
            lastBytes = bytes
            lastTime = now
            return speed
        }
    }

    companion object {
        private const val BUFFER_SIZE = 64 * 1024
        private const val MIN_MULTI_PART_BYTES = 512L * 1024
        private const val MAX_SEGMENTS = 16
        private const val MIN_TIMEOUT_SECONDS = 5
        private const val MAX_TIMEOUT_SECONDS = 120
    }
}
