package com.w4ndmr.app

import android.app.Application
import com.w4ndmr.app.browser.adblock.FilterUpdateWorker
import com.w4ndmr.app.downloader.DownloadScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class W4ndmrApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        DownloadScheduler.scheduleRecovery(this)
        FilterUpdateWorker.schedule(this)
    }
}
