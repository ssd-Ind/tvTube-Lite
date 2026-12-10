# Troubleshooting

## Build Errors

- **SDK / Gradle mismatch:** Ensure JDK 17 is active and Android SDK platform 37 (or matching `compileSdk`) is installed in `local.properties` (`sdk.dir=...`).
- **Daemon memory issues:** Run builds with `--no-daemon` (`gradle assembleRelease --no-daemon`).

## Playback Issues

- **Black screen or codec stutter:** The app disables AV1 (`av01`/`av1`) and Dolby Vision (`dvh1`/`dvhe`) in WebView so 32-bit Fire TV hardware decoders (`vp9`/`avc1`) are used. If a specific stream stutters, select a fixed resolution in YouTube TV's player quality menu.

## Search & Keyboard Issues

- **Amazon keyboard does not submit with `Enter`:** On Amazon `FireTVIME`, select **Next** (or press the Play/Pause button on the remote) to submit the query.
- **Voice search service unavailable:** Fire TV Stick devices without Google's system speech recognizer cannot use `RecognizerIntent`. Use the microphone button while Amazon's `FireTVIME` keyboard is open instead.

## Update-Related Problems

- **"Could not check for updates":** Requires internet access and a published GitHub Release at `https://github.com/ssd-Ind/tvTube-Lite/releases/latest`.
- **Update fails to install:** Ensure "Install unknown apps" is permitted for `tvTube` on Fire OS / Android TV, and verify the downloaded APK uses the same signing key as the installed build.
