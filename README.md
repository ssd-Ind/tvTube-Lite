<div align="center">
  <img src="assets/icon.png" alt="tvTube-Lite app icon" width="144" height="144" />
  <h1>tvTube-Lite</h1>
  <h3>A lightweight Kotlin YouTube TV client for 32-bit Fire TV &amp; Android TV</h3>
  <p>
    <a href="https://github.com/ssd-Ind/tvTube-Lite/releases/latest"><img src="https://img.shields.io/badge/Release-v1.0.0-F5B041?style=for-the-badge&logo=android&logoColor=121216" alt="Latest release" /></a>
    <img src="https://img.shields.io/badge/Android-5.1%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 5.1+" />
    <img src="https://img.shields.io/badge/ABI-armeabi--v7a-3DDC84?style=for-the-badge" alt="armeabi-v7a" />
  </p>
</div>

## Overview

`tvTube-Lite` is a native Kotlin wrapper around the YouTube TV interface built specifically for resource-constrained 32-bit Fire TV Stick devices and Android TVs.

## Features

- Lightweight WebView-based YouTube TV playback tuned for 32-bit `armeabi-v7a` Fire TV hardware
- Native Amazon Fire TV built-in keyboard (`FireTVIME`) integration with direct single-click top search
- Consistent D-pad search focus highlighting and repeated searches without returning Home
- Voice search support via Fire TV keyboard dictation and Android `RecognizerIntent`
- Interactive **Skip Sponsor** overlay powered by the [SponsorBlock API](https://wiki.sponsor.ajay.app/)
- In-app GitHub Releases update checker and APK installer

## Download

<p>
  <a href="https://github.com/ssd-Ind/tvTube-Lite/releases/latest"><img src="https://img.shields.io/badge/Download_APK-Latest_Release-F5B041?style=for-the-badge&logo=github&logoColor=121216" alt="Download latest APK" /></a>
</p>

Install via ADB:

```sh
adb install -r tvTube-Lite-v1.0.0-arm.apk
```

## Build

```sh
./gradlew assembleRelease
```

## Documentation

Full technical documentation is available in [`docs/`](docs/README.md).
