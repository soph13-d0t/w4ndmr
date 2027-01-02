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
import com.w4ndmr.app.settings.AboutSettingsScreen
import com.w4ndmr.app.settings.AppearanceSettingsScreen
import com.w4ndmr.app.settings.BackupScreen
import com.w4ndmr.app.settings.BrowserSettingsScreen
import com.w4ndmr.app.settings.DownloadSettingsScreen
import com.w4ndmr.app.settings.FilterSourcesScreen
import com.w4ndmr.app.settings.NotificationSettingsScreen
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
    const val SETTINGS_DOWNLOAD = "settings/download"
    const val SETTINGS_NOTIFICATIONS = "settings/notifications"
    const val SETTINGS_BROWSER = "settings/browser"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_ABOUT = "settings/about"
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
                    onBack = { nav.popBackStack() },
                    onOpenDownload = { nav.navigate(Routes.SETTINGS_DOWNLOAD) },
                    onOpenNotifications = { nav.navigate(Routes.SETTINGS_NOTIFICATIONS) },
                    onOpenBrowser = { nav.navigate(Routes.SETTINGS_BROWSER) },
                    onOpenAppearance = { nav.navigate(Routes.SETTINGS_APPEARANCE) },
                    onOpenAbout = { nav.navigate(Routes.SETTINGS_ABOUT) }
                )
            }
            composable(Routes.SETTINGS_DOWNLOAD) {
                DownloadSettingsScreen(
                    vm = settingsVm,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.SETTINGS_NOTIFICATIONS) {
                NotificationSettingsScreen(
                    vm = settingsVm,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.SETTINGS_BROWSER) {
                BrowserSettingsScreen(
                    vm = settingsVm,
                    adBlockRules = container.adBlocker.ruleCount,
                    onBack = { nav.popBackStack() },
                    onOpenSiteSettings = { nav.navigate(Routes.SITE_SETTINGS) },
                    onOpenFilterSources = { nav.navigate(Routes.FILTER_SOURCES) },
                    onOpenBackup = { nav.navigate(Routes.BACKUP) },
                    onOpenUserScripts = { nav.navigate(Routes.USER_SCRIPTS) }
                )
            }
            composable(Routes.SETTINGS_APPEARANCE) {
                AppearanceSettingsScreen(
                    vm = settingsVm,
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.SETTINGS_ABOUT) {
                AboutSettingsScreen(onBack = { nav.popBackStack() })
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
