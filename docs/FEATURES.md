# Features

## Video Browsing & Playback

- Loads `https://www.youtube.com/tv` inside an optimized Android `WebView` with a Cobalt-compatible TV user agent.
- Filters unsupported software/heavy codecs (`av01`, `av1`, `dvh1`, `dvhe`) via `MediaSource.isTypeSupported` and `navigator.mediaCapabilities.decodingInfo` hooks while advertising hardware-accelerated `vp9` and `avc1` support.
- Disables expensive CSS effects (`backdrop-filter`, `box-shadow`, `text-shadow`, `transition`, `animation`) for smoother UI responsiveness on 32-bit Fire TV hardware.

## Advertisement Blocking

- Controlled by the **Ad Block** toggle (`enableAdBlock`) in **Settings → tvTube Settings**.
- Hooks `window.JSON.parse`, `Response.prototype.json()`, `XMLHttpRequest.prototype.response`, and `XMLHttpRequest.prototype.responseText` starting at `onPageStarted` to strip `adPlacements`, `playerAds`, `adSlots`, `adBreakHeartbeatParams`, and `adSlotRenderer` before playback or browse rendering.
- Filters ad-serving requests (`/pagead/`, `doubleclick.net`, `googlesyndication.com`, `googleadservices.com`, `/api/stats/ads`, `/ptracking`, `/get_midroll_info`, `/youtubei/v1/player/ad_break`) in `WebViewClient.shouldInterceptRequest`.

## Search & Voice Search

- **Single top Search entry point:** Search is removed from the left-side navigation menu, leaving a single top Search bar.
- **Direct Amazon keyboard activation:** Clicking the top Search bar (or pressing `Search` / `Menu` on the remote) opens a top-aligned input dialog that immediately brings up Amazon's built-in `FireTVIME` keyboard.
- **Voice dictation:** Users can speak directly into Amazon's built-in keyboard (`Click to speak or type` is shown inside the app's search box). Android `RecognizerIntent` (`ACTION_RECOGNIZE_SPEECH`) is also bridged for devices that provide a system speech service.
- **Consistent focus & repeat searches:** Pressing `Up` from search results focuses the top Search bar with high-contrast white-pill highlighting so consecutive searches work without returning to Home.

## SponsorBlock & Intro/Outro Skipping

- Queries the SponsorBlock API by YouTube video ID across `sponsor`, `selfpromo`, `exclusive_access`, `interaction`, `intro`, `outro`, `preview`, `filler`, and `music_offtopic` categories.
- Configurable per category and per skip mode (automatic skip vs. D-pad-focusable **Skip Sponsor** / **Skip Intro** / **Skip Outro** button) via **Settings → tvTube Settings → SponsorBlock Settings**.

## tvTube Settings & Update Checker

- Full in-app **tvTube Settings** (`Ad Block`, `SponsorBlock Settings`, `DeArrow Settings`, `Miscellaneous Settings`, `Subtitle Settings`, `Video Player Settings`, `User Interface Settings`, and `tvTube Cobalt Updater`).
- Checks `https://api.github.com/repos/ssd-Ind/tvTube-Lite/releases/latest` for newer versions and downloads/launches APK updates via `FileProvider`.
