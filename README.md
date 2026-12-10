<div align="center">
  <img src="assets/icon.png" alt="tvTube-Lite app icon" width="160" height="160" />
  <h1>tvTube-Lite</h1>
  <h3>A lightweight Kotlin YouTube TV client for 32-bit Fire TV &amp; Android TV</h3>
  <p>
    <a href="https://github.com/ssd-Ind/tvTube-Lite/releases/latest"><img src="https://img.shields.io/badge/Release-v1.0.1-F5B041?style=for-the-badge&logo=android&logoColor=121216" alt="Latest release" /></a>
    <img src="https://img.shields.io/badge/Android-5.1%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 5.1+" />
    <img src="https://img.shields.io/badge/ABI-armeabi--v7a-3DDC84?style=for-the-badge" alt="armeabi-v7a" />
  </p>
</div>

<br>

> [!WARNING]
> <details>
>   <summary>Disclaimer &amp; Privacy</summary>
>   <p>tvTube-Lite runs locally on your device. Preferences and session state stay in local app storage and are never sent to third-party tracking servers. SponsorBlock lookups contact the public SponsorBlock API, and update checks query GitHub Releases. Accessing YouTube through third-party clients may violate YouTube's Terms of Service—use tvTube-Lite at your own risk.</p>
> </details>

<div align="center">
  <h1>Features</h1>
</div>

- Lightweight Kotlin WebView client tuned for 32-bit `armeabi-v7a` Fire TV Stick & Android TV hardware
- Hardware-accelerated `vp9` / `avc1` playback with `av01` / `dvh1` / `dvhe` filtering for smooth 4K streaming
- Multi-layer **Ad Block** (`enableAdBlock`) across `fetch()`, `XMLHttpRequest`, `JSON.parse`, and ad network requests
- Full **SponsorBlock** integration (`sponsor`, `intro`, `outro`, `selfpromo`, `exclusive_access`, `interaction`, `preview`, `filler`, `music_offtopic`) with auto-skip or D-pad **Skip** buttons
- Complete **tvTube Settings** menu (Ad Block, SponsorBlock, DeArrow, Video Player, Subtitles, UI, and Updater)
- Direct Amazon `FireTVIME` keyboard search, voice dictation, consistent white-pill focus highlighting, and single-press `Back` dismissal
- In-app **GitHub Releases** update checker and `FileProvider` APK installer

<br>

<div align="center">
  <h1>Download</h1>
  <p>
    <a href="https://github.com/ssd-Ind/tvTube-Lite/releases/latest"><img src="https://img.shields.io/badge/Download_APK-Latest_Release-F5B041?style=for-the-badge&logo=github&logoColor=121216" alt="Download latest APK" /></a>
  </p>
</div>

<details>
  <summary>Installation &amp; Build Notes</summary>

  - Install or update in-place via ADB:
    ```sh
    adb install -r tvTube-Lite-v1.0.1-arm.apk
    ```
  - Build from source:
    ```sh
    gradle assembleRelease --no-daemon
    ```
  - Full documentation is available in [`docs/`](docs/README.md).

</details>
