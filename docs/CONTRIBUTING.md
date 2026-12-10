# Contributing

## Development Setup

1. Clone the repository:
   ```sh
   git clone https://github.com/ssd-Ind/tvTube-Lite.git
   cd tvTube-Lite
   ```
2. Configure `local.properties` with your local Android SDK path (`sdk.dir=/path/to/Android/sdk`).
3. Build with Gradle and Java 17:
   ```sh
   gradle assembleRelease --no-daemon
   ```

## Project Structure

- `app/src/main/java/com/tvtube/app/MainActivity.kt` — WebView host, JS hooks, D-pad & Back handling, Skip Sponsor overlay UI
- `app/src/main/java/com/tvtube/app/TvTubeBridge.kt` — `@JavascriptInterface` bridge for keyboard, voice, display modes, and APK updates
- `app/src/main/java/com/tvtube/app/SponsorBlockManager.kt` — SponsorBlock API client and segment cache
- `app/src/main/assets/tvtube_userscript.js` — YouTube TV UI/guide customization and GitHub release update checker
- `docs/` — Project documentation

## Guidelines

- Keep changes focused and test on a real Fire TV or Android TV device via ADB before submitting.
- Never commit `local.properties`, keystores (`*.jks`, `*.keystore`), or credentials.
