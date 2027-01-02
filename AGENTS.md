# AGENTS.md

## Build

- JDK 17+ and Android SDK platform 37.2 / build-tools 36.0.0 are required.
- `local.properties` is git-ignored; set `sdk.dir` or export `ANDROID_HOME`.
- Debug build: `./gradlew assembleDebug`
- Tests and lint: `./gradlew testDebugUnitTest lintDebug`
- CI runs tests, lint, and `assembleRelease`.
- `.github/workflows/publish-apk.yml` builds the debug APK on every push to
  `main`/`master` and refreshes a rolling `debug` pre-release; manual runs
  (`workflow_dispatch`) pin the version and cut a versioned release instead.
- Release build (R8): `./gradlew assembleRelease`
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- The app is arm64-v8a only (`abiFilters` in `app/build.gradle.kts`). Verify
  with `aapt dump badging` (`native-code: 'arm64-v8a'`) and `unzip -l` (only
  `lib/arm64-v8a/`).

## Stack

- Kotlin 2.5.0 via AGP 9.5.3 built-in Kotlin (do not apply
  `org.jetbrains.kotlin.android`), Gradle 9.9.4, compileSdk 37.2
  (`compileSdkMinor = 2`), minSdk 26, targetSdk 34.
- Compose BOM 2026.12.00 + Material 3, Room 2.8.5 (KSP), OkHttp 5.5.1,
  DataStore 1.3.0, WorkManager 2.12.0. Release builds enable R8 and
  resource shrinking.
- Manual dependency container: `AppContainer` created in `W4ndmrApp`.

## Conventions

- Feature packages under `com.w4ndmr.app` (`browser`, `downloader`, `files`,
  `settings`, `ui/downloads`, `data/*`, `stubs`, `util`).
- Download state is a string constant set in `DownloadState`.
- `settings/SettingsScreen.kt` is only an index of five category
  destinations. Each category has its own screen (`DownloadSettingsScreen`,
  `NotificationSettingsScreen`, `BrowserSettingsScreen`,
  `AppearanceSettingsScreen`, `AboutSettingsScreen`) built with `SettingsPage`
  from `settings/SettingsComponents.kt`, which also holds the shared
  `SettingRow`, `SettingNavRow`, `SearchEngineRow`, `ThemeRow`, `AccentRow`
  and input dialogs.
- The browser has no app-level navigation drawer. Tabs and bookmarks open in
  `browser/drawer/TwoPaneDrawer` (start and end panes over the page);
  `DrawerController` holds the open target and lock state, and the
  `swapDrawerSides` setting swaps which pane sits on which side.
- Torrent and cloud-sync features are interfaces in `stubs/` with no-op implementations. HLS/DASH sniffing lives in `data/net/StreamProbe.kt` and `downloader/StreamDownloader.kt`.
- No legacy storage permissions: use app-specific external storage and
  MediaStore.
- All native HTTP goes through `Http.client`; it enforces HTTPS, public
  destinations (`DestinationPolicy`), and redirect checks. Browser-sniffed
  media must pass `MediaUrlPolicy`.
- Persisted cookies and extra headers are encrypted with `SecretStore`
  (Android Keystore). Incognito tabs must not capture cookies.
- Room schema exports live in `app/schemas`; bump the DB version and add a
  migration for any entity change. Current schema version: 5.
- Retry decisions live in `downloader/DownloadRetryPolicy.kt`; file checksums
  live in `downloader/HashUtils.kt`.
- Download power rules live in `downloader/DownloadPowerPolicy.kt` (battery
  hold, wake/Wi-Fi locks), list automation in
  `downloader/DownloadAutomationPolicy.kt`, and notification gating in
  `downloader/NotificationPolicy.kt`.
- Browser rendering and privacy toggles resolve through
  `browser/BrowserDisplayPolicy.kt`; clear-on-exit targets come from
  `browser/ExitCleanup.kt` and are applied in `MainActivity.onDestroy`.
- Per-site overrides are resolved by `browser/SiteSettingsPolicy.kt` (rule
  matching, defaults) and stored through `browser/SiteSettingsRepository.kt`;
  reading mode extraction lives in `browser/ReadingModeExtractor.kt`.
- `DownloadScheduler` starts the foreground service and enqueues a one-time
  WorkManager recovery job; `DownloadRecoveryWorker` restores queued work and
  starts the service when unfinished tasks exist.

## Security and release checks

- `python3 scripts/check_osv.py` scans `gradle/verification-metadata.xml`
  against OSV; CI runs it in `.github/workflows/security.yml`.
- Dependency verification is strict (`verify-metadata`), so the metadata file
  must cover every configuration CI resolves. After a dependency or Kotlin
  plugin bump regenerate it from a cold cache, otherwise artifacts already in
  the local cache are skipped and CI fails with `Dependency verification
  failed`: `GRADLE_USER_HOME=$(mktemp -d) ./gradlew
  --write-verification-metadata sha256 testDebugUnitTest lintDebug
  assembleDebug assembleRelease --rerun-tasks`.
- Release workflows verify APK `versionName`/`versionCode`, signing
  certificates, checksums, and zip alignment before upload.
