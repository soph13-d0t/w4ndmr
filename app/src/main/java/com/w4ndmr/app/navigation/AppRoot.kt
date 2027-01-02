package com.w4ndmr.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.w4ndmr.app.AppContainer
import com.w4ndmr.app.browser.BookmarksScreen
import com.w4ndmr.app.browser.BrowserScreen
import com.w4ndmr.app.browser.BrowserViewModel
import com.w4ndmr.app.browser.HistoryScreen
import com.w4ndmr.app.data.prefs.AppSettings
import com.w4ndmr.app.files.FilesScreen
import com.w4ndmr.app.files.FilesViewModel
import com.w4ndmr.app.settings.BackupScreen
import com.w4ndmr.app.settings.FilterSourcesScreen
import com.w4ndmr.app.settings.SettingsScreen
import com.w4ndmr.app.settings.UserScriptsScreen
import com.w4ndmr.app.settings.SiteSettingsScreen
import com.w4ndmr.app.settings.SettingsViewModel
import com.w4ndmr.app.ui.downloads.DownloadsScreen
import com.w4ndmr.app.ui.downloads.DownloadsViewModel

object Routes {
    const val BROWSER = "browser"
    const val DOWNLOADS = "downloads"
    const val FILES = "files"
    const val SETTINGS = "settings"
    const val BOOKMARKS = "bookmarks"
    const val HISTORY = "history"
    const val SITE_SETTINGS = "site_settings"
    const val FILTER_SOURCES = "filter_sources"
    const val BACKUP = "backup"
    const val USER_SCRIPTS = "user_scripts"
}

@Composable
fun AppRoot(
    container: AppContainer,
    browserVm: BrowserViewModel,
    downloadsVm: DownloadsViewModel,
    filesVm: FilesViewModel,
    settingsVm: SettingsViewModel,
    settings: AppSettings,
    startRoute: String = Routes.BROWSER
) {
    val nav = rememberNavController()

    NavHost(
        navController = nav,
        startDestination = startRoute,
        modifier = Modifier.fillMaxSize()
    ) {
            composable(Routes.BROWSER) {
                BrowserScreen(
                    vm = browserVm,
                    onOpenDownloads = { navigate(nav, Routes.DOWNLOADS) },
                    onOpenBookmarks = { nav.navigate(Routes.BOOKMARKS) },
                    onOpenHistory = { nav.navigate(Routes.HISTORY) },
                    onOpenSettings = { navigate(nav, Routes.SETTINGS) }
                )
            }
            composable(Routes.DOWNLOADS) {
                DownloadsScreen(
                    vm = downloadsVm,
                    onBack = { nav.popBackStack(Routes.BROWSER, false) },
                    onOpenFiles = { navigate(nav, Routes.FILES) },
                    onOpenBrowser = { navigate(nav, Routes.BROWSER) }
                )
            }
            composable(Routes.FILES) {
                FilesScreen(filesVm, onBack = { nav.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    vm = settingsVm,
                    adBlockRules = container.adBlocker.ruleCount,
                    onBack = { nav.popBackStack() },
                    onOpenSiteSettings = { nav.navigate(Routes.SITE_SETTINGS) },
                    onOpenFilterSources = { nav.navigate(Routes.FILTER_SOURCES) },
                    onOpenBackup = { nav.navigate(Routes.BACKUP) },
                    onOpenUserScripts = { nav.navigate(Routes.USER_SCRIPTS) }
                )
            }
            composable(Routes.USER_SCRIPTS) {
                UserScriptsScreen(
                    container = container,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.BACKUP) {
                BackupScreen(
                    container = container,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.FILTER_SOURCES) {
                FilterSourcesScreen(
                    container = container,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.SITE_SETTINGS) {
                SiteSettingsScreen(
                    container = container,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.BOOKMARKS) {
                BookmarksScreen(
                    container = container,
                    onOpenUrl = { url ->
                        browserVm.loadUrl(url)
                        nav.popBackStack(Routes.BROWSER, false)
                    },
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    container = container,
                    onOpenUrl = { url ->
                        browserVm.loadUrl(url)
                        nav.popBackStack(Routes.BROWSER, false)
                    },
                    onBack = { nav.popBackStack() }
                )
            }
    }
}

private fun navigate(nav: NavHostController, route: String) {
    nav.navigate(route) {
        popUpTo(nav.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
