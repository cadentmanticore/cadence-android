# Platform compatibility

| Platform | Status | Tested |
|---|---|---|
| Android 8.0–15 phones | Primary target (minSdk 26, target 35) | Compiles; lint reports no `NewApi` errors. **3.0 not run on any device or emulator** (no hardware virtualization here) |
| Tablets, foldables | Phone layout stretches | No |
| Android Auto | Browse/search tree from 2.0; lint flags a missing voice-search intent filter | No |
| Wear OS, Android TV | Not started | — |
| iOS, iPadOS | Not started | — |
| Desktop | Not started | — |
| Web | Account, catalogues and Owner Headquarters only; no playback | API tests; screenshots at 390px in headless Chromium |

2.0's notes report a device pass on an API 27 emulator. That was not repeated for 3.0.

## Features needing newer Android
| Feature | API |
|---|---|
| Tile subtitles | 29 (older: appended to label) |
| Real backdrop blur | 31 |
| One-tap "add tile" prompt | 33 (older: use the system editor) |
| Notification permission prompt | 33 |

API 26 specifics: 2.0 required 27. The minimum was lowered after lint; runtime behavior on 8.0 is unverified.
