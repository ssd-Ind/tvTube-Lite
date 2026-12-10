# Architecture

## Overview

`tvTube-Lite` is a single-activity Kotlin Android application (`com.tvtube.app`) built around a fullscreen hardware-accelerated `WebView` and a native `FrameLayout` overlay layer.

## Core Components

- **`MainActivity.kt`** (`app/src/main/java/com/tvtube/app/MainActivity.kt`)
  - Hosts the `FrameLayout` containing `webView` and the native `skipSponsorButton` overlay.
  - Injects `tvtube_userscript.js` and `FIRETV_ENHANCEMENTS_JS` on page load.
  - Handles D-pad `Search`/`Menu` shortcuts, `Back` navigation (exit confirmation on Home, Escape dispatch for overlays, dismissing `skipSponsorButton` focus), and deep-link/voice intents.
- **`TvTubeBridge.kt`** (`app/src/main/java/com/tvtube/app/TvTubeBridge.kt`)
  - Exposed to JavaScript as `window.__tvTubeBridge`.
  - Provides native dialogs (`openNativeSearchKeyboard`), system queries (`getVersion`, `getArchitecture`, `hasSystemFeature`), display mode refresh rate switching (`setFrameRate`), Picture-in-Picture (`enterPIP`), playback progress callbacks (`onPlaybackProgress`), and APK update download/installation (`installAppFromURL`).
- **`SponsorBlockManager.kt`** (`app/src/main/java/com/tvtube/app/SponsorBlockManager.kt`)
  - Executes non-blocking HTTP requests to `https://sponsor.ajay.app/api/skipSegments` on a dedicated single-thread executor.
  - Caches fetched segments per video ID in a `ConcurrentHashMap`.
- **`tvtube_userscript.js`** (`app/src/main/assets/tvtube_userscript.js`)
  - Customizes the YouTube TV guide menu, provides `tvTube Settings`, exposes `h5vcc.tvtube` compatibility shims, and checks GitHub Releases for updates.

## Dependencies

- `androidx.appcompat:appcompat:1.7.0` (also provides `androidx.core.content.FileProvider`).
- Standard Android SDK (`compileSdk = 37`, `minSdk = 22`, `targetSdk = 34`) and Java 17 toolchain.
