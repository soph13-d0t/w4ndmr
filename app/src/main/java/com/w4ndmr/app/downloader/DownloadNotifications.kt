package com.w4ndmr.app.downloader

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.w4ndmr.app.MainActivity
import com.w4ndmr.app.R
import com.w4ndmr.app.data.db.DownloadState
import com.w4ndmr.app.data.db.DownloadTask
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.util.formatBytes
import com.w4ndmr.app.util.formatEta
import com.w4ndmr.app.util.formatSpeed

class DownloadNotifications(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.download_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.download_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun contentIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_ROUTE, MainActivity.ROUTE_DOWNLOADS)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun actionIntent(action: String, taskId: Long): PendingIntent {
        val intent = Intent(context, DownloadService::class.java)
            .setAction(action)
            .putExtra(DownloadService.EXTRA_TASK_ID, taskId)
        val requestCode = (taskId.toInt() * 16) + (action.hashCode() and 0x0F)
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildSummary(activeCount: Int, settings: AppSettings = AppSettings()): Notification =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("w4ndmr")
            .setContentText(
                if (activeCount == 1) "1 download in progress" else "$activeCount downloads in progress"
            )
            .setContentIntent(contentIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setVisibility(visibility(settings))
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .build()

    fun buildTask(task: DownloadTask, settings: AppSettings = AppSettings()): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(task.fileName)
            .setContentIntent(contentIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setVisibility(visibility(settings))
            .setGroup(GROUP_KEY)

        when (task.state) {
            DownloadState.RUNNING -> {
                val percent = if (task.totalBytes > 0) {
                    ((task.downloadedBytes * 100 / task.totalBytes).toInt()).coerceIn(0, 100)
                } else 0
                builder.setContentText(taskStatusText(task))
                builder.setProgress(100, percent, task.totalBytes <= 0)
                builder.setOngoing(true)
                builder.addAction(0, "Pause", actionIntent(DownloadService.ACTION_PAUSE, task.id))
                builder.addAction(0, "Cancel", actionIntent(DownloadService.ACTION_CANCEL, task.id))
            }
            DownloadState.QUEUED -> {
                builder.setContentText("Queued")
                builder.setOngoing(true)
                builder.addAction(0, "Cancel", actionIntent(DownloadService.ACTION_CANCEL, task.id))
            }
            DownloadState.PAUSED -> {
                builder.setContentText("Paused - ${formatBytes(task.downloadedBytes)} of ${formatBytes(task.totalBytes)}")
                builder.setOngoing(false)
                builder.addAction(0, "Resume", actionIntent(DownloadService.ACTION_RESUME, task.id))
                builder.addAction(0, "Cancel", actionIntent(DownloadService.ACTION_CANCEL, task.id))
            }
            DownloadState.FAILED -> {
                builder.setContentText(task.error ?: "Download failed")
                builder.setOngoing(false)
                builder.addAction(0, "Retry", actionIntent(DownloadService.ACTION_RESUME, task.id))
            }
            DownloadState.COMPLETED -> {
                builder.setContentText("Complete - ${formatBytes(task.totalBytes)}")
                builder.setOngoing(false)
                builder.setAutoCancel(true)
            }
            else -> {
                builder.setContentText(task.state.lowercase())
                builder.setOngoing(false)
                builder.setAutoCancel(true)
            }
        }
        return builder.build()
    }

    private fun taskStatusText(task: DownloadTask): String {
        val parts = mutableListOf<String>()
        parts += "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}"
        val speed = formatSpeed(task.speedBps)
        if (speed.isNotEmpty()) parts += speed
        if (task.speedBps > 0 && task.totalBytes > 0) {
            val remaining = (task.totalBytes - task.downloadedBytes).coerceAtLeast(0)
            parts += formatEta(remaining / task.speedBps)
        }
        return parts.joinToString(" - ")
    }

    @SuppressLint("MissingPermission")
    fun postSummary(activeCount: Int, settings: AppSettings) {
        if (!canNotify()) return
        runCatching { manager.notify(SUMMARY_ID, buildSummary(activeCount, settings)) }
    }

    @SuppressLint("MissingPermission")
    fun postTask(task: DownloadTask, settings: AppSettings) {
        if (!canNotify()) return
        if (task.state == DownloadState.CANCELED) {
            cancel(task.id)
            return
        }
        val visible = NotificationPolicy.shouldPostTask(
            task.state,
            settings.notifications,
            isScreenOn(),
            settings.quietNotificationsWhenScreenOff
        )
        if (!visible) {
            cancel(task.id)
            return
        }
        runCatching { manager.notify(task.id.toInt(), buildTask(task, settings)) }
    }

    private fun isScreenOn(): Boolean =
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        }.getOrDefault(true)

    private fun visibility(settings: AppSettings): Int =
        when (NotificationPolicy.lockScreenVisibility(settings.hideNotificationsOnLockScreen)) {
            NotificationPolicy.LockScreenVisibility.SECRET -> NotificationCompat.VISIBILITY_SECRET
            NotificationPolicy.LockScreenVisibility.PRIVATE -> NotificationCompat.VISIBILITY_PRIVATE
        }

    fun cancel(taskId: Long) {
        runCatching { manager.cancel(taskId.toInt()) }
    }

    companion object {
        const val CHANNEL_ID = "w4ndmr_downloads"
        const val GROUP_KEY = "com.w4ndmr.app.DOWNLOADS"
        const val SUMMARY_ID = 1
    }
}
