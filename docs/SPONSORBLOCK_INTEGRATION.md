# SponsorBlock Integration

## Overview

`tvTube-Lite` integrates with the community-driven [SponsorBlock API](https://wiki.sponsor.ajay.app/) to display an interactive **Skip Sponsor** button during sponsored or self-promotional segments.

Segments are **never** skipped automatically; the user decides whether to click **Skip Sponsor**.

## Segment Retrieval & Caching

- Implemented in `SponsorBlockManager.kt` (`app/src/main/java/com/tvtube/app/SponsorBlockManager.kt`).
- Queries `https://sponsor.ajay.app/api/skipSegments?videoID=<id>&categories=["sponsor","selfpromo"]` on a background `SingleThreadExecutor` with 5-second connect and read timeouts.
- Supported categories:
  - `sponsor` (paid sponsorships / promotions)
  - `selfpromo` (unpaid self-promotion / merch)
- Responses (including `404 Not Found` and transient failures) are cached per video ID in a `ConcurrentHashMap` so repeated API requests are avoided during playback.

## Playback-Position Monitoring

- `FIRETV_ENHANCEMENTS_JS` polls the watch URL (`v=` parameter) and `<video>` `currentTime` every 500 ms (skipping when `.ad-showing` is active) and reports `(videoId, positionSeconds, isWatchPage)` to `TvTubeBridge.onPlaybackProgress(...)`.
- Multiple sponsor segments in the same video are supported; skipped segment UUIDs are tracked in `skippedSegmentUuids` per video.

## Skip Button Behavior

- Positioned at `Gravity.BOTTOM | Gravity.END` (`96dp` bottom margin, `36dp` end margin) above the player scrub bar.
- Visible (`View.VISIBLE`) only when `positionSeconds` falls within `[startTime, endTime - 0.5)`.
- Requests D-pad focus when entering a segment so a single `OK`/`Select` click seeks immediately via `window.__tvTubeSeekTo(endTime)` and hides the button.
- Pressing `Back` or any D-pad arrow moves focus back to the `WebView` player controls.

## Limitations

- Detection depends on community-submitted SponsorBlock segments; unsubmitted or newly uploaded videos may not have segments available.
- Does not block or alter YouTube's own pre-roll/mid-roll ad playback.
