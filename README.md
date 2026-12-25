# Cadence

- `android/` – the native Android app (the product).
- `src/` – backend API, account pages, Feature Explorer and Owner Headquarters (Next.js + PostgreSQL).
- `tests/api.test.mjs`, `scripts/` – API test, owner recovery, backup, document generator.

Start with [CADENCE_HANDOFF.md](CADENCE_HANDOFF.md). The Android app is built from `android/` only (`cd android && gradle assemblePreview`). Owner setup: [CADENCE_OWNER_HEADQUARTERS.md](CADENCE_OWNER_HEADQUARTERS.md).
