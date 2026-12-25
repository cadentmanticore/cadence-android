# Cadence: progress (resume here)

Version `3.0.0-alpha1`. State, evidence and next steps: `CADENCE_HANDOFF.md`, `CADENCE_FEATURE_STATUS.md`, `CADENCE_TEST_REPORT.md`.

## Done this session
Repository audit; root-duplicate fix; Home editor; word lyrics; AudD recognition; Resonance; empty-Player contrast fix; owner-address configuration; screen tests; documentation.

## Working notes
- Edit Android code in `android/` only.
- After changing settings or registries: `CADENCE_WRITE_CATALOG=1 gradle testDebugUnitTest`, copy `assets/catalog.json` to `src/data/`, run `node scripts/gen-docs.mjs`.
- On a 4 GB machine set `org.gradle.jvmargs=-Xmx1400m` in `~/.gradle/gradle.properties`.

## Next
See "Next steps" in the handoff.

## History
Earlier 2.0 notes: `android/CADENCE_AUTONOMOUS_PROGRESS.md`.
