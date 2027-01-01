# AGENTS.md

## Build

- JDK 17+ and Android SDK platform 34 / build-tools 35.0.0 are required.
- `local.properties` is git-ignored; set `sdk.dir` or export `ANDROID_HOME`.
- Debug build: `./gradlew assembleDebug`
- Tests and lint: `./gradlew testDebugUnitTest lintDebug`
- CI runs tests, lint, and `assembleRelease`; release workflows are manual-only.
- Release build (R8): `./gradlew assembleRelease`
- APK: `app/build/outputs/apk/debug/app-debug.apk`
- The app is arm64-v8a only (`abiFilters` in `app/build.gradle.kts`). Verify
  with `aapt dump badging` (`native-code: 'arm64-v8a'`) and `unzip -l` (only
  `lib/arm64-v8a/`).

## Stack

- Kotlin 2.4.21, AGP 8.13.2, Gradle 8.14.9, compileSdk 34, minSdk 26,
  targetSdk 34.
- Compose BOM 2024.10.01 + Material 3, Room 2.8.5 (KSP), OkHttp 4.12.0,
  DataStore Preferences, WorkManager 2.9.1. Release builds enable R8 and
  resource shrinking.
- Manual dependency container: `AppContainer` created in `W4ndmrApp`.

## Conventions

- Feature packages under `com.w4ndmr.app` (`browser`, `downloader`, `files`,
  `settings`, `ui/downloads`, `data/*`, `stubs`, `util`).
- Download state is a string constant set in `DownloadState`.
- Torrent and cloud-sync features are interfaces in `stubs/` with no-op implementations. HLS/DASH sniffing lives in `data/net/StreamProbe.kt` and `downloader/StreamDownloader.kt`.
- No legacy storage permissions: use app-specific external storage and
  MediaStore.
- All native HTTP goes through `Http.client`; it enforces HTTPS, public
  destinations (`DestinationPolicy`), and redirect checks. Browser-sniffed
  media must pass `MediaUrlPolicy`.
- Persisted cookies and extra headers are encrypted with `SecretStore`
  (Android Keystore). Incognito tabs must not capture cookies.
- Room schema exports live in `app/schemas`; bump the DB version and add a
  migration for any entity change. Current schema version: 4.
- Retry decisions live in `downloader/DownloadRetryPolicy.kt`; file checksums
  live in `downloader/HashUtils.kt`.
- `DownloadScheduler` starts the foreground service and enqueues a one-time
  WorkManager recovery job; `DownloadRecoveryWorker` restores queued work and
  starts the service when unfinished tasks exist.

## Security and release checks

- `python3 scripts/check_osv.py` scans `gradle/verification-metadata.xml`
  against OSV; CI runs it in `.github/workflows/security.yml`.
- Release workflows verify APK `versionName`/`versionCode`, signing
  certificates, checksums, and zip alignment before upload.
