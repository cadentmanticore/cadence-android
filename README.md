# Cadence

A native Android music player in Kotlin and Jetpack Compose. Android 8.1 (API 27) and newer.

## Build

Requires JDK 17, Android SDK 35 and Gradle 8.9.

```sh
gradle testDebugUnitTest
gradle assembleRelease   # app/build/outputs/apk/release/app-release.apk
```

The release build is minified and signed with the debug key. Configure your own keystore before distributing it.

## Providers

Online sources are off until enabled in Settings > Sources & Accounts. Jamendo needs a client ID,
YouTube result lists need your own Data API key, and personal servers need your address and login.
No keys or passwords belong in this repository.

## Project state

See [CADENCE_AUTONOMOUS_PROGRESS.md](CADENCE_AUTONOMOUS_PROGRESS.md) for what is verified, what is only built, and what is not possible.
