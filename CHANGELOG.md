# Changelog

## Unreleased

### Rebrand

- Rename the app from `on3dmr` to `w4ndmr`, including the application ID
  (`com.w4ndmr.app`), Kotlin packages, theme and Compose identifiers,
  notification channel, DataStore/Room names, download folder, and release
  artifacts. The new application ID installs alongside the previous build, so
  existing app data is not migrated.

### Downloads

- Expand the download details sheet with request headers, user-agent, persisted retry count, and MD5/SHA-256 checksums.
- Add request header and user-agent editing for existing downloads, used by retries and re-downloads.
- Add a New Download dialog with URL, optional filename, user-agent, and custom request headers.
- Persist task retry counts and add piece-level retries with exponential backoff.
- Restore interrupted downloads to the queue and recover them with WorkManager when the app starts or the network returns.
- Calculate MD5 and SHA-256 checksums after completion, with an on-demand recalculation action.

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
