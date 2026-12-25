# Release guide

## Build variants
| Command | Output |
|---|---|
| `gradle testDebugUnitTest` | unit tests |
| `gradle assembleDebug` | debug APK |
| `gradle assemblePreview` | minified, **debug-signed** test APK |
| `gradle assembleRelease` | minified APK, **unsigned** unless a keystore is supplied |

Requires JDK 17, Android SDK 35, Gradle 8.9 (no wrapper is committed).

## Production signing
Create a key once, keep it outside the repository and back it up offline:
`keytool -genkeypair -v -keystore cadence.jks -alias cadence -keyalg RSA -keysize 4096 -validity 9125`
Then set `CADENCE_KEYSTORE`, `CADENCE_KEYSTORE_PASSWORD`, `CADENCE_KEY_ALIAS`, `CADENCE_KEY_PASSWORD` and run `gradle assembleRelease`. Losing the key means users cannot update.

## Publish
1. Bump `versionCode` and `versionName`.
2. `CADENCE_WRITE_CATALOG=1 gradle testDebugUnitTest`, copy `app/src/main/assets/catalog.json` to the web `src/data/`, run `node scripts/gen-docs.mjs`.
3. Upload the APK somewhere over HTTPS, compute `sha256sum`.
4. Headquarters → Platform → Releases: save draft, publish. Withdraw to roll back.

## Install
Download on the phone, allow installs from the browser, open the APK. An APK signed with a different key cannot update an existing install: **back up settings first**, then uninstall (local playlists and history are lost on uninstall).

## 3.0.0-alpha1 notes
Listening modes, gesture editor, 13 Quick Settings tiles, action widgets, 106 themes, Settings button in Search, Feature Explorer, optional account and settings backup, API 26, web control center. Pill swipe direction is now left = previous, right = next, as specified (2.0 was the reverse); artwork swipes are unchanged.

## Backup and recovery
Server: `scripts/backup.sh`. App: Settings → Backup & Restore. Source: Git.
