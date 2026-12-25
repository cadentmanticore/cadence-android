# Cadence test report

Environment: Linux sandbox, Temurin JDK 17, Gradle 8.9, Android SDK 35. No KVM, so **no emulator or physical device**.

| Check | Result |
|---|---|
| Baseline before changes: `testDebugUnitTest`, `assemblePreview` | Passed (26 tests) |
| `gradle testDebugUnitTest` after changes | Passed, including `ScreenTest`, `LiveServerTest` (server check enabled; AudD check run once earlier) |
| `gradle assemblePreview assembleRelease` (R8) | Passed. APKs built, **not installed or run** |
| `gradle lintDebug` | Completes; 5 errors, 166 warnings (below) |
| Backend `node --test tests/api.test.mjs` on an empty database | 2/2 passed |
| Web `next build` | Passed; all routes present (before the fix: only `/404`) |

Test APK: `artifacts/cadence-3.0.0-alpha1-test.apk`, debug-signed, not for production.
SHA-256 `0fe04a1728271c550f1c88730854aebe793db609dd03be96bcf90ff7c14dd40a`.

## What the screen tests are
Robolectric (SDK 34) with native graphics boots `MainActivity`, opens every route and performs a touch drag. Screenshots are in `docs/screenshots/`.
They do **not** cover audio, the playback service (left unbound, since Robolectric cannot host a Media3 session), Keystore behaviour, permissions dialogs, widgets on a launcher or notifications.

## Lint errors (not fixed)
- 4 × `ProduceStateDoesNotAssignValue`: the flagged lambdas do assign `value`; treated as false positives.
- 1 × `MissingIntentFilterForMediaSearch`: Android Auto voice search is not handled.

## Running the optional checks
```
createdb cadence_test            # throwaway; push the schema, start the server with
                                 # CADENCE_OWNER_SETUP_TOKEN and CADENCE_OWNER_EMAIL set
BASE=http://127.0.0.1:3100 node --test tests/api.test.mjs      # same two variables in this shell
CADENCE_TEST_SERVER=http://127.0.0.1:3100 CADENCE_TEST_AUDD=1 gradle testDebugUnitTest
```

## Device checklist still to run
Play, background and lock screen; notification and headset buttons; incoming call focus; queue restore; word lyrics with an enhanced LRC; recognition with a token; two phones in a Resonance room; widgets; Android 8 and 13–15.
