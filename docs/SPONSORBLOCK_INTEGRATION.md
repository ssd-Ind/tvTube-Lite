# SponsorBlock Integration

## Overview

`tvTube-Lite` integrates with the community-driven [SponsorBlock API](https://wiki.sponsor.ajay.app/) to detect sponsored, promotional, intro, outro, and other non-content segments during video playback.

## Segment Retrieval & Caching

- Implemented in `SponsorBlockManager.kt` (`app/src/main/java/com/tvtube/app/SponsorBlockManager.kt`).
- Queries `https://sponsor.ajay.app/api/skipSegments` on a background `SingleThreadExecutor` with 5-second connect and read timeouts.
- Supported categories:
  - `sponsor` (Sponsor)
  - `selfpromo` (Self-promotion)
  - `exclusive_access` (Exclusive content)
  - `interaction` (Interaction reminder)
  - `intro` (Intro)
  - `outro` (Outro)
  - `preview` (Preview / Recap)
  - `filler` (Filler)
  - `music_offtopic` (Off-topic content)
- Responses (including `404 Not Found` and transient failures) are cached per video ID in a `ConcurrentHashMap` so repeated API requests are avoided during playback.

## Configuration & Skip Behavior

- All SponsorBlock preferences are stored in `ytaf-configuration` and managed through **Settings → tvTube Settings → SponsorBlock Settings** (`Enable SponsorBlock`, `Manual SponsorBlock Segment Skip`, and `Segments`).
- When a category is enabled and listed in `sponsorBlockManualSkips`, `MainActivity` displays a D-pad-focusable button (`Skip Sponsor`, `Skip Intro`, `Skip Outro`, `Skip Self-Promo`, `Skip Exclusive`, `Skip Interaction`, `Skip Preview`, `Skip Filler`, or `Skip Off-Topic`) at `Gravity.BOTTOM | Gravity.END`.
- When a category is enabled and not listed in `sponsorBlockManualSkips`, playback seeks automatically to the end of the segment.
- Clicking the skip button or pressing `OK`/`Select` seeks via `window.__tvTubeSeekTo(endTime)` and hides the button. Pressing `Back` or any D-pad arrow moves focus back to the `WebView` player controls.

## Limitations

- Detection depends on community-submitted SponsorBlock segments; videos without submitted segments will not trigger skip prompts or automatic skips.
- Does not replace platform ad-blocking (`Ad Block`).
