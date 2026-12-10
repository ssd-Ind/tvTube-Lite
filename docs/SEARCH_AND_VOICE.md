# Search and Voice

## Single Top Search Entry Point

- `tvtube_userscript.js` filters out `guideEntryRenderer.navigationEndpoint.searchEndpoint` from `/youtubei/v1/guide` responses so the left-side navigation drawer contains no duplicate Search item.
- The top Search bar (`ytlr-search-text-box`) displays `"Click to speak or type"` when empty.

## Amazon Built-in Keyboard Integration

1. Clicking or pressing `Enter`/`DPAD_CENTER` on the top Search bar (or pressing the remote `Search` or `Menu` button) calls `window.__tvTubeBridge.openNativeSearchKeyboard()`.
2. `TvTubeBridge.openNativeSearchKeyboard()` opens a top-aligned `Dialog` containing a single-line `EditText` (`hint = ""`, `IME_ACTION_SEARCH`) and requests `InputMethodManager.SHOW_FORCED` so Amazon's `FireTVIME` opens immediately.
3. YouTube TV's built-in A–Z on-screen keyboard (`ytlr-keyboard`, etc.) is hidden via CSS and a `MutationObserver` (`hideYouTubeInAppKeyboard()`).
4. Submitting the query dispatches `_yttv[k].instance.resolveCommand({ searchEndpoint: { query } })` (with a hash fallback `#/results?search_query=...`).

## Focus Highlighting & Repeated Searches

- `syncTopSearchFocusHighlight()` monitors `focusin`, `focusout`, D-pad `keydown` timers, and DOM mutations to apply a high-contrast white pill highlight (`#F1F1F1` background, `#0F0F0F` text, `3px solid #FFFFFF` outline) whenever the top Search bar is focused on either the Home screen or the `#/search` results screen.
- Pressing `ArrowUp` from search results or suggestions falls back to focusing the top Search bar if native spatial navigation hits a dead-end.
- Pressing `ArrowDown`, `ArrowLeft`, or `ArrowRight` blurs the `EditText`/search element so focus highlights cleanly clear when moving away.
- Pressing `Back` while `FireTVIME` is open is intercepted in `EditText.onKeyPreIme(KeyEvent.KEYCODE_BACK)` to immediately dismiss the keyboard and dialog on the first press.

## Voice Search & Known Limitations

- Pressing and holding the Fire TV remote microphone button while `FireTVIME` is open transcribes speech directly into the search input without triggering global Alexa search.
- `TvTubeBridge.startVoiceSearch()` also bridges `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` for devices with a system speech recognizer. Fire TV Stick devices without Google/system speech recognition service installed show a toast indicating voice search service is unavailable when invoked via Web Speech API.
