# Changelog

## Unreleased

### Download power and automation

- Hold new downloads while the battery is at or below a configurable threshold
  (5-50%, off by default) and the device is not charging; the queue resumes when
  the charger is connected or the level recovers.
- Hold a partial wake lock while downloads run (on by default) and optionally a
  high-performance Wi-Fi lock. Both are released when the queue goes idle.
- Make the connection timeout configurable (5-120s, default 30s). Probes,
  segmented transfers and stream downloads all use the derived client.
- Make the retry count configurable (0-10, default 3) for both whole tasks and
  individual segments.
- Drop finished rows from the download list while keeping the published file,
  and prune finished rows older than a retention window (0-365 days) on start.

### Settings

- Split the single scrolling Settings screen into a short index plus one screen
  per category (Download, Notifications, Browser, Appearance, About). Each
  category is a navigation destination with its own top bar and back arrow, and
  the nested Filter lists, Backup & restore, User scripts and Site settings
  screens return to the Browser category. Settings and defaults are unchanged.

### CI

- Run the debug APK build and publish workflow on every push to `main` or
  `master`, not only on manual dispatch. Push builds use the versions committed
  in `app/build.gradle.kts`, upload the APK as a workflow artifact, and refresh
  a rolling `debug` pre-release; manual runs still pin a version and create a
  versioned release.

### Notifications

- Suppress running and queued progress rows while the screen is off, keep
  download notifications out of the lock screen, and vibrate on completion or
  failure.

### Privacy

- Block third-party cookies by default, with a switch to allow them.
- Darken pages that have no dark theme through WebView algorithmic darkening
  (falls back to force dark on older WebView builds).
- Force zoom on pages that pin their viewport.
- Replace the single "clear data on exit" switch with independent cache,
  history, cookie and site-storage switches. Existing installs inherit their
  previous choice, and backups still read the legacy key.

### Rebrand

- Rename the app from `on3dmr` to `w4ndmr`, including the application ID
  (`com.w4ndmr.app`), Kotlin packages, theme and Compose identifiers,
  notification channel, DataStore/Room names, download folder, and release
  artifacts. The new application ID installs alongside the previous build, so
  existing app data is not migrated.
- Replace the launcher icon with a black adaptive icon carrying the cyan
  download glyph, and add a monochrome layer so themed icons work. The splash
  screen reuses the same foreground over the purple splash background.

### Browser

- Add reading mode: the current page is reduced to its article text and shown
  in a full-screen reader with A- / A+ scaling plus a word and paragraph count.
- Add per-site settings for JavaScript, image loading, desktop user agent and
  ad blocking. Rules apply to subdomains and refine their parent rule; the
  browser menu edits the current site, Settings lists, adds and clears rules.

### Downloads

- Expand the download details sheet with request headers, user-agent, persisted retry count, and MD5/SHA-256 checksums.
- Add request header and user-agent editing for existing downloads, used by retries and re-downloads.
- Add a New Download dialog with URL, optional filename, user-agent, and custom request headers.
- Persist task retry counts and add piece-level retries with exponential backoff.
- Restore interrupted downloads to the queue and recover them with WorkManager when the app starts or the network returns.
- Calculate MD5 and SHA-256 checksums after completion, with an on-demand recalculation action.

### Maintenance

- Update libraries: Compose BOM `2026.12.00`, AndroidX Core `1.20.0`,
  Activity `1.13.1`, Lifecycle `2.11.1`, Navigation `2.10.2`, WebKit `1.18.0`,
  DataStore `1.3.0`, WorkManager `2.12.0`, core-splashscreen `1.2.0`, and
  OkHttp `5.5.1`.
- Upgrade the build toolchain to AGP `9.5.3` and Gradle `9.9.4`. Kotlin now
  comes from the plugin's built-in Kotlin support, so
  `org.jetbrains.kotlin.android` is no longer applied.
- Compile against API 37 (`compileSdk 37.2`), which the updated AndroidX and
  Compose artifacts require. `targetSdk` stays at 34 so that this change does
  not opt the app into new runtime behavior such as forced edge-to-edge and
  `dataSync` foreground service timeouts.
- Refresh `gradle/verification-metadata.xml` for the new artifacts.

## 0.0.3

- Reset the app version to `0.0.3` with versionCode `4`.

## 1.0.2

### Downloads

- Open a live detail sheet from any download with progress, source, storage, timeline, and error information.
- Add explicit Open, Share, Pause, Resume, Retry, Cancel, Download again, and Delete actions.
- Add status chips and a contextual selection bar with select-all, pause, resume, and delete.
- Add **Clear completed**, which removes list entries but leaves files on disk.
- Add empty-state actions for opening the browser or clearing a search.

### Maintenance

- Display the app version from `BuildConfig` instead of hardcoded UI strings.
- Set the default build metadata to version `1.0.2` (versionCode `3`).
- Skip the dependency-review CI job unless the repository dependency graph is enabled and `ENABLE_DEPENDENCY_REVIEW` is set.

## 1.0.0

### Security

- Block IPv4-compatible, NAT64, 6to4, Teredo, benchmarking, documentation, discard-only, ORCHID, and related IPv6 transition prefixes.
- Reject download paths that escape the configured download root, including paths through symbolic links.
- Restrict browser navigation to HTTP and HTTPS URLs.
- Restrict the WebView media bridge to HTTPS origins, enable Safe Browsing, disable third-party cookies, and handle renderer process loss.
- Upgrade vulnerable transitive dependencies, including Guava, Commons Compress, HttpClient, Netty, Bouncy Castle, and Protobuf.

### Build and release

- Add OSV dependency scanning in CI.
- Verify APK version metadata, signatures, alignment, and checksums in release workflows.
