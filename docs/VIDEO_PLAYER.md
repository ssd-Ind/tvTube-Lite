# Video Player

## Playback Architecture

- Playback runs inside Android `WebView` (`https://www.youtube.com/tv`) with `mediaPlaybackRequiresUserGesture = false`, `FLAG_KEEP_SCREEN_ON`, and `RENDERER_PRIORITY_IMPORTANT` (Android 8.0+).
- Codec hooks in `FIRETV_ENHANCEMENTS_JS` disable `av01`/`av1`/`dvh1`/`dvhe` in `MediaSource.isTypeSupported` and `navigator.mediaCapabilities.decodingInfo` while reporting `vp9`/`avc1` as smooth and power-efficient.

## Player Controls & Lifecycle

- Standard YouTube TV player controls (play/pause, seek bar, captions, quality/settings, next/previous, description, subscribe) remain intact.
- `TvTubeBridge.setFrameRate(frameRate)` switches the display mode on Android 6.0+ (`Build.VERSION_CODES.M`) to match the video frame rate when auto frame rate is enabled in `tvTube Settings`.
- `TvTubeBridge.enterPIP()` supports Picture-in-Picture on Android 8.0+ devices that advertise `PackageManager.FEATURE_PICTURE_IN_PICTURE`.

## Remote Navigation

- **D-pad Left/Right:** Seeks backward/forward or navigates player buttons.
- **D-pad Center / Enter:** Toggles play/pause, activates focused player controls, or clicks the **Skip Sponsor** button when visible.
- **Back:**
  - If the **Skip Sponsor** button has focus, `Back` dismisses it for the current segment and returns focus to the player.
  - Otherwise on non-Home pages (including video playback and settings), `MainActivity.onBackPressed()` dispatches `KeyEvent.KEYCODE_ESCAPE` to the `WebView` to close overlays or return to the previous screen.
  - On the Home screen with no overlay open, `Back` opens an `"Exit tvTube?"` confirmation dialog.
