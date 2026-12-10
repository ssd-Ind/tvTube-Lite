# Configuration

## Application Identifiers (`app/build.gradle.kts`)

| Setting | Value |
| --- | --- |
| `namespace` | `com.tvtube.app` |
| `applicationId` | `com.tvtube.app` |
| `minSdk` | `22` (Android 5.1) |
| `targetSdk` | `34` (Android 14) |
| `compileSdk` | `37` |
| `versionCode` | `2` |
| `versionName` | `1.0.1` |
| `abiFilters` | `armeabi-v7a` |

## Build Settings

- **Release minification:** `isMinifyEnabled = true`, `isShrinkResources = true` with `proguard-rules.pro`.
- **Java compatibility:** `JavaVersion.VERSION_17`.

## Permissions (`app/src/main/AndroidManifest.xml`)

- `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`
- `RECORD_AUDIO`, `com.amazon.permission.media.session.voicecommandcontrol`
- `REQUEST_INSTALL_PACKAGES`

## External Endpoints

- **YouTube TV:** `https://www.youtube.com/tv`
- **SponsorBlock API:** `https://sponsor.ajay.app/api/skipSegments`
- **GitHub Releases API:** `https://api.github.com/repos/ssd-Ind/tvTube-Lite/releases/latest`
