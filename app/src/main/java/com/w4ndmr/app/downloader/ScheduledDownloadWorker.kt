package com.w4ndmr.app.downloader

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.w4ndmr.app.W4ndmrApp
import com.w4ndmr.app.data.db.ScheduledDownload
import com.w4ndmr.app.data.net.DownloadSpec
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Starts a queued download when its scheduled time arrives. */
class ScheduledDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1L)
        if (id <= 0) return Result.failure()
        val container = (applicationContext as W4ndmrApp).container
        val dao = container.database.scheduledDownloadDao()
        val item = dao.get(id) ?: return Result.success()

        return try {
            container.downloadEngine.enqueue(item.toSpec())
            DownloadScheduler.ensureRunning(applicationContext)
            if (item.repeatDaily) {
                val next = item.copy(startAt = ScheduleTimes.nextRepeat(item.startAt, System.currentTimeMillis()))
                dao.update(next)
                ScheduledDownloadScheduler.schedule(applicationContext, next)
            } else {
                dao.deleteById(id)
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_ID = "scheduled-download-id"
        private const val MAX_ATTEMPTS = 3
    }
}

object ScheduledDownloadScheduler {

    fun schedule(context: Context, item: ScheduledDownload) {
        val delay = (item.startAt - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ScheduledDownloadWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ScheduledDownloadWorker.KEY_ID to item.id))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        runCatching {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(workName(item.id), ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun cancel(context: Context, id: Long) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(workName(id)) }
    }

    private fun workName(id: Long): String = "scheduled-download-$id"
}

fun ScheduledDownload.toSpec(): DownloadSpec = DownloadSpec(
    url = url,
    fileName = fileName,
    userAgent = userAgent,
    extraHeaders = headersJson?.let(::decodeHeaders).orEmpty()
)

private fun decodeHeaders(json: String): Map<String, String> = runCatching {
    val obj = JSONObject(json)
    obj.keys().asSequence().associateWith { obj.optString(it) }
}.getOrDefault(emptyMap())

fun encodeHeaders(headers: Map<String, String>): String? {
    if (headers.isEmpty()) return null
    val obj = JSONObject()
    headers.forEach { (name, value) -> obj.put(name, value) }
    return obj.toString()
}
