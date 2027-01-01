package com.w4ndmr.app.downloader

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object DownloadScheduler {
    private const val RECOVERY_WORK = "download-recovery"

    fun ensureRunning(context: Context) {
        startService(context)
        scheduleRecovery(context)
    }

    fun startService(context: Context) {
        val intent = Intent(context, DownloadService::class.java)
        runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun scheduleRecovery(context: Context) {
        val request = OneTimeWorkRequestBuilder<DownloadRecoveryWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        runCatching {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(RECOVERY_WORK, ExistingWorkPolicy.KEEP, request)
        }
    }
}
