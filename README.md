# w4ndmr

A native Android all-in-one browser and download manager. Built with Kotlin,
Jetpack Compose + Material 3, Room, OkHttp, and DataStore. The UI uses a
branded navigation drawer, purple chrome, compact flat download rows, counted
text tabs, and a "File(s) detected!" media dialog.

> **arm64-v8a only.** The app module sets `abiFilters += "arm64-v8a"` and no
> other ABI is shipped. See [arm64-only build](#arm64-only-build).

## Features

### Browser
- Unlimited tabs with a grid tab switcher, per-tab close, and close-all.
- Incognito tabs: no history writes, no cache persistence, cookies disabled
  while the incognito tab is selected.
- Omnibox accepts a URL or a search query. Search engine is configurable
  (Google, Bing, DuckDuckGo).
- Suggestions from history and bookmarks while typing.
- Back / forward / reload / stop, home, page progress bar, desktop-mode UA
  toggle, find-in-page with match counter, text zoom (50-200%).
- Bookmarks with folders, edit/delete, and Netscape HTML import/export.
- History with search, per-entry delete, and clear by range (last hour, today,
  everything).
- Bundled EasyList-style host filter list applied in
  `shouldInterceptRequest`.
- Media and link sniffing:
  - `DownloadListener` for navigations to downloadable content.
  - Main-frame requests for downloadable extensions.
  - Request interception and an injected script report `<video>`, `<audio>`,
    `<source>`, `performance` resource entries, `.m3u8`, and `.mpd` URLs.
  - HLS master playlists are expanded into video variant rows plus a separate
    audio rendition when the master declares one. DASH manifests are expanded
    into the best video representations plus an audio representation. Selecting
    both a video and audio row muxes them into one MP4. Rows show resolution,
    bandwidth, duration, segment count, and a DRM badge when applicable.
  - "File(s) detected!" dialog with select-all, per-file checkboxes, type
    badges, resolution, duration, size, segment count, and a download button. A HEAD probe fills in missing metadata for ordinary files.
  - Capture can be switched off from the browser menu or Settings.
- Long-press context menu on links and images: open in tab, download link or
  image, copy, share.
- JavaScript alert / confirm / prompt are surfaced as Compose dialogs instead
  of WebView-owned windows.
- Reading mode: the page's HTML is extracted into an article (page chrome,
  navigation, scripts and short blocks dropped) and shown in a full-screen
  reader with A- / A+ font scaling and a word/paragraph count.
- Privacy and rendering: third-party cookies are blocked by default, pages can
  be darkened through WebView algorithmic darkening, and zoom can be forced on
  pages that pin their viewport. Cache, history, cookies and site storage can
  each be cleared on exit.
- Per-site settings: JavaScript, image loading, desktop UA and ad blocking can
  be overridden per host from the browser menu. A rule covers its subdomains,
  subdomain rules refine their parent, and unset fields follow the browser
  defaults. Saved rules are listed, added and cleared in Settings.

### Download engine
- Foreground `DownloadService` (`dataSync`) with a queue and a summary
  notification plus per-task notifications that show progress, speed, ETA, and
  pause / resume / cancel actions.
- Power rules: new work is held while the battery is at or below the configured
  threshold and the device is not charging, then resumes when the charger is
  plugged in or the level recovers. A partial wake lock and, optionally, a
  high-performance Wi-Fi lock are held only while downloads are active.
- Connection timeout is configurable (5-120s) and applied to probes, transfers
  and stream downloads through a derived OkHttp client.
- Automation: finished rows can be dropped from the list while keeping the
  file, and finished rows older than a retention window are pruned on start.
- Segmented downloads: a HEAD / `Range: bytes=0-0` probe detects
  `Content-Length` and `Accept-Ranges`; the file is split into up to N parts
  (default 8, configurable 1-16) using HTTP Range requests over OkHttp, then
  merged. Falls back to a single stream when ranges are unsupported.
- Per-segment progress is persisted to Room. Parts are written with
  `RandomAccessFile`, truncated to the persisted offset on resume, and kept
  across process death. Tasks that were running when the process died are
  restored to the queue.
- Piece-level retries for transient I/O failures, plus task-level retries with
  exponential backoff. The retry count is persisted and shown in download
  details.
- WorkManager recovery work runs when the app starts and after the device
  comes back online. It restores queued work and starts the foreground
  download service when unfinished tasks exist.
- Concurrency limit, global token-bucket speed limiter, Wi-Fi-only / metered
  network rules, and a queue pump triggered by enqueue, completion, and network
  availability.
- MD5 and SHA-256 checksums are calculated after completion and can be
  recalculated from the details sheet.
- Filename resolution from `Content-Disposition` or URL, sanitisation,
  duplicate-name handling, and category subfolders
  (`videos`, `music`, `images`, `documents`, `apks`, `archives`, `other`).
- Cookie and User-Agent capture from WebView so authenticated resources work.
- Completion publishes the file to the app-specific external downloads
  directory and, on Android 10+, also inserts a copy into
  `MediaStore.Downloads` under `Download/w4ndmr/<category>`.
- Open and share through `FileProvider`; delete removes both the app file and
  the MediaStore copy.

### HLS and DASH streams
- HLS media playlists are parsed into segment lists, including `EXT-X-MAP`
  initialisation segments, `EXT-X-BYTERANGE`, and `EXT-X-KEY` AES-128 keys.
  Segments are downloaded sequentially, decrypted when needed, appended to a
  single output file, and published as `.ts` or fMP4 `.mp4`.
- DASH `SegmentTemplate` (with `$Number$`, `$Time$`, `$RepresentationID$`, and
  `$Bandwidth$` substitution), `SegmentList`, and basic `SegmentBase`
  representations are supported. Initialisation segments are written first and
  media segments are appended to an fMP4 file.
- Stream progress is persisted as `streamIndex` plus the byte offset, so a
  paused or interrupted stream resumes at the last completed segment.
- When a video and an audio variant from the same HLS/DASH stream are selected,
  both are downloaded to temporary files and muxed into one MP4 with Android
  `MediaMuxer`. Selecting only one track still produces a single-track file.
- DRM-protected DASH and SAMPLE-AES HLS are detected and marked as
  playback-only. They can play in the WebView when the page's DRM stack is
  available; the downloader does not decrypt or bypass DRM.

### Downloads screen
- Scrollable filter pills with count badges: All, Active, Done, Failed.
- Active-download summary with aggregate speed, ETA, queued/paused counts, and
  pause/resume all.
- Compact white rows with a coloured category tile, filename, green
  "Resume: Yes/No", state, size or percentage, thin progress bar, and a
  three-dot action menu: pause, resume, cancel, retry, open, share,
  re-download, delete with or without the file.
- Details sheet with request headers, user-agent, retry count, and MD5/SHA-256
  checksums. Request headers and user-agent can be edited for retries and
  re-downloads.
- New Download dialog accepts a URL, optional filename, user-agent, and custom
  request headers.
- Sort by newest, oldest, name, or size.
- Long-press or tap-while-selecting for multi-select; batch pause, resume, and
  delete.
- Free / used / total storage indicator for the download volume.

### Files
- Browse the download directory tree.
- Sort by name, size, or date.
- Open with the system chooser, share, rename, delete, and create folders.

### Settings
Settings is a short index of five categories; each category opens on its own
screen with a back arrow.

- Download: concurrent downloads, segments per download, retries per download,
  speed limit, Wi-Fi only, low-battery pause threshold, wake and Wi-Fi locks,
  connection timeout, remove finished rows from the list, remove links after N
  days, and the default subfolder.
- Notifications: progress notifications, quiet while the screen is off, hide on
  the lock screen, and vibrate when a download finishes or fails.
- Browser: search engine, homepage, desktop mode default, ad blocking,
  capture audio/video (HLS/DASH sniffing), incognito default, third-party
  cookie blocking, in-page dark mode, forced zoom, per-target clear-on-exit,
  and a Site settings screen for per-host overrides.
- Appearance: system / light / dark theme.
- About section with version and ABI information.

### Stubbed extension points (explicitly out of scope)
The following interfaces live in `com.w4ndmr.app.stubs` and are wired into
`AppContainer` as no-op implementations so they can be implemented without
restructuring the app:

- `TorrentSupport` - torrent / magnet downloads.
- `CloudSync` - backup and restore.

HLS/DASH sniffing, segment downloading, and muxing are implemented in
`data/net/StreamProbe.kt`, `downloader/StreamDownloader.kt`, and
`downloader/StreamMuxer.kt`.

## Project layout

```
app/src/main/java/com/w4ndmr/app/
  MainActivity.kt            Compose host, permissions, deep-link intent
  W4ndmrApp.kt               Application + AppContainer
  AppContainer.kt            Manual dependency container
  data/db/                   Room entities, DAOs, database, download states
  data/net/                  OkHttp client, probe, filename helpers, UA
  data/prefs/                DataStore settings
  data/repo/                 Library, files, download directories, intents
  downloader/                Engine, segmented transfer, retries, hashes, service, notifications
  browser/                   Tabs, omnibox, ad-block, sniffer, bookmarks, history
  ui/downloads/              Downloads view model and screen
  files/                     File manager view model and screen
  settings/                  Settings view model and screen
  ui/theme/                  Material 3 color schemes and theme
  ui/components/             Shared Compose components
  stubs/                     Torrent and cloud sync extension interfaces
  util/                      Formatting, media types, view-model factory
```

Room schema (version 5):

- `DownloadTask` - URL, filename, MIME, paths, MediaStore URI, sizes, state,
  error, range support, segment count, category, headers, cookies, UA, referer,
  stream type, stream metadata, next stream segment index, Wi-Fi flag, speed,
  retry count, MD5/SHA-256 checksums, timestamps.
- `DownloadSegment` - `(taskId, idx)` primary key, byte range, downloaded bytes.
- `Bookmark` - title, URL, folder, created timestamp.
- `HistoryEntry` - title, URL, visited timestamp, visit count (unique URL).
- `SiteSetting` - host primary key, optional JavaScript / images / desktop mode
  / ad block overrides, updated timestamp.

## Build

Requirements:

- JDK 17 or newer (the reference build used OpenJDK 21).
- Android SDK with platform 37.2 and build-tools 36.0.0.
- Network access for Gradle and Maven dependencies.

```bash
export ANDROID_HOME=/path/to/android-sdk
export JAVA_HOME=/path/to/jdk
./gradlew assembleDebug
```

The debug APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

Install on an arm64 device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` with `sdk.dir=/path/to/android-sdk` is also supported and is
git-ignored.

## arm64-only build

`app/build.gradle.kts` declares:

```kotlin
defaultConfig {
    ndk {
        abiFilters += "arm64-v8a"
    }
}
splits {
    abi { isEnable = false }
}
```

`abiFilters` is enforced even though the app contains no native code of its own
(the only `.so` files come from AndroidX dependencies). Verify the result:

```bash
/opt/android-sdk/build-tools/36.0.0/aapt dump badging \
  app/build/outputs/apk/debug/app-debug.apk | grep native-code
# native-code: 'arm64-v8a'

unzip -l app/build/outputs/apk/debug/app-debug.apk | grep 'lib/'
# lib/arm64-v8a/... only
```

## APK build and release workflow

The repository includes `.github/workflows/publish-apk.yml`. It runs on every
push to `main` or `master` and can also be started from
**Actions → Build and publish APK → Run workflow**.

Push runs build the debug APK with the versions committed in
`app/build.gradle.kts`, verify the version, signing certificate, zip alignment,
and the arm64-only ABI set, upload the APK and its checksum as a workflow
artifact, and then refresh a rolling pre-release tagged `debug`. Each push
replaces the previous APK, so this URL always serves the newest build of the
default branch:

```
https://github.com/soph13-d0t/w4ndmr/releases/download/debug/w4ndmr-debug-arm64-v8a.apk
```

Manual runs take the following inputs and create a versioned release instead:

Inputs:

- `version_name` - APK `versionName`, for example `0.0.8`.
- `version_code` - APK `versionCode`; increase it for an installable update.
- `tag` - GitHub release tag, for example `v0.0.8`. Leave empty to build
  and upload the workflow artifact without creating a release.
- `prerelease` - mark the GitHub release as a pre-release.
- `draft` - create the GitHub release as a draft.

Both triggers run unit tests and lint before building, upload the APK as a
workflow artifact, and publish the APK with its SHA-256 checksum. A manual run
with an empty `tag` only uploads the artifact and skips the release.

The same version override can be used locally:

```bash
./gradlew assembleDebug \
  -PversionName=0.0.8 \
  -PversionCode=8
```

`workflow_dispatch` workflows must exist on the default branch before the
**Run workflow** button is available.

## Verifying a release APK

Download the APK and checksum, then verify them before installing:

```bash
sha256sum -c w4ndmr-0.0.8-arm64-v8a-debug.apk.sha256
apksigner verify --print-certs w4ndmr-0.0.8-arm64-v8a-debug.apk
```

Compare the APK SHA-256 and certificate SHA-256 values with the release notes.
Production builds should use a dedicated release keystore, never the debug
key.

## Dependency security scan

`.github/workflows/security.yml` runs `scripts/check_osv.py` on pushes and pull
requests. The script reads `gradle/verification-metadata.xml` and queries the
OSV database for advisories affecting the recorded Maven components. It fails
the workflow when an advisory is found.

The optional dependency-review job in `ci.yml` requires the repository
dependency graph. Enable it under **Settings → Security**, then set the
repository variable `ENABLE_DEPENDENCY_REVIEW` to `true`. Until then the job is
skipped and the OSV scan remains the active dependency check.

## Storage and permissions

- Manifest permissions: `INTERNET`, `ACCESS_NETWORK_STATE`,
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`,
  `POST_NOTIFICATIONS`, `WAKE_LOCK`.
- No legacy storage permissions are requested. Downloads are written to the
  app-specific external files directory and optionally published to
  `MediaStore.Downloads` on Android 10+.
- Files are shared and opened through a `FileProvider` authority
  (`com.w4ndmr.app.fileprovider`).

## Security notes

- No component is exported except the launcher activity. `DownloadService` and
  the `FileProvider` are `exported="false"`.
- The `FileProvider` only exposes the app-specific external files, cache, and
  files directories declared in `res/xml/file_paths.xml`.
- `android:allowBackup="false"` and backup/data-extraction rules exclude the
  database, preferences, and downloaded files.
- No legacy storage permissions are requested. Files are written to
  app-specific storage and published through `MediaStore` on Android 10+.
- The WebView media bridge uses `WebMessageListener` with an origin check and
  only accepts media URLs on the reporting frame's site. Loopback, link-local,
  private, multicast, and single-label hosts are rejected. WebView versions
  without `WEB_MESSAGE_LISTENER` do not expose a JavaScript bridge.
- WebView can open `http://` pages, but the native OkHttp layer used for
  downloads, manifests, keys, and media probes accepts HTTPS only. HTTPS is used
  whenever the site provides it; certificate validation is not disabled.
- `Content-Range` responses are checked against the requested byte range before
  data is written, and DASH manifests are parsed with DTDs and external entities
  disabled under a 4 MiB read limit.
- The bundled ad-block list is applied before requests leave the WebView.

## Known limitations

- Incognito is an approximation: WebView has no per-tab cookie jar, so cookies
  are disabled globally while an incognito tab is selected and the tab's cache
  is cleared on close.
- The MediaStore copy on Android 10+ duplicates the completed file for system
  visibility; deleting a download removes both copies.
- The ad-block list is a bundled subset, not a live EasyList subscription.
- HLS AES-128 and clear HLS are supported. SAMPLE-AES and DRM-protected
  streams are playback-only and are rejected by the downloader with a clear
  error.
- Muxing requires a video and audio track that Android's extractors can read.
  If the media cannot be muxed, the download fails rather than publishing a
  partial file.
- Torrents and cloud sync remain stubs.

## License

MIT - see [LICENSE](LICENSE).
