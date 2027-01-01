package com.w4ndmr.app

import android.content.Context
import com.w4ndmr.app.browser.AdBlocker
import com.w4ndmr.app.browser.SiteSettingsRepository
import com.w4ndmr.app.browser.adblock.FilterListRepository
import com.w4ndmr.app.browser.userscripts.UserScriptRepository
import com.w4ndmr.app.data.backup.BackupManager
import com.w4ndmr.app.data.db.AppDatabase
import com.w4ndmr.app.data.net.Http
import com.w4ndmr.app.data.prefs.SettingsRepository
import com.w4ndmr.app.data.security.SecretStore
import com.w4ndmr.app.data.repo.FileRepository
import com.w4ndmr.app.data.repo.LibraryRepository
import com.w4ndmr.app.downloader.DownloadEngine
import com.w4ndmr.app.stubs.StubFeatures

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase = AppDatabase.get(appContext)
    val settings = SettingsRepository(appContext)
    val secrets = SecretStore()
    val library = LibraryRepository(database.bookmarkDao(), database.historyDao())
    val siteSettings = SiteSettingsRepository(database.siteSettingDao())
    val backups = BackupManager(database, settings)
    val userScripts = UserScriptRepository(database.userScriptDao())
    val files = FileRepository(appContext)
    val filterSources = FilterListRepository(appContext, database.filterSourceDao(), Http.client)
    val adBlocker = AdBlocker(filterSources)
    val downloadEngine = DownloadEngine(
        context = appContext,
        downloadDao = database.downloadDao(),
        segmentDao = database.segmentDao(),
        settingsRepository = settings,
        client = Http.client,
        secrets = secrets
    )
    val stubs = StubFeatures()
}
