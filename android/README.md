# Cadence

A native Android music player in Kotlin and Jetpack Compose. Android 8.0 (API 26) and newer.

```sh
gradle testDebugUnitTest
gradle assemblePreview    # minified test APK, debug-signed
gradle assembleRelease    # unsigned unless CADENCE_KEYSTORE is set
```
JDK 17, Android SDK 35, Gradle 8.9. After changing registries or settings:
`CADENCE_WRITE_CATALOG=1 gradle testDebugUnitTest`.

Online providers are off until enabled. No keys or passwords belong in this repository.
Project documentation (`CADENCE_*.md`) and the backend live in the parent project.
