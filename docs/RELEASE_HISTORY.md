# Release History

## v1.0.0

Initial public release of **tvTube-Lite**.

### New Features
- Lightweight pure-Kotlin YouTube TV client for 32-bit (`armeabi-v7a`) Fire TV and Android TV devices.
- Interactive **Skip Sponsor** overlay button powered by the SponsorBlock API (`sponsor` and `selfpromo` categories) with D-pad focus support and segment caching.
- Direct single-click Amazon `FireTVIME` keyboard integration with `"Click to speak or type"` guidance inside the app's search box.
- In-app GitHub Releases update checker and `FileProvider`-based APK installer (`tvTube-Lite-v1.0.0-arm.apk`).

### Fixes & Improvements
- Removed duplicate Search entry from the left-side guide menu.
- Fixed consecutive searches from the results screen without returning to Home.
- Fixed consistent white-pill focus highlighting on the top Search bar across all search sessions and proper unfocusing when navigating away.
- Fixed `Back` button dismissal of `FireTVIME` on the first press and normal navigation on the second press.
- Fixed `vp9`/`avc1` codec filtering for smoother 4K playback on 32-bit Fire TV hardware.
