# Ownership architecture

Operating guide: `CADENCE_OWNER_HEADQUARTERS.md`. Threats: `CADENCE_SECURITY_MODEL.md`.

## Roles
| Role | Where it lives | Can |
|---|---|---|
| Guest | no account | All local features |
| User | `users.role = 'user'` | Settings sync, devices, Resonance, own data export and deletion |
| Owner | `users.role = 'owner'` (database allows one) | Users, devices, flags, releases, audit, repository and builds |
| Administrator | **not implemented** | — |

## Authority
1. Claim once with `CADENCE_OWNER_SETUP_TOKEN` (server secret, 24+ characters) for the address in `CADENCE_OWNER_EMAIL`. No defaults, no master password.
2. Every owner and GitHub route calls `requireOwner`: role from the database, TOTP enabled, session passed MFA.
3. Destructive or sensitive actions also need `requireElevated` (fresh code, five minutes).
4. The Android app holds no role flag that grants anything, and no GitHub token.

## Project management path
Owner browser → `/hq` → server (holds `GITHUB_TOKEN`) → GitHub API: files, branches, pull requests, tags, Actions builds and artifacts. Builds run on GitHub runners.

## Recovery
Recovery codes; `scripts/owner.mjs reset-mfa` / `revoke-sessions` on the server; `scripts/backup.sh` for the database.

## Remaining work
Administrator role with scoped permissions; app reading feature flags; configuration versioning; production signing in CI using repository secrets; audit export and alerting; deploying the server somewhere permanent (the app needs its HTTPS address).

## Server configuration
`DATABASE_URL`, `CADENCE_SECRET_KEY`, `CADENCE_OWNER_EMAIL`, `CADENCE_OWNER_SETUP_TOKEN`; optional `GITHUB_TOKEN`, `RESEND_API_KEY`, `EMAIL_FROM`, `CADENCE_PUBLIC_URL`.
