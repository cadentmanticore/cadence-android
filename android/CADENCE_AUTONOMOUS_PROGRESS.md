> **Historical: this is the 2.0 progress file.** Current status is in `CADENCE_AUTONOMOUS_PROGRESS.md` at the project root.

# Cadence 2.0: progress and handoff

Status labels: **Device** = exercised on an emulated Android 8.1 (API 27) with the release APK.
**Unit** = covered by JVM tests. **Built** = implemented and compiled, not exercised at runtime.

## Completed

| Area | State | Notes |
|---|---|---|
| Release APK (R8, about 3.8 MB), min API 27, target 35 | Device | Signed with a **debug key** |
| Onboarding, permission, local library scan, embedded artwork | Device | |
| Home, Library, Settings, Now Playing, Queue, Equalizer, Theme gallery, Widget gallery | Device | Visually checked |
| Playback, queue restore after reinstall, media session with custom actions | Device | No audio output on the emulator |
| Artwork backdrop following the current track | Device | Software blur, no API 31 needed |
| Widgets (25) | Device (in-app inflation) | Not placed on a launcher |
| 9-band and parametric EQ, bass shelf, preamp, balance, mono, ReplayGain math | Unit (math) | Audible result unverified |
| Lyrics parser, natural-language search, smart lists, tag cleanup, theme scope, settings round-trip | Unit | |
| Theme editor, import/export, Glass/Background/Animation/Gesture/Typography/Layout/Icon/Player studios | Built | |
| Overlapping crossfade, sleep timer, speed, pitch, virtualizer, loudness, per-output profiles | Built | |
| Synced lyrics UI, offset, LRC import, tap-to-sync, karaoke sweep (line level) | Built | |
| Notification buttons, Android Auto browse/search tree | Built | Auto not tested |
| Ambient view, screen saver service | Built | |
| App lock, screenshot block, Keystore secrets, backup/restore, data deletion | Built | |
| Local, Radio Browser, Internet Archive, Audius, Jamendo, Subsonic/Navidrome, Jellyfin, Deezer/iTunes previews, YouTube Data API search | Built | Not tested against live services |
| Offline downloads (own servers and Internet Archive) | Built | |

## Partial

- Glass backdrop blur on bars needs Android 12+; older versions use a denser material.
- Parametric EQ is in-app DSP (16-bit PCM). Other formats pass through unprocessed.
- Moods are keyword matches on tags, not audio analysis.
- Karaoke highlight is per line: sources provide no word timing.
- Library loads fully into memory; a play action queues a window of 400 tracks.
- MusicBrainz/Cover Art Archive enrichment code is kept but not wired into the new UI.
- UI strings are English only and mostly hardcoded.

## Not possible or not included

- In-app YouTube Music streaming, account or suggestions (no permitted API).
- Replacing the system Always-On Display.
- Controlling Android's media notification layout.
- Google Cast.

## Defects found on device and fixed

1. Crash on first counted play on Android 8.1-10: the previous code used SQL `ON CONFLICT DO UPDATE`.
2. Crash after recording a play: widget refresh touched the player off the main thread.
3. List text unreadable through the navigation bar without blur.
4. Ambient preview painted outside its bounds.
5. Artwork Clock widget failed to load (`setGravity` is not allowed in RemoteViews on 8.1).
   Found by the in-app widget self-test (24/25). The fix is in the final APK but the self-test
   was **not re-run** afterwards. Re-run it: Settings > Advanced > Widget self-test.

## Build and test results

- `gradle testDebugUnitTest`: 14 tests, 0 failures.
- `gradle assembleRelease`: success. APK SHA-256
  `fcf698b5da91d1bca20275d23ba6b6438c5a38ac10bbe9dbfe0e38b8282f0967`.
- No crashes in the last emulator pass (run on the build before the final widget fix).

## Architecture decisions

- Kept the existing data layer, providers and resolvers; replaced UI, theme system and playback.
- One serializable `Settings` object (`settings/`) drives app, service, widgets and ambient view.
- Stream URLs are resolved inside the player at load time, so tokens never enter media items.
- Room schema 5 adds `source`, `externalId`, `genre`, so favorites, playlists and history work for online tracks.
- One Gradle module with feature packages. Splitting into modules is a reasonable next step.
- `tools/gen_widgets.py` generates widget XML, receivers and icons. After editing it, paste the
  printed receiver list (`tools/receivers.xml`) into the manifest.

## Main paths (under `app/src/main/kotlin/com/cadentelite/cadence`)

`ui/` screens and design system, `playback/` service and controller, `audio/` DSP, `artwork/`,
`widgets/`, `aod/`, `settings/`, `intelligence/`, `lyrics/`, `online/`, `downloads/`, `security/`, `backup/`.

## Next tasks, in order

1. Listen on real hardware: EQ, crossfade, ReplayGain, Bluetooth and headset buttons.
2. Place widgets on several launchers and resize them.
3. Test Android Auto with the desktop head unit.
4. Test each online provider and a Navidrome and Jellyfin server.
5. Test Android 13, 14 and 15 (permissions, foreground service rules).
6. Add instrumentation tests, including a Room 4 to 5 migration test.
7. Create a release keystore, move strings to resources, profile memory and frame time.

## External blockers

- No GitHub push credentials in the build sandbox: commits are delivered as a git bundle.
- A physical device, car and provider accounts were not available.
