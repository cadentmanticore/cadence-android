# Cadence: feature audit (repository as received, then this session's changes)

## What was there
- **Version:** `3.0.0-alpha1` (versionCode 3). Already a substantial native Kotlin/Compose app, not a prototype.
- **Android** (`android/`): one Gradle module; AGP 8.7.3, Kotlin 2.1.0, Compose, Media3 1.5.1, Room. **minSdk 26**, target/compile 35 (older notes say API 27; Gradle says 26).
- **Backend** (repository root, `src/`): Next.js + PostgreSQL: accounts, TOTP, owner role, Owner Headquarters, GitHub operations.
- **Working foundations (by code review and existing unit tests):** playback service, queue restore, media session, local library, 25 widget types, tiles, themes and studios, listening modes, multiple providers, settings backup.

## Defects and risks found
| Finding | Effect | Action |
|---|---|---|
| A duplicate Android project at the root (`app/`, `gradle/`, `tools/`, Gradle files), byte-identical to `android/` | Next.js treats a root `app/` as its router, so the backend built **only `/404`** | Root copy removed (originals in `android/` and Git history); CI now runs in `android/` |
| `README.md` linked a missing `CADENCE_HANDOFF.md` | No handoff | Written |
| A personal email was the built-in default owner address | Identity hard-coded in a public repository | `CADENCE_OWNER_EMAIL` is now required |
| Enhanced LRC word stamps were not parsed | `<00:12.00>` tags shown inside lyric text | Parsed and highlighted |
| Player with nothing playing, light theme: dark title on dark backdrop | Unreadable heading | Fixed |
| No home rearranging, recognition or shared listening | Required features missing | Added (see status) |
| `gradle.properties` asks for a 3 GB heap | Daemon killed on a 4 GB machine | Left as is; override in `~/.gradle/gradle.properties` |

## Still risky
- Nothing has been run on a phone or emulator in this session (no hardware virtualization).
- `usesCleartextTraffic="true"` for LAN music servers.
- Android Auto voice search: lint reports a missing `MEDIA_PLAY_FROM_SEARCH` intent filter.
- Online providers have not been exercised against their live services (AudD upload is the exception).
- UI strings are English only and mostly hard-coded.

## Licensing and provider concerns
- The repository has **no LICENSE file**; the owner should choose one before distributing.
- Metrolist and ArchiveTune are GPL-3.0. No code or assets were copied from either.
- In-app YouTube Music streaming/downloading is deliberately not offered (no permitted API).
- LRCLIB, AudD, Jamendo and the other services have their own terms; review them before public release.
- A full third-party licence screen for bundled libraries is not yet present.
