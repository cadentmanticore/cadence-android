# Cadence feature status

Labels: **Implemented and tested** (an automated test exercised the behaviour) · **Implemented but not tested** · **Partially implemented** · **Blocked by external dependency** · **Not started**.
No feature has been tested on a physical device or emulator in this session. The per-item list is `CADENCE_FEATURE_CATALOG.md`.

| Area | Status | Evidence / gap |
|---|---|---|
| Screen navigation (all routes open) | Implemented and tested | `ScreenTest` boots the real activity (JVM) |
| Home layout editor: drag, hide, reorder | Implemented and tested | Touch drag test, model tests, screenshot |
| Home layout undo/redo, saved layouts, copy/import | Partially implemented | Model tested; buttons not driven by tests. Player, widget and quick-action drag editing: not started |
| Themes incl. System, White, Black; studios | Implemented but not tested | Contrast unit tested; few screens reviewed |
| Theme editor, import/export | Implemented but not tested | |
| Local playback, background, media session, notification | Implemented but not tested | Earlier 2.0 notes report emulator checks; not repeated |
| Queue, shuffle, repeat, speed, sleep timer | Implemented but not tested | |
| Equalizer / DSP / crossfade | Implemented but not tested | Math unit tested; audio never heard |
| Local library, playlists, favourites, history | Implemented but not tested | |
| Line-synced lyrics, offset, LRC import, tap-to-sync | Implemented but not tested | |
| Word-level lyrics (enhanced LRC only) | Partially implemented | Parser tested; highlighting not seen on a device. LRCLIB gives line timing only |
| Lyrics translation | Not started | |
| Music recognition | Blocked by external dependency | Needs the user's AudD token. Upload/reply verified with AudD's public test token; microphone capture untested |
| Resonance: server rooms, permissions, chat, queue | Implemented and tested | `tests/api.test.mjs` |
| Resonance: Android API client | Implemented and tested | `LiveServerTest` against a running server |
| Resonance: live playback following, UI in a room | Implemented but not tested | Sync rules unit tested; needs two devices |
| Sharing albums, playlists, themes or files in chat | Not started | |
| Email/password account, TOTP, sessions, deletion | Implemented and tested | API tests (server); Android screens not driven |
| Cloud sync | Partially implemented | Settings only. Playlists, favourites, history: not started |
| Google sign-in (Credential Manager) | Not started | Needs a Google Cloud OAuth client |
| Owner role and authorization | Implemented and tested | API tests |
| Owner Headquarters GitHub/build tools | Implemented but not tested | Needs `GITHUB_TOKEN` |
| Separate administrator role | Not started | Only owner and user |
| Online providers | Implemented but not tested | Need accounts/servers/keys |
| Downloads | Implemented but not tested | Only where the source permits |
| Widgets (25) and action widgets, Quick Settings tiles | Implemented but not tested | |
| Ambient view and screen saver | Implemented but not tested | Not the system AOD |
| Accessibility | Partially implemented | Labels and drag alternatives; no TalkBack or font-scale pass |
| Localization | Not started | |
| Google Cast | Not started | |
