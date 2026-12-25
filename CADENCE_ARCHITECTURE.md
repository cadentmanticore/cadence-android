# Architecture

```
┌──────────── Android app (android/, Kotlin + Compose) ────────────┐
│ ui/ screens & design system        settings/ one Settings object │
│ playback/ Media3 service ⇄ PlayerConnection                      │
│ command/Actions ◄── gestures/ · tiles/ · widgets/ActionWidget    │
│ modes/ · audio/ · data/ (Room, MediaStore) · online/ providers   │
│ cloud/ optional client (session token in Keystore store)         │
└───────────────────────────┬──────────────────────────────────────┘
                            │ HTTPS  /api/v1  (Bearer)
┌──────────── Web app (src/, Next.js) ─────────────────────────────┐
│ pages: / /features /gestures /account /hq   (cookie sessions)    │
│ app/api/v1/[...path] → server/{core,account,owner,github}        │
└──────────────┬──────────────────────────────┬────────────────────┘
          PostgreSQL (Drizzle)          GitHub REST API → Actions (builds)
```

## Decisions
- **Keep the existing 2.0 app.** Its data layer, providers, playback service and widgets were retained; 3.0 adds to them.
- **One action registry** is the only place behaviour is defined for gestures, tiles, action widgets.
- **One modular monolith** for the backend. No microservices.
- **Builds run on GitHub Actions**, never on the web server. The console only triggers and reads them.
- **Files are edited in Git**, not on the server disk, so every change has history and can be restored.
- **Local first.** The app never requires an account for local playback.

## Android layers
`domain/` models and source interfaces; `data/` Room and MediaStore; `online/` provider clients; `playback/resolver/` turns a track into a stream URL at load time so tokens never sit in media items. Manual dependency injection through `di/AppContainer`. A single Gradle module; splitting into modules is future work.

## Data models
Android: Room entities for tracks, albums, artists, playlists, favorites, play stats, lyrics cache; `Settings` (serialized JSON) for all customization.
Server: see `src/db/schema.ts` (users, sessions, tokens, devices, device_commands, sync_blobs, audit_log, feature_flags, announcements, releases, reports, rate_limits).

## Dependencies
Android: AGP 8.7.3, Kotlin 2.1.0, Compose BOM 2024.12.01, Media3 1.5.1, Room 2.6.1, OkHttp 4.12, Haze 1.6.10 (`gradle/libs.versions.toml`, `app/build.gradle.kts`). Web: Next.js 16, React 19, Drizzle ORM, Tailwind 4. No new third-party runtime dependency was added in 3.0 on either side. No automated vulnerability scan of the Gradle dependencies has been run.

## Added in this session
- `settings/HomeLayout.kt` + `ui/screens/HomeEditor.kt`: section order and visibility in `Settings.home`; `History` gives undo/redo.
- `lyrics/Lrc.kt`: enhanced LRC word stamps become `LyricLine.words`. Nothing is interpolated.
- `recognition/AudD.kt` + `ui/screens/Recognize.kt`: 9 s AAC clip to AudD with the user's token (Keystore store); clip deleted afterwards.
- `social/`: **Resonance**. `ResonanceApi` (pure JVM client), `Sync` (pure rules), `ResonanceSession` (2 s polling while the app process lives).
- Server `server/resonance.ts`; tables `rooms`, `room_members`, `room_events`, `room_queue`.

### Resonance design
- Each listener plays their **own copy**, matched by title and artist. No audio or stream URL crosses the server.
- The server stamps playback updates with its own clock; followers add the age and half the round trip, and seek only when drift exceeds 1.5 s.
- Host and co-hosts publish when the person changes song, play state or position, and follow only other people's changes.
- Membership is checked on every request. Members see display names, never emails or account ids.
- Limits: 25 people, 100 queued songs, rooms expire after 12 h without the host. One hosted room per account.
- Polling adds up to about 2 s before a change is seen. WebSockets would reduce this but need a long-running server.
- The shared queue is a list for people to see; it does not auto-play yet.
