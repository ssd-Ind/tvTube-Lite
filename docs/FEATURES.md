# Features

## Video Browsing & Playback

- Loads `https://www.youtube.com/tv` inside an optimized Android `WebView` with a Cobalt-compatible TV user agent.
- Filters unsupported software/heavy codecs (`av01`, `av1`, `dvh1`, `dvhe`) via `MediaSource.isTypeSupported` and `navigator.mediaCapabilities.decodingInfo` hooks while advertising hardware-accelerated `vp9` and `avc1` support.
- Disables expensive CSS effects (`backdrop-filter`, `box-shadow`, `text-shadow`, `transition`, `animation`) for smoother UI responsiveness on 32-bit Fire TV hardware.

## Search & Voice Search

- **Single top Search entry point:** Search is removed from the left-side navigation menu (`guideEntryRenderer.navigationEndpoint.searchEndpoint` filtered from `/youtubei/v1/guide`), leaving a single top Search bar.
- **Direct Amazon keyboard activation:** Clicking the top Search bar (or pressing `Search` / `Menu` on the remote) opens a top-aligned input dialog that immediately brings up Amazon's built-in `FireTVIME` keyboard.
- **Voice dictation:** Users can speak directly into Amazon's built-in keyboard (`Click to speak or type` is shown inside the app's search box). Android `RecognizerIntent` (`ACTION_RECOGNIZE_SPEECH`) is also bridged for devices that provide a system speech service.
- **Consistent focus & repeat searches:** Pressing `Up` from search results focuses the top Search bar with high-contrast white-pill highlighting so consecutive searches work without returning to Home.

## SponsorBlock Skip Button

- Queries the SponsorBlock API (`sponsor` and `selfpromo` categories) by YouTube video ID.
- Displays a D-pad-focusable **Skip Sponsor** button over the bottom-right corner of the player only while playback is inside a known segment.
- Clicking **Skip Sponsor** seeks immediately to the end of the segment and hides the button. Segments are never auto-skipped without user interaction.

## TV Remote & Navigation

- Supports Leanback launcher integration (`LEANBACK_LAUNCHER`), `DPAD` navigation, `Back` key dismissal of the search keyboard, Escape-key overlay dismissal inside YouTube TV, and an exit confirmation dialog on the Home screen.

## Update Checking

- Checks `https://api.github.com/repos/ssd-Ind/tvTube-Lite/releases/latest` for newer versions and downloads/launches APK updates via `FileProvider`.
