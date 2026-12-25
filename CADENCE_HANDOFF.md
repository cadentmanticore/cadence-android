# Cadence handoff

## What changed
- **Fixed:** the backend served only `/404` because of a duplicate Android project at the repository root (removed; `android/` is the only copy; CI updated).
- **Added:** Home layout editor, word-level lyrics for enhanced LRC, music recognition (AudD), Resonance shared listening (server + app).
- **Fixed:** unreadable empty Player title on light themes; home-header mark; owner address no longer hard-coded.
- **Tests:** screen rendering and drag tests, live server test, more unit and API tests.

## What works, and how we know
See `CADENCE_FEATURE_STATUS.md` and `CADENCE_TEST_REPORT.md`. In short: logic, server and screen composition are tested; **nothing has run on a phone**.

## Build
```
cd android && gradle testDebugUnitTest assemblePreview    # JDK 17, SDK 35, Gradle 8.9
npm install && npm run build                              # backend, repository root
npx drizzle-kit push                                      # creates the new room_* tables
```
Test APK: `artifacts/cadence-3.0.0-alpha1-test.apk` (debug-signed; rebuilt after the last change).
Not pushed to GitHub; no release was published.

## You need to provide
| For | What |
|---|---|
| Accounts, sync, Resonance | The server deployed at an HTTPS address, entered in Account & Sync |
| Ownership | `CADENCE_OWNER_EMAIL` (**new: required**), `CADENCE_OWNER_SETUP_TOKEN`, `CADENCE_SECRET_KEY` |
| Recognition | An AudD token (dashboard.audd.io), entered in the app |
| Production APK | A keystore via `CADENCE_KEYSTORE*` variables |
| GitHub tools in Headquarters | A fine-grained `GITHUB_TOKEN` |
| Legal | A LICENSE file for the repository |

## Known bugs and limits
- Resonance follows only songs found in your library, favourites or history; its queue does not auto-play.
- Android Auto voice search is not handled.
- If you had already claimed ownership, nothing changes; a new claim needs `CADENCE_OWNER_EMAIL`.

## Next steps, in order
1. Install the APK and run the device checklist in the test report.
2. Deploy the server and try Resonance with two phones.
3. Sync playlists and favourites between devices.
4. Third-party licence screen and repository LICENSE.
5. Instrumented tests for the playback service; drag editing for the player.
