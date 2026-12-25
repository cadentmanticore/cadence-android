# Cadence 3.0 master specification and traceability

Condensed from the owner's brief; section numbers match it. Status: **Done** (implemented and verified to the level stated), **Built** (implemented, runtime not verified), **Partial**, **Not started**, **Blocked**.

| § | Requirement | Status | Notes |
|---|---|---|---|
| 1 | Audit existing repository, keep what works, API 26 | Done | 2.0 baseline built and tested before changes; minSdk lowered to 26 |
| 2 | Integrated platform, native Android app | Partial | Native app + backend + web console |
| 3 | 5,000+ catalogue entries with explorer | **Partial: target not met** | See feature catalogue for exact count |
| 3 | 5,000+ gesture combinations | Done | 10,030 assignable |
| 3 | 125+ widget variants | Built | 25 types + one-function action widgets (shared layout) |
| 3 | 100+ themes | Built | 106, contrast tested |
| 3 | 100+ effects and animations | Not started | Only motion and glass settings |
| 3 | 20+ listening modes | Done (logic) | 21 |
| 3 | 20+ screens | Built | |
| 3 | 10+ icon families | Partial | 4 |
| 4 | Liquid design, Pure White/Black, custom image backgrounds | Built | No reference images were supplied |
| 5 | Screens and navigation; Settings in Search header | Built | Missing: Listen Together, music recognition, Help screen in app |
| 6 | Playback engine and interactive pill | Built | Inherited from 2.0; pill now fully configurable |
| 7 | Lyrics | Partial | Synced/plain, offset, import, tap-to-sync. No translation, search UI or word timing |
| 8 | Audio engine | Partial | EQ, parametric, ReplayGain, crossfade, per-output. No spatial audio. Sound never verified by ear |
| 9 | Listening modes | Built | Scheduling, custom, import/export; no mode-specific widgets beyond action widgets |
| 10 | Gesture engine | Built | 5 surfaces, 17 gestures, conflicts, test pad, import/export. No conditions, parameters, keyboard or headset remapping, or multiple profiles |
| 11 | Widgets and editor | Built | Editor covers the 25 types only |
| 12 | Notification, Quick Settings, lock screen, AOD | Built | 13 tiles; no music-recognition tile (no provider). AOD replacement blocked by Android |
| 13 | Accounts | Partial | Register, sign-in, MFA, sessions, devices, export, delete. Email features need a mail provider |
| 14 | Providers | Built | Inherited; none tested live. No plugin loading |
| 15 | AI features | Partial | On-device smart lists and rule-based natural-language search only |
| 16 | Recognition; Listen Together | Not started | Recognition needs a licensed service |
| 17 | Security | Partial | Threat model and controls; no pen test or dependency audit |
| 18 | Exclusive server-enforced owner | Done | API tested |
| 19A | Owner overview | Done | |
| 19B–C | Files and Developer Studio | Partial | GitHub-backed editor; no terminal or diagnostics |
| 19D | Build Center | Partial | GitHub Actions; write paths untested (no token) |
| 19E | Git operations | Partial | Reads verified; writes untested; no conflict resolution |
| 19F | Releases | Partial | Records, channels, checksums, withdraw; no staged rollout or updater |
| 19G | Infrastructure | Partial | Health, flags, maintenance; backup is a script |
| 19H | User management | Partial | No custom roles |
| 19I | Platform controls | Partial | No targeted notifications or config versioning |
| 20 | Device management | Partial | Approved fixed requests + ADB script |
| 21 | Owner security and recovery | Done | MFA, step-up, recovery codes, CLI |
| 22 | Multi-platform | Partial | Android and web only |
| 23 | Performance and accessibility | Partial | Not profiled; not audited with TalkBack |
| 24 | Six phases | Partial | Phase 2 designs exist as working screens, not separate mockups; phases 5–6 lack device testing and a production signature |
| 26 | Persistent documents | Done | |
| 27 | Release acceptance | **Not met** | Alpha only. See test report |
