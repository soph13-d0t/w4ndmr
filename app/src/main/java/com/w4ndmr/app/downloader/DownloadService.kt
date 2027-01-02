package com.w4ndmr.app.downloader

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.w4ndmr.app.W4ndmrApp
import com.w4ndmr.app.data.db.DownloadState
import com.w4ndmr.app.data.db.DownloadTask
import com.w4ndmr.app.data.prefs.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container by lazy { (application as W4ndmrApp).container }
    private lateinit var notifications: DownloadNotifications
    private lateinit var feedback: DownloadFeedback

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val lastStates = mutableMapOf<Long, String>()

    override fun onCreate() {
        super.onCreate()
        notifications = DownloadNotifications(this)
        feedback = DownloadFeedback(this)
        notifications.ensureChannel()
        val initial = notifications.buildSummary(1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                DownloadNotifications.SUMMARY_ID,
                initial,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(DownloadNotifications.SUMMARY_ID, initial)
        }
        observeQueue()
    }

    private fun observeQueue() {
        scope.launch {
            combine(
                container.database.downloadDao().observeAll(),
                container.settings.settings
            ) { tasks, settings -> tasks to settings }.collect { (tasks, settings) ->
                val active = tasks.filter { it.isActive }
                applyPowerLocks(active.size, settings)
                trackTransitions(tasks, settings)
                if (active.isEmpty()) {
                    dropFinishedLinks(tasks, settings)
                    notifications.cancel(DownloadNotifications.SUMMARY_ID.toLong())
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@collect
                }
                notifications.postSummary(active.size, settings)
                tasks.forEach { task -> notifications.postTask(task, settings) }
                dropFinishedLinks(tasks, settings)
            }
        }
    }

    private fun applyPowerLocks(activeCount: Int, settings: AppSettings) {
        val locks = DownloadPowerPolicy.activeLocks(
            activeCount,
            settings.acquireWakeLock,
            settings.keepWifiLock
        )
        if (PowerLock.WAKE in locks) acquireWakeLock() else releaseWakeLock()
        if (PowerLock.WIFI in locks) acquireWifiLock() else releaseWifiLock()
    }

    // The queue emits on every progress update, which refreshes the wake lock timeout.
    private fun acquireWakeLock() {
        val manager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val lock = wakeLock ?: runCatching {
            manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$LOCK_TAG:wake").apply {
                setReferenceCounted(false)
            }
        }.getOrNull()?.also { wakeLock = it } ?: return
        runCatching { lock.acquire(WAKE_LOCK_TIMEOUT_MILLIS) }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock -> runCatching { if (lock.isHeld) lock.release() } }
        wakeLock = null
    }

    private fun acquireWifiLock() {
        if (wifiLock?.isHeld == true) return
        val manager = getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
        val lock = runCatching {
            manager.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "$LOCK_TAG:wifi").apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull() ?: return
        wifiLock = lock
    }

    private fun releaseWifiLock() {
        wifiLock?.let { lock -> runCatching { if (lock.isHeld) lock.release() } }
        wifiLock = null
    }

    private fun trackTransitions(tasks: List<DownloadTask>, settings: AppSettings) {
        tasks.forEach { task ->
            val previous = lastStates.put(task.id, task.state)
            val finished = task.state == DownloadState.COMPLETED || task.state == DownloadState.FAILED
            if (previous != null && previous != task.state && finished && settings.vibrateOnDownloadEvents) {
                feedback.vibrate()
            }
        }
        lastStates.keys.retainAll(tasks.mapTo(HashSet()) { it.id })
    }

    private fun dropFinishedLinks(tasks: List<DownloadTask>, settings: AppSettings) {
        tasks.filter {
            DownloadAutomationPolicy.shouldDropAfterCompletion(it.state, settings.removeFinishedFromList)
        }.forEach { task ->
            notifications.cancel(task.id)
            lastStates.remove(task.id)
            scope.launch { container.downloadEngine.dropFinishedLink(task.id) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        if (taskId > 0) {
            when (action) {
                ACTION_PAUSE -> container.downloadEngine.pause(taskId)
                ACTION_RESUME -> container.downloadEngine.resume(taskId)
                ACTION_CANCEL -> container.downloadEngine.cancel(taskId)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        releaseWakeLock()
        releaseWifiLock()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE = "com.w4ndmr.app.action.PAUSE"
        const val ACTION_RESUME = "com.w4ndmr.app.action.RESUME"
        const val ACTION_CANCEL = "com.w4ndmr.app.action.CANCEL"
        const val EXTRA_TASK_ID = "task_id"

        private const val LOCK_TAG = "w4ndmr:downloads"
        private const val WAKE_LOCK_TIMEOUT_MILLIS = 10L * 60 * 1000
    }
}
