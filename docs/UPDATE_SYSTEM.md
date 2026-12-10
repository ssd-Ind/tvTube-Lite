# Update System

## How Updates Are Checked

- `tvtube_userscript.js` queries the GitHub Releases API:
  ```text
  https://api.github.com/repos/ssd-Ind/tvTube-Lite/releases/latest
  ```
- The installed version is read from `PackageManager` via `TvTubeBridge.getVersion()` (`versionName` in `app/build.gradle.kts`, e.g. `"1.0.0"`).
- The latest release tag has any leading `"v"` stripped (`tag_name.replace("v", "")`) and is compared against the installed version (`r !== t`).

## Release Asset Selection

- `TvTubeBridge.getArchitecture()` returns `Build.SUPPORTED_ABIS.firstOrNull() ?: "armeabi-v7a"`.
- For `arm64-v8a` devices, the updater looks for an asset whose filename includes `arm64.apk`.
- For 32-bit `armeabi-v7a` devices (such as Fire TV Stick), it looks for an asset whose filename includes `arm.apk`, falling back to any `.apk` asset if needed.
- Therefore, release APKs for 32-bit Fire TV should include `arm.apk` in the filename (e.g., `tvTube-Lite-v1.0.0-arm.apk`).

## Download & Installation Workflow

1. When a newer release is found, `tvTube` presents an update prompt with the release date, release notes, and an **Update Now** action (`UPDATE_DOWNLOAD`).
2. Selecting **Update Now** calls `TvTubeBridge.installAppFromURL(url)`.
3. `TvTubeBridge` downloads the APK on a background thread to `cacheDir/tvtube-update.apk`, verifies it is non-empty, and launches `Intent.ACTION_VIEW` (`application/vnd.android.package-archive`) using `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`) and `REQUEST_INSTALL_PACKAGES`.
4. Network or HTTP errors are caught and logged without crashing the app.

## Signing & Compatibility Requirements

- In-place APK updates on Android require the new APK to have the same `applicationId` (`com.tvtube.app`) and be signed with the same signing certificate as the installed version.
- End-to-end in-app self-update testing requires an older version (e.g., `0.9.0`) installed on the device when a newer GitHub Release (e.g., `v1.0.1`) is published.
