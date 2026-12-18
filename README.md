# Ultra Browser — Ultra Privacy Browser for Android

A lightweight, fast, privacy-first web browser built with **Kotlin, Jetpack Compose, Material Design 3 and Android WebView**. No background services, no analytics, no ads, minimal dependencies.

## Features

### Privacy & anti-fingerprinting
- **Three protection levels** (Standard / Strict / Maximum) selectable from the privacy dashboard.
- **Document-start anti-fingerprinting scripts** (via `androidx.webkit` `addDocumentStartJavaScript`, with an `onPageStarted` fallback on old WebView versions):
  - Canvas readback noise (seeded per tab session) — or full canvas readback blocking at Maximum.
  - WebGL vendor/renderer strings standardized to a common ANGLE/Intel value; WebGL disabled at Maximum.
  - `navigator.hardwareConcurrency` and `navigator.deviceMemory` reported as common values (4/4).
  - Screen metrics rounded to 100px steps (Strict) or fixed to a common 360×800 viewport profile (Maximum).
  - Sensor APIs removed and motion/orientation event listeners suppressed.
  - Battery API removed, plugins/mimeTypes emptied, Permissions API reports denied for camera/mic/geolocation/notifications.
  - Maximum also disables WebRTC, fixes timezone to UTC and language to en-US.
- **Camera, microphone and location are denied by default.** If you switch blocking off, every site request still shows a prompt, and the Android runtime permission is requested only after you explicitly allow.
- **Do Not Track + Sec-GPC** headers and JS properties.

> **Honest limitation:** these protections operate at the JavaScript layer. Android WebView still exposes some device/network characteristics (TLS fingerprint, GPU driver behavior, etc.). Completely hiding hardware fingerprinting is **not** possible with WebView — that requires a custom browser engine. Ultra minimizes the surface; it does not claim to erase it.

### Anti-tracking
- Built-in curated blocklist (~230 domains): ads, analytics, data brokers, session recorders, social pixels, fingerprinters and cryptominers.
- **EasyList-compatible filter import**: paste rules, load a `.txt` file, or fetch EasyList with one tap. Supported syntax: `||domain^`, `$third-party`, `@@` exceptions and hosts-file lines (cosmetic/regex rules are intentionally ignored — WebView can't apply them efficiently).
- Third-party cookie blocking (per-WebView `CookieManager` policy).
- Tracking-pixel heuristics for third-party beacon/pixel/collect requests.
- **HTTPS-only mode**: upgrades `http://` navigations and blocks mixed content.
- **Private tabs**: no history, no DOM storage, and when the last private tab closes, cookies, web storage, form data and caches are cleared automatically. (WebView has a single global cookie jar, so this clear also affects normal tabs — a documented WebView limitation.)

### Custom User Agent (dedicated screen)
- Enable/disable custom UA, manually enter any string, save multiple profiles, edit/delete, set a default, apply a profile persistently **or to the current session only**, reset to browser default, and view/copy the currently active UA. Applies across navigation, reloads and new tabs.

### Browser
- Multiple tabs with an elegant grid switcher (live snapshots), private tab segment, close-all.
- Fast address/search bar with local-only suggestions (history + bookmarks — nothing is sent to a search engine while typing).
- Bookmarks (double as home shortcuts), history grouped by day with search, download manager backed by the system `DownloadManager` (progress, open, cancel).
- Back/forward, refresh/stop, home, desktop-site mode, find in page, share page, **QR code** for the current page, full-screen browsing mode and immersive HTML5 video full screen.
- Search engines: DuckDuckGo (default), Google, Bing, Startpage, Brave, Ecosia.
- Light/dark/system theme, optional algorithmic darkening of web pages, text-size zoom.
- Handles `http/https` VIEW intents (can act as a browser), external app schemes safely (`intent://` sanitized), long-press link/image menu, JS dialogs, SSL-error interstitials, file uploads.

### Performance
- At most **6 live WebViews**; least-recently-used background tabs are snapshotted, their back/forward state saved, and the WebView destroyed. Revisiting restores them lazily.
- `onTrimMemory` evicts background WebViews and frees snapshots; renderer crashes (`onRenderProcessGone`) recover gracefully instead of crashing the app.
- JS timers paused and cookies flushed when the app is backgrounded. No services, no receivers except download completion while running.
- R8 minification + resource shrinking for the release build; only two extra dependencies beyond the Compose stack (`androidx.webkit`, ZXing core for QR generation).

## Build locally

Requirements: JDK 17, Android SDK (compileSdk 36, build-tools 36.0.0).

```bash
./gradlew assembleDebug          # debug APK
./gradlew assembleRelease        # minified release APK
```

Output: `app/build/outputs/apk/debug/app-debug.apk` and `app/build/outputs/apk/release/app-release.apk`.

> The release build is signed with the bundled `debug.keystore` so CI artifacts install directly on a device. **Replace it with your own keystore before publishing to a store.**

## Build with GitHub Actions (automatic APK)

The workflow at `.github/workflows/android.yml` runs on every push to `main`/`master`, on tags `v*`, on pull requests, and manually via **Run workflow**:

1. Checks out the repo, installs JDK 17 (Temurin) and the Android SDK.
2. Restores Gradle caches, then runs `./gradlew assembleDebug assembleRelease --stacktrace` (full error traces on failure).
3. Uploads both APKs as artifacts: **`ultra-browser-debug-apk`** and **`ultra-browser-release-apk`**.
4. On failure, uploads `build-reports` with lint/problem reports for clear diagnostics.

Download: open the workflow run → **Artifacts** section → click the APK artifact (zip containing the APK).

## Project layout

```
app/src/main/java/com/agon/app/
├── MainActivity.kt              # entry point, nav host, activity-result plumbing
├── browser/                     # TabManager, WebView clients, URL utils
├── privacy/                     # TrackerBlocker (EasyList parser), FingerprintShield (JS)
├── data/                        # models + JSON/DataStore repositories
├── viewmodel/BrowserViewModel.kt
└── ui/                          # Compose screens, components, theme
```

## Known limitations (by design, honestly)
- WebView cannot fully hide hardware/network fingerprints (see above).
- EasyList support is domain-rule based; element-hiding and regex network rules are not applied.
- Private tabs share WebView's global cookie jar; exiting private mode clears cookies for all tabs.
- `blob:`/`data:` downloads are not supported; regular HTTP(S) downloads use the system download manager.
