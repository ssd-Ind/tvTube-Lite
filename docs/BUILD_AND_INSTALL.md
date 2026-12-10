# Build and Install

## Requirements

- **JDK:** Java 17 (`JavaVersion.VERSION_17`)
- **Android SDK:** `compileSdk = 37`, `minSdk = 22`, `targetSdk = 34`
- **Gradle:** Gradle 9.9.2 (or Android Gradle Plugin compatible wrapper)
- **Target ABI:** `armeabi-v7a` (32-bit ARM for Fire TV Stick)

## Building the Release APK

From the repository root:

```sh
gradle assembleRelease --no-daemon
```

If using a specific Gradle distribution:

```sh
/path/to/gradle assembleRelease --no-daemon
```

The generated APK is output to:

```text
app/build/outputs/apk/release/app-release.apk
```

Release builds enable R8 code shrinking (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`).

## Installing on Fire TV / Android TV via ADB

1. Enable **ADB Debugging** on your Fire TV (`Settings > My Fire TV > Developer Options > ADB Debugging`).
2. Connect over TCP/IP:

```sh
adb connect <FIRE_TV_IP>:5555
```

3. Install or update in-place:

```sh
adb -s <FIRE_TV_IP>:5555 install -r app/build/outputs/apk/release/app-release.apk
```

4. Launch the app:

```sh
adb -s <FIRE_TV_IP>:5555 shell am start -n com.tvtube.app/.MainActivity
```

## Signing Note

In `app/build.gradle.kts`, `buildTypes.release` currently uses `signingConfig = signingConfigs.getByName("debug")`. Subsequent releases intended as in-place updates must be signed with the same keystore.
