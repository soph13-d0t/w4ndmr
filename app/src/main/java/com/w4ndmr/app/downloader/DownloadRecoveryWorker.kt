package com.w4ndmr.app.downloader

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.w4ndmr.app.W4ndmrApp
import kotlinx.coroutines.CancellationException

class DownloadRecoveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as W4ndmrApp).container
        return try {
            if (container.downloadEngine.restoreQueue()) {
                DownloadScheduler.startService(applicationContext)
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
